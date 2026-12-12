package com.example.speakup.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.speakup.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "speakup_settings")

class SettingsRepository(private val context: Context) {

    companion object {
        private val KEY_SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        private val KEY_READ_NOTIFICATIONS = booleanPreferencesKey("read_notifications")
        private val KEY_READ_CALLER_ID = booleanPreferencesKey("read_caller_id")
        private val KEY_READ_ONLY_HEADPHONES = booleanPreferencesKey("read_only_headphones")
        private val KEY_ALLOW_BT_HEADPHONES = booleanPreferencesKey("allow_bt_headphones")
        private val KEY_ALLOW_WIRED_HEADPHONES = booleanPreferencesKey("allow_wired_headphones")
        private val KEY_READ_ONLY_SCREEN_OFF = booleanPreferencesKey("read_only_screen_off")
        private val KEY_READ_SENDER_ONLY = booleanPreferencesKey("read_sender_only")
        private val KEY_TTS_RATE = floatPreferencesKey("tts_rate")
        private val KEY_TTS_PITCH = floatPreferencesKey("tts_pitch")
        private val KEY_TTS_ENGINE = stringPreferencesKey("tts_engine")
        private val KEY_TTS_VOICE = stringPreferencesKey("tts_voice")
        private val KEY_CLEAN_TEXT = booleanPreferencesKey("clean_text")
        private val KEY_SELECTED_BT_ADDRESSES = stringSetPreferencesKey("selected_bt_addresses")
        private val KEY_SELECTED_PACKAGES = stringSetPreferencesKey("selected_packages")

        val DEFAULT_MESSENGERS = setOf(
            "com.google.android.apps.messaging",
            "org.telegram.messenger",
            "com.whatsapp",
            "com.viber.voip",
            "com.instagram.android",
            "com.vkontakte.android"
        )
    }

    val appSettingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            isServiceEnabled = prefs[KEY_SERVICE_ENABLED] ?: true,
            readNotifications = prefs[KEY_READ_NOTIFICATIONS] ?: true,
            readCallerId = prefs[KEY_READ_CALLER_ID] ?: true,
            readOnlyHeadphones = prefs[KEY_READ_ONLY_HEADPHONES] ?: true,
            allowBluetoothHeadphones = prefs[KEY_ALLOW_BT_HEADPHONES] ?: true,
            allowWiredHeadphones = prefs[KEY_ALLOW_WIRED_HEADPHONES] ?: true,
            readOnlyScreenOff = prefs[KEY_READ_ONLY_SCREEN_OFF] ?: false,
            readSenderOnly = prefs[KEY_READ_SENDER_ONLY] ?: false,
            ttsSpeechRate = prefs[KEY_TTS_RATE] ?: 1.0f,
            ttsPitch = prefs[KEY_TTS_PITCH] ?: 1.0f,
            selectedEnginePackage = prefs[KEY_TTS_ENGINE],
            selectedVoiceName = prefs[KEY_TTS_VOICE],
            cleanTextEnabled = prefs[KEY_CLEAN_TEXT] ?: true,
            selectedBluetoothAddresses = prefs[KEY_SELECTED_BT_ADDRESSES] ?: emptySet(),
            selectedPackages = prefs[KEY_SELECTED_PACKAGES] ?: DEFAULT_MESSENGERS
        )
    }

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_SERVICE_ENABLED] = enabled }
    }

    suspend fun setReadNotifications(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_READ_NOTIFICATIONS] = enabled }
    }

    suspend fun setReadCallerId(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_READ_CALLER_ID] = enabled }
    }

    suspend fun setReadOnlyHeadphones(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_READ_ONLY_HEADPHONES] = enabled }
    }

    suspend fun setAllowBluetoothHeadphones(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_ALLOW_BT_HEADPHONES] = enabled }
    }

    suspend fun setAllowWiredHeadphones(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_ALLOW_WIRED_HEADPHONES] = enabled }
    }

    suspend fun setReadOnlyScreenOff(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_READ_ONLY_SCREEN_OFF] = enabled }
    }

    suspend fun setReadSenderOnly(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_READ_SENDER_ONLY] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.dataStore.edit { prefs -> prefs[KEY_TTS_RATE] = rate }
    }

    suspend fun setTtsPitch(pitch: Float) {
        context.dataStore.edit { prefs -> prefs[KEY_TTS_PITCH] = pitch }
    }

    suspend fun setTtsEngine(enginePackage: String?) {
        context.dataStore.edit { prefs ->
            if (enginePackage == null) prefs.remove(KEY_TTS_ENGINE) else prefs[KEY_TTS_ENGINE] = enginePackage
        }
    }

    suspend fun setTtsVoice(voiceName: String?) {
        context.dataStore.edit { prefs ->
            if (voiceName == null) prefs.remove(KEY_TTS_VOICE) else prefs[KEY_TTS_VOICE] = voiceName
        }
    }

    suspend fun setCleanTextEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_CLEAN_TEXT] = enabled }
    }

    suspend fun toggleBluetoothDeviceSelection(address: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SELECTED_BT_ADDRESSES] ?: emptySet()
            val updated = if (current.contains(address)) {
                current - address
            } else {
                current + address
            }
            prefs[KEY_SELECTED_BT_ADDRESSES] = updated
        }
    }

    suspend fun toggleAppSelection(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SELECTED_PACKAGES] ?: DEFAULT_MESSENGERS
            val updated = if (current.contains(packageName)) {
                current - packageName
            } else {
                current + packageName
            }
            prefs[KEY_SELECTED_PACKAGES] = updated
        }
    }
}
