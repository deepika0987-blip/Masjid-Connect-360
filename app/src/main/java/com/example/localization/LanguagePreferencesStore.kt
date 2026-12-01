package com.example.localization

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.masjidSettingsDataStore by preferencesDataStore(name = "masjid_connect_settings")

class LanguagePreferencesStore(private val context: Context) {

    private object Keys {
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
    }

    val languageFlow: Flow<AppLanguage> = context.masjidSettingsDataStore.data.map { prefs ->
        appLanguageFromCode(prefs[Keys.PREFERRED_LANGUAGE])
    }

    suspend fun loadLanguage(): AppLanguage {
        return runCatching { languageFlow.first() }.getOrDefault(AppLanguage.ENGLISH)
    }

    suspend fun saveLanguage(language: AppLanguage) {
        runCatching {
            context.masjidSettingsDataStore.edit { prefs ->
                prefs[Keys.PREFERRED_LANGUAGE] = language.code
            }
        }
    }
}
