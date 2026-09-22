package com.voiceshield.app.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.voiceshield.app.model.CallHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "voiceshield_prefs")

class PreferencesRepository(private val context: Context) {

    companion object {
        private val KEY_SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_PHONE_NUMBER = stringPreferencesKey("phone_number")
        private val KEY_VOICESHIELD_ID = stringPreferencesKey("voiceshield_id")
        private val KEY_PHONE_VERIFIED = booleanPreferencesKey("phone_verified")
        private val KEY_FIREBASE_UID = stringPreferencesKey("firebase_uid")
        
        // Settings Keys
        private val KEY_AI_ANALYSIS = booleanPreferencesKey("ai_analysis_enabled")
        private val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        private val KEY_PRIVACY_DATA = booleanPreferencesKey("privacy_data_enabled")
    }

    val isSetupCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_SETUP_COMPLETED] ?: false
    }

    val userName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_NAME] ?: ""
    }

    val phoneNumber: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_PHONE_NUMBER] ?: ""
    }

    val voiceShieldId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_VOICESHIELD_ID] ?: ""
    }

    val isPhoneVerified: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_PHONE_VERIFIED] ?: false
    }

    val firebaseUid: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_FIREBASE_UID] ?: ""
    }

    // Settings flows
    val isAiAnalysisEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AI_ANALYSIS] ?: true
    }

    val isNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATIONS] ?: true
    }

    val isPrivacyDataEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_PRIVACY_DATA] ?: true
    }

    // Call History flow (Scoped to UID)
    fun getCallHistory(firebaseUid: String): Flow<List<CallHistoryEntry>> = context.dataStore.data.map { prefs ->
        if (firebaseUid.isEmpty()) return@map emptyList()
        val key = stringPreferencesKey("call_history_$firebaseUid")
        val jsonStr = prefs[key] ?: ""
        if (jsonStr.isBlank()) {
            emptyList()
        } else {
            try {
                Json.decodeFromString<List<CallHistoryEntry>>(jsonStr)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    suspend fun addCallHistoryEntry(firebaseUid: String, entry: CallHistoryEntry) {
        if (firebaseUid.isEmpty()) return
        context.dataStore.edit { prefs ->
            val key = stringPreferencesKey("call_history_$firebaseUid")
            val currentJson = prefs[key] ?: ""
            val currentList = if (currentJson.isBlank()) {
                emptyList()
            } else {
                try {
                    Json.decodeFromString<List<CallHistoryEntry>>(currentJson)
                } catch (e: Exception) {
                    emptyList()
                }
            }.toMutableList()
            
            currentList.add(0, entry) // Add at top (newest first)
            prefs[key] = Json.encodeToString(currentList.toList())
        }
    }

    suspend fun saveProfile(name: String, phone: String, vsId: String, verified: Boolean, uid: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_NAME] = name
            prefs[KEY_PHONE_NUMBER] = phone
            prefs[KEY_VOICESHIELD_ID] = vsId
            prefs[KEY_PHONE_VERIFIED] = verified
            prefs[KEY_FIREBASE_UID] = uid
        }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SETUP_COMPLETED] = completed
        }
    }

    suspend fun updateSettings(aiEnabled: Boolean, notificationsEnabled: Boolean, privacyEnabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AI_ANALYSIS] = aiEnabled
            prefs[KEY_NOTIFICATIONS] = notificationsEnabled
            prefs[KEY_PRIVACY_DATA] = privacyEnabled
        }
    }

    suspend fun clearUserSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_SETUP_COMPLETED)
            prefs.remove(KEY_USER_NAME)
            prefs.remove(KEY_PHONE_NUMBER)
            prefs.remove(KEY_VOICESHIELD_ID)
            prefs.remove(KEY_PHONE_VERIFIED)
            prefs.remove(KEY_FIREBASE_UID)
        }
    }
}
