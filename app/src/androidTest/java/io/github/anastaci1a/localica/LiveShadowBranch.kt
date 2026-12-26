package io.github.anastaci1a.localica

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.LocalInspectionTables
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.navigation.*
import io.github.anastaci1a.localica.ui.*
import io.github.anastaci1a.localica.ui.engine.RetainedGlassShadow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import java.io.File

/** Every remembered value in the composition: its [root] table and those that lazy children and popups add to [tables]. */
private fun visitSlots(root: CompositionData, tables: Set<CompositionData>?, visit: (Any?) -> Unit) {
    fun inspect(table: CompositionData) {
        for (group in table.compositionGroups) {
            group.data.forEach(visit)
            inspect(group)
        }
    }
    inspect(root)
    tables?.toList()?.filter { it !== root }?.forEach(::inspect)
}

private fun visitShadows(root: CompositionData, tables: Set<CompositionData>?, visit: (RetainedGlassShadow) -> Unit) =
    visitSlots(root, tables) { if (it is RetainedGlassShadow) visit(it) }

/** Test-only owner. Every cache keeps its production geometry, raster and native drawing code.
 * Only its dedicated preparation scope is cancelled, with strict before/after guards. */
internal class LiveShadowBranchPin {
    private lateinit var root: CompositionData
    private var tables: Set<CompositionData>? = null
    private val scopeField = RetainedGlassShadow::class.java.getDeclaredField("scope").apply { isAccessible = true }
    private val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<RetainedGlassShadow, Boolean>())
    val cacheCount get() = seen.size

    fun bind(root: CompositionData, tables: Set<CompositionData>?) { this.root = root; this.tables = tables }

    /** Main-thread only, after composition AND lazy layout apply. Unlike an outer draw callback,
     * this visits new independently retained/lazy children even when their parent did not redraw. */
    fun pinApplied() {
        visitShadows(root, tables) {
            check(it.rasterizations == 0) { "Shadow prepared before live-branch pin" }
            if (seen.add(it)) (scopeField.get(it) as CoroutineScope).cancel()
        }
        assertLive()
    }

    fun assertLive() {
        check(seen.all { it.rasterizations == 0 }) { "Live-branch pin admitted a prepared shadow" }
        android.util.Log.i("PERF2_SHADOW_PIN", "branch=live caches=${seen.size} rasterizations=0")
    }
}

/** TestComposeRules uses StandardTestDispatcher for effects, including rememberCoroutineScope.
 * Advancing at most one16ms frame, then pinning every applied cache, precedes delay(48).
 * Native readback and host time do not advance this virtual preparation scheduler. */
internal fun advanceLiveShadowFrame(compose: ComposeContentTestRule, pin: LiveShadowBranchPin) {
    check(!compose.mainClock.autoAdvance) { "Live-shadow fixture must own every virtual frame" }
    val before = compose.mainClock.currentTime
    compose.mainClock.advanceTimeByFrame()
    compose.waitForIdle()
    check(compose.mainClock.currentTime - before in 1L..16L) { "Uncontrolled shadow scheduler advance" }
    compose.runOnIdle { pin.pinApplied() }
}

/** Observe actual production owners/keys; no raster, geometry, shader or publication mutation. */
internal class ShadowStates {
    private lateinit var root: CompositionData
    private var tables: Set<CompositionData>? = null
    private val seen = mutableListOf<RetainedGlassShadow>()
    private val requested = RetainedGlassShadow::class.java.getDeclaredField("requested").apply { isAccessible = true }
    private val raster = RetainedGlassShadow::class.java.getDeclaredField("raster\$delegate").apply { isAccessible = true }
    val count get() = seen.size
    fun bind(root: CompositionData, tables: Set<CompositionData>?) { this.root = root; this.tables = tables }
    fun collect() = visitShadows(root, tables) { value -> if (seen.none { it === value }) seen += value }
    private fun current(owner: RetainedGlassShadow): Any? = (raster.get(owner) as State<*>).value
    private fun matches(owner: RetainedGlassShadow): Boolean {
        val prepared = current(owner) ?: return false
        val key = prepared.javaClass.getDeclaredField("key").apply { isAccessible = true }.get(prepared)
        return requested.get(owner) == key
    }
    fun prepared() = seen.size >= 1 && seen.all { it.rasterizations > 0 && matches(it) }
    fun receipt(live: Boolean): JSONArray = JSONArray().apply {
        seen.forEachIndexed { index, owner ->
            if (live) check(owner.rasterizations == 0 && current(owner) == null)
            else check(owner.rasterizations > 0 && matches(owner))
            put(JSONObject().put("owner", index).put("branch", if (live) "live" else "retained")
                .put("rasterizations", owner.rasterizations).put("requestedKey", requested.get(owner).toString())
                .put("retainedKeyMatches", matches(owner)))
        }
    }
}

