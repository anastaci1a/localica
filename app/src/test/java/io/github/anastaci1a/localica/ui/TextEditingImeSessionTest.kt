package io.github.anastaci1a.localica.ui

import org.junit.Assert.*
import org.junit.Test

class TextEditingImeSessionTest {
    @Test fun inputTraceUsesOneMonotonicCoroutineIdAcrossMultipleConnections() {
        val events = mutableListOf<String>()
        val trace = TextEditingInputTrace { events += it }
        val first = trace.start()
        trace.created(first)
        trace.created(first)
        trace.retire(first)
        val second = trace.start()
        assertTrue(second > first)
        assertEquals(listOf("inputSession phase=start generation=$first",
            "inputSession phase=create generation=$first", "inputSession phase=create generation=$first",
            "inputSession phase=retire generation=$first", "inputSession phase=start generation=$second"), events)
    }

    @Test fun inputTraceRetirementCannotRelabelANewerOrDelayedConnection() {
        val events = mutableListOf<String>()
        val trace = TextEditingInputTrace { events += it }
        val old = trace.start()
        val current = trace.start()
        trace.retire(old)
        trace.created(current)
        trace.created(old)
        assertEquals("inputSession phase=create generation=$current", events[3])
        assertEquals("inputSession phase=create generation=$old", events[4])
    }

    @Test fun inputTraceConsumerFailureCannotInterruptInputOrRetirement() {
        val trace = TextEditingInputTrace { error("Diagnostic consumer failure") }
        val generation = trace.start()
        trace.created(generation)
        trace.retire(generation)
        assertTrue(trace.start() > generation)
    }

    private fun TextEditingImeSession.frame(current: Int, source: Int, target: Int,
        visible: Boolean = true, empty: Boolean = true, focused: Boolean = true,
        windowFocused: Boolean = true) = shouldEnd(focused, windowFocused, visible,
            current, source, target, endAtHideStart = empty)

