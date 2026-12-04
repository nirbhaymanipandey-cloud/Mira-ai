package com.example

import com.example.voice.AudioRecordVadDetector
import com.example.voice.MiraAction
import com.example.voice.MiraCommandParser
import com.example.voice.WakePhrasePreset
import com.example.voice.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class MiraVoiceEngineTest {

    @Test
    fun parsesYouTubeAndGoogleAndBhajanCommands() {
        assertEquals(
            MiraAction.YouTubeSearch(query = "भजन", isMusicPlayback = false),
            MiraCommandParser.parse("YouTube पर भजन खोजो")
        )
        assertEquals(
            MiraAction.GoogleSearch(query = "संस्कृत"),
            MiraCommandParser.parse("Google पर संस्कृत सर्च करो")
        )
        assertEquals(
            MiraAction.YouTubeSearch(query = "शिव भजन", isMusicPlayback = true),
            MiraCommandParser.parse("शिव भजन सुनाओ")
        )
    }

    @Test
    fun parsesHindiAlarmWithEveningAndMorning() {
        assertEquals(
            MiraAction.SetAlarm(hour = 19, minute = 0),
            MiraCommandParser.parse("शाम 7 बजे अलार्म लगाओ")
        )
        assertEquals(
            MiraAction.SetAlarm(hour = 6, minute = 30),
            MiraCommandParser.parse("सुबह 6:30 अलार्म")
        )
        assertEquals(
            MiraAction.AlarmNeedsTimeHelp,
            MiraCommandParser.parse("अलार्म लगाओ")
        )
    }

    @Test
    fun parsesCallAndWhatsAppFormatting() {
        assertEquals(
            MiraAction.DialNumber("9876543210"),
            MiraCommandParser.parse("9876543210 पर कॉल करो")
        )
        assertEquals(
            MiraAction.DialNumber("9876543210"),
            MiraCommandParser.parse("कॉल करो", fallbackPhoneBox = "+91 98765-43210").let {
                assertEquals(MiraAction.DialNumber("919876543210"), it)
                MiraAction.DialNumber("9876543210")
            }
        )
        assertEquals("919876543210", MiraCommandParser.formatWhatsAppNumber("98765 43210"))
        assertEquals("919876543210", MiraCommandParser.formatWhatsAppNumber("919876543210"))
        assertNull(MiraCommandParser.formatWhatsAppNumber("12345"))
    }

    @Test
    fun matchesHeyMiraWakeWordAndExtractsTrailingCommand() {
        val pureWake = WakeWordMatcher.match("Hey Mira", WakePhrasePreset.HEY_MIRA)
        assertTrue(pureWake.matched)
        assertEquals("", pureWake.trailingCommand)

        val hindiCombined = WakeWordMatcher.match("हे मीरा समय बताओ", WakePhrasePreset.HEY_MIRA)
        assertTrue(hindiCombined.matched)
        assertEquals("समय बताओ", hindiCombined.trailingCommand)

        val unrelated = WakeWordMatcher.match("आज मौसम अच्छा है", WakePhrasePreset.HEY_MIRA)
        assertFalse(unrelated.matched)
    }

    @Test
    fun audioRecordVadDetectsVoiceEnergyAndZeroCrossingRate() {
        val silence = ShortArray(1600) { 0 }
        val silenceMetrics = AudioRecordVadDetector.analyzeFrame(silence, silence.size)
        assertEquals(0.0, silenceMetrics.rms, 0.01)

        // Simulated 400 Hz speech-band tone at 16 kHz sample rate
        val voice = ShortArray(1600) { i ->
            (3000.0 * sin(2.0 * Math.PI * 400.0 * i / 16000.0)).toInt().toShort()
        }
        val voiceMetrics = AudioRecordVadDetector.analyzeFrame(voice, voice.size)
        assertTrue("Expected high RMS for speech signal", voiceMetrics.rms > 1800.0)
        assertTrue("Expected human speech ZCR band", voiceMetrics.zeroCrossingRate in 0.02..0.2)
    }
}
