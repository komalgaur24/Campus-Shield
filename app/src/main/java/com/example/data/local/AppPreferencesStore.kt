package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "campus_shield_prefs")

class AppPreferencesStore(private val context: Context) {
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    private val KEY_SEEN_NOTIF_IDS = stringSetPreferencesKey("seen_notif_ids")

    val themeMode: Flow<String> = context.dataStore.data.map { it[KEY_THEME_MODE] ?: "system" }
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[KEY_ONBOARDING_DONE] ?: false }
    val seenNotificationIds: Flow<Set<String>> = context.dataStore.data.map { it[KEY_SEEN_NOTIF_IDS] ?: emptySet() }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    suspend fun markNotificationsSeen(ids: Set<String>) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SEEN_NOTIF_IDS] ?: emptySet()
            prefs[KEY_SEEN_NOTIF_IDS] = (current + ids).toList().takeLast(200).toSet()
        }
    }
}
