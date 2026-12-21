package io.github.anastaci1a.localica.ui

import io.github.anastaci1a.localica.navigation.GlassAppearance
import io.github.anastaci1a.localica.navigation.GlassRendererMode
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassModesContractTest {
    @Test fun twoModesHaveDistinctStableNames() {
        assertEquals(listOf("Normal", "FlatNone"), GlassRendererMode.entries.map { it.name })
        assertEquals(listOf("Normal", "None"), GlassRendererMode.entries.map { it.label })
    }
    @Test fun retiredSamplingModesRestoreNormal() {
        for (stored in listOf("SingleToneBlur", "None"))
            assertEquals(GlassRendererMode.Normal, GlassRendererMode.fromStored(stored))
    }
    @Test fun normalIsTheDefault() {
        assertEquals("Normal", GlassAppearance().renderer.name)
    }
    @Test fun everyStoredModeResolvesToItsBackend() {
        for ((stored, backends) in mapOf("Normal" to listOf(GlassBackend.AverageFallback, GlassBackend.Normal), "FlatNone" to listOf(GlassBackend.FlatNone, GlassBackend.FlatNone))) {
            val mode = GlassRendererMode.fromStored(stored)
            assertEquals(stored, mode.name)
            assertEquals(backends, listOf(32, 33).map { effectiveGlassBackend(mode, it) })
        }
    }
}
