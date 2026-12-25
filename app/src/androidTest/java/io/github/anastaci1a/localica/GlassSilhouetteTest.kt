package io.github.anastaci1a.localica

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class GlassSilhouetteTest {
    private fun splitOptics(size: Size, p: Float) = splitPillOptics(splitPillBodies(size, p).filter { it.width > 0f }, size, p)
    @get:Rule val compose = createComposeRule()

    @Test fun sampledNormalsRemainContinuousAcrossTexelBoundaries() {
        val frame = GlassSilhouetteFrame(splitOptics(Size(120f, 60f), .3f))
        val field = LensDistanceMap.create(frame.path)
        for (y in 2 until field.bitmap.height - 2 step 3) for (x in 2 until field.bitmap.width - 2)
            for (fraction in listOf(0f, .5f)) {
            val boundary = field.origin + Offset((x + fraction) / field.scale, (y + .3f) / field.scale)
            val a = field.sample(boundary - Offset(.0001f, 0f))
            val b = field.sample(boundary + Offset(.0001f, 0f))
            assertTrue("A sampling boundary must not jump its refracting normal", (a.inward - b.inward).getDistance() < .001f)
        }
    }

    @Test fun innerNeckUpdatesAndReversesWithoutAnOuterSizeChange() {
        var progress by mutableFloatStateOf(0f)
        compose.setContent { EngineTheme {
            val pill = rememberSplitPill { progress }
            Box(Modifier.size(120.dp, 60.dp).then(pill.follow).background(Color.Blue).testTag("silhouette")) {
                LiquidGlassSurface(Modifier.fillMaxSize(), source = null, shadow = false,
                    pressFeedback = false, silhouette = pill.silhouette) {
                    Box(Modifier.fillMaxSize().background(Color.Red))
                }
            }
        } }
        fun neckIsRed(): Boolean {
            val image = compose.onNodeWithTag("silhouette").captureToImage().toPixelMap()
            val pixel = image[image.width / 2 - 2, 2]
            return pixel.red > .8f && pixel.blue < .2f
        }
        assertTrue("The joined pill covers the top of its center", neckIsRed())
        compose.runOnIdle { progress = .45f }
        assertFalse("Rounding the inner corners exposes the backing without resizing", neckIsRed())
        compose.runOnIdle { progress = 0f }
        assertTrue("Rejoining restores the center without a layout change", neckIsRed())
    }

    @Test fun endpointOpticsStayAnalyticAndTheModernAdapterAcceptsTheSameFields() {
        val frames = listOf(0f, .15f, .25f, .35f, .5f, 1f).map { progress ->
            GlassSilhouetteFrame(splitOptics(androidx.compose.ui.geometry.Size(
                120f + 10f * ((progress - .5f) * 2f).coerceIn(0f, 1f), 60f), progress))
        }
        assertNull(frames.first().field)
        assertNull(frames.last().field)
        assertTrue("The split control never allocates a sampled field", frames.all { it.field == null })
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val renderer = LensRenderer()
            frames.forEach { frame -> renderer.effect(frame.geometry, 0f, 1.3f,
                map = frame.field, fieldWeight = frame.description.fieldWeight, circles = frame.description.circles,
                splitInner = frame.description.splitInner) }
        }
    }

    @Test fun renderedEndpointsAndTheirApproachDoNotReplaceTheOpticalSurface() {
        var phase by mutableIntStateOf(0)
        lateinit var backing: FrostedBackdrop
        compose.setContent { EngineTheme(clear = true) {
            backing = rememberFrostedBackdrop(Unit)
            val progress = when (phase) { 2 -> .0001f; 3 -> .4999f; 4, 5 -> .5f; else -> 0f }
            val pill = rememberSplitPill { progress }
            Box(Modifier.size(280.dp, 160.dp)) {
                Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(backing)) {
                    val tile = 13.dp.toPx()
                    // A joined None surface and two separate surfaces have different
                    // averaging footprints. Use one color to isolate the shape/rim handoff.
                    val colors = if (android.os.Build.VERSION.SDK_INT < 33) List(4) { Color(0xFF8BC7BD) }
                        else listOf(Color(0xFF8BC7BD), Color(0xFFF0C06F), Color(0xFF7D91C9), Color(0xFFCD83A7))
                    for (y in 0..(size.height / tile).toInt()) for (x in 0..(size.width / tile).toInt()) {
                        drawRect(colors[(x + 3 * y) % colors.size], Offset(x * tile, y * tile), Size(tile, tile))
                    }
                }
                Box(Modifier.align(Alignment.Center).size(120.dp, 60.dp).then(pill.follow).testTag("optical-case")) {
                    if (phase == 5) Row {
                        repeat(2) { LiquidGlassSurface(Modifier.size(60.dp), backing, shadow = false, pressFeedback = false) }
                    } else LiquidGlassSurface(Modifier.fillMaxSize(), backing, shadow = false, pressFeedback = false,
                        silhouette = if (phase == 0) null else pill.silhouette)
                }
            }
        } }
        if (android.os.Build.VERSION.SDK_INT < 33) compose.waitUntil(10000) { backing.snapshot != null }
        fun capture(index: Int): ImageBitmap {
            compose.runOnIdle { phase = index }
            return compose.onNodeWithTag("optical-case").captureToImage().also { bitmap ->
                val raw = IntArray(bitmap.width * bitmap.height).also { bitmap.asAndroidBitmap().getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
                val bytes = java.nio.ByteBuffer.allocate(raw.size * 4).apply { raw.forEach { putInt(it) } }.array()
                val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let {
                    java.io.File(it, "split-optics-$index.sha256").apply { parentFile?.mkdirs(); writeText("$hash  split-optics-$index\n") }
                }
                android.util.Log.i("GlassSplitOptics", "phase=$index pixelSha256=$hash")
                val folder = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
                java.io.File(folder, "split-optics-$index.png").outputStream().use {
                    bitmap.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
        val images = (0..5).map(::capture)
        for ((a, b) in listOf(0 to 1, 1 to 2, 3 to 4, 4 to 5)) {
            val first = images[a].toPixelMap(); val second = images[b].toPixelMap()
            var error = 0.0
            for (y in 1 until first.height - 1) for (x in 1 until first.width - 1) {
                val p = first[x, y]; val q = second[x, y]
                error += (abs(p.red - q.red) + abs(p.green - q.green) + abs(p.blue - q.blue)) / 3
            }
            val mean = error / ((first.width - 2) * (first.height - 2))
            android.util.Log.i("GlassSplitOptics", "phases=$a->$b meanChannelDifference=$mean")
            val limit = if (a == 0) .002 else .005
            assertTrue("Optical handoff $a->$b must not replace the surface (mean=$mean, limit=$limit)", mean < limit)
        }
    }

    /** Pre-U03.01c oracle: the split silhouette GlassSilhouette built from the size and phase alone (one body at rest). */
    private fun legacyGeometry(size: Size, progress: Float): GlassSilhouetteGeometry {
        val p = progress.coerceIn(0f, 1f)
        val bodies = splitPillBodies(size, p).let { if (p == 0f) it.take(1) else it }
        val raw = if (p < .25f) p * 4f else (2f - p * 4f).coerceAtLeast(0f)
        val centers = if (p > .25f) bodies.map { Offset((it.left + it.right) / 2f, (it.top + it.bottom) / 2f) }.let { it.first() to it.last() } else null
        val rim = (p * 2f).coerceIn(0f, 1f)
        return GlassSilhouetteGeometry(bodies, raw * raw * (3f - 2f * raw), centers, rim * rim * (3f - 2f * rim), if (p > 0f && p < .5f) size.height * p else null)
    }

    @Test fun persistentSplitPillMatchesTheLegacyFramesWithinTheHandoffTolerance() {
        // D17: pixel parity at p ∈ {0, .1, .25, .4, .5, .75, 1} on the real surface, with the
        // handoff test's own mean channel tolerance (.002); the worst pixel is logged.
        var progress by mutableFloatStateOf(0f)
        compose.setContent { EngineTheme(clear = true) {
            val legacy = remember { GlassSilhouette { legacyGeometry(it, progress) } }
            val pill = rememberSplitPill { progress }
            Column {
                for ((tag, silhouette, follow) in listOf(Triple("legacy", legacy, Modifier), Triple("persistent", pill.silhouette, pill.follow)))
                    Box(Modifier.size(120.dp, 60.dp).then(follow).background(Color.Blue).testTag(tag)) {
                        LiquidGlassSurface(Modifier.fillMaxSize(), source = null, shadow = false, pressFeedback = false, silhouette = silhouette) {
                            Box(Modifier.fillMaxSize().background(Color.Red))
                        }
                    }
            }
        } }
        for (p in listOf(0f, .1f, .25f, .4f, .5f, .75f, 1f, .4f, 0f)) {
            compose.runOnIdle { progress = p }
            compose.waitForIdle()
            val a = compose.onNodeWithTag("legacy").captureToImage().toPixelMap()
            val b = compose.onNodeWithTag("persistent").captureToImage().toPixelMap()
            var error = 0.0; var worst = 0f
            for (y in 0 until a.height) for (x in 0 until a.width) {
                val u = a[x, y]; val v = b[x, y]
                val d = (abs(u.red - v.red) + abs(u.green - v.green) + abs(u.blue - v.blue)) / 3
                error += d; worst = maxOf(worst, d)
            }
            val mean = error / (a.width * a.height)
            android.util.Log.i("GlassSplitParity", "p=$p meanChannelDifference=$mean worstPixel=$worst")
            assertTrue("Split pill p=$p differs from the legacy frame (mean=$mean)", mean < .002)
        }
    }

    /** A flight's two bodies as it writes them, in pixels: a menu with its trigger over a corner, and one that holds it. */
    private val apart = floatArrayOf(0f, 0f, 1000f, 240f, 66f, 1f, 940f, -40f, 1040f, 60f, 50f, 1f)
    private val nested = floatArrayOf(0f, 0f, 600f, 700f, 66f, 1f, 500f, 30f, 540f, 70f, 20f, 1f)
    private fun GlassSilhouetteFrame.show(bodies: FloatArray, melt: Float) = apply { fly { bodies.copyInto(it); it[12] = melt } }

    @Test fun aFlightsLensReadsTheUnionUntilOneBodyHoldsTheOther() {
        val frame = GlassSilhouetteFrame(GlassSilhouetteGeometry(emptyList()), true)
        fun assertDepths(bodies: FloatArray, melt: Float, within: Rect, limit: () -> Float) {
            val map = checkNotNull(frame.show(bodies, melt).field); val grid = frame.lensGrid; assertEquals(1f, frame.description.fieldWeight)
            val texels = java.nio.ShortBuffer.allocate(128 * 128 * 4).also { map.bitmap.copyPixelsToBuffer(it) }
            for (row in 0 until grid[4].toInt()) for (column in 0 until grid[3].toInt()) {
                val at = map.origin + Offset(column + .5f, row + .5f) / map.scale; if (!within.contains(at)) continue
                val union = (0..6 step 6).minOf { val r = bodies[it + 4]; val dx = max(bodies[it] - at.x, at.x - bodies[it + 2]) + r; val dy = max(bodies[it + 1] - at.y, at.y - bodies[it + 3]) + r
                    min(max(dx, dy), 0f) + hypot(max(dx, 0f), max(dy, 0f)) - r }
                assertEquals("Melt $melt: the depth at $at", max(-union, 0f), android.util.Half.toFloat(texels[(row * 128 + column) * 4]) * map.range, limit())
            }
        }
        // A fold of the distance halfway between two samples is read up to half a step off.
        assertDepths(apart, 0f, Rect(-100f, -100f, 1200f, 400f)) { frame.grid[2] / 2 }
        // The melt leaves a straight edge where it is, and the depths behind it too.
        assertDepths(nested, 30f, Rect(-100f, 300f, 60f, 400f)) { .2f }
        frame.show(nested, 3.5f); assertTrue(frame.melted); assertNotNull(frame.field)
        assertTrue("A melt that is almost gone gives the lens back: ${frame.description.fieldWeight}", frame.description.fieldWeight in .01f..(.5f))
        val last = checkNotNull(frame.field).bitmap
        for (melt in listOf(3f, 0f)) { frame.show(nested, melt); assertNull(frame.field) }
        assertNotSame("Every build takes the other bitmap, and none was made in between", last, checkNotNull(frame.show(apart, 0f).field).bitmap)
    }
}
