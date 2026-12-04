package com.example.voice

import java.util.Locale

enum class WakePhrasePreset(val key: String) {
    HEY_MIRA("hey_mira"),
    OK_MIRA("ok_mira");

    companion object {
        fun fromKey(key: String?): WakePhrasePreset =
            entries.firstOrNull { it.key == key } ?: HEY_MIRA
    }
}

enum class WakeWordSensitivity(
    val key: String,
    val rmsThreshold: Double,
    val noiseMultiplier: Double,
    val requiredActiveFrames: Int
) {
    LOW("low", rmsThreshold = 1350.0, noiseMultiplier = 3.2, requiredActiveFrames = 4),
    MEDIUM("medium", rmsThreshold = 850.0, noiseMultiplier = 2.4, requiredActiveFrames = 3),
    HIGH("high", rmsThreshold = 520.0, noiseMultiplier = 1.9, requiredActiveFrames = 2);

    companion object {
        fun fromKey(key: String?): WakeWordSensitivity =
            entries.firstOrNull { it.key == key } ?: MEDIUM
    }
}

data class WakeWordMatchResult(
    val matched: Boolean,
    val detectedPhrase: String = "",
    val trailingCommand: String = ""
)

object WakeWordMatcher {

    private val heyMiraPatterns = listOf(
        "hey mira",
        "hey meera",
        "he mira",
        "he meera",
        "hi mira",
        "hi meera",
        "hello mira",
        "hello meera",
        "हे मीरा",
        "हे मिरा",
        "हे मेरा",
        "हाय मीरा",
        "हैलो मीरा",
        "अरे मीरा",
        "सुनो मीरा"
    )

    private val okMiraPatterns = listOf(
        "ok mira",
        "okay mira",
        "ok meera",
        "okay meera",
        "ओके मीरा",
        "ओके मिरा",
        "हे मीरा",
        "hey mira",
        "hey meera",
        "मीरा",
        "mira",
        "meera"
    )

