package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ytokDataStore by preferencesDataStore(name = "ytok_ui_prefs")

class YtokPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyCountry = stringPreferencesKey("country_name")
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyFcmToken = stringPreferencesKey("fcm_token")

    val languageFlow: Flow<String> = context.ytokDataStore.data.map { it[keyLanguage] ?: "EN" }
    val countryFlow: Flow<String> = context.ytokDataStore.data.map { it[keyCountry] ?: "Nepal" }
    val themeModeFlow: Flow<String> = context.ytokDataStore.data.map { it[keyTheme] ?: "DARK" }
    val fcmTokenFlow: Flow<String> = context.ytokDataStore.data.map { it[keyFcmToken] ?: "" }

    suspend fun setLanguage(code: String) {
        context.ytokDataStore.edit { it[keyLanguage] = code }
    }

    suspend fun setCountry(country: String) {
        context.ytokDataStore.edit { it[keyCountry] = country }
    }

    suspend fun setThemeMode(mode: String) {
        context.ytokDataStore.edit { it[keyTheme] = mode }
    }

    suspend fun setFcmToken(token: String) {
        context.ytokDataStore.edit { it[keyFcmToken] = token }
    }
}
