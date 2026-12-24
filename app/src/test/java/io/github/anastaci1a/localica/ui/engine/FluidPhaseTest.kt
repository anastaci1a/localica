package io.github.anastaci1a.localica.ui.engine

import androidx.compose.ui.geometry.*
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

/** #1083: a Fluid window's phase and its five companions on a stepped clock, against the reference twin's [FluidTwinTable]. */
class FluidPhaseTest {
    private val spec = (uiSpec(InterfaceSettings(), UiSpecData(popupMotion = FluidPopupMotion), ExpansionGeometryDomain(1000f, 4000f, 1f / 30)) as SpecResult.Accepted).spec
    private val fluid = checkNotNull(FluidPopupMotion.fluid)
    private val names = listOf("g", "kick 0", "kick 1", "melt", "zoom", "radius lane")
    /** The twin's fixture at 3 px per dp: a 44 x 44 trigger and a 252 x 300 menu with a corner of 26. */
    private val home = Rect(984f, 174f, 1116f, 306f)
    private val envelope = Rect(390f, 330f, 1146f, 1230f)
    private val twin = FluidTwinTable.trim().lines().map { it.split(' ') }.associate { row -> row[0] to row.drop(1).associate { sample ->
        val (time, channels) = sample.split(':'); time.toInt() to channels.split(',').map { it.toDouble() }.toDoubleArray() } }

    /** One popup window's motion, shown and placed; [admit] passes the native gate, which is t = 0 of an Open. */
    private inner class Flight(val h: EngineHarness, prepared: Boolean = false) {
        val motion = PopupWindowMotion(h.clock, spec.expansion, "fluid", prepared, quiet = false, kind = PopupKind.Menu)
        val owner = motion.expansion
        val channels = listOf(owner.main) + owner.companions
        init { motion.show(true); place(envelope) }
        fun place(to: Rect) = motion.place(home, to, 3f, corner = 26f * 3)
        fun rest(hz: Int = 60) { var frames = 0; while (h.clock.activeCount > 0) { h.advance(1.0 / hz); assertTrue("never rests", frames++ < 600) } }
        fun admit(hz: Int = 60) { rest(hz); assertTrue(owner.awaitingNativeGate); assertTrue(owner.acknowledgeNativeGate(owner.nativeGeneration)) }
        fun values(stamp: FrameStamp = h.clock.stampNow) = DoubleArray(6) { if (it == 0) motion.geometryCurve.at(owner.main.rawValue(stamp).toFloat()).toDouble() else channels[it].rawValue(stamp) }
        fun velocities(stamp: FrameStamp = h.clock.stampNow) = DoubleArray(6) { channels[it].rawVelocity(stamp) }
        fun edges() = requireNotNull(motion.bounds).valueAt(h.clock.stampNow)
        fun dispose() = motion.dispose()
    }

    private fun assertTwin(label: String, expected: DoubleArray, actual: DoubleArray, melt: Double = 1e-4) =
        names.forEachIndexed { i, name -> assertEquals("$label: $name", expected[i], actual[i], if (i == 3) melt else 1e-4) }

    /** Frame intervals in 1/120 s: 60 Hz, 120 Hz, and 60 Hz with one 100 ms hitch before the queue's first actions, across them, and across the melt's last one. */
    private val paces = mapOf("60 Hz" to List(100) { 2 }, "120 Hz" to List(200) { 1 }) + listOf(0, 2, 12).associate { at -> "60 Hz, hitch after frame $at" to List(100) { if (it == at) 12 else 2 } }

    private fun Flight.follow(case: String, label: String, pace: List<Int>) {
        val table = twin.getValue(case); val last = table.keys.max(); var at = 0
        assertTwin("$label, $case at t = 0", table.getValue(0), values())
        for (step in pace) { at += step; h.advance(step / 120.0); assertTwin("$label, $case at $at/120 s", table.getValue(min(at, last)), values()) }
        assertEquals("$label, $case rests", 0, h.clock.activeCount)
    }

