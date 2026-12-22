package io.github.anastaci1a.localica.ui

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
}
