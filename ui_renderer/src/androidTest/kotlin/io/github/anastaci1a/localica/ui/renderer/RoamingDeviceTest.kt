package io.github.anastaci1a.localica.ui.renderer

import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.KEYCODE_ENTER
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction.Cancel
import androidx.compose.foundation.interaction.PressInteraction.Press
import androidx.compose.foundation.interaction.PressInteraction.Release
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso.pressBack
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Slides
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped
import kotlin.math.sign
import kotlin.reflect.KClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a finger does in a dialog or a menu of the glass skin, among whose things it can slide. */
class RoamingDeviceTest : Shown() {
    private val heard = mutableListOf<Interaction>()

    private val roams =
        object : Skin by Hearing(heard) {
            override fun roams(kind: Kind) =
                GlassSkin.roams(kind)?.run {
                    Slides(rest, holds, stays) { goal, _ -> also { lit = goal } }
                }
        }

    private lateinit var lit: () -> Rect?

    private fun menu(owner: Element) {
        show({ roams }) { page(owner) }
        tap(owner.id.value)
        stopClock()
    }

    private fun litAfter(millis: Long): Boolean {
        clock.advanceTimeBy(millis)
        compose.waitForIdle()
        return lit() != null
    }

    private fun ask(content: List<Element>) {
        open =
            Screen(Id("ask"), "Ask", content = listOf(list(content)))
                .opens(Kind.Dialog, action("Yes"))
        show({ roams }) { pageOf(opens = open) }
    }

    private fun hold(words: String) = finger { down(at(words)) }

    private fun slide(words: String) = finger { moveTo(at(words)) }

    private fun move(x: Int, y: Int) = finger { move(x, y) }

    private fun lift() = finger { up() }

    private fun at(words: String) =
        with(compose.density) {
            bounds(words).run { Offset((left + width / 2).toPx(), (top + height / 2).toPx()) }
        }

    private fun told(vararg expected: KClass<out Interaction>) {
        compose.waitForIdle()
        assertEquals(expected.asList(), heard.map { it::class })
        heard.clear()
    }

    /** A touch that a child takes reaches no `clickable` around it, but the box around that. */
    @Test
    fun aFingerChoosesWhatItLiftsFromWhereverItStarted() {
        ask(texts(0..0))
        hold("Row 0")
        told()
        slide("No")
        told(Press::class)
        slide("Yes")
        told(Press::class, Cancel::class)
        lift()
        told(Release::class)
        hold("Yes")
        slide("No")
        lift()
        told(Press::class, Press::class, Cancel::class, Release::class)
        hold("Yes")
        finger { cancel() }
        told(Press::class, Cancel::class)
        heard(Tapped(Id("Yes")), Dismissed(Id("ask")))
    }

    /** A scroll starts from a touch that was taken, and takes up a finger that was kept from it. */
    @Test
    fun aMenuThatScrollsKeepsAFingerThatRestedFor10Dp() {
        menu(choice)
        val top = { bounds("Option 15").top }
        for ((x, y) in listOf(0 to 30, 0 to -1, 0 to 40, 1 to 0)) {
            val rests = top()
            hold("Option 15")
            assertFalse(litAfter(120))
            if (y != 30) {
                assertTrue(litAfter(60))
                move(9 * x, 9 * y.sign)
                assertTrue(litAfter(20))
                assertEquals(rests, top())
            }
            move(x, y)
            assertFalse(litAfter(20))
            move(0, 20 * y.sign)
            nextFrame()
            assertEquals(y == 0, top() == rests)
            lift()
            assertFalse(litAfter(2000))
        }
        heard()
    }

    /** A menu that closes hears no more of a finger, and Compose starts its pointer input anew. */
    @Test
    fun aQuickTapInAMenuLightsWhatItChoosesForAMoment() {
        menu(owner("Row"))
        hold("Copy")
        lift()
        heard(Tapped(Id("Row copy")))
        assertTrue(litAfter(80))
        assertFalse(litAfter(40))
    }

    @Test
    fun aMenuThatFitsLetsAFingerGoAnywhereAndAKeyLightsAnItemToo() {
        menu(owner("Row"))
        hold("More")
        slide("Copy")
        assertFalse(litAfter(120))
        assertTrue(litAfter(60))
        val first = lit()
        slide("More")
        assertTrue(litAfter(20))
        assertNotEquals(first, lit())
        finger { moveTo(Offset.Zero) }
        assertFalse(litAfter(20))
        lift()
        takeKeys()
        compose
            .onNodeWithText("Copy")
            .requestFocus()
            .performKeyPress(KeyEvent(android.view.KeyEvent(ACTION_DOWN, KEYCODE_ENTER)))
        assertTrue(litAfter(20))
        assertEquals(first, lit())
        heard()
    }

    @Test
    fun theTitleOfASubmenuHasNoShareInTheGrayOfItsItems() {
        menu(owner("Row"))
        hold("More")
        lift()
        assertFalse(litAfter(2000))
        hold("Move")
        assertTrue(litAfter(160))
        slide("More")
        assertFalse(litAfter(20))
    }

    @Test
    fun whatLiesInTheContentKeepsItsFinger() {
        ask(listOf(slider, action("Row")))
        touch("Slider") {
            land()
            pull(-18)
        }
        slide("Yes")
        lift()
        told()
        hold("Row")
        slide("Yes")
        lift()
        told(Press::class, Cancel::class)
        assertEquals(listOf(slider.id), events.map { (it as Changed).source }.distinct())
    }

    /** Pointer input that starts anew hears no more of a finger that is down. */
    @Test
    fun whatClosesOrChangesUnderAFingerLetsGoOfItAtOnce() {
        ask(texts(0..0))
        for (after in listOf(Screen(Id("next"), "Next").opens(Kind.Dialog, action("Yes")), null)) {
            hold("Yes")
            told(Press::class)
            pressBack()
            stopClock()
            open = after
            nextFrame(2)
            told(Cancel::class)
            move(-8, 0)
            lift()
            told()
            startClock()
        }
        heard(Dismissed(Id("ask")), Dismissed(Id("next")))
    }
}