    private fun everyPaceEqualsTheTable(prepared: Boolean) = paces.forEach { (label, pace) -> EngineHarness(spec = spec).use { h ->
        h.setContext(if (label == "120 Hz") 120 else 60); val f = Flight(h, prepared)
        if (prepared) while (!f.owner.awaitingNativeGate) { h.advance(1.0 / 60); assertTrue("the preparation runs no queue", f.owner.companions.all { it.settled }) }
        assertEquals(if (prepared) FluidPopupMotion.preparedRamp else 0f, f.owner.phase.valueAt(h.clock.stampNow), 0f)
        f.admit(); f.follow("open", label, pace)
        f.motion.show(false); f.follow("close", label, pace)
        f.admit(); assertTrue("the return runs no queue", f.owner.companions.all { it.settled })
        f.rest(); assertTrue(f.owner.retirementReady); assertEquals(0f, f.owner.phase.valueAt(h.clock.stampNow), 0f); f.dispose()
    } }

    @Test fun everyChannelEqualsTheTableAtEveryPace() = everyPaceEqualsTheTable(prepared = false)

    @Test fun aPreparedOriginFliesTheSameTableFromGateRest() = everyPaceEqualsTheTable(prepared = true)

    @Test fun aReversalKeepsEveryValueAndVelocityAndRunsTheOppositeQueue() {
        for (ms in listOf(50, 100, 150, 250, 400)) for (first in listOf("open", "close")) for (prepared in listOf(false, true)) EngineHarness(spec = spec).use { h ->
            h.setContext(60); val f = Flight(h, prepared); f.admit()
            if (first == "close") { f.rest(); f.motion.show(false) }
            repeat(ms * 60 / 1000) { h.advance(1.0 / 60) }
            val label = "$first reversed at $ms ms, prepared $prepared"; val stamp = h.clock.stampNow; val x = f.values(stamp); val v = f.velocities(stamp)
            f.motion.show(first == "close")
            f.values(stamp).forEachIndexed { i, now -> assertEquals("$label: ${names[i]} value", x[i], now, 1e-9) }
            f.velocities(stamp).forEachIndexed { i, now -> assertEquals("$label: ${names[i]} velocity", v[i], now, 1e-9) }
            // The twin tests its finish on frames and this code at the time itself. In one flight the melt settles at 78 ms, between the twin's last frame and the queue's 80 ms, so the twin turns it off from 1/9 dp short.
            val melt = if (ms == 400 && first == "open") .12 else 1e-4
            val table = twin.getValue("$first$ms"); var at = ms * 120 / 1000
            while (h.clock.activeCount > 0) { table[at]?.let { assertTwin("$label at $at/120 s", it, f.values(), melt) }; h.advance(1.0 / 60); at += 2 }
            assertTwin("$label at rest", table.getValue(table.keys.max()), f.values()); f.dispose()
        }
    }

    @Test fun aCloseReversedBeforeItsLastActionLeavesKick1UpUntilTheNextClose() = EngineHarness(spec = spec).use { h ->
        val f = Flight(h); f.admit(); f.rest(); f.motion.show(false); h.advance(.1); f.motion.show(true); f.rest()
        assertEquals(1.0, f.values()[2], 0.0); f.motion.show(false); h.advance(.1); assertEquals(1.0, f.values()[2], 0.0)
        f.rest(); assertEquals(0.0, f.values()[2], 0.0); f.dispose()
    }

