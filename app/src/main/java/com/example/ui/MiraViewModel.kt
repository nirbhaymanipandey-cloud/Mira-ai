package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.MiraPreferencesRepository
import com.example.voice.WakePhrasePreset
import com.example.voice.WakeWordCoordinator
import com.example.voice.WakeWordSensitivity
import com.example.voice.WakeWordServiceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecentCommandEntry(
    val id: Long,
    val phrase: String,
    val response: String,
    val timeLabel: String
)

data class MiraUiState(
    val statusText: String = "",
    val partialTranscript: String = "",
    val isListening: Boolean = false,
    val commandAudioLevel: Float = 0f,
    val typedCommand: String = "",
    val phoneNumber: String = "",
    val whatsappMessage: String = "",
    val wakeWordEnabledPref: Boolean = false,
    val wakeWordStatus: WakeWordServiceStatus = WakeWordServiceStatus.OFF,
    val wakeWordAudioLevel: Float = 0f,
    val wakeWordError: String? = null,
    val sensitivity: WakeWordSensitivity = WakeWordSensitivity.MEDIUM,
    val wakePhrasePreset: WakePhrasePreset = WakePhrasePreset.HEY_MIRA,
    val recentCommands: List<RecentCommandEntry> = emptyList()
)

private data class LocalEditorState(
    val statusText: String,
    val partialTranscript: String = "",
    val isListening: Boolean = false,
    val commandAudioLevel: Float = 0f,
    val typedCommand: String = "",
    val phoneNumber: String = "",
    val whatsappMessage: String = "",
    val recentCommands: List<RecentCommandEntry> = emptyList()
)

class MiraViewModel(
    private val preferencesRepository: MiraPreferencesRepository,
    initialWelcomeStatus: String
) : ViewModel() {

    private val localState = MutableStateFlow(LocalEditorState(statusText = initialWelcomeStatus))

    val uiState: StateFlow<MiraUiState> = combine(
        localState,
        preferencesRepository.preferencesFlow,
        WakeWordCoordinator.serviceStatus,
        WakeWordCoordinator.audioLevel,
        WakeWordCoordinator.errorMessage
    ) { local, prefs, serviceStatus, wakeLevel, wakeError ->
        MiraUiState(
            statusText = local.statusText,
            partialTranscript = local.partialTranscript,
            isListening = local.isListening,
            commandAudioLevel = local.commandAudioLevel,
            typedCommand = local.typedCommand,
            phoneNumber = local.phoneNumber,
            whatsappMessage = local.whatsappMessage,
            wakeWordEnabledPref = prefs.wakeWordEnabled,
            wakeWordStatus = serviceStatus,
            wakeWordAudioLevel = wakeLevel,
            wakeWordError = wakeError,
            sensitivity = prefs.sensitivity,
            wakePhrasePreset = prefs.wakePhrasePreset,
            recentCommands = local.recentCommands
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MiraUiState(statusText = initialWelcomeStatus)
    )

    init {
        viewModelScope.launch {
            val saved = preferencesRepository.preferencesFlow.first()
            WakeWordCoordinator.updateConfig(saved.sensitivity, saved.wakePhrasePreset)
            if (saved.lastWhatsAppNumber.isNotEmpty()) {
                localState.update { it.copy(phoneNumber = saved.lastWhatsAppNumber) }
            }
        }
    }

    fun onListeningChanged(listening: Boolean) {
        localState.update {
            it.copy(
                isListening = listening,
                partialTranscript = if (!listening) "" else it.partialTranscript
            )
        }
    }

    fun onStatusChanged(status: String) {
        localState.update { it.copy(statusText = status) }
    }

    fun onPartialTranscriptChanged(partial: String) {
        localState.update { it.copy(partialTranscript = partial) }
    }

    fun onCommandAudioLevelChanged(level: Float) {
        localState.update { it.copy(commandAudioLevel = level) }
    }

    fun onTypedCommandChanged(value: String) {
        localState.update { it.copy(typedCommand = value) }
    }

    fun clearTypedCommand() {
        localState.update { it.copy(typedCommand = "") }
    }

    fun onPhoneNumberChanged(value: String) {
        localState.update { it.copy(phoneNumber = value) }
        viewModelScope.launch {
            preferencesRepository.setLastWhatsAppNumber(value)
        }
    }

    fun onWhatsAppMessageChanged(value: String) {
        localState.update { it.copy(whatsappMessage = value) }
    }

    fun recordCommandHistory(phrase: String, response: String) {
        val timeLabel = SimpleDateFormat("h:mm a", Locale.forLanguageTag("hi-IN")).format(Date())
        val entry = RecentCommandEntry(
            id = System.currentTimeMillis(),
            phrase = phrase,
            response = response,
            timeLabel = timeLabel
        )
        localState.update { state ->
            state.copy(recentCommands = (listOf(entry) + state.recentCommands).take(8))
        }
    }

    fun clearHistory() {
        localState.update { it.copy(recentCommands = emptyList()) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWakeWordEnabled(enabled)
        }
    }

    fun setSensitivity(sensitivity: WakeWordSensitivity) {
        WakeWordCoordinator.updateConfig(sensitivity, uiState.value.wakePhrasePreset)
        viewModelScope.launch {
            preferencesRepository.setSensitivity(sensitivity)
        }
    }

    fun setWakePhrasePreset(preset: WakePhrasePreset) {
        WakeWordCoordinator.updateConfig(uiState.value.sensitivity, preset)
        viewModelScope.launch {
            preferencesRepository.setWakePhrasePreset(preset)
        }
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MiraViewModel(
                preferencesRepository = MiraPreferencesRepository(appContext),
                initialWelcomeStatus = appContext.getString(R.string.status_welcome)
            ) as T
        }
    }
}