    fun match(transcript: String, preset: WakePhrasePreset): WakeWordMatchResult {
        val normalized = transcript
            .lowercase(Locale.forLanguageTag("hi-IN"))
            .replace(Regex("[,!?।.]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) return WakeWordMatchResult(matched = false)

        val candidates = when (preset) {
            WakePhrasePreset.HEY_MIRA -> heyMiraPatterns
            WakePhrasePreset.OK_MIRA -> okMiraPatterns
        }

        for (pattern in candidates) {
            val index = normalized.indexOf(pattern)
            if (index >= 0) {
                val trailing = normalized
                    .substring(index + pattern.length)
                    .trim()
                return WakeWordMatchResult(
                    matched = true,
                    detectedPhrase = pattern,
                    trailingCommand = trailing
                )
            }
        }
        return WakeWordMatchResult(matched = false)
    }
}

sealed class MiraAction {
    data class YouTubeSearch(val query: String, val isMusicPlayback: Boolean = false) : MiraAction()
    data class GoogleSearch(val query: String) : MiraAction()
    data object OpenWhatsApp : MiraAction()
    data object OpenBluetoothSettings : MiraAction()
    data object OpenWifiSettings : MiraAction()
    data object OpenDeviceSettings : MiraAction()
    data class SetAlarm(val hour: Int, val minute: Int) : MiraAction()
    data object AlarmNeedsTimeHelp : MiraAction()
    data object TellTime : MiraAction()
    data class DialNumber(val phoneNumber: String) : MiraAction()
    data object DialNeedsNumberHelp : MiraAction()
    data object FallbackUnrecognized : MiraAction()
}

object MiraCommandParser {

    private val alarmTimeRegex = Regex("(\\d{1,2})(?::(\\d{1,2}))?")
    private val phoneDigitsRegex = Regex("[0-9]{6,15}")

    fun parse(rawInput: String, fallbackPhoneBox: String = ""): MiraAction {
        val normalized = rawInput
            .lowercase(Locale.forLanguageTag("hi-IN"))
            .replace("hey mira", "")
            .replace("hey meera", "")
            .replace("ok mira", "")
            .replace("हे मीरा", "")
            .replace("हे मिरा", "")
            .replace("ओके मीरा", "")
            .replace("mira", "")
            .replace("meera", "")
            .replace("मीरा", "")
            .trim()

        if (normalized.isEmpty()) {
            return MiraAction.FallbackUnrecognized
        }

        return when {
            normalized.contains("youtube") || normalized.contains("यूट्यूब") -> {
                val query = normalized
                    .replace("यूट्यूब पर", "")
                    .replace("youtube पर", "")
                    .replace("यूट्यूब", "")
                    .replace("youtube", "")
                    .replace("चलाओ", "")
                    .replace("खोजो", "")
                    .replace("सर्च करो", "")
                    .trim()
                MiraAction.YouTubeSearch(query = query, isMusicPlayback = false)
            }

            normalized.contains("google") || normalized.contains("गूगल") -> {
                val query = normalized
                    .replace("गूगल पर", "")
                    .replace("google पर", "")
                    .replace("गूगल", "")
                    .replace("google", "")
                    .replace("सर्च करो", "")
                    .replace("खोजो", "")
                    .trim()
                MiraAction.GoogleSearch(query = query)
            }

            normalized.contains("भजन") || normalized.contains("गाना") || normalized.contains("song") -> {
                val query = normalized
                    .replace("चलाओ", "")
                    .replace("सुनाओ", "")
                    .trim()
                MiraAction.YouTubeSearch(query = query, isMusicPlayback = true)
            }

            normalized.contains("सर्च") || normalized.contains("खोजो") -> {
                val query = normalized
                    .replace("सर्च करो", "")
                    .replace("खोजो", "")
                    .replace("सर्च", "")
                    .trim()
                MiraAction.GoogleSearch(query = query)
            }

            normalized.contains("whatsapp") || normalized.contains("व्हाट्सएप") -> {
                MiraAction.OpenWhatsApp
            }

            normalized.contains("bluetooth") || normalized.contains("ब्लूटूथ") -> {
                MiraAction.OpenBluetoothSettings
            }

            normalized.contains("wifi") || normalized.contains("wi-fi") || normalized.contains("वाईफाई") -> {
                MiraAction.OpenWifiSettings
            }

            normalized.contains("सेटिंग") || normalized.contains("settings") -> {
                MiraAction.OpenDeviceSettings
            }

            normalized.contains("अलार्म") || normalized.contains("alarm") -> {
                val match = alarmTimeRegex.find(normalized)
                var hour = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                val minute = match?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0

                if (hour != null && hour in 0..23 && minute in 0..59) {
                    if ((normalized.contains("शाम") ||
                            normalized.contains("रात") ||
                            normalized.contains("दोपहर") ||
                            normalized.contains("pm")) && hour in 1..11
                    ) {
                        hour += 12
                    } else if ((normalized.contains("सुबह") || normalized.contains("am")) && hour == 12) {
                        hour = 0
                    }
                    MiraAction.SetAlarm(hour = hour, minute = minute)
                } else {
                    MiraAction.AlarmNeedsTimeHelp
                }
            }

            normalized.contains("समय") || normalized.contains("टाइम") || normalized.contains("time") -> {
                MiraAction.TellTime
            }

            normalized.contains("कॉल") || normalized.contains("call") -> {
                val spokenDigits = phoneDigitsRegex
                    .find(normalized.replace(" ", "").replace("-", ""))
                    ?.value
                val boxDigits = fallbackPhoneBox.filter { it.isDigit() }
                val target = spokenDigits ?: if (boxDigits.length >= 10) boxDigits else null

                if (target != null) {
                    MiraAction.DialNumber(target)
                } else {
                    MiraAction.DialNeedsNumberHelp
                }
            }

            else -> MiraAction.FallbackUnrecognized
        }
    }

    fun formatWhatsAppNumber(rawPhone: String): String? {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 10) return null
        return if (digits.length == 10) "91$digits" else digits
    }
}
