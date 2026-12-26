package io.github.anastaci1a.localica.ui

import io.github.anastaci1a.localica.navigation.GlassRendererMode
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import org.junit.Assert.*
import org.junit.Test

class GlassBackendTest {
    @Test fun normalUsesPlatformSupportAndNoneIsAlwaysAvailable() {
        for (api in listOf(26, 28, 31, 32, 33, 36)) {
            val normal = if (api >= 33) GlassBackend.Normal else GlassBackend.AverageFallback
            assertEquals(normal, effectiveGlassBackend(GlassRendererMode.Normal, api))
            assertEquals(GlassBackend.FlatNone, effectiveGlassBackend(GlassRendererMode.FlatNone, api))
        }
    }

    @Test fun unsupportedNormalPreferencesResolveToAverageFallback() {
        for (api in 26..32) assertEquals(GlassBackend.AverageFallback,
            effectiveGlassBackend(GlassRendererMode.Normal, api))
        assertEquals(GlassBackend.Normal, effectiveGlassBackend(GlassRendererMode.Normal, 33))
        assertEquals(GlassBackend.Normal, effectiveGlassBackend(GlassRendererMode.Normal, 36))
    }

    @Test fun normalIsTheDefault() = assertEquals(GlassRendererMode.Normal, InterfaceSettings().renderer)
}
