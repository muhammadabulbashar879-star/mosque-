package com.example.data

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppLanguage(val code: String) {
    BN("bn"),
    EN("en");

    val isEn: Boolean get() = this == EN
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.BN }

private val Context.dataStore by preferencesDataStore(name = "mosque_saas_prefs")

class ThemePreferences(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode")
    private val activeCommitteeKey = stringPreferencesKey("active_committee_id")
    private val languageKey = stringPreferencesKey("app_language")
    private val notificationsEnabledKey = booleanPreferencesKey("notifications_enabled")

    val darkModeFlow: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        prefs[darkModeKey]
    }

    val activeCommitteeFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[activeCommitteeKey]
    }

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        if (prefs[languageKey] == AppLanguage.EN.code) AppLanguage.EN else AppLanguage.BN
    }

    val notificationsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[notificationsEnabledKey] ?: true
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }

    suspend fun setActiveCommitteeId(committeeId: String) {
        context.dataStore.edit { prefs ->
            prefs[activeCommitteeKey] = committeeId
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[notificationsEnabledKey] = enabled
        }
    }
}