/** #852: a settled comparison must hold the same shadow branch in every capture. A
 * [RetainedGlassShadow] draws live rings until its raster is prepared off Main (after a
 * delay on the composition clock); the two branches round up to 2 levels apart whatever the
 * renderer. Observe production owners only: no raster, key or geometry is changed. */
internal class PreparedShadows {
    private lateinit var root: CompositionData
    private var tables: Set<CompositionData>? = null
    private fun field(name: String) = RetainedGlassShadow::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val scope = field("scope")
    private val requested = field("requested")
    private val preparation = field("preparation")
    private val raster = field("raster\$delegate")
    private val surfaces = HoverGroupRenderer::class.java.getDeclaredField("surfaces").apply { isAccessible = true }
    fun bind(root: CompositionData, tables: Set<CompositionData>?) { this.root = root; this.tables = tables }
    /** The caches of the current composition. One that left it, with its page or popup, has a cancelled scope. */
    private fun owners(): List<RetainedGlassShadow> {
        val owners = mutableListOf<RetainedGlassShadow>()
        fun add(owner: RetainedGlassShadow) {
            if (owners.none { it === owner } && (scope.get(owner) as CoroutineScope).isActive) owners += owner
        }
        // Lifted items keep their shadows inside the group renderers of their host.
        fun lifted(group: HoverGroupRenderer) = (surfaces.get(group) as Map<*, *>).values.forEach { add((it as HoverSurfaceRenderer).shadow) }
        visitSlots(root, tables) { value ->
            when (value) {
                is RetainedGlassShadow -> add(value)
                is HoverGroupRenderer -> lifted(value)
                is ArrayList<*> -> value.forEach { if (it is HoverGroupRenderer) lifted(it) }
            }
        }
        return owners
    }
    fun drawn() = owners().filter { requested.get(it) != null }
    private fun prepared(owner: RetainedGlassShadow): Boolean {
        val image = (raster.get(owner) as State<*>).value ?: return false
        val key = image.javaClass.getDeclaredField("key").apply { isAccessible = true }.get(image)
        return owner.rasterizations > 0 && requested.get(owner) == key
    }
    /** Past its delay the preparation waits for a child, its work off Main. */
    private fun delayed(owner: RetainedGlassShadow) = (preparation.get(owner) as Job).children.none()
    /** On a [held] clock the delay cannot end, so a cache may also rest there. Work off Main ends in host time and is always awaited. */
    fun ready(held: Boolean = false) = drawn().let { owners -> owners.isNotEmpty() && owners.all { prepared(it) || held && delayed(it) } }
    fun receipt() = drawn().joinToString { "${System.identityHashCode(it)}:${it.rasterizations}:${prepared(it)}" }
}

/** Idling sees neither the delay of a shadow's preparation nor its work off Main. */
internal fun ComposeContentTestRule.awaitPreparedShadows(shadows: PreparedShadows) =
    waitUntil(10_000) { runOnIdle { shadows.ready(held = !mainClock.autoAdvance) } }

/** Glass and [content] over one backdrop, captured in both themes at each of [opacities] with the shadows held in their live branch or prepared.
 * Identical test-only scheduling on independently frozen production arms.
 * These are declared live/retained settled fixtures, never a first-presented-frame claim. Without a [mode] the glass is the one stored. */