    @Test fun everyChannelRestsWhenItsFinishRuleHoldsAndNothingRunsAfterwards() = EngineHarness(spec = spec).use { h ->
        val f = Flight(h); f.admit()
        for (case in listOf("open", "close")) {
            if (case == "close") f.motion.show(false)
            val start = h.clock.stampNow; val rests = twin.getValue("${case}Rests").getValue(0); val end = twin.getValue(case).let { it.getValue(it.keys.max()) }; val frames = IntArray(6)
            for (i in 0..5) if (rests[i] == 0.0) assertTrue("$case ${names[i]} never starts", f.channels[i].settled) else {
                val before = stampAt(start, rests[i] - 2e-4); val after = stampAt(start, rests[i] + 2e-4)
                assertNotEquals("$case ${names[i]} still moves", 0.0, f.velocities(before)[i], 0.0)
                assertEquals("$case ${names[i]} velocity at rest", 0.0, f.velocities(after)[i], 0.0); assertEquals("$case ${names[i]} at rest", end[i], f.values(after)[i], 1e-6)
            }
            for (frame in 1..200) { h.advance(1.0 / 120); for (i in 0..5) if (frames[i] == 0 && f.channels[i].settled) frames[i] = frame }
            for (i in 0..5) assertEquals("$case ${names[i]} ends on the first frame past its rule", max(1, ceil(rests[i] * 120).toInt()), frames[i])
            assertEquals(0, h.clock.activeCount); val awaits = h.awaits; h.advance(.5); assertEquals("a frame runs after rest", awaits, h.awaits)
        }
        f.dispose()
    }

    @Test fun slowMotionStretchesTheSpringsAndRequantizesTheQueue() = EngineHarness(spec = spec, speed = .5f).use { h ->
        val f = Flight(h); f.admit(); val start = h.clock.stampNow; val due = .144 // 100 ms x 0.7 / 0.5 = 140 ms, on the 16 ms grid
        val (x, v) = SpringOracle.at(0.0, 0.0, 1.0, fluid.kick.omega * .5, 1.0, due)
        for (i in 0..60) { val t = i * .01; val expected = if (t <= due) SpringOracle.at(0.0, 0.0, 1.0, fluid.kick.omega * .5, 1.0, t) else SpringOracle.at(x, v, 0.0, fluid.open.omega * .5, fluid.open.zeta.toDouble(), t - due)
            assertEquals("kick 0 at $t s", expected.first, f.values(stampAt(start, t))[1], 1e-6) }
        f.dispose()
    }

    @Test fun aHeldFlightFreezesEveryChannelAndReleasesToItsEnds() = EngineHarness(spec = spec).use { h ->
        val f = Flight(h); f.admit(); repeat(3) { h.advance(1.0 / 60) }; val x = f.values()
        f.motion.hold(); assertEquals(0, h.clock.activeCount); h.advance(.2); assertArrayEquals(x, f.values(), 0.0)
        f.motion.release(); assertArrayEquals(x, f.values(), 1e-9); f.rest()
        assertTwin("released", twin.getValue("open").let { it.getValue(it.keys.max()) }, f.values()); f.dispose()
    }

    @Test fun rowsTakeInputAtFrameNineAndThePanelIsReadyAtFrameTen() {
        for (prepared in listOf(false, true)) EngineHarness(spec = spec).use { h ->
            val f = Flight(h, prepared); f.admit()
            val progress = (1..20).map { h.advance(1.0 / 60); f.owner.boundedProgress(f.motion.popupCurve) }
            assertEquals(9, 1 + progress.indexOfFirst { it >= .85f }); assertEquals(10, 1 + progress.indexOfFirst { it >= .9f })
            assertEquals(.881f, progress[8], 1e-3f); assertEquals(.932f, progress[9], 1e-3f); f.dispose()
        }
        assertTrue("progress.value }.collect { p -> foregroundReady=p>=.85f; panelReady=p>=.9f }" in popup)
    }

