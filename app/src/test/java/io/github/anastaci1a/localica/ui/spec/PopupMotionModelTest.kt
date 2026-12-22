package io.github.anastaci1a.localica.ui.spec

import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.navigation.MaximumAnimationSpeedTenths
import io.github.anastaci1a.localica.navigation.MinimumAnimationSpeedTenths
import io.github.anastaci1a.localica.ui.engine.Damped
import io.github.anastaci1a.localica.ui.engine.SpringOracle
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/** #854 T1: the stock model is its provenance record, its derived times and overshoot follow the closed forms, and admission rejects every section 3.4 violation. */
class PopupMotionModelTest {
    private val m = StockPopupMotion
    private fun laws(model: PopupMotionModel) = mapOf("open" to model.open, "close" to model.close, "crossOpen" to model.crossOpen, "gate" to model.gate)
    private fun with(key: String, law: SpringLaw) = when (key) {
        "open" -> m.copy(open = law); "close" -> m.copy(close = law); "crossOpen" -> m.copy(crossOpen = law); else -> m.copy(gate = law)
    }
    private fun rejects(reason: String, model: PopupMotionModel) {
        assertTrue("$reason in ${popupMotionAdmission(model)}", reason in popupMotionAdmission(model))
        val result = uiSpec(InterfaceSettings(), UiSpecData(popupMotion = model))
        assertTrue("uiSpec must reject $reason: $result", result is SpecResult.Rejected && "popupMotion.$reason" in result.reasons)
    }

    @Test fun stockModelEqualsItsProvenanceRecord() {
        assertEquals(mapOf("open" to SpringLaw(28f, .78f), "close" to SpringLaw(20f, 1f), "crossOpen" to SpringLaw(120f, 1f), "gate" to SpringLaw(20f, 1f)), laws(m))
        assertEquals(listOf(1.4f, .25f, .05f), listOf(m.snapAspect, m.preparedRamp, m.rampBlend))
        // 855-ios262-60fps-interim: the 26.2 open is the livelier spring (about twice as fast as the WWDC25 captures) and the close is slower than it by t90.
        for (f in listOf(.5, .9)) assertTrue("open t$f", SpringOracle.crossing(f, m.open.omega.toDouble(), m.open.zeta.toDouble()) < SpringOracle.crossing(f, m.close.omega.toDouble(), m.close.zeta.toDouble()))
        assertEquals("855-ios262-60fps-interim-r926", m.revision)
        assertTrue("The cross axis reaches 90 % within one 30 fps frame", SpringOracle.crossing(.9, m.crossOpen.omega.toDouble(), m.crossOpen.zeta.toDouble()) <= 1.0 / 30)
    }

    @Test fun lawLookupReadsOnlyThroughTheModel() {
        for (kind in PopupKind.entries) {
            assertEquals(m.open, m.law(kind, PopupDirection.Open, false)); assertEquals(m.close, m.law(kind, PopupDirection.Close, false)); assertEquals(m.gate, m.law(kind, PopupDirection.Gate, false))
            assertEquals(m.crossOpen, m.law(kind, PopupDirection.Open, true)); assertEquals(m.close, m.law(kind, PopupDirection.Close, true)); assertEquals(m.gate, m.law(kind, PopupDirection.Gate, true))
        }
    }

    @Test fun derivedTimesAndOvershootMatchTheClosedFormsAtEverySpeed() {
        for ((key, law) in laws(m)) for (s in (5..15).map { it / 10.0 }) {
            val w = law.omega * s; val z = law.zeta.toDouble(); val spring = Damped(0.0, 0.0, 1.0, w, z, 1.0, 1.0 / 120)
            for (f in listOf(.5, .9, .99)) {
                val t = SpringOracle.crossing(f, w, z)
                assertEquals("$key s=$s t$f", f, spring.raw(t, false), 1e-9)
                // Every time scales by 1/s while zeta and the overshoot are unchanged.
                assertEquals("$key s=$s t$f scaling", SpringOracle.crossing(f, law.omega.toDouble(), z) / s, t, 1e-12)
            }
            val kappa = exp(-PI * z / sqrt(1 - z * z)).takeIf { z < 1 } ?: 0.0
            assertEquals(key, kappa, springOvershoot(z), 1e-15)
            if (z < 1) {
                assertEquals("$key peak", 1 + kappa, spring.raw(PI / (w * sqrt(1 - z * z)), false), 1e-9)
                assertEquals("$key exact extremum", 1 + kappa, spring.extrema.endInclusive, 1e-12)
            } else assertTrue("$key never overshoots", spring.extrema.endInclusive <= 1 + SettleThreshold)
        }
    }

