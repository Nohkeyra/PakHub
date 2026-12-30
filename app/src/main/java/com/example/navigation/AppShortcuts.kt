package com.example.navigation

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.localized

/** A place inside the app that a widget or a long press on the app's icon can open. */
enum class AppPlace(val key: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    WAITING("waiting", R.string.shortcut_waiting, R.drawable.shortcut_waiting),
    CALENDAR("calendar", R.string.nav_calendar, R.drawable.shortcut_calendar),
    BOOKING("booking", R.string.nav_booking, R.drawable.shortcut_booking),
    DOCUMENTS("documents", R.string.nav_documents, R.drawable.shortcut_documents),

    /** Where the notification of a message from the restaurant leads; not offered on the app's icon. */
    INBOX("inbox", R.string.inbox_title, R.drawable.ic_notification),

    /** Where the server's own alert leads; not offered on the app's icon. */
    HEALTH("health", R.string.diagnostics_title, R.drawable.ic_notification),
    ;

    companion object {
        /** Any app can start the main activity, so an unknown key is no place at all. */
        fun of(key: String?): AppPlace? = entries.firstOrNull { it.key == key }

        val forGuest = listOf(BOOKING)
        val forCustomer = listOf(BOOKING, DOCUMENTS)
        val forAdmin = listOf(WAITING, CALENDAR, BOOKING)
    }
}

/** What a long press on the app's icon offers: only what this account can use, in the language of the app. */
object AppShortcuts {
    fun show(context: Context, places: List<AppPlace>, language: AppLanguage) {
        val words = context.localized(language)
        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            places.mapIndexed { rank, place ->
                ShortcutInfoCompat.Builder(context, place.key)
                    .setShortLabel(words.getString(place.label))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(icon(context, place.icon)))
                    .setRank(rank)
                    .setIntent(
                        Intent(context, MainActivity::class.java)
                            .setAction(Intent.ACTION_VIEW)
                            .putExtra(MainActivity.EXTRA_PLACE, place.key),
                    )
                    .build()
            },
        )
    }

    /** An adaptive icon is 108 dp wide, and the launcher cuts its own shape out of the middle. */
    private fun icon(context: Context, @DrawableRes glyph: Int): Bitmap {
        val dp = context.resources.displayMetrics.density
        val size = (108 * dp).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ContextCompat.getColor(context, R.color.wawasan_dark_surface))
        val inset = (38 * dp).toInt()
        ContextCompat.getDrawable(context, glyph)?.mutate()?.apply {
            setTint(ContextCompat.getColor(context, R.color.wawasan_dark_accent))
            setBounds(inset, inset, size - inset, size - inset)
            draw(canvas)
        }
        return bitmap
    }
}
