package io.github.anastaci1a.localica.ui.renderer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.pressBack
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import kotlin.math.abs
import kotlin.math.withSign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RendererTest {
    @get:Rule val compose = createComposeRule()

    private val events = mutableStateListOf<Event>()

    private val slider = Slider(Id("Slider"), "Slider", 0.5f)

    private var direction by mutableStateOf(LayoutDirection.Ltr)

    private fun show(screen: () -> Screen) = compose.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            Renderer(screen(), PlainSkin) { events += it }
        }
    }

    private fun page(element: Element) =
        Screen(
            Id("page"),
            "Page",
            content = listOf(group(GroupKind.List, listOf(element) + texts(0..99))),
        )

    private fun group(kind: GroupKind, elements: List<Element>) =
        Group(Id("$kind"), kind, elements, "$kind title")

    private fun buttons(names: List<String>) =
        group(GroupKind.Toolbar, names.map { Action(Id(it), it) })

    private fun texts(places: IntRange) = places.map { Text(Id("$it"), "Row $it") }

    private fun rows(places: IntRange) = group(GroupKind.List, texts(places))

    private fun tabs(chosen: String, inside: Screen): Screen {
        val picks = listOf("One", "The second tab").map { Pick(Id(it), it, it == chosen) }
        val bar = group(GroupKind.TabBar, picks)
        return Screen(Id("tabs"), "Tabs", navigation = listOf(bar), inside = inside)
    }

    private fun scrollTo(place: Int) =
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(place)

    private fun touch(words: String, act: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithText(words).performTouchInput(act)
    }

    /** Puts a finger on the control, near its end. */
    private fun TouchInjectionScope.land() =
        down(percentOffset(1f, 0.7f) - Offset(24.dp.toPx(), 0f))

    /** Moves a finger sideways past the touch slop, and then by [x] dp. */
    private fun TouchInjectionScope.pull(x: Int) =
        moveBy(Offset(x.dp.toPx() + viewConfiguration.touchSlop.withSign(x), 0f))

    private fun TouchInjectionScope.move(x: Int, y: Int, finger: Int = 0) =
        moveBy(finger, Offset(x.dp.toPx(), y.dp.toPx()))

    /** What the one event says, after a drag of 18 dp raised a slider from [value]. */
    private fun raised(value: Float): Float {
        val changed = (events.single() as Changed).value
        assertEquals(value + 0.04f, changed, 0.03f)
        return changed
    }

    private fun bounds(words: String) = compose.onNodeWithText(words).getUnclippedBoundsInRoot()

    @Test
    fun aLongListIsAskedOnlyForPlacesNearby() {
        val asked = mutableSetOf<Int>()
        val elements =
            object : AbstractList<Element>() {
                override val size = 50_000

                override fun get(index: Int): Element {
                    asked += index
                    return Text(Id("$index"), "$index")
                }
            }
        show { Screen(Id("long"), "Long", content = listOf(group(GroupKind.List, elements))) }
        val places = listOf(0, elements.size / 2, elements.lastIndex)
        for (place in places) scrollTo(place)
        assertTrue("$asked", asked.containsAll(places))
        val far = asked.filter { place -> places.none { abs(it - place) <= 500 } }
        assertEquals(emptyList<Int>(), far)
    }

    @Test
    fun aRowStaysWhereItIsWhenRowsComeAboveIt() {
        var first by mutableStateOf(0)
        show { Screen(Id("list"), "List", content = listOf(rows(first..99))) }
        scrollTo(60)
        val before = bounds("Row 60")
        first = -5
        assertEquals(before, bounds("Row 60"))
    }

    @Test
    fun aTabKeepsItsPlaceAndEndsAboveTheBar() {
        show {
            val chosen = events.lastOrNull()?.source?.value ?: "One"
            tabs(chosen, Screen(Id("in $chosen"), "In $chosen", content = listOf(rows(0..99))))
        }
        scrollTo(60)
        val before = bounds("Row 60")
        compose.onNodeWithText("The second tab").performClick()
        compose.onAllNodesWithText("In The second tab").assertCountEquals(2)
        compose.onNodeWithText("One").performClick()
        assertEquals(before, bounds("Row 60"))
        scrollTo(101)
        assertTrue(bounds("Row 99").bottom <= bounds("One").top)
    }

    @Test
    fun backScrollsToTheTopBeforeItLeavesTheScreen() {
        var left = 0
        compose.setContent {
            BackHandler { left++ }
            Renderer(Screen(Id("list"), "List", content = listOf(rows(0..99))), PlainSkin) {}
        }
        fun page() = compose.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
        val whole = page()
        val top = bounds("Row 0")
        scrollTo(60)
        assertEquals(whole, page())
        pressBack()
        assertEquals(top, bounds("Row 0"))
        scrollTo(1)
        val near = bounds("Row 0")
        compose.mainClock.autoAdvance = false
        pressBack()
        // The travel starts from where the page is.
        compose.mainClock.advanceTimeByFrame()
        assertEquals(near, bounds("Row 0"))
        compose.mainClock.autoAdvance = true
        assertEquals(top, bounds("Row 0"))
        assertEquals(0, left)
        pressBack()
        assertEquals(1, left)
    }

    @Test
    fun eachThingIsReadWithItsRoleAndReportsATapOnce() {
        val icon = Icon(android.R.drawable.ic_delete)
        val header = Group(Id("bar"), GroupKind.Toolbar, listOf(Action(Id("Reset"), "Reset", icon)))
        val save = Action(Id("Save"), "Save", icon)
        val content =
            listOf(
                group(GroupKind.Toolbar, listOf(save, Action(Id("Off"), "Off", enabled = false))),
                group(
                    GroupKind.List,
                    listOf(Switch(Id("Wi-Fi"), "Wi-Fi", selected = true), slider),
                ),
            )
        show { tabs("One", Screen(Id("page"), "Page", listOf(header), content)) }
        fun tap(words: String, role: Role, state: SemanticsMatcher) {
            val called = hasText(words) or hasContentDescription(words)
            val acts = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
            compose.onNode(called and acts and state).performClick()
        }
        tap("Reset", Role.Button, isEnabled())
        tap("Save", Role.Button, isEnabled())
        tap("Off", Role.Button, isNotEnabled())
        tap("Wi-Fi", Role.Switch, isOn())
        tap("One", Role.Tab, isSelected())
        tap("The second tab", Role.Tab, isNotSelected())
        val range = hasProgressBarRangeInfo(ProgressBarRangeInfo(slider.value, 0f..1f))
        compose.onNode(hasText("Slider") and range).performSemanticsAction(
            SemanticsActions.SetProgress
        ) {
            it(2f)
        }
        val taps = listOf("Reset", "Save", "One", "The second tab").map { Tapped(Id(it)) }
        assertEquals(taps, events.filterIsInstance<Tapped>())
        val others = listOf(Switched(Id("Wi-Fi"), false), Changed(slider.id, 1f))
        assertEquals(others, events - taps)
        for (title in listOf("Page", "Toolbar title", "List title")) {
            compose.onAllNodes(hasText(title) and isHeading()).onFirst().assertExists()
        }
        // Only Reset, an icon alone, is described. An icon beside words is not read.
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription), true)
            .assertCountEquals(1)
    }

    @Test
    fun aButtonThatGoesUnderTheFingerPassesNoTapOn() {
        var names by mutableStateOf(listOf("One", "Two"))
        show { Screen(Id("page"), "Page", content = listOf(buttons(names))) }
        compose.onNodeWithText("One").performTouchInput { down(center) }
        names = listOf("Two")
        compose.onRoot().performTouchInput { up() }
        assertEquals(emptyList<Event>(), events.toList())
    }

    @Test
    fun aSliderKeepsTheFingerItTook() {
        var value by mutableStateOf(slider.value)
        show { page(slider.copy(value = value)) }
        for ((side, x) in LayoutDirection.entries.zip(listOf(18, -18))) {
            direction = side
            val before = bounds("Row 0")
            touch("Slider") {
                land()
                pull(x)
                down(1, percentOffset(0.2f, 0.7f))
                move(0, -90, finger = 1)
                move(0, -90)
                up()
                up(1)
            }
            assertEquals(before, bounds("Row 0"))
            value = raised(value)
            events.clear()
        }
        fun raise() =
            touch("Slider") {
                land()
                pull(-18)
                up()
            }
        compose.mainClock.autoAdvance = false
        value = 1f
        // Caught on its way it has a new value to report. At its end it has none.
        compose.mainClock.advanceTimeBy(32)
        raise()
        compose.mainClock.autoAdvance = true
        raise()
        assertEquals(1, events.size)
    }

    @Test
    fun aSliderIgnoresATapAndBothControlsASteepFinger() {
        var control by mutableStateOf<Element>(slider)
        show { page(control) }
        touch("Slider") {
            land()
            up()
        }
        for (element in listOf(slider, Switch(Id("Switch"), "Switch", false))) {
            control = element
            scrollTo(0)
            val before = bounds("Row 0")
            touch(element.label) {
                land()
                move(if (element == slider) 60 else 5, -90)
                move(200, 0)
            }
            assertTrue(bounds("Row 0").top < before.top)
            touch(element.label) { up() }
        }
        assertEquals(emptyList<Event>(), events.toList())
    }

    @Test
    fun aSliderThatLosesItsFingerReturnsAndReportsNothing() {
        var enabled by mutableStateOf(true)
        show { page(slider.copy(enabled = enabled)) }
        touch("Slider") {
            land()
            pull(70)
            cancel()
            land()
            pull(70)
        }
        enabled = false
        compose.onNode(hasText("Slider") and isNotEnabled()).assertExists()
        touch("Slider") {
            up()
            land()
            pull(70)
            up()
        }
        enabled = true
        assertEquals(emptyList<Event>(), events.toList())
        touch("Slider") {
            land()
            pull(18)
            up()
        }
        raised(slider.value)
    }

    @Test
    fun aSwitchCountsAWobbleAsATapAndADragByItsSide() {
        var on by mutableStateOf(false)
        show { page(Switch(Id("Switch"), "Switch", on)) }
        fun drag(out: Int, back: Int = 0, down: Int = 0) =
            touch("Switch") {
                land()
                pull(out)
                move(-back, down)
                up()
            }
        fun assertReported(vararg sides: Boolean) {
            assertEquals(sides.map { Switched(Id("Switch"), it) }, events.toList())
            events.clear()
        }
        drag(5)
        drag(16)
        assertReported(true, true)
        drag(5, down = 90)
        drag(16, back = 16)
        // Pushed further towards the side it has, and again below when it is on.
        drag(-16)
        assertReported()
        compose.mainClock.autoAdvance = false
        on = true
        // The thumb is still on its way when the finger catches it.
        compose.mainClock.advanceTimeBy(32)
        drag(16, back = 16)
        compose.mainClock.autoAdvance = true
        drag(16)
        assertReported()
        drag(-16)
        assertReported(false)
    }

    @Test
    fun largeWordsAreWholeInANarrowWindow() {
        val names = (1..4).map { "Button $it" }
        val text = Text(Id("text"), "Words that need more than one line")
        val content = listOf(buttons(names), group(GroupKind.List, listOf(text)))
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides large) {
                Box(Modifier.requiredWidth(360.dp)) {
                    Renderer(
                        tabs("One", Screen(Id("page"), "Page", content = content)),
                        PlainSkin,
                    ) {}
                }
            }
        }
        val places = names.map(::bounds)
        assertTrue("$places", places.distinctBy { it.top }.size > 1)
        val read = SemanticsActions.GetTextLayoutResult
        val words = compose.onAllNodes(SemanticsMatcher.keyIsDefined(read), true)
        for (node in words.fetchSemanticsNodes()) {
            val layout = buildList { node.config[read].action?.invoke(this) }.single()
            assertFalse("${layout.layoutInput.text}", layout.didOverflowHeight)
        }
    }
}