    @Test fun inheritedZeroTargetCannotArmTheNewEditor() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(80, 0, 0))
        assertFalse(session.frame(0, 0, 0, visible = false))
    }

    @Test fun matchingEndpointsWithoutMatchingCurrentInsetAreNotSettled() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(120, 300, 300))
        assertFalse(session.frame(90, 300, 0))
        assertFalse(session.frame(0, 0, 0, visible = false))
    }

    @Test fun emptySearchEndsOnceAtTheRealHideStart() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(300, 300, 300))
        assertTrue(session.frame(280, 300, 0))
        assertFalse(session.frame(0, 0, 0, visible = false))
    }

    @Test fun nonemptySearchWaitsForTheKeyboardToHide() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(300, 300, 300, empty = false))
        assertFalse(session.frame(280, 300, 0, empty = false))
        assertTrue(session.frame(0, 0, 0, visible = false, empty = false))
    }

    @Test fun emptySearchIgnoresTransientInvisibilityWhileTheTargetStillShows() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(600, 600, 600))
        // API36 may momentarily lose current visibility during input handoff,
        // even after publishing equal shown current/source/target insets.
        assertFalse(session.frame(0, 600, 600, visible = false))
        assertFalse(session.frame(0, 600, 600, visible = false))
        // Do not discard the armed session: a real hide still ends it without
        // needing a second settled shown frame after the visibility gap.
        assertTrue(session.frame(580, 600, 0))
        assertFalse(session.frame(0, 0, 0, visible = false))
    }

    @Test fun nonemptySearchKeepsEditingAcrossAShownTargetVisibilityGap() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(600, 600, 600, empty = false))
        assertFalse(session.frame(0, 600, 600, visible = false, empty = false))
        assertFalse(session.frame(0, 600, 400, visible = false, empty = false))
        assertFalse(session.frame(580, 600, 0, empty = false))
        assertTrue(session.frame(0, 600, 0, visible = false, empty = false))
        assertFalse(session.frame(0, 0, 0, visible = false, empty = false))
    }

    @Test fun floatingKeyboardEndsOnItsVisibilityEdgeRatherThanItsAlwaysZeroTarget() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(0, 0, 0, visible = false))
        assertFalse(session.frame(0, 0, 0))
        assertFalse(session.frame(0, 0, 0))
        assertTrue(session.frame(0, 0, 0, visible = false))
    }

    @Test fun alreadyVisibleFloatingKeyboardStillEndsEditingOnBack() {
        val session = TextEditingImeSession()
        assertFalse(session.frame(0, 0, 0, focused = false))
        assertFalse(session.frame(0, 0, 0))
        assertFalse(session.frame(0, 0, 0))
        assertTrue(session.frame(0, 0, 0, visible = false))
    }

    @Test fun coveredOrUnfocusedEditorsDoNotInheritThePriorSession() {
        for (loseWindow in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.frame(300, 300, 300))
            assertFalse(session.frame(300, 300, 300, focused = loseWindow, windowFocused = !loseWindow))
            assertFalse(session.frame(120, 300, 0))
            assertFalse(session.frame(0, 0, 0, visible = false))
        }
    }

    @Test fun keyboardThatVanishesUnmovedAfterAReturnKeepsEditing() {
        for (empty in listOf(false, true)) for (goneWhileCovered in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.frame(300, 300, 300, empty = empty))
            assertFalse(session.frame(300, 300, 300, empty = empty, windowFocused = false))
            if (goneWhileCovered) assertFalse(session.frame(0, 0, 0, visible = false, empty = empty, windowFocused = false))
            assertFalse(session.frame(300, 300, 300, empty = empty))
            assertFalse(session.frame(0, 0, 0, visible = false, empty = empty))
            // It comes back for this editor: hiding it now is the user's, even in one step.
            assertFalse(session.frame(300, 300, 300, empty = empty))
            assertTrue(session.frame(0, 0, 0, visible = false, empty = empty))
        }
    }

    @Test fun hideThatTravelsAfterAReturnStillEndsEditing() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.frame(300, 300, 300, empty = empty, windowFocused = false))
            assertFalse(session.frame(300, 300, 300, empty = empty))
            assertEquals(empty, session.frame(280, 300, 0, empty = empty))
            assertEquals(!empty, session.frame(0, 0, 0, visible = false, empty = empty))
        }
    }

    // API30+ boundary: unknown/false native visibility cannot confirm exposure.
    // These tests exercise the pure model, not Android root-insets acquisition.
    private fun TextEditingImeSession.zeroFrame(visible: Boolean, nativeVisible: Boolean?,
        empty: Boolean, focused: Boolean = true, windowFocused: Boolean = true) =
        shouldEnd(focused, windowFocused, visible, 0, 0, 0, endAtHideStart = empty,
            zeroHeightConfirmed = nativeVisible == true)

    @Test fun nonoverlappingNativeThenComposeVisibilityNeverArmsZeroHeight() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            // Exact false-exposure ordering: no sample has both streams visible.
            assertFalse(session.zeroFrame(false, true, empty))
            assertFalse(session.zeroFrame(true, false, empty))
            assertFalse(session.zeroFrame(false, false, empty))
            assertFalse(session.zeroFrame(false, null, empty))
        }
    }

    @Test fun confirmedFloatingExposureArmsInEitherObservationOrderAndEndsOnce() {
        for (empty in listOf(false, true)) for (nativeFirst in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.zeroFrame(visible = !nativeFirst, nativeVisible = nativeFirst, empty = empty))
            // Compose-first case: ONLY native evidence changes on this sample.
            // The bridge must reevaluate rather than await a Compose-key change.
            assertFalse(session.zeroFrame(true, true, empty))
            assertFalse(session.zeroFrame(true, true, empty))
            assertTrue(session.zeroFrame(false, false, empty))
            assertFalse(session.zeroFrame(false, false, empty))
        }
    }

    @Test fun falseOrUnknownNativeEvidenceNeverArmsAnUnshownZeroHeightSession() {
        for (empty in listOf(false, true)) for (native in listOf<Boolean?>(false, null)) {
            val session = TextEditingImeSession()
            assertFalse(session.zeroFrame(true, native, empty))
            assertFalse(session.zeroFrame(true, native, empty))
            assertFalse(session.zeroFrame(false, native, empty))
        }
    }

    @Test fun lostNativeConfirmationDoesNotChangeAnAlreadyArmedDismissal() {
        for (empty in listOf(false, true)) for (native in listOf<Boolean?>(false, null)) {
            val session = TextEditingImeSession()
            assertFalse(session.zeroFrame(true, true, empty))
            assertFalse(session.zeroFrame(true, native, empty))
            // Confirmation gates arming only, never an existing falling edge.
            assertTrue(session.zeroFrame(false, native, empty))
            assertFalse(session.zeroFrame(false, native, empty))
        }
    }

    @Test fun focusOrCoverageResetRequiresFreshSameSampleFloatingConfirmation() {
        for (empty in listOf(false, true)) for (loseWindow in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.zeroFrame(true, true, empty))
            assertFalse(session.zeroFrame(true, true, empty,
                focused = loseWindow, windowFocused = !loseWindow))
            // Returning focus with stale/unknown native data must not re-arm.
            assertFalse(session.zeroFrame(true, null, empty))
            assertFalse(session.zeroFrame(false, false, empty))
            // An already-visible floating keyboard works again when confirmed.
            assertFalse(session.zeroFrame(true, true, empty))
            assertTrue(session.zeroFrame(false, false, empty))
            assertFalse(session.zeroFrame(false, false, empty))
        }
    }

    @Test fun unconfirmedZeroHeightDoesNotAlterDockedArmingOrDismissalTiming() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            fun docked(current: Int, source: Int, target: Int, visible: Boolean = true) =
                session.shouldEnd(true, true, visible, current, source, target,
                    endAtHideStart = empty, zeroHeightConfirmed = false)
            assertFalse(docked(300, 300, 300))
            assertFalse(docked(0, 300, 300, visible = false))
            assertEquals(empty, docked(280, 300, 0))
            assertEquals(!empty, docked(0, 0, 0, visible = false))
            assertFalse(docked(0, 0, 0, visible = false))
        }
    }


    @Test fun dev77OriginalFalseZeroVisibilityCannotCloseTheResizedOpening() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            // Original run40809324727, same popup view31319365. Shape reached1
            // and resized98->224px BEFORE these two observations. Native false
            // at1720921 must not certify Compose visible/all-zero exposure.
            assertFalse(session.zeroFrame(false, false, empty, focused = false, windowFocused = false))
            assertFalse(session.zeroFrame(false, false, empty, focused = false))
            assertFalse(session.zeroFrame(false, false, empty))
            assertFalse(session.zeroFrame(true, false, empty)) // uptime1720921
            assertFalse(session.zeroFrame(false, false, empty)) // uptime1721253
            // A later REAL zero-height show remains usable and hides once.
            assertFalse(session.zeroFrame(true, true, empty))
            assertTrue(session.zeroFrame(false, false, empty))
            assertFalse(session.zeroFrame(false, false, empty))
        }
    }

    @Test fun nativeFocusLossInvalidatesFloatingButDoesNotRedefineDockedHidePolicy() {
        for (empty in listOf(false, true)) {
            val docked = TextEditingImeSession()
            assertFalse(docked.shouldEnd(true, true, true, 600, 600, 600, empty, false))
            // Native focus can lead Compose focus. Preserve baseline docked rules.
            docked.invalidateZeroHeightExposure()
            assertEquals(empty, docked.shouldEnd(true, true, true, 580, 600, 0, empty, false))
            assertEquals(!empty, docked.shouldEnd(true, true, false, 0, 0, 0, empty, false))
            assertFalse(docked.shouldEnd(true, true, false, 0, 0, 0, empty, false))

            val floating = TextEditingImeSession()
            assertFalse(floating.zeroFrame(true, true, empty))
            floating.invalidateZeroHeightExposure()
            assertFalse(floating.zeroFrame(true, false, empty))
            assertFalse(floating.zeroFrame(false, false, empty))
            assertFalse(floating.zeroFrame(true, true, empty))
            assertTrue(floating.zeroFrame(false, false, empty))
        }
    }

    @Test fun nativeWakeupCannotDonateAnEarlierTrueToAFreshFalseOrUnknownDecision() {
        for (empty in listOf(false, true)) for (fresh in listOf<Boolean?>(false, null)) {
            val session = TextEditingImeSession()
            val wakeupObservedVisible = true // Only increments revision; never model input.
            assertTrue(wakeupObservedVisible)
            assertFalse(session.zeroFrame(true, fresh, empty))
            assertFalse(session.zeroFrame(false, false, empty))
        }
    }

    @Test fun replacementHostCannotInheritAPreviousFloatingExposure() {
        for (empty in listOf(false, true)) {
            val oldHost = TextEditingImeSession()
            assertFalse(oldHost.zeroFrame(true, true, empty))
            oldHost.invalidateZeroHeightExposure()
            val replacementHost = TextEditingImeSession() // remember(view) boundary.
            assertFalse(replacementHost.zeroFrame(true, null, empty))
            assertFalse(replacementHost.zeroFrame(false, false, empty))
            assertFalse(replacementHost.zeroFrame(true, true, empty))
            assertTrue(replacementHost.zeroFrame(false, false, empty))
            assertFalse(oldHost.zeroFrame(false, false, empty))
        }
    }

    @Test fun genuineIntermediateNativeExposureCanStillArmBetweenRecordedFalseSamples() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.zeroFrame(true, false, empty)) // Recorded1720921.
            // The original trace has no same-host read for the next332ms.
            // Native-only polling MAY see true there: do not pretend the sparse
            // original replay rules out this real floating-compatible overlap.
            assertFalse(session.zeroFrame(true, true, empty))
            assertTrue(session.zeroFrame(false, false, empty)) // Recorded1721253.
            assertFalse(session.zeroFrame(false, false, empty))
        }
    }

    @Test fun sampledScopedRefocusZeroHeightDoesNotArmWithoutNativeConfirmation() {
        val session = TextEditingImeSession()
        // Reproduced scoped-refocus trace: focused hidden, visible/allzero, hidden.
        for (visible in listOf(false, true, false))
            assertFalse(session.shouldEnd(true, true, visible, 0, 0, 0, false,
                zeroHeightConfirmed = false))
    }

    @Test fun intermediateDockedNativeExposureMustNotBecomeFloatingHistory() {
        val session = TextEditingImeSession()
        // The refined native adapter rejects a same-snapshot visible/600 sample.
        for (confirmed in listOf(false, false, false))
            assertFalse(session.shouldEnd(true, true, true, 0, 0, 0, false,
                zeroHeightConfirmed = confirmed))
        assertFalse(session.shouldEnd(true, true, false, 0, 0, 0, false,
            zeroHeightConfirmed = false))
    }

    @Test fun genuineIntermediateFloatingExposureStillEndsEditingExactlyOnce() {
        for (empty in listOf(false, true)) {
            val session = TextEditingImeSession()
            assertFalse(session.shouldEnd(true, true, true, 0, 0, 0, empty,
                zeroHeightConfirmed = false))
            assertFalse(session.shouldEnd(true, true, true, 0, 0, 0, empty,
                zeroHeightConfirmed = true))
            assertTrue(session.shouldEnd(true, true, false, 0, 0, 0, empty,
                zeroHeightConfirmed = false))
            assertFalse(session.shouldEnd(true, true, false, 0, 0, 0, empty,
                zeroHeightConfirmed = false))
        }
    }
}
