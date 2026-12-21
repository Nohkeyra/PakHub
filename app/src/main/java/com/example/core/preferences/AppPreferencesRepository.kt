package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.wawasanPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wawasan_ui_preferences",
)

data class UiPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
)

interface AppPreferencesRepository {
    val preferences: Flow<UiPreferences>
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setLanguage(language: AppLanguage)
}

class DataStoreAppPreferencesRepository(
    private val context: Context,
) : AppPreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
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
            .map { prefs ->
                val mode = when (prefs[Keys.THEME_MODE]) {
                    AppThemeMode.LIGHT.name -> AppThemeMode.LIGHT
                    else -> AppThemeMode.DARK
                }
                val language = AppLanguage.fromTag(prefs[Keys.LANGUAGE_TAG])
                UiPreferences(themeMode = mode, language = language)
            }

    override suspend fun setThemeMode(mode: AppThemeMode) {
        context.wawasanPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.wawasanPreferencesDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_TAG] = language.tag
        }
    }
}
