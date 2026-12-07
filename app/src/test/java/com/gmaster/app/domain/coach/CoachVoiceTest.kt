package com.gmaster.app.domain.coach

import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.CoachProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachVoiceTest {

    @Test
    fun tuningCombinesProfileWithUserSettings() {
        val tabeen = CoachProfiles.of(CoachId.TABEEN)
        val tuning = VoiceTunings.of(CoachId.TABEEN, rateMultiplier = 1.5f, volume = 0.4f)
        assertEquals(tabeen.voicePitch, tuning.pitch, 0.0001f)
        assertEquals(tabeen.voiceRate * 1.5f, tuning.rate, 0.0001f)
        assertEquals(0.4f, tuning.volume, 0.0001f)
    }

    @Test
    fun tuningClampsOutOfRangeSettings() {
        val fast = VoiceTunings.of(CoachId.RADIT, rateMultiplier = 5f, volume = 2f)
        assertTrue("rate must stay in range", fast.rate <= VoiceTunings.MAX)
        assertEquals(1f, fast.volume, 0f)

        val slow = VoiceTunings.of(CoachId.IRA, rateMultiplier = 0.1f, volume = -1f)
        assertTrue("rate must stay in range", slow.rate >= VoiceTunings.MIN)
        assertEquals(0f, slow.volume, 0f)
    }

    @Test
    fun everyCoachHasAnAudibleProfile() {
        // Distinct identities should translate into distinct speech parameters.
        val tunings = CoachId.entries.map {
            VoiceTunings.of(it, rateMultiplier = 1f, volume = 1f)
        }
        assertTrue("coach voices should not all be identical", tunings.toSet().size >= 4)
        assertTrue("every coach must be audible", tunings.all { it.volume > 0f })
    }

    @Test
    fun silentVoiceReportsWhyItIsSilent() {
        val silent = SilentVoice()
        val status = silent.status.value
        assertTrue(status is VoiceStatus.Unavailable)
        silent.speak(CoachId.MATTHEW, "test", 1f, 1f)
        silent.stop()
        silent.shutdown()
    }
}
