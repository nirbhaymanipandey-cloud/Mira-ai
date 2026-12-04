package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.voice.WakePhrasePreset
import com.example.voice.WakeWordSensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.miraDataStore: DataStore<Preferences> by preferencesDataStore(name = "mira_prefs")

data class MiraPreferences(
    val wakeWordEnabled: Boolean = false,
    val sensitivity: WakeWordSensitivity = WakeWordSensitivity.MEDIUM,
    val wakePhrasePreset: WakePhrasePreset = WakePhrasePreset.HEY_MIRA,
    val lastWhatsAppNumber: String = ""
)

class MiraPreferencesRepository(private val context: Context) {

    private object Keys {
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val SENSITIVITY = stringPreferencesKey("wake_word_sensitivity")
        val WAKE_PHRASE_PRESET = stringPreferencesKey("wake_phrase_preset")
        val LAST_WHATSAPP_NUMBER = stringPreferencesKey("last_whatsapp_number")
    }

    val preferencesFlow: Flow<MiraPreferences> = context.miraDataStore.data.map { prefs ->
        MiraPreferences(
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            sensitivity = WakeWordSensitivity.fromKey(prefs[Keys.SENSITIVITY]),
            wakePhrasePreset = WakePhrasePreset.fromKey(prefs[Keys.WAKE_PHRASE_PRESET]),
            lastWhatsAppNumber = prefs[Keys.LAST_WHATSAPP_NUMBER] ?: ""
        )
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.miraDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setSensitivity(sensitivity: WakeWordSensitivity) {
        context.miraDataStore.edit { it[Keys.SENSITIVITY] = sensitivity.key }
    }

    suspend fun setWakePhrasePreset(preset: WakePhrasePreset) {
        context.miraDataStore.edit { it[Keys.WAKE_PHRASE_PRESET] = preset.key }
    }

    suspend fun setLastWhatsAppNumber(number: String) {
        context.miraDataStore.edit { it[Keys.LAST_WHATSAPP_NUMBER] = number }
    }
}
