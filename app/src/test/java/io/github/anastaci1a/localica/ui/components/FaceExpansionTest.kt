package io.github.anastaci1a.localica.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.engine.*
import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test

/** U04.02a part A (D06(a), D09, D33): a face host's one ExpandCollapse waits for its measured faces, then one body grows from itself on
 * the laws of the style record alone. */
class FaceExpansionTest {
    private val styles = listOf(StockPopupMotion, FluidPopupMotion)
    // The selection pill at 2.75x: a 154 x 48 dp count pill and a 364 x 56 dp action row.
    private val compact = centeredFrame(IntSize(424, 132))
    private val expanded = centeredFrame(IntSize(1001, 154))
    private val pill = TriggerRole.Itself(compact)

    /** One face on [model], stepped at 60 Hz; it starts closed at [from]. */
    private inner class Flight(val h: EngineHarness, val model: PopupMotionModel, val speed: Float, from: TriggerRole.Itself = pill) {
        val motion = PopupMotion(h.clock, h.clock.spec.expansion, "itself")
        val face = FaceExpansion(motion, 2.75f)
        val phase get() = motion.expansion.main
        val edges get() = requireNotNull(motion.bounds).channels.toList()
        init { h.setContext(60, speed, access = h.clock.spec.access); face.measured(from, expanded) }
        fun at(rect: Rect, label: String = "") = assertArrayEquals(label, edgesOf(rect), edges.map { it.rawValue(h.clock.stampNow) }.toDoubleArray(), 1e-3)
        /** Value and speed of the phase and of every edge now. */
        fun live() = h.clock.stampNow.let { stamp -> (listOf(phase) + edges).flatMap { listOf(it.rawValue(stamp), it.rawVelocity(stamp)) }.toDoubleArray() }
        fun step(frames: Int = 1) = repeat(frames) { h.advance(1.0 / 60) }
        fun rest() { h.advance(5.0); assertEquals(0, h.clock.activeCount); assertTrue(motion.expansion.retirementReady) }
        fun law(open: Boolean) = model.law(null, if (open) PopupDirection.Open else PopupDirection.Close, false)
    }
    private fun flights(speeds: List<Float> = listOf(1f), from: TriggerRole.Itself = pill, access: MotionAccess = MotionAccess.Standard, body: Flight.(String) -> Unit) {
        for (model in styles) for (speed in speeds) {
            val spec = (uiSpec(InterfaceSettings(), UiSpecData(popupMotion = model, access = access), ExpansionGeometryDomain(1000f, 2000f, 1f / 60)) as SpecResult.Accepted).spec
            EngineHarness(access, spec).use { h -> Flight(h, model, speed, from).body("${model.revision} at $speed") }
        }
    }

    @Test fun requestBeforeLayoutWaitsForTheMeasuredFacesThenTakesTheCloseLaw() = flights { label ->
        val motion = PopupMotion(h.clock, h.clock.spec.expansion, "pill", true); val face = FaceExpansion(motion, 2.75f)
        face.request(false)
        assertTrue("No basis, no intent", face.view.expanded); assertEquals(0, h.clock.activeCount)
        face.measured(pill, expanded)
        assertFalse(face.view.expanded); assertEquals(0f, face.view.phase.target, 0f); h.advance(.05)
        assertEquals(label, SpringOracle.at(1.0, 0.0, 0.0, law(false).omega.toDouble(), law(false).zeta.toDouble(), .05).first, face.view.phase.value().toDouble(), 1e-6)
        // Layout re-measures every frame of the morph; an unchanged basis is no new intent.
        val stamp = h.clock.stampNow; val sample = face.view.phase.sampleAt(stamp)
        face.measured(pill, expanded); assertEquals(sample, face.view.phase.sampleAt(stamp))
        h.advance(5.0); assertTrue(face.view.phase.settled); assertEquals(0f, face.view.phase.value(), 0f)
        assertEquals(0, h.clock.activeCount)
    }

    @Test fun reducedAccessReachesTheRequestedFaceInTwoDisplayIntervals() = flights(access = MotionAccess.Reduced) { label ->
        for (open in listOf(true, false)) {
            face.request(open); h.advance(2.0 / 120 + 1e-6)
            assertTrue(label, phase.settled); at(if (open) expanded else compact, label)
        }
    }

    @Test fun oneBodyKeepsOneOutlineAndPassesItsEndsOnlyByTheLawsOvershoot() = flights(listOf(.5f, 1f, 1.5f)) { label ->
        val from = edgesOf(compact); val to = edgesOf(expanded)
        for (open in listOf(true, false)) {
            val over = SpringOracle.kappa(law(open).zeta.toDouble()) + 1e-3; var reach = 0.0
            face.request(open)
            repeat(120) { frame ->
                step(); val p = phase.rawValue(h.clock.stampNow)
                reach = maxOf(reach, if (open) p else 1 - p)
                edges.forEachIndexed { i, edge -> assertEquals("$label edge $i frame $frame", from[i] + (to[i] - from[i]) * p, edge.rawValue(h.clock.stampNow), 1e-2) }
            }
            assertTrue("$label passes its end by ${reach - 1}", reach in 1.0 - 1e-3..1 + over)
            rest(); at(if (open) expanded else compact, label)
        }
        assertTrue("No melt, kick or second body", motion.expansion.companions.isEmpty())
    }

    @Test fun aReversalAtAnyMomentKeepsTheLiveValueAndSpeed() {
        // Early, midway, past the end, at rest, and several turns in a row.
        for (turns in listOf(listOf(1), listOf(4), listOf(11), listOf(90), listOf(1, 1, 1, 1), listOf(6, 2, 8, 1, 3))) flights(listOf(.5f, 1f, 1.5f)) { style ->
            var open = true; face.request(true)
            for (frames in turns) {
                step(frames)
                val before = live(); open = !open; face.request(open)
                val label = "$style, $turns, turning ${if (open) "open" else "closed"}"
                assertArrayEquals(label, before, live(), 1e-3)
                step()
                assertEquals(label, SpringOracle.at(before[0], before[1], if (open) 1.0 else 0.0, law(open).omega * speed.toDouble(), law(open).zeta.toDouble(), 1.0 / 60).first,
                    phase.rawValue(h.clock.stampNow), 2e-3)
            }
            rest(); at(if (open) expanded else compact, style)
        }
    }

    @Test fun withoutAnAnchorTheSourceIsItsOwnCentreAndANewSourceNeverMovesALiveBody() = flights(from = TriggerRole.Itself()) { label ->
        at(Rect(expanded.left * .82f, expanded.top * .82f, expanded.right * .82f, expanded.bottom * .82f), label)
        // At rest a new source is the new start, at once and without a flight.
        face.measured(pill, expanded); at(compact, label); assertEquals(0, h.clock.activeCount)
        face.request(true); step(5)
        val before = live(); val edge = Rect(expanded.left, expanded.bottom, expanded.right, expanded.bottom)
        face.measured(TriggerRole.Itself(edge), expanded); assertArrayEquals(label, before, live(), 1e-3)
        face.request(false); rest(); at(edge, label)
    }

    @Test fun sharedFrameEasesEveryEdgeLinearlyBetweenTheFaceSlots() {
        val from = Rect(10f, 20f, 30f, 40f); val to = Rect(100f, 0f, 160f, 24f)
        assertEquals(from, sharedFrame(from, to, 0f)); assertEquals(to, sharedFrame(from, to, 1f))
        val mid = sharedFrame(from, to, .25f)
        assertEquals(Rect(32.5f, 15f, 62.5f, 36f), mid)
    }
}
