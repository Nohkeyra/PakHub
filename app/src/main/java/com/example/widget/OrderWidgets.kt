package com.example.widget

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.glance.appwidget.updateAll
import com.example.WawasanApplication
import com.example.core.localization.AppLanguage
import com.example.domain.model.OrderRecord
import com.example.feature.lock.AppLock
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

internal data class WidgetSessionKey(val uid: String, val isAdmin: Boolean)

sealed interface WidgetContent {
    data object SignedOut : WidgetContent
    data object Failed : WidgetContent
    data class Orders(val orders: List<OrderRecord>, val isAdmin: Boolean, val isOld: Boolean = false) : WidgetContent
}

data class WidgetView(
    val content: WidgetContent,
    val isDark: Boolean,
    val language: AppLanguage,
    val isPrivate: Boolean,
)

/** The orders behind all home screen widgets: read once and shared, so three widgets do not read three times. */
object OrderWidgets {
    private const val LOAD_TIMEOUT_MS = 20_000L

    /** Shorter than the 30 minutes between two updates by Android, so each of those reads again. */
    private const val FRESH_MS = 5 * 60_000L

    private const val LONG_AGO = -FRESH_MS

    private class Known(val session: WidgetSessionKey, val content: WidgetContent.Orders, val at: Long)

    private val mutex = Mutex()

    @Volatile private var known: Known? = null
    @Volatile private var activeSession: WidgetSessionKey? = null
    private val changeCount = MutableStateFlow(0)
    private val loading = MutableStateFlow(false)
    val changes: StateFlow<Int> = changeCount
    val isLoading: StateFlow<Boolean> = loading

    /** Reads the orders again and draws every widget. */
    suspend fun refresh(context: Context) {
        known = known?.let { Known(it.session, it.content, LONG_AGO) }
        redraw(context)
    }

    /** The app has the live orders already; the widgets need no read of their own. */
    suspend fun show(context: Context, uid: String, orders: List<OrderRecord>, isAdmin: Boolean) {
        val session = WidgetSessionKey(uid, isAdmin)
        activeSession = session
        known = Known(session, WidgetContent.Orders(orders, isAdmin), SystemClock.elapsedRealtime())
        redraw(context)
    }

    /** For a new language, theme, app lock setting or account. */
    suspend fun redraw(context: Context) {
        changeCount.update { it + 1 }
        UpcomingOrdersWidget().updateAll(context)
        RespondWidget().updateAll(context)
        SetPriceWidget().updateAll(context)
    }

    /** Stays on after sign-out: switching a widget off would take it from the home screen for good. */
    fun offerAdminWidgets(context: Context) {
        listOf(RespondWidgetReceiver::class.java, SetPriceWidgetReceiver::class.java).forEach {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, it),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    /**
     * Drop data as soon as the verified role or account changes. Widgets can outlive the
     * activity, so their process cache must follow the same session boundary as the workspace.
     */
    suspend fun activateSession(context: Context, uid: String, isAdmin: Boolean) {
        val active = WidgetSessionKey(uid, isAdmin)
        activeSession = active
        if (known != null && known?.session != active) {
            known = null
            redraw(context)
        }
    }

    /** What is known now, without waiting; never return a cache from another role. */
    suspend fun current(context: Context): WidgetView? {
        val user = Firebase.auth.currentUser ?: return view(context, WidgetContent.SignedOut)
        val cached = known ?: return null
        if (cached.session.uid != user.uid) return null
        val isAdmin = try {
            user.getIdToken(false).await().claims["admin"] == true
        } catch (_: Exception) {
            known = null
            return view(context, WidgetContent.Failed)
        }
        val active = WidgetSessionKey(user.uid, isAdmin)
        if (activeSession != null && activeSession != active) return view(context, WidgetContent.Failed)
        if (cached.session != active) {
            known = null
            return null
        }
        return view(context, cached.content)
    }

    suspend fun load(context: Context): WidgetView = view(context, mutex.withLock { loadContent(context) })

    private suspend fun loadContent(context: Context): WidgetContent {
        val user = Firebase.auth.currentUser
        if (user == null) {
            known = null
            return WidgetContent.SignedOut
        }
        loading.value = true
        var unread: WidgetContent = WidgetContent.Failed
        return try {
            withTimeout(LOAD_TIMEOUT_MS) {
                // Resolve the current Firebase role before considering any cached widget data.
                val isAdmin = user.getIdToken(false).await().claims["admin"] == true
                val active = WidgetSessionKey(user.uid, isAdmin)
                if (activeSession != null && activeSession != active) return@withTimeout WidgetContent.Failed
                val cached = known
                val before = cached?.takeIf { it.session == active }
                if (cached != null && before == null) known = null
                if (before != null && SystemClock.elapsedRealtime() - before.at < FRESH_MS) return@withTimeout before.content
                unread = before?.content?.copy(isOld = true) ?: WidgetContent.Failed
                val repository = (context.applicationContext as WawasanApplication).appContainer.orderRepository
                val read = repository.fetchOrders(user.uid, isAdmin)
                val content = WidgetContent.Orders(read.orders, isAdmin, isOld = read.isOldCopy)
                // A role/account transition may have happened while the Firestore read was running.
                if (Firebase.auth.currentUser?.uid != user.uid || (activeSession != null && activeSession != active)) {
                    return@withTimeout WidgetContent.Failed
                }
                // Do not let a slow read overwrite data supplied by a newer session.
                if (known === before || known == null) {
                    known = Known(active, content, if (read.isOldCopy) LONG_AGO else SystemClock.elapsedRealtime())
                }
                content
            }
        } catch (_: TimeoutCancellationException) {
            unread
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            unread
        } finally {
            loading.value = false
        }
    }

    private suspend fun view(context: Context, content: WidgetContent): WidgetView {
        val preferences = (context.applicationContext as WawasanApplication).appContainer.preferencesRepository.preferences.first()
        return WidgetView(
            content = content,
            isDark = preferences.themeMode == AppThemeMode.DARK,
            language = preferences.language,
            isPrivate = AppLock.isEnabled(context),
        )
    }
}
