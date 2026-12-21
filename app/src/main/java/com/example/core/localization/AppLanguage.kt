package com.example.core.localization

import java.util.Locale

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    BAHASA_MELAYU("ms");

    fun toLocale(): Locale = Locale.forLanguageTag(tag)

    companion object {
        fun fromTag(tag: String?): AppLanguage = when (tag?.lowercase(Locale.ROOT)) {
            "ms", "ms-my", "my" -> BAHASA_MELAYU
            else -> ENGLISH
        }
    }
}
