package com.contoh.editor.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperDeviceCapabilityTest {

    @Test
    fun recommendModel_returnsTinyForLowRamOrFewCores() {
        val lowRam = WhisperDeviceCapability.recommendModel(totalRamBytes = 3_000_000_000L, cpuCores = 8)
        assertEquals(WhisperModelSpec.TINY_MULTI, lowRam)

        val lowMemoryFlag = WhisperDeviceCapability.recommendModel(totalRamBytes = 8_000_000_000L, cpuCores = 8, lowMemory = true)
        assertEquals(WhisperModelSpec.TINY_MULTI, lowMemoryFlag)

        val dualCore = WhisperDeviceCapability.recommendModel(totalRamBytes = 6_000_000_000L, cpuCores = 2)
        assertEquals(WhisperModelSpec.TINY_MULTI, dualCore)
    }

    @Test
    fun recommendModel_returnsBaseIdForMidHighDevice() {
        val high = WhisperDeviceCapability.recommendModel(totalRamBytes = 8_000_000_000L, cpuCores = 8)
        assertEquals(WhisperModelSpec.BASE_ID, high)
    }

    @Test
    fun allWhisperModels_haveMitLicenseAndNonEmptyUrl() {
        assertTrue(WhisperModelSpec.entries.size >= 3)
        WhisperModelSpec.entries.forEach { spec ->
            assertEquals("MIT", spec.license)
            assertTrue(spec.url.startsWith("https://"))
        }
    }
}
