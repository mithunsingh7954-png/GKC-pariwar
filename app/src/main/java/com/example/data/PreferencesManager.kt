package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gkc_pariwar_prefs")

class PreferencesManager(private val context: Context) {

    private val languageKey = stringPreferencesKey("app_language")
    private val downloadedIdsKey = stringSetPreferencesKey("downloaded_material_ids")
    private val pushEnabledKey = booleanPreferencesKey("notifications_enabled")
    private val autoVoiceReplyKey = booleanPreferencesKey("ai_auto_voice_reply")
    private val fcmTokenKey = stringPreferencesKey("fcm_device_token")
    private val shownNotificationIdsKey = stringSetPreferencesKey("shown_notification_ids")

    val languageFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[languageKey] ?: "en"
    }

    val downloadedMaterialIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[downloadedIdsKey] ?: emptySet()
    }

    val notificationsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[pushEnabledKey] ?: true
    }

    val autoVoiceReplyFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[autoVoiceReplyKey] ?: false
    }

    val fcmTokenFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[fcmTokenKey] ?: ""
    }

    val shownNotificationIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[shownNotificationIdsKey] ?: emptySet()
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[languageKey] = if (lang == "hi") "hi" else "en"
        }
    }

    suspend fun markMaterialDownloaded(materialId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[downloadedIdsKey] ?: emptySet()
            prefs[downloadedIdsKey] = current + materialId
        }
    }

    suspend fun removeDownloadedMaterial(materialId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[downloadedIdsKey] ?: emptySet()
            prefs[downloadedIdsKey] = current - materialId
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[pushEnabledKey] = enabled
        }
    }

    suspend fun setAutoVoiceReply(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[autoVoiceReplyKey] = enabled
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[fcmTokenKey] = token
        }
    }

    suspend fun recordShownNotificationId(notificationId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[shownNotificationIdsKey] ?: emptySet()
            val trimmed = if (current.size > 120) current.toList().takeLast(100).toSet() else current
            prefs[shownNotificationIdsKey] = trimmed + notificationId
        }
    }
}
