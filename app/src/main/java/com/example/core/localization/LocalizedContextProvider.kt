package com.example.core.localization

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Translated resources around the activity itself. A bare configuration context has no link to
 * the activity, and Google sign-in, permission requests and the app lock all need that link.
 */
private class LocalizedContext(base: Context, private val localized: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = localized
}

/** This context with its texts in [language], for places outside the screens such as a widget. */
fun Context.localized(language: AppLanguage): Context {
    val configuration = Configuration(resources.configuration).apply { setLocale(language.toLocale()) }
    return LocalizedContext(this, createConfigurationContext(configuration).resources)
}

/**
 * Provides a localized [Configuration] and [Context] for instant, flicker-free
 * switching between English (`values/`) and Bahasa Melayu (`values-ms/`) resources.
 * [textScale] comes on top of the text size chosen in Android.
 */
@Composable
fun LocalizedContent(
    language: AppLanguage,
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current

    val localizedConfiguration = remember(baseConfiguration, language, textScale) {
        Configuration(baseConfiguration).apply {
            setLocale(language.toLocale())
            // Asked from Android each time: the activity's own value already carries the last choice.
            fontScale = Settings.System.getFloat(baseContext.contentResolver, Settings.System.FONT_SCALE, 1f) * textScale
        }
    }
    val localizedContext = remember(baseContext, localizedConfiguration) {
        LocalizedContext(baseContext, baseContext.createConfigurationContext(localizedConfiguration).resources)
    }

    // Dialogs and bottom sheets open their own window, which reads the language and the
    // text size from the activity and not from the values provided below.
    SideEffect {
        val resources = baseContext.resources
        val current = resources.configuration
        if (current.locales[0] != language.toLocale() || current.fontScale != localizedConfiguration.fontScale) {
            @Suppress("DEPRECATION")
            resources.updateConfiguration(localizedConfiguration, resources.displayMetrics)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration,
        LocalDensity provides remember(localizedContext) { Density(localizedContext) },
        content = content,
    )
}
