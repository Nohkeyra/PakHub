package com.example.core.localization

import android.content.res.Resources
import java.util.Locale

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    BAHASA_MELAYU("ms");

    fun toLocale(): Locale = Locale.forLanguageTag(tag)

    companion object {
        /** The language of the phone itself, whatever the app was set to. Malay or else English. */
        fun ofPhone(): AppLanguage = fromTag(Resources.getSystem().configuration.locales[0]?.language)

        fun fromTag(tag: String?): AppLanguage = when (tag?.lowercase(Locale.ROOT)) {
            "ms", "ms-my", "my" -> BAHASA_MELAYU
            else -> ENGLISH
        }
    }
}
