package io.github.anastaci1a.localica.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.engine.*
import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test

class GlassMorphPixelsTest {
    private fun sweep(from: Rect, to: Rect) = (0..4000).map { sample ->
        val p = sample / 4000f
        fun mix(a: Float, b: Float) = a + (b - a) * p
        glassMorphPixelBounds(Rect(mix(from.left, to.left), mix(from.top, to.top),
            mix(from.right, to.right), mix(from.bottom, to.bottom)))
    }

    private fun monotone(values: List<Int>) {
        val rising = values.last() >= values.first()
        values.zipWithNext().forEach { (a, b) -> assertTrue("Edge reverses: $a -> $b",
            if (rising) b >= a else b <= a) }
    }

    @Test fun popupEdgesAreMonotoneAndEndpointsKeepTheirRestingPixels() {
        val cases = listOf(
            Rect(573f, 1291f, 660f, 1351f) to Rect(12f, 952f, 660f, 1351f),
            Rect(31f, 73f, 118f, 133f) to Rect(31f, 73f, 679f, 472f),
            Rect(573f, 1291f, 660f, 1351f) to Rect(101f, 501f, 679f, 901f),
            Rect(120f, 900f, 660f, 960f) to Rect(12f, 180f, 708f, 900f))
        for ((from, to) in cases) {
            val frames = sweep(from, to)
            monotone(frames.map { it.left }); monotone(frames.map { it.right })
            monotone(frames.map { it.top }); monotone(frames.map { it.bottom })
            assertEquals(motionPixelRect(from), frames.first())
            assertEquals(motionPixelRect(to), frames.last())
            // Relative placement mirrors these same edges; RTL cannot introduce a second rounding.
            monotone(frames.map { 1440 - it.right }); monotone(frames.map { 1440 - it.left })
            for (endpoint in listOf(frames.first(), frames.last())) {
                assertEquals(0f, endpoint.translationX, 0f); assertEquals(0f, endpoint.translationY, 0f)
                assertEquals(1f, endpoint.scaleX, 0f); assertEquals(1f, endpoint.scaleY, 0f)
            }
        }
    }

    @Test fun anchoredFarEdgesStayFixedThroughHalfPixelPositionAndSize() {
        val frames = sweep(Rect(573f, 1291f, 660f, 1351f), Rect(12f, 952f, 660f, 1351f))
        frames.forEach { assertEquals(660, it.right); assertEquals(1351, it.bottom) }
        val middle = frames[2000]
        assertEquals(293, middle.left)
        assertEquals(367, middle.width)
    }

    @Test fun bandOvershootKeepsItsExtentAndTinyExtentsKeepOneDrawablePixel() {
        // D23/D06(d): a 1.03× band overshoot past a 720 × 1280 viewport is no longer clamped (the window clips).
        val pixels = glassMorphPixelBounds(Rect(12.5f, 24.5f, 12.5f + 720f * 1.03f, 24.5f + 1280f * 1.03f))
        assertEquals(motionPixelRect(Rect(12.5f, 24.5f, 12.5f + 720f * 1.03f, 24.5f + 1280f * 1.03f)), pixels)
        assertTrue(pixels.width > 720 && pixels.height > 1280)
        val minimum = glassMorphPixelBounds(Rect(12.5f, 24.5f, 12.6f, 24.6f))
        assertEquals(1, minimum.width); assertEquals(1, minimum.height)
    }

    /** #1083: the counter is the one SelectionOutlineAllocationTest reads. A device test covers the paths and the rim. */
    @Test fun aFluidFramesTwoBodiesAllocateNothing() {
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val counter = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
        val thread = Thread.currentThread().id
        fun allocated() = counter.invoke(bean, thread) as Long
        val spec = (uiSpec(InterfaceSettings(), UiSpecData(popupMotion = FluidPopupMotion), ExpansionGeometryDomain(1000f, 4000f, 1f / 30)) as SpecResult.Accepted).spec
        EngineHarness(spec = spec).use { h ->
            h.setContext(60); val home = Rect(984f, 174f, 1116f, 306f); val menu = Rect(390f, 330f, 1140f, 1230f); val pixels = motionPixelRect(menu); val out = FloatArray(13)
            val motion = PopupWindowMotion(h.clock, spec.expansion, "fluid", false, quiet = false, kind = PopupKind.Menu)
            motion.show(true); motion.place(home, menu, 3f, corner = 75f)
            while (h.clock.activeCount > 0) h.advance(1.0 / 60)
            assertTrue(motion.expansion.acknowledgeNativeGate(motion.expansion.nativeGeneration)); repeat(3) { h.advance(1.0 / 60) }
            var looks = 0f
            fun frames() { for (i in 0 until 10_000) { motion.slots(home, 66f, pixels, Offset.Zero, 3f, out); val g = i / 10_000f
                looks += motion.crossBlur(g) + motion.faceOpacity(g, false) + motion.faceOpacity(g, true) + motion.zoom(300f) + motion.lens() } }
            frames(); allocated(); val before = allocated(); frames(); val bytes = allocated() - before
            assertTrue("the flight never started", out[2] - out[0] > 0f && out[5] < 1f && looks > 0f)
            // The counter's own reflective calls are the only bytes allowed: an object a frame would be 160,000 or more.
            assertTrue("10,000 frames allocated $bytes bytes", bytes < 4096)
            motion.dispose()
        }
    }
}
