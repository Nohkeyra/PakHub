package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val FOLLOW_PHONE = "system"

private val Context.wawasanPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wawasan_ui_preferences",
)

/** The four sizes of Pu (14, 16, 18 and 20 px), on top of the text size of the phone itself. */
enum class TextSize(val scale: Float) { SMALL(0.875f), NORMAL(1f), LARGE(1.125f), LARGEST(1.25f) }

data class UiPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    /** Null follows the language of the phone. */
    val chosenLanguage: AppLanguage? = null,
    val textSize: TextSize = TextSize.NORMAL,
    val vibrates: Boolean = true,
    val keepsScreenOn: Boolean = false,
    val isFullScreen: Boolean = false,
    /** The pencil that is heard while the icon is drawn. */
    val hasOpenerSound: Boolean = true,
    /** The day on which the icon was last drawn at the start of the app. */
    val openerDay: String? = null,
) {
    /** The language the app speaks now. */
    val language: AppLanguage get() = chosenLanguage ?: AppLanguage.ofPhone()
}

interface AppPreferencesRepository {
    val preferences: Flow<UiPreferences>
    suspend fun update(change: (UiPreferences) -> UiPreferences)
}

class DataStoreAppPreferencesRepository(
    private val context: Context,
) : AppPreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CHOICE = stringPreferencesKey("language_choice")
        /** Versions up to 1.36 kept "en" here for everyone, so only "ms" shows that somebody chose it. */
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val VIBRATES = booleanPreferencesKey("vibrates")
        val KEEPS_SCREEN_ON = booleanPreferencesKey("keeps_screen_on")
        val FULL_SCREEN = booleanPreferencesKey("full_screen")
        val OPENER_DAY = stringPreferencesKey("opener_day")
        val OPENER_SOUND = booleanPreferencesKey("opener_sound")
    }

    override val preferences: Flow<UiPreferences> =
        context.wawasanPreferencesDataStore.data
            .catch { error ->
                if (error is IOException) {
                    emit(androidx.datastore.preferences.core.emptyPreferences())
                } else {
                    throw error
                }
            }
            .map(::read)

    override suspend fun update(change: (UiPreferences) -> UiPreferences) {
        context.wawasanPreferencesDataStore.edit { stored ->
            val next = change(read(stored))
            stored[Keys.THEME_MODE] = next.themeMode.name
            stored[Keys.LANGUAGE_CHOICE] = next.chosenLanguage?.tag ?: FOLLOW_PHONE
            stored.remove(Keys.LANGUAGE_TAG)
            stored[Keys.TEXT_SIZE] = next.textSize.name
            stored[Keys.VIBRATES] = next.vibrates
            stored[Keys.KEEPS_SCREEN_ON] = next.keepsScreenOn
            stored[Keys.FULL_SCREEN] = next.isFullScreen
            next.openerDay?.let { stored[Keys.OPENER_DAY] = it }
            stored[Keys.OPENER_SOUND] = next.hasOpenerSound
        }
    }

    internal fun read(stored: Preferences): UiPreferences {
        val usual = UiPreferences()
        return UiPreferences(
            themeMode = AppThemeMode.entries.find { it.name == stored[Keys.THEME_MODE] } ?: usual.themeMode,
            chosenLanguage = when (val choice = stored[Keys.LANGUAGE_CHOICE]) {
                null -> AppLanguage.BAHASA_MELAYU.takeIf { stored[Keys.LANGUAGE_TAG] == it.tag }
                FOLLOW_PHONE -> null
                else -> AppLanguage.fromTag(choice)
            },
            textSize = TextSize.entries.find { it.name == stored[Keys.TEXT_SIZE] } ?: usual.textSize,
            vibrates = stored[Keys.VIBRATES] ?: usual.vibrates,
            keepsScreenOn = stored[Keys.KEEPS_SCREEN_ON] ?: usual.keepsScreenOn,
            isFullScreen = stored[Keys.FULL_SCREEN] ?: usual.isFullScreen,
            openerDay = stored[Keys.OPENER_DAY],
            hasOpenerSound = stored[Keys.OPENER_SOUND] ?: usual.hasOpenerSound,
        )
    }
}