    @Test fun aFluidKindDoesNotSnapItsCrossAxis() {
        val basis = ExpansionBasis(Rect(300f, 0f, 400f, 100f), Rect(0f, 0f, 700f, 450f), 1f) // wider than its main axis is tall
        fun rig(h: EngineHarness, model: PopupMotionModel) = PopupRig(h, basis, PopupKind.Menu, model = model)
        EngineHarness(spec = spec).use { h ->
            val snapping = rig(h, StockPopupMotion.copy(variants = StockPopupMotion.variants + (PopupKind.Menu to PopupMotionVariant.CrossAxisSnap)))
            assertNotNull(snapping.owner.crossPhase()); snapping.owner.dispose()
            val rig = rig(h, FluidPopupMotion); assertNull(rig.owner.crossPhase()); assertTrue("a retained face has no companions", rig.owner.companions.isEmpty())
            for (open in listOf(true, false)) { rig.owner.target(open)
                repeat(100) { h.advance(1.0 / 60); val stamp = h.clock.stampNow; val p = rig.owner.main.rawValue(stamp)
                    for (i in listOf(0, 2, 3)) assertEquals("open $open edge $i", p, (rig.edge(i, stamp) - rig.start[i]) / (rig.end[i] - rig.start[i]), 1e-6) } }
            assertEquals(0, h.clock.activeCount); rig.owner.dispose()
        }
    }

    @Test fun thePhaseAndItsCompanionsCommitInOneStep() = EngineHarness(spec = spec).use { h ->
        val f = Flight(h); val joined = mutableListOf<Pair<MotionFloat, FrameStamp>>(); var kinds: List<Int>? = null
        h.clock.events = object : MotionEvents {
            override fun created(motion: MotionFloat) {}
            override fun retired(motion: MotionFloat, stamp: FrameStamp) {}
            override fun joined(motion: MotionFloat, join: MotionJoin) { if (kinds == null) kinds = f.channels.map { it.kind }; if (motion in f.channels) joined += motion to join.stamp }
        }
        f.admit(); assertEquals("every channel but kick 1 already flies at the first event", listOf(2, 2, 0, 2, 2, 2), kinds); assertEquals(f.channels - f.channels[2], joined.map { it.first }); assertTrue(joined.all { it.second === joined[0].second })
        f.rest(); joined.clear(); kinds = null
        f.motion.show(false); assertEquals(List(6) { 2 }, kinds); assertEquals(f.channels, joined.map { it.first }); assertTrue(joined.all { it.second === joined[0].second })
        h.clock.events = null; f.dispose()
    }

    @Test fun theRectangleIsTheEnvelopeFromPlacementToDisposal() {
        val grown = envelope.copy(bottom = 1500f)
        for (prepared in listOf(false, true)) EngineHarness(spec = spec).use { h ->
            val f = Flight(h, prepared); fun fly(expected: Rect) { var frames = 0; do { assertEquals("prepared $prepared", expected, f.edges()); h.advance(1.0 / 60) } while (h.clock.activeCount > 0 && frames++ < 600); assertEquals(expected, f.edges()) }
            fly(envelope); assertTrue("at gate rest", f.owner.awaitingNativeGate); f.place(grown); assertEquals("no window shows it yet", grown, f.edges()); f.place(envelope); assertEquals(envelope, f.edges())
            f.admit(); repeat(2) { h.advance(1.0 / 60); assertEquals(envelope, f.edges()) }
            val x = f.values(); f.place(grown); assertEquals("a shown window's rectangle moves without a step", envelope, f.edges()); assertArrayEquals(x, f.values(), 1e-9)
            for (frame in 3..100) { h.advance(1.0 / 60); assertTwin("a new layout leaves the flight alone, frame $frame", twin.getValue("open").let { it.getValue(min(frame * 2, it.keys.max())) }, f.values())
                assertEquals(envelope.copy(bottom = f.edges().bottom), f.edges()) }
            assertEquals(grown, f.edges()); f.motion.show(false); fly(grown); f.admit(); fly(grown); assertTrue(f.owner.retirementReady); f.dispose()
        }
    }