    @Test fun admissionAcceptsStockAndTheSettleHorizonScalesWithSpeed() {
        assertEquals(emptyList<String>(), popupMotionAdmission(m))
        val spec = (uiSpec(InterfaceSettings()) as SpecResult.Accepted).spec
        assertEquals(m, spec.popupMotion); assertEquals(1f, spec.speed, 0f)
        for ((key, law) in laws(m)) {
            val slowest = popupLawHorizon(law, MinimumAnimationSpeedTenths / 10.0); assertTrue("$key $slowest", slowest <= 2.0)
            // The settle thresholds are absolute (position and velocity per second), so the horizon falls with speed but not exactly as 1/s.
            val horizons = listOf(.5, .75, 1.0, 1.5).map { popupLawHorizon(law, it) }
            assertTrue("$key horizon falls with speed $horizons", horizons.zipWithNext().all { (a, b) -> b < a })
            assertTrue("$key horizon stays near 1/s $horizons", listOf(.5, .75, 1.0, 1.5).zip(horizons).all { (s, t) -> abs(t * s / horizons[2] - 1) < .1 })
        }
    }

    @Test fun admissionRejectsEveryLawOutOfItsRange() {
        for (key in laws(m).keys) for (law in listOf(SpringLaw(0f, 1f), SpringLaw(.99f, 1f), SpringLaw(400.5f, 1f), SpringLaw(Float.NaN, 1f), SpringLaw(Float.POSITIVE_INFINITY, 1f),
            SpringLaw(20f, .49f), SpringLaw(20f, 4.01f), SpringLaw(20f, Float.NaN), SpringLaw(20f, Float.POSITIVE_INFINITY))) rejects(key, with(key, law))
    }

    @Test fun admissionPinsOpenOvershootToTheBandAndEveryOtherLawToNoOvershoot() {
        // The damping ratio at which the open overshoot equals the band, from the closed form.
        var lo = .5; var hi = .999; repeat(100) { val mid = (lo + hi) / 2; if (SpringOracle.kappa(mid) > StockPopupExpansionBand) lo = mid else hi = mid }
        val edge = hi
        rejects("open.overshoot", m.copy(open = SpringLaw(m.open.omega, (edge - .01).toFloat())))
        assertFalse("open.overshoot" in popupMotionAdmission(m.copy(open = SpringLaw(m.open.omega, (edge + .01).toFloat()))))
        rejects("open.overshoot", m.copy(open = SpringLaw(m.open.omega, .5f)))
        for (key in listOf("close", "crossOpen", "gate")) for (zeta in listOf(.5f, .9f, .999f)) rejects("$key.overshoot", with(key, SpringLaw(laws(m).getValue(key).omega, zeta)))
        for (key in listOf("close", "crossOpen", "gate")) assertFalse(popupMotionAdmission(with(key, SpringLaw(laws(m).getValue(key).omega, 2f))).any { it.endsWith("overshoot") })
    }

    @Test fun admissionPinsTheSettleHorizonAtTheSlowestSpeed() {
        for (key in laws(m).keys) {
            val law = laws(m).getValue(key)
            rejects("$key.horizon", with(key, SpringLaw(1f, law.zeta)))
            // The omega at which the horizon at s = .5 is 2 s, by bisection on the horizon itself.
            var lo = 1f; var hi = law.omega; repeat(60) { val mid = (lo + hi) / 2; if (popupLawHorizon(SpringLaw(mid, law.zeta), MinimumAnimationSpeedTenths / 10.0) > 2.0) lo = mid else hi = mid }
            assertFalse("$key just above", "$key.horizon" in popupMotionAdmission(with(key, SpringLaw(hi * 1.01f, law.zeta))))
            assertTrue("$key just below", "$key.horizon" in popupMotionAdmission(with(key, SpringLaw(lo * .99f, law.zeta))))
        }
    }