internal fun captureControlledReference(compose: ComposeContentTestRule, live: Boolean, mode: GlassRendererMode? = null, opacities: List<Float> = listOf(1f),
    retheme: () -> Unit = {}, name: (branch: String, isDark: Boolean) -> String, content: @Composable (dark: () -> Boolean, opacity: () -> Float) -> Unit) {
    val base = InstrumentationRegistry.getInstrumentation().targetContext
    val context = object : ContextWrapper(base) {
        override fun getSharedPreferences(ignored: String, mode: Int) =
            base.getSharedPreferences("legacy-controlled-740", mode)
    }
    val raw = context.getSharedPreferences("interface", Context.MODE_PRIVATE)
    raw.edit().clear().putString("glass-renderer", "None").commit()
    val appearance = InterfacePreferences(context).read().glass.let { if (mode == null) it else it.copy(renderer = mode) }
    val pin = LiveShadowBranchPin()
    val shadows = ShadowStates()
    var dark by mutableStateOf(false)
    var opacity by mutableFloatStateOf(1f)
    lateinit var source: FrostedBackdrop
    val branch = if (live) "live" else "retained"
    val root = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
        ?: base.getExternalFilesDir(null)!!
    compose.mainClock.autoAdvance = false
    try {
        compose.setContent {
            val tables = remember { mutableSetOf<CompositionData>() }
            shadows.bind(currentComposer.compositionData, tables)
            pin.bind(currentComposer.compositionData, tables)
            CompositionLocalProvider(LocalInspectionTables provides tables, LocalDensity provides Density(1f),
                LocalGlassRendererRuntime provides remember { GlassRendererRuntime(appearance.renderer) },
                LocalGlassAppearance provides appearance) {
                LocalicaTheme { GlassPanelTheme(dark) {
                    source = rememberFrostedBackdrop(Unit, dark = dark)
                    val observe = Modifier.drawWithContent {
                        if (live) pin.pinApplied()
                        shadows.collect()
                        drawContent()
                        if (live) pin.assertLive()
                    }
                    Box(Modifier.size(320.dp, 400.dp).testTag("controlled-reference").then(observe)) {
                        Canvas(Modifier.fillMaxSize().recordFrostedBackdrop(source)) {
                            drawRect(Color(0xFFF4A020))
                            for (x in 0 until 32) drawRect(if (x % 2 == 0) Color(0xFF1030E0) else Color(0xFFD02050),
                                Offset(x * 10f, 120f), Size(10f, 200f))
                        }
                        CompositionLocalProvider(LocalFrostedBackdrop provides source) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                LiquidGlassSurface(Modifier.size(200.dp, 56.dp), cornerRadius = 28.dp, pressFeedback = false) {}
                                content({ dark }, { opacity })
                            }
                        }
                    }
                } }
            }
        }
        fun frame() {
            if (live) advanceLiveShadowFrame(compose, pin)
            else { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
            compose.runOnIdle { shadows.collect() }
        }
        // Identical bounded warm-up, independent of observed pixel values.
        repeat(64) { frame() }
        for (isDark in listOf(false, true)) {
            compose.runOnIdle(retheme)
            for (alpha in opacities) {
                compose.runOnIdle { dark = isDark; opacity = alpha }
                repeat(8) { frame() }
                if (!live) compose.waitUntil(10_000) { compose.runOnIdle { shadows.prepared() } }
                compose.runOnIdle {
                    if (mode != GlassRendererMode.FlatNone) {
                        assertTrue(source.recorded)
                        assertEquals(source.rendererGeneration, source.recordedGeneration)
                        if (Build.VERSION.SDK_INT < 33) assertNotNull(source.snapshot)
                    }
                    assertTrue("The fixture must contain actual production shadows", shadows.count >= 1)
                    if (live) pin.assertLive() else assertTrue(shadows.prepared())
                }
                val before = compose.runOnIdle { shadows.receipt(live) }
                val image = compose.onNodeWithTag("controlled-reference").captureToImage()
                val after = compose.runOnIdle { shadows.receipt(live) }
                assertEquals("Native copy cannot cross a shadow branch or key", before.toString(), after.toString())
                val prefix = name(branch, isDark)
                File(root, "$prefix.png").outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
                File(root, "$prefix.json").writeText(JSONObject().put("api", Build.VERSION.SDK_INT)
                    .put("branch", branch).put("dark", isDark).put("alpha", alpha).put("mode", appearance.renderer.name).put("clockMs", compose.mainClock.currentTime)
                    .put("rendererGeneration", source.rendererGeneration.toString())
                    .put("recordedGeneration", source.recordedGeneration.toString())
                    .put("sourceReady", source.recorded && (Build.VERSION.SDK_INT >= 33 || source.snapshot != null))
                    .put("shadowsBefore", before).put("shadowsAfter", after).toString(2))
            }
        }
    } finally {
        compose.mainClock.autoAdvance = true
        raw.edit().clear().commit()
        base.deleteSharedPreferences("legacy-controlled-740")
    }
}