    /** t = 0 is the gate's acknowledgement: the window owns the surface in the same step and the first frame after it already moves. */
    @Test fun ownershipMovesWithTheGateAndTheNextFrameFlies() = EngineHarness(spec = spec).use { h ->
        val home = ShadowPlane(h.clock, HostKey.next(Any())); val window = ShadowPlane(h.clock, HostKey.next(Any())); val f = Flight(h)
        val node = SurfaceNode(h.clock, "trigger", PersistentShape(h.clock, ShapeTarget(listOf(RoundRect(this.home, CornerRadius(66f))), JoinPolicy.Union)), SurfaceTarget(Stratum.Floating, 1f, ShadowRole.Glass), home)
        node.follow(f.owner, Curve.constant(1f), requireNotNull(f.motion.bounds), f.motion.popupCurve)
        node.transfer(window, motionProfileId(MotionProfile.Control)); assertFalse(node.owns(window))
        window.acknowledge(); assertTrue(node.owns(window)); f.admit()
        h.advance(1.0 / 60); assertTwin("first frame", twin.getValue("open").getValue(2), f.values())
        node.dispose(); f.dispose()
    }

    private val popup by lazy { File("src/main/java/io/github/anastaci1a/localica/ui/GlassMorph.kt").readText().substringAfter("internal fun GlassMorphPopup(").substringBefore("\n@Composable\ninternal fun ") }

    /** Source contract: the opening gate waits for the window's measure and a prepared origin's own draw, then nothing holds a Fluid clock; its contact ends there and no body runner exists. */
    @Test fun theOpeningGateHasNoOtherWaitAndAFluidPopupRunsNoBody() {
        val gate = popup.substringAfter("if (motion.expansion.nativeOpening == true && visible) {").substringBefore("} else if (motion.expansion.nativeOpening == false")
        assertEquals(listOf("snapshotFlow { modalWindow != null && measuredOriginWindow === modalWindow }", "continuousOrigin?.awaitDrawn()", "snapshotFlow { node.ownsWindow(plane) }"),
            Regex("""snapshotFlow \{[^}]*}|\w+\?\.awaitDrawn\(\)|withFrame\w*|delay\(""").findAll(gate).map { it.value }.toList())
        assertTrue(Regex("""node\.transferWindow\(plane\)\n(\s*//[^\n]*\n)*\s*if \(motion\.fluid\) plane\.acknowledge\(\)\n""").containsMatchIn(gate))
        assertTrue(Regex("""if \(motion\.fluid\) \{\s*anchor\.contact\.travel = 0f; anchor\.contact\.pressed = false\s*anchor\.contact\.state\.momentum\.reset\(\)""").containsMatchIn(gate))
        assertEquals(1, Regex("""rememberGlassBody\(""").findAll(popup).count()); assertTrue("val body = if (motion.fluid) remember { mutableStateOf(GlassShape()) } else rememberGlassBody(" in popup)
    }

    @Test fun everyOtherKindFliesItsStockLawUnderTheFluidModel() {
        val basis = ExpansionBasis(Rect(300f, 300f, 400f, 400f), Rect(0f, 300f, 400f, 1500f), 1f)
        for (kind in PopupKind.entries.filter { FluidPopupMotion.variant(it) != PopupMotionVariant.Fluid }) EngineHarness(spec = spec).use { h ->
            val rigs = listOf(StockPopupMotion, FluidPopupMotion).map { PopupRig(h, basis, kind, model = it, gate = 0f) }
            for ((open, frames) in listOf(true to 12, false to 5, true to 100)) { rigs.forEach { it.owner.target(open); if (it.owner.awaitingNativeGate) it.owner.acknowledgeNativeGate(it.owner.nativeGeneration) }
                repeat(frames) { h.advance(1.0 / 60); val stamp = h.clock.stampNow; val (stock, mixed) = rigs
                    assertEquals("$kind phase", stock.owner.main.rawValue(stamp), mixed.owner.main.rawValue(stamp), 0.0); assertEquals("$kind velocity", stock.owner.main.rawVelocity(stamp), mixed.owner.main.rawVelocity(stamp), 0.0)
                    for (i in 0..3) assertEquals("$kind edge $i", stock.edge(i, stamp), mixed.edge(i, stamp), 0.0) } }
            assertTrue(rigs.all { it.owner.companions.isEmpty() }); rigs.forEach { it.owner.dispose() }
        }
    }
}