    @Test fun admissionRejectsBadSnapRampAndVariants() {
        for (aspect in listOf(1f, .9f, 0f, Float.NaN, Float.POSITIVE_INFINITY)) rejects("snapAspect", m.copy(snapAspect = aspect))
        assertFalse("snapAspect" in popupMotionAdmission(m.copy(snapAspect = 1.01f)))
        for (p0 in listOf(-.1f, .51f, Float.NaN)) rejects("ramp", m.copy(preparedRamp = p0))
        for (b in listOf(0f, -.05f, .26f, Float.NaN)) rejects("ramp", m.copy(rampBlend = b))
        assertFalse("ramp" in popupMotionAdmission(m.copy(preparedRamp = 0f, rampBlend = .25f)))
        assertFalse("ramp" in popupMotionAdmission(m.copy(preparedRamp = .5f, rampBlend = .01f)))
        rejects("variants", m.copy(variants = m.variants - PopupKind.Dialog))
        rejects("variants", m.copy(variants = m.variants + (PopupKind.Legacy to PopupMotionVariant.Base)))
        rejects("variants", m.copy(variants = m.variants + (PopupKind.Menu to PopupMotionVariant.Legacy)))
        assertFalse("variants" in popupMotionAdmission(m.copy(variants = m.variants + (PopupKind.Menu to PopupMotionVariant.Auto))))
    }

