package com.example.feature.lock

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BatikBand
import com.example.core.designsystem.WawasanBrandEmblem
import com.example.feature.more.BusyButton

/** Optional lock: fingerprint, face or the phone's own screen lock before the app opens. */
object AppLock {
    private const val PREFERENCES = "wawasan_device"
    private const val KEY = "app_lock"
    const val RELOCK_AFTER_MS = 60_000L

    /** Fingerprint with a screen-lock fallback exists from Android 11. */
    fun isAvailable(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        context.getSystemService(BiometricManager::class.java)?.canAuthenticate(authenticators()) ==
        BiometricManager.BIOMETRIC_SUCCESS

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(KEY, false) && isAvailable(context)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()
    }

    /** With the lock on, the list of recent apps must not show what is behind it. */
    fun hideFromRecents(activity: Activity) {
        val isLocked = isEnabled(activity)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!isLocked)
        } else if (isLocked) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun ask(activity: Activity, title: String, onSuccess: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(authenticators())
            .build()
            .authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                },
            )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun authenticators() =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        WawasanBrandEmblem(size = 140.dp)
        BatikBand()
        Text(
            stringResource(R.string.lock_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        BusyButton(stringResource(R.string.lock_open), onClick = onUnlock)
    }
}
