package com.example.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface MiraVoiceCallbacks {
    fun onListeningStateChanged(listening: Boolean)
    fun onStatusTextChanged(status: String)
    fun onPartialSpeech(partial: String)
    fun onAudioRmsChanged(normalizedLevel: Float)
    fun onFinalSpeechRecognized(phrase: String)
}

/**
 * Manages active Hindi/English [SpeechRecognizer], [TextToSpeech], and safe system [Intent] execution.
 */
class MiraVoiceController(
    private val context: Context,
    private val callbacks: MiraVoiceCallbacks
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var speechRecognizer: SpeechRecognizer? = null
    private var ttsReady: Boolean = false
    var isListening: Boolean = false
        private set

    init {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                setupSpeechListener(it)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hindi = Locale.forLanguageTag("hi-IN")
            val result = tts?.setLanguage(hindi)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.US
            }
            ttsReady = true
        }
    }

    private fun setupSpeechListener(recognizer: SpeechRecognizer) {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                callbacks.onStatusTextChanged(context.getString(R.string.status_listening))
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                callbacks.onAudioRmsChanged(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                finishListeningState()
            }

            override fun onError(error: Int) {
                finishListeningState()
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        context.getString(R.string.status_error_no_match)

                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        context.getString(R.string.status_error_permission)

                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        context.getString(R.string.status_error_network)

                    else -> context.getString(R.string.status_error_generic)
                }
                callbacks.onStatusTextChanged(message)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    callbacks.onPartialSpeech(partial)
                }
            }

            override fun onResults(results: Bundle?) {
                finishListeningState()
                val phrase = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (phrase.isNotEmpty()) {
                    callbacks.onStatusTextChanged(context.getString(R.string.status_you_said, phrase))
                    callbacks.onFinalSpeechRecognized(phrase)
                } else {
                    callbacks.onStatusTextChanged(context.getString(R.string.status_nothing_heard))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun finishListeningState() {
        isListening = false
        callbacks.onListeningStateChanged(false)
        callbacks.onAudioRmsChanged(0f)
        WakeWordCoordinator.setPausedForCommand(false)
    }

    fun startListening() {
        val recognizer = speechRecognizer
        if (recognizer == null || !SpeechRecognizer.isRecognitionAvailable(context)) {
            speak(context.getString(R.string.status_recognizer_unavailable))
            return
        }

        if (isListening) {
            stopListening()
            return
        }

        // Pause background AudioRecord VAD so there is zero mic contention
        WakeWordCoordinator.setPausedForCommand(true)

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "हिंदी में बोलिए")
        }

        isListening = true
        callbacks.onListeningStateChanged(true)
        callbacks.onPartialSpeech("")
        callbacks.onStatusTextChanged(context.getString(R.string.status_preparing_mic))
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            finishListeningState()
            callbacks.onStatusTextChanged(context.getString(R.string.status_error_generic))
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        finishListeningState()
    }

    fun speak(text: String) {
        callbacks.onStatusTextChanged(text)
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mira_${System.currentTimeMillis()}")
        }
    }

    fun executeAction(action: MiraAction): String {
        return when (action) {
            is MiraAction.YouTubeSearch -> {
                val msg = if (action.isMusicPlayback) {
                    context.getString(R.string.speech_playing_youtube)
                } else {
                    context.getString(R.string.speech_searching_youtube)
                }
                speak(msg)
                safeStart(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(action.query))
                    )
                )
                msg
            }

            is MiraAction.GoogleSearch -> {
                val msg = context.getString(R.string.speech_searching_google)
                speak(msg)
                safeStart(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/search?q=" + Uri.encode(action.query))
                    )
                )
                msg
            }

            is MiraAction.OpenWhatsApp -> {
                val msg = context.getString(R.string.speech_opening_whatsapp)
                speak(msg)
                val launch = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                if (launch != null) {
                    safeStart(launch)
                } else {
                    safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.whatsapp.com")))
                }
                msg
            }

            is MiraAction.OpenBluetoothSettings -> {
                val msg = context.getString(R.string.speech_opening_bluetooth)
                speak(msg)
                safeStart(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                msg
            }

            is MiraAction.OpenWifiSettings -> {
                val msg = context.getString(R.string.speech_opening_wifi)
                speak(msg)
                safeStart(Intent(Settings.ACTION_WIFI_SETTINGS))
                msg
            }

            is MiraAction.OpenDeviceSettings -> {
                val msg = context.getString(R.string.speech_opening_settings)
                speak(msg)
                safeStart(Intent(Settings.ACTION_SETTINGS))
                msg
            }

            is MiraAction.SetAlarm -> {
                val msg = context.getString(R.string.speech_setting_alarm)
                speak(msg)
                safeStart(
                    Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                        .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                )
                msg
            }

            is MiraAction.AlarmNeedsTimeHelp -> {
                val msg = context.getString(R.string.speech_alarm_help)
                speak(msg)
                msg
            }

            is MiraAction.TellTime -> {
                val formattedTime = SimpleDateFormat("h:mm a", Locale.forLanguageTag("hi-IN"))
                    .format(Date())
                val msg = context.getString(R.string.speech_current_time, formattedTime)
                speak(msg)
                msg
            }

            is MiraAction.DialNumber -> {
                val msg = context.getString(R.string.speech_opening_dialer)
                speak(msg)
                safeStart(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${action.phoneNumber}")))
                msg
            }

            is MiraAction.DialNeedsNumberHelp -> {
                val msg = context.getString(R.string.speech_call_help)
                speak(msg)
                msg
            }

            is MiraAction.FallbackUnrecognized -> {
                val msg = context.getString(R.string.speech_fallback)
                speak(msg)
                msg
            }
        }
    }

    fun openGemini() {
        speak(context.getString(R.string.speech_opening_gemini))
        val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (launch != null) {
            safeStart(launch)
        } else {
            safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")))
        }
    }

    fun sendWhatsAppMessage(rawPhone: String, rawMessage: String): Boolean {
        val formattedNumber = MiraCommandParser.formatWhatsAppNumber(rawPhone)
        val message = rawMessage.trim()
        if (formattedNumber == null || message.isEmpty()) {
            speak(context.getString(R.string.whatsapp_invalid_input))
            return false
        }
        val url = "https://wa.me/$formattedNumber?text=" + Uri.encode(message)
        speak(context.getString(R.string.whatsapp_ready_speech))
        safeStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        return true
    }

    fun dialPhoneNumber(rawPhone: String): Boolean {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 6) {
            speak(context.getString(R.string.speech_call_help))
            return false
        }
        speak(context.getString(R.string.speech_opening_dialer))
        safeStart(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
        return true
    }

    private fun safeStart(intent: Intent) {
        try {
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            speak(context.getString(R.string.status_no_app_available))
        }
    }

    fun release() {
        WakeWordCoordinator.setPausedForCommand(false)
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