    @Test fun speedIsAdmittedOnlyInItsRange() {
        for (s in listOf(.49f, 1.51f, 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val result = uiSpec(InterfaceSettings(), UiSpecData(speed = s)); assertTrue("$s: $result", result is SpecResult.Rejected && "speed" in result.reasons)
        }
        assertEquals(MinimumAnimationSpeedTenths / 10f, ((uiSpec(InterfaceSettings(), UiSpecData(speed = .5f)) as SpecResult.Accepted).spec).speed, 0f)
        assertEquals(MaximumAnimationSpeedTenths / 10f, ((uiSpec(InterfaceSettings(), UiSpecData(speed = 1.5f)) as SpecResult.Accepted).spec).speed, 0f)
    }

    private val fm = FluidPopupMotion
    private val fl = checkNotNull(fm.fluid)
    private fun fluid(open: SpringLaw = fl.open, close: SpringLaw = fl.close) = fm.copy(fluid = fl.copy(open = open, close = close))
    /** One companion channel from rest at [x0]: (start s, target, spring) segments carrying value and velocity, sampled at [t], as derived-tables.txt builds it. */
    private fun channel(x0: Double, t: Double, vararg segments: Triple<Double, Double, SpringLaw>) = segments.indices.fold(x0 to 0.0) { (x, v), i ->
        val (start, q, s) = segments[i]; val end = min(t, segments.getOrNull(i + 1)?.first ?: t)
        if (end > start) springState(x, v, q, s.omega.toDouble(), s.zeta.toDouble(), end - start) else x to v }.first

    @Test fun fluidModelEqualsItsAuditRowsAndKeepsEveryStockLaw() {
        assertEquals(emptyList<String>(), popupMotionAdmission(fm)); assertTrue(uiSpec(InterfaceSettings(), UiSpecData(popupMotion = fm)) is SpecResult.Accepted)
        assertEquals(laws(m), laws(fm)); assertEquals(m, fm.copy(revision = m.revision, variants = m.variants, fluid = null))
        for (kind in PopupKind.entries) assertEquals("$kind", if (kind in listOf(PopupKind.Menu, PopupKind.RowMenu, PopupKind.BottomMenu)) PopupMotionVariant.Fluid else m.variant(kind), fm.variant(kind))
        // Audit 1.4 at s = 0.7, as (damping ratio, response s): eject, absorb, kick, melt on, melt off, zoom out, zoom in.
        listOf(fl.open, fl.close, fl.kick, fl.meltOn, fl.meltOff, fl.zoomOut, fl.zoomIn).zip(listOf(.75 to .35, .8 to .49, 1.0 to .14, 1.0 to .07, 1.0 to .42, 1.0 to .21, .8 to .315))
            .forEach { (l, row) -> assertEquals("$l", row.first, l.zeta.toDouble(), 1e-7); assertEquals("$l", row.second, 2 * PI / l.omega, 1e-7) }
        assertEquals(listOf(100f, 120f, 150f, 300f, .7f, 16f, .001f), fl.delaysMs + listOf(fl.scale, fl.quantumMs, fl.finish))
        assertEquals(listOf(.5f, .25f, 20f, -80f, 40f, 1.65f, 1.2f, 215f, 305f, 4f, .65f), fl.run { listOf(pivotRatio, companionScale, melt, kickAmount, companionKick, zoomSmall, zoomLarge, zoomFromPt, zoomSpanPt, contentBlur, opacityKnee) })
        assertEquals(.0284, springOvershoot(fl.open.zeta.toDouble()), 1e-4); assertEquals(.0152, springOvershoot(fl.close.zeta.toDouble()), 1e-4)
    }

    @Test fun aFluidKindReadsItsOwnPairAndEveryOtherKindTheStockLaws() {
        for (kind in PopupKind.entries) for (d in PopupDirection.entries) for (cross in listOf(false, true))
            assertEquals("$kind $d $cross", if (fm.variant(kind) != PopupMotionVariant.Fluid) m.law(kind, d, cross) else if (d == PopupDirection.Open) fl.open else fl.close, fm.law(kind, d, cross))
    }

    @Test fun admissionHoldsTheFluidPairToTheOpenRuleOnItsOwnKeysOnly() {
        rejects("close.overshoot", m.copy(close = fl.close)); rejects("close.overshoot", fm.copy(close = fl.close))
        for (key in listOf("fluid.open", "fluid.close")) {
            fun swap(l: SpringLaw) = if (key == "fluid.open") fluid(open = l) else fluid(close = l)
            val omega = (if (key == "fluid.open") fl.open else fl.close).omega
            rejects("$key.overshoot", swap(SpringLaw(omega, .68f))) // the band's edge is a damping ratio of 0.690
            assertFalse("$key.overshoot" in popupMotionAdmission(swap(SpringLaw(omega, .7f))))
            rejects(key, swap(SpringLaw(.5f, .8f))); rejects("$key.horizon", swap(SpringLaw(1f, .8f)))
        }
        rejects("variants", m.copy(fluid = fl)); rejects("variants", fm.copy(fluid = null))
    }

    @Test fun fluidLawsReproduceTheDerivedTables() {
        assertEquals(listOf(80f, 96f, 112f, 224f), listOf(70f, 84f, 105f, 210f).map { fl.queueMs(it) })
        assertEquals(listOf(80f, 96f, 112f, 224f), fl.delaysMs.map { fl.queueMs(it * fl.scale) })
        val (a80, a96, a112, a224) = fl.delaysMs.map { fl.queueMs(it * fl.scale) / 1000.0 }; val melt = fl.melt.toDouble()
        // Open, nominal admissions: g, kick / K, melt, zoom fraction, slot 0 radius lane / W (rest 0.1 W).
        fun opening(t: Double) = listOf(channel(0.0, t, Triple(0.0, 1.0, fl.open)), channel(0.0, t, Triple(0.0, 1.0, fl.kick), Triple(a80, 0.0, fl.open)),
            channel(0.0, t, Triple(0.0, melt, fl.meltOn), Triple(a224, 0.0, fl.meltOff)), channel(0.0, t, Triple(0.0, 1.0, fl.zoomOut), Triple(a96, 0.0, fl.zoomIn)),
            channel(.5, t, Triple(0.0, 1.0, fl.open), Triple(a80, .1, fl.open)))
        for ((frame, row) in mapOf(0 to listOf(0.0, 0.0, 0.0, 0.0, .5), 1 to listOf(.0385, .1726, 8.8167, .0898, .5192), 2 to listOf(.1319, .4408, 15.9931, .2633, .5659),
                36 to listOf(.9995, .0007, .4779, .0001, .1005))) opening(frame / 60.0).zip(row).forEach { (v, e) -> assertEquals("open frame $frame", e, v, 1e-4) }
        // Close from rest: c, slot 0 kick / K0, slot 1 kick / K1, melt.
        fun closing(t: Double) = listOf(channel(0.0, t, Triple(0.0, 1.0, fl.close)), channel(0.0, t, Triple(0.0, 1.0, fl.kick), Triple(a80, 0.0, fl.close)),
            channel(0.0, t, Triple(0.0, 1.0, fl.close), Triple(a112, 0.0, fl.close)), channel(0.0, t, Triple(0.0, melt, fl.meltOn), Triple(a80, 0.0, fl.meltOff)))
        for ((frame, row) in mapOf(1 to listOf(.0204, .1726, .0204, 8.8167), 6 to listOf(.4099, .9205, .4099, 19.2904), 24 to listOf(1.0151, .0156, .0393, .9850),
                48 to listOf(.9998, -.0003, -.0007, .0051))) closing(frame / 60.0).zip(row).forEach { (v, e) -> assertEquals("close frame $frame", e, v, 1e-4) }
        for ((rest, ms) in listOf(.05 to 159.0, .1 to 163.5, .15 to 169.0)) assertEquals("radius lane under the W/2 cap, rest $rest W", ms,
            generateSequence(160) { it + 1 }.first { channel(.5, it / 2000.0, Triple(0.0, 1.0, fl.open), Triple(a80, rest, fl.open)) <= .5 } / 2.0, 0.0)
        // The worked fixture: a 44 x 44 trigger centred (350, 80) is the source and the pivot; the menu Q is 250 x 300 at (130, 110).
        assertEquals(.073333f, fl.pivotScale(44f, 250f, 300f), 1e-6f)
        assertEquals(listOf(225f, -45f), listOf(fluidPivotOrigin(350f, 44f, 328f, 372f, 250f), fluidPivotOrigin(80f, 44f, 58f, 102f, 250f))) // P = (225, -45, 250, 250)
        assertEquals(listOf(304f, 103f), listOf(fl.companionOrigin(350f, 255f, 130f, 380f, 44f), fl.companionOrigin(80f, 260f, 110f, 410f, 44f))) // J = (304, 103, 44, 44)
        assertEquals(80f, fluidKick(fl.kickAmount, 80f, 110f, 300f), 0f); assertEquals(1.5246f, fl.zoom(300f), 1e-4f)
        assertEquals(listOf(.5f to 2f, 1f to 0f, .5f to 0f), listOf(fl.content(.5f, true), fl.content(.65f, false), fl.content(.325f, false)))
        val w = fl.open.omega.toDouble(); val z = fl.open.zeta.toDouble(); val tolerance = fl.finish.toDouble()
        assertTrue(fluidFinished(1.0, 0.0, 1.0, w, z, tolerance)); assertFalse(fluidFinished(.9995, 0.0, 1.0, w, z, tolerance)); assertFalse(fluidFinished(1.0, 1e-3, 1.0, w, z, tolerance))
        assertTrue(fluidFinished(.1, 0.0, 0.0, w, z, 1 / 2.625)); assertFalse(fluidFinished(.2, 0.0, 0.0, w, z, 1 / 2.625)) // the melt: one pixel at 2.625 px per dp
        // Over the reachable g of a Fluid kind the content law stays finite (its opacity and blur follow p past both ends) and the drawn slots of 3.2 keep positive sizes.
        val k = fl.pivotScale(44f, 250f, 300f)
        for (i in 0..1000) { val g = -.0157f + i * (1.0289f + .0157f) / 1000; val s0 = k + (1 - k) * g
            assertTrue("g $g", 250 * s0 > 0 && (250 + 50 * g) * s0 > 0 && 44 * (1 + (fl.companionScale - 1) * g) > 0 && (fl.content(g, true).toList() + fl.content(g, false).toList()).all { it.isFinite() }) }
    }
}
