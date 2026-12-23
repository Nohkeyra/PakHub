package com.example.core.localization

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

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
 */
@Composable
fun LocalizedContent(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current

    val localizedConfiguration = remember(baseConfiguration, language) {
        Configuration(baseConfiguration).apply {
            setLocale(language.toLocale())
        }
    }
    val localizedContext = remember(baseContext, localizedConfiguration) {
        LocalizedContext(baseContext, baseContext.createConfigurationContext(localizedConfiguration).resources)
    }

    // Dialogs and bottom sheets open their own window, which reads the language from the
    // activity and not from the values provided below.
    SideEffect {
        val resources = baseContext.resources
        if (resources.configuration.locales[0] != language.toLocale()) {
            @Suppress("DEPRECATION")
            resources.updateConfiguration(localizedConfiguration, resources.displayMetrics)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration,
        content = content,
    )
}
