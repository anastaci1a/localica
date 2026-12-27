package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RendererTest {
    @get:Rule val compose = createComposeRule()

    private val events = mutableStateListOf<Event>()

    private fun show(screen: () -> Screen) = compose.setContent {
        Renderer(screen(), PlainSkin) { events += it }
    }

    private fun group(kind: GroupKind, elements: List<Element>) =
        Group(Id("$kind"), kind, elements, "$kind title")

    private fun buttons(names: List<String>) =
        group(GroupKind.Toolbar, names.map { Action(Id(it), it) })

    private fun rows(places: IntRange) =
        group(GroupKind.List, places.map { Text(Id("$it"), "Row $it") })

    private fun tabs(chosen: String, inside: Screen): Screen {
        val picks = listOf("One", "The second tab").map { Pick(Id(it), it, it == chosen) }
        val bar = group(GroupKind.TabBar, picks)
        return Screen(Id("tabs"), "Tabs", navigation = listOf(bar), inside = inside)
    }

    private fun scrollTo(place: Int) =
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(place)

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
        compose.onNodeWithText("In The second tab").assertExists()
        compose.onNodeWithText("One").performClick()
        assertEquals(before, bounds("Row 60"))
        scrollTo(101)
        assertTrue(bounds("Row 99").bottom <= bounds("One").top)
    }

    @Test
    fun eachThingIsReadWithItsRoleAndReportsATapOnce() {
        val icon = Icon(android.R.drawable.ic_delete)
        val header = Group(Id("bar"), GroupKind.Toolbar, listOf(Action(Id("Reset"), "Reset", icon)))
        val save = Action(Id("Save"), "Save", icon)
        val content =
            listOf(
                group(GroupKind.Toolbar, listOf(save, Action(Id("Off"), "Off", enabled = false))),
                group(GroupKind.List, listOf(Switch(Id("Wi-Fi"), "Wi-Fi", selected = true))),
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
        val taps = listOf("Reset", "Save", "One", "The second tab").map { Tapped(Id(it)) }
        assertEquals(taps, events.filterIsInstance<Tapped>())
        assertEquals(listOf(Switched(Id("Wi-Fi"), false)), events - taps)
        for (title in listOf("Page", "Toolbar title", "List title")) {
            compose.onNode(hasText(title) and isHeading()).assertExists()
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
        assertTrue("$places", places.all { it.right <= 360.dp })
        assertTrue("$places", places.distinctBy { it.top }.size > 1)
        val read = SemanticsActions.GetTextLayoutResult
        val words = compose.onAllNodes(SemanticsMatcher.keyIsDefined(read), true)
        for (node in words.fetchSemanticsNodes()) {
            val layout = buildList { node.config[read].action?.invoke(this) }.single()
            assertFalse("${layout.layoutInput.text}", layout.didOverflowHeight)
        }
    }
}
