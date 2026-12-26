package io.github.anastaci1a.localica

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.ui.GlassBackend
import io.github.anastaci1a.localica.ui.effectiveGlassBackend
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Actual Android preferences in an owned namespace; no production interface settings are cleared. */
@RunWith(AndroidJUnit4::class)
class GlassRendererPreferenceTest {
    private fun withPreferences(test: (Context, SharedPreferences) -> Unit) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val ownedName = "glass-renderer-test-${UUID.randomUUID()}"
        val context = object : ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                check(name == "interface")
                return base.getSharedPreferences(ownedName, mode)
            }
        }
        val raw = context.getSharedPreferences("interface", Context.MODE_PRIVATE)
        try { test(context, raw) } finally {
            raw.edit().clear().commit()
            base.deleteSharedPreferences(ownedName)
        }
    }

    @Test fun retiredModesMigrateAndRetiredScrollSettingIsRemoved() = withPreferences { context, raw ->
        for (name in listOf("SingleToneBlur", "None", "Automatic", "Modern", "Legacy")) for (scroll in listOf(false, true)) {
            raw.edit().clear().putString("glass-renderer", name)
                .putBoolean("glass-live-scroll", scroll).putBoolean("confirm-exit", true).commit()
            val restored = InterfacePreferences(context).read()
            assertEquals("Normal", restored.renderer.name)
            assertEquals("Normal", raw.getString("glass-renderer", null))
            assertFalse(raw.contains("glass-live-scroll"))
            assertTrue(restored.confirmExit)
            assertEquals(restored, InterfacePreferences(context).read())
        }
    }

    @Test fun missingAndUnknownRendererNamesRestoreNormalWithoutChangingOtherSettings() = withPreferences { context, raw ->
        assertEquals(InterfaceSettings(), InterfacePreferences(context).read())
        raw.edit().putBoolean("confirm-exit", true).putFloat("glass-depth", .8f).commit()
        val expected = InterfaceSettings(confirmExit = true)
        for (name in listOf("RemovedRenderer", "modern", "", "Legacy ")) {
            raw.edit().putString("glass-renderer", name).commit()
            assertEquals(expected, InterfacePreferences(context).read())
            assertEquals("Read must not rewrite stored values", name, raw.getString("glass-renderer", null))
        }
    }

    @Test fun everyRequestedModeRoundTripsAllExistingSettingsAndNormalStaysRequested() = withPreferences { context, raw ->
        val original = InterfaceSettings(tabs = listOf(MainTab.Songs, MainTab.Folders), tabHistory = false,
            confirmExit = true, expandOnPlay = false, albumArtistFirst = false, reducedMotion = true,
            artworkTap = ArtworkAction.Change, artworkHold = ArtworkAction.View, animationSpeedTenths = 15,
            artworkLayout = ArtworkLayout.Floating, artworkTransition = ArtworkTransition.Carousel,
            artworkSwipe = false, grayTone = .7f, lyricDelayMs = -750)
        for (mode in GlassRendererMode.entries) {
            val requested = original.copy(renderer = mode)
            InterfacePreferences(context).write(requested)
            val restored = InterfacePreferences(context).read()
            assertEquals(requested, restored)
            assertEquals(mode.name, raw.getString("glass-renderer", null))
            if (mode == GlassRendererMode.Normal) {
                assertEquals(GlassBackend.AverageFallback, effectiveGlassBackend(restored.renderer, 26))
                assertEquals(GlassRendererMode.Normal, InterfacePreferences(context).read().renderer)
                assertEquals("Normal", raw.getString("glass-renderer", null))
            }
        }
        InterfacePreferences(context).write(InterfaceSettings())
        assertEquals(InterfaceSettings(), InterfacePreferences(context).read())
        assertEquals("Normal", raw.getString("glass-renderer", null))
    }

    @Test fun removedGlassValuesOfAnyTypeAreIgnoredAndLeftInPlace() = withPreferences { context, raw ->
        val original = InterfaceSettings(tabs = listOf(MainTab.Songs, MainTab.Folders), confirmExit = true,
            artworkHold = ArtworkAction.View, renderer = GlassRendererMode.FlatNone, grayTone = .7f, lyricDelayMs = -750)
        val names = listOf("glass-blur", "glass-white-tint", "glass-shadow-strength", "glass-shadow-spread",
            "glass-contrast-trim", "glass-contrast", "glass-contrast-weight", "glass-shape-damping", "glass-depth",
            "glass-control-expansion", "glass-lift-shadow-strength", "tab-lens-style", "tab-lens-blur", "tab-lens-tint",
            "tab-classic-opacity", "tab-overlay-darkening", "tab-overlay-foreground")
        val values: List<Any> = listOf(Float.NaN, -9f, 1e9f, "Overlay", "", true, 7, Long.MAX_VALUE, setOf("odd"))
        InterfacePreferences(context).write(original)
        for (value in values) {
            raw.edit().apply { for (name in names) when (value) {
                is Float -> putFloat(name, value)
                is String -> putString(name, value)
                is Boolean -> putBoolean(name, value)
                is Int -> putInt(name, value)
                is Long -> putLong(name, value)
                else -> putStringSet(name, setOf("odd"))
            } }.commit()
            val restored = InterfacePreferences(context).read()
            assertEquals("Stored $value", original, restored)
            InterfacePreferences(context).write(restored)
            assertEquals("Stored $value", original, InterfacePreferences(context).read())
            for (name in names) assertEquals(name, value, raw.all[name])
        }
    }
}
