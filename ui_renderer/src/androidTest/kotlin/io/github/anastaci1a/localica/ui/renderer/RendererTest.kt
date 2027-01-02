package io.github.anastaci1a.localica.ui.renderer

import android.content.res.Configuration
import android.graphics.RenderNode
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.KEYCODE_ENTER
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction.Cancel
import androidx.compose.foundation.interaction.PressInteraction.Press
import androidx.compose.foundation.interaction.PressInteraction.Release
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.core.view.WindowCompat
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Bars
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Shapes
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Slides
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.skin.defaultRecipe
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Section
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Sort
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.reflect.KClass
import kotlinx.coroutines.launch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith

internal fun pageOf(
    vararg content: PageGroup,
    bar: Toolbar? = null,
    floats: List<PageGroup> = emptyList(),
    opens: Presentation? = null,
    notice: Notice? = null,
) = Screen(Id("page"), "Page", listOfNotNull(bar), content.asList(), null, floats, opens, notice)

private fun page(vararg elements: Element) = pageOf(list(elements.asList() + texts(0..99)))

internal fun list(elements: List<Element>) = ElementList(Id("List"), elements, "List title")

internal fun toolbar(actions: List<Action>) = Toolbar(Id("Toolbar"), actions, "Toolbar title")

private fun action(name: String) = Action(Id(name), name)

private fun buttons(names: List<String>) = toolbar(names.map(::action))

private fun texts(places: IntRange) = places.map { Text(Id("$it"), "Row $it") }

private fun rows(places: IntRange) = list(texts(places))

private fun actions(places: IntRange) = places.map { action("Row $it") }

internal val bin = Icon("delete")

private fun sign(name: String) = Action(Id(name), name, bin)

private val choice = Choice(Id("Choice"), "Choice", (0..29).map { "Option $it" }, chosen = 15)

/** An action with a menu and a submenu. */
internal fun owner(name: String): Action {
    val more = Action(Id("$name more"), "More", menu = listOf(Action(Id("$name move"), "Move")))
    return action(name).copy(menu = listOf(Action(Id("$name copy"), "Copy"), more))
}

internal fun tabs(
    chosen: String,
    inside: Screen,
    names: List<String> = listOf("One", "The second tab"),
    floats: List<PageGroup> = emptyList(),
): Screen {
    val picks = names.map { Pick(Id(it), it, it == chosen) }
    val bar = TabBar(Id("TabBar"), picks, inside)
    return Screen(Id("tabs"), "Tabs", navigation = bar, floats = floats)
}

private fun switch(on: Boolean) = Switch(Id("Switch"), "Switch", on)

private val slider = Slider(Id("Slider"), "Slider", 0.5f, Sort.Level)

/** Each is at its end, which lies below the scroll thumb. */
private val sliders =
    page(*Array(60) { slider.copy(id = Id("a$it"), value = 1f, sort = Sort.Value) })

private fun Screen.opens(kind: Kind, confirm: Action? = action("OK")) =
    if (kind == Kind.Sheet) Sheet(this, "No", confirm) else Dialog(this, "No", confirm)

private fun assertNear(expected: Float, found: Dp) = assertEquals(expected, found.value, 1f)

private fun assertNear(expected: Dp, found: Dp) = assertNear(expected.value, found)

private val bothKinds = listOf(Kind.Sheet, Kind.Dialog)

private fun opened(
    kind: Kind = Kind.Sheet,
    rows: Int = 0,
    name: String = "$kind",
    opens: Presentation? = null,
): Presentation {
    val content = listOf(list(texts(100..99 + rows) + owner("Menu") + slider))
    return Screen(Id(name), name, content = content, opens = opens).opens(kind)
}

private fun further(name: String, opens: Presentation? = null): Presentation {
    val rows = list(actions(0..99))
    return Further(Screen(Id(name), name, content = listOf(rows), opens = opens))
}

private fun SemanticsNode.words() = buildList {
    config[SemanticsActions.GetTextLayoutResult].action?.invoke(this)
}
    .single()

/** Keeps what the material of a thing is told. */
private data class Heard(val told: MutableList<Interaction>) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node() {
            override fun onAttach() {
                coroutineScope.launch { interactionSource.interactions.collect(told::add) }
            }
        }
}

/**
 * Keeps in [heard] what each thing of one [kind] is told, and counts how often one is [drawn], but
 * for the items of a menu.
 */
internal open class Hearing(
    val heard: MutableList<Interaction> = mutableListOf(),
    val kind: Kind = Kind.Action,
) : Skin by PlainSkin {
    var drawn = 0

    private val hears =
        object : Material by PlainSkin.materials.content {
            override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
                drawBehind {
                    drawn++
                }

            override fun touch(appearance: Appearance) = Heard(heard)
        }

    override fun recipe(kind: Kind, context: Context) =
        PlainSkin.recipe(kind, context).let {
            if (kind == this.kind && (context.on != Kind.Menu || context.selected))
                it.copy(material = hears)
            else it
        }
}

/** Puts a finger on the control, near its end. */
private fun TouchInjectionScope.land() = down(percentOffset(1f, 0.7f) - Offset(24.dp.toPx(), 0f))

/** Moves a finger sideways past the touch slop, and then by [x] dp. */
private fun TouchInjectionScope.pull(x: Int) =
    moveBy(Offset(x.dp.toPx() + viewConfiguration.touchSlop * x.sign, 0f))

private fun TouchInjectionScope.move(x: Int, y: Int, finger: Int = 0) =
    moveBy(finger, Offset(x.dp.toPx(), y.dp.toPx()))

internal class Tagged(val own: Material, val tag: Modifier) : Material by own {
    constructor(own: Material, tag: String) : this(own, Modifier.testTag(tag))

    override fun Modifier.appear(
        shape: Shape,
        fill: Shade?,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ) = with(own) { this@appear.appear(shape, fill, appearance, motion, way) }.then(tag)

    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
        with(own) { this@rest.rest(shape, fill, appearance) }.then(tag)
}

/**
 * The skin [own], but what it shows of these [kinds] is tagged, and not [drawn], or grows [alone].
 * It may ask for [solid] surfaces. What it is shown with is [told].
 */
private class Watched(
    val drawn: Boolean = true,
    override val solid: Boolean = false,
    val alone: Boolean = false,
    val own: Skin = GlassSkin,
    val kinds: List<Kind> = listOf(Kind.Menu),
    val told: (Way) -> Unit = {},
) : Skin by own {
    private inner class Other(val own: Material) : Material by own {
        override fun Modifier.appear(
            shape: Shape,
            fill: Shade?,
            appearance: Appearance,
            motion: Motion,
            way: Way,
        ): Modifier {
            val shown = if (drawn) this else drawWithContent {}
            if (alone) way.source?.above = 1f
            told(way)
            val goes = if (alone) Way(way.other, way.goal, onRest = way.onRest) else way
            return with(own) {
                shown.testTag("watched").appear(shape, fill, appearance, motion, goes)
            }
        }
    }

    override fun recipe(kind: Kind, context: Context) =
        own.recipe(kind, context).run {
            if (kind in kinds) copy(material = material?.let(::Other)) else this
        }
}

/**
 * Tags a tile, a thumb that is dragged, the track of a switch that is on, a bar, a mark, a notice.
 */
internal object Marked : Skin by PlainSkin {
    private val tagged =
        setOf(Kind.Bar, Kind.SliderThumb, Kind.ScrollThumb, Kind.SubmenuMark, Kind.ChoiceMark)

    override val spacing =
        PlainSkin.spacing.run {
            copy(menu = menu.copy(ends = 10.dp), further = icon, grown = { 0.5f })
        }

    private class Mark(private val name: String) : Material by PlainSkin.materials.content {
        override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
            with(PlainSkin.materials.content) {
                testTag(name).rest(RectangleShape, fill, appearance)
            }
    }

    override fun recipe(kind: Kind, context: Context) =
        PlainSkin.recipe(kind, context).let {
            val marked =
                context.tile || kind in tagged || kind == Kind.SwitchTrack && context.selected
            when {
                marked -> it.copy(material = Mark("$kind"))
                kind == Kind.Notice ->
                    it.copy(material = Tagged(PlainSkin.materials.content, "$kind"))
                else -> it
            }
        }
}

internal fun Skin.changed(change: Recipe.(Kind, Context) -> Recipe): Skin =
    object : Skin by this {
        override fun recipe(kind: Kind, context: Context) =
            this@changed.recipe(kind, context).change(kind, context)
    }

/** The JVM leaves out a test of this category. Each kind says why. */
interface Phone

/** Only a frame of the window has a page measured, and Robolectric draws none. */
interface Measures : Phone

/** Only a GPU draws the corners of a round rectangle apart from its middle. */
interface Corners : Phone

/** Compose builds no line ahead of the page in Robolectric. */
interface LinesAhead : Phone

/** The glass skin, with the thumbs of its scroll bar and of a switch and its check mark tagged. */
private val Glassy = GlassSkin.changed { kind, context ->
    when (kind) {
        Kind.ScrollThumb,
        Kind.ChoiceMark -> copy(material = Marked.recipe(kind, context).material)
        Kind.SwitchThumb -> copy(material = Tagged(material!!, "$kind"))
        else -> this
    }
}

/** The glass skin, with edges that do not blur. */
private object Sharp : Skin by GlassSkin {
    override fun bars(appearance: Appearance, last: Bars?) =
        GlassSkin.bars(appearance.copy(solid = true), last)
}

/** A renderer on the screen, what it reported, and the ways to look at it and touch it. */
@RunWith(AndroidJUnit4::class)
abstract class Shown {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    protected val clock
        get() = compose.mainClock

    protected val events = mutableStateListOf<Event>()

    protected fun heard(vararg expected: Event) {
        assertEquals(expected.asList(), events.toList())
        events.clear()
    }

    protected open val pictures = Pictures(1) { _, _ -> null }

    protected var direction by mutableStateOf(LayoutDirection.Ltr)

    /** Also the day is set here, or what a test sees would depend on the phone. */
    protected var night by mutableStateOf(false)

    /** How many times as large the phone's letters are. */
    protected var large by mutableFloatStateOf(1f)

    private lateinit var input: InputModeManager

    /** Only with keys Compose gives a button the focus. */
    protected fun takeKeys() = compose.runOnUiThread { input.requestInputMode(InputMode.Keyboard) }

    protected var skin by mutableStateOf<Skin>(PlainSkin)

    protected var open by mutableStateOf<Presentation?>(null)

    protected fun show(own: () -> Skin = { skin }, screen: () -> Screen) = compose.setContent {
        input = LocalInputModeManager.current
        val phone = Configuration(LocalConfiguration.current)
        phone.uiMode =
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        CompositionLocalProvider(
            LocalConfiguration provides phone,
            LocalLayoutDirection provides direction,
            LocalDensity provides Density(LocalDensity.current.density, large),
            // Android's stretch is only drawn, and never idle under a finger.
            LocalOverscrollFactory provides null,
        ) {
            Renderer(screen(), own(), pictures, "Back") { events += it }
        }
    }

    /** The page, or what lies over it. The other list is that of a notice. */
    protected val front = compose.onAllNodes(hasScrollToIndexAction()).onFirst()

    /** What opened and is read. */
    protected val pane =
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))

    protected fun scrollTo(place: Int) = front.performScrollToIndex(place)

    /** How far the page is scrolled. */
    protected fun scrolled() =
        front.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Lets the page travel by [way] pixels. */
    protected fun scrollBy(way: Float, list: Int = 0) =
        compose.onAllNodes(hasScrollToIndexAction())[list].performSemanticsAction(
            SemanticsActions.ScrollBy
        ) {
            it(0f, way)
        }

    /** The thumb of the scroll bar, where the skin is [Marked] or [Glassy]. */
    protected val bar = compose.onNodeWithTag("${Kind.ScrollThumb}", true)

    protected fun touchBar(act: TouchInjectionScope.() -> Unit) = bar.performTouchInput(act)

    protected fun pullBar(y: Int) = touchBar {
        down(center)
        advanceEventTime(200)
        move(0, y)
    }

    protected fun barBox() = bar.getUnclippedBoundsInRoot()

    /** The middle of the thumb. Its length follows the lines in view and moves it a little. */
    protected fun barAt() = barBox().run { top + bottom }.value / 2

    /**
     * Waits for a page that comes after its thumb until it shows [text]. A line that is built ahead
     * is found too, but it has no place yet.
     */
    protected fun waitFor(text: String) =
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }
        }

    protected fun has(text: String) = compose.onNodeWithText(text).assertExists()

    protected fun lacks(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    protected fun finger(act: TouchInjectionScope.() -> Unit) =
        compose.onRoot().performTouchInput(act)

    protected fun touch(words: String, act: TouchInjectionScope.() -> Unit = { click() }) {
        named(words).performTouchInput(act)
    }

    /** Taps this, and waits for what comes of it unless the clock stands. */
    protected fun tap(words: String) {
        touch(words)
        compose.waitForIdle()
    }

    /** The way in dp from which on a finger moves something. */
    protected val slop
        get() =
            compose.density.run {
                ViewConfiguration.get(compose.activity).scaledTouchSlop.toDp().value
            }

    /** Draws so many [times]. Before that, what a finger just changed has to reach Compose. */
    protected fun nextFrame(times: Int = 1) =
        repeat(times) {
            compose.waitForIdle()
            clock.advanceTimeByFrame()
        }

    protected fun stopClock() {
        clock.autoAdvance = false
    }

    protected fun startClock() {
        clock.autoAdvance = true
    }

    /** Stops the clock, and draws so many. */
    protected fun frames(count: Int) {
        stopClock()
        nextFrame(count)
    }

    protected fun bounds(words: String) = compose.onNodeWithText(words).getUnclippedBoundsInRoot()

    /** What shows these words, or a sign with this name, [alone] or as a part of its button. */
    protected fun named(words: String, alone: Boolean = false) =
        compose.onNode(hasText(words) or hasContentDescription(words), alone)

    protected fun box() = pane.getUnclippedBoundsInRoot()

    /** Where this is seen in the window, in pixels. */
    protected fun SemanticsNodeInteraction.seen() = fetchSemanticsNode().boundsInRoot

    protected fun window() = compose.onRoot().getUnclippedBoundsInRoot()

    protected fun picture() = compose.onRoot().captureToImage().toPixelMap()

    /** The rows of pixels between two heights. */
    protected fun rows(from: Dp, to: Dp) =
        with(compose.density) { from.roundToPx() until to.roundToPx() }

    /** That two pictures have the same words between two heights. */
    protected fun List<PixelMap>.assertSame(from: Dp, to: Dp) {
        val (one, other) =
            map { picture ->
                rows(from, to).map { y -> List(picture.width / 4) { picture[it, y] } }
            }
        assertEquals(one, other)
    }

    /** How much the second of two pictures leaves of the steps between the pixels in a row. */
    protected fun List<PixelMap>.left(from: Dp, to: Dp): Double {
        fun PixelMap.steps() =
            rows(from, to).sumOf { y ->
                (1 until width / 4).sumOf {
                    abs(get(it, y).green - get(it - 1, y).green).toDouble()
                }
            }
        return last().steps() / first().steps()
    }
}

class BarsTest : Shown() {
    @Test
    fun aTabKeepsItsPlaceAndEndsAboveWhatFloatsOnEachAsWideAsTheBar() {
        val names = listOf("One", "The second tab", "Three", "Four")
        show {
            val chosen = events.lastOrNull()?.source?.value ?: "One"
            val floats = listOf(list(listOf(action("A row that floats"))))
            val loose = if (chosen == "One") listOf(buttons(listOf("Loose"))) else emptyList()
            val page = listOf(rows(0..99))
            val inside = Screen(Id("in $chosen"), "In $chosen", content = page, floats = loose)
            tabs(chosen, inside, names, floats)
        }
        fun player() =
            named("A row that floats").run {
                fetchSemanticsNode().id to getUnclippedBoundsInRoot()
            }
        scrollTo(60)
        val before = bounds("Row 60") to player()
        touch("The second tab")
        compose.onAllNodesWithText("In The second tab").assertCountEquals(1)
        assertEquals(before.second, player())
        scrollTo(101)
        assertTrue(bounds("Row 99").bottom <= bounds("A row that floats").top)
        touch("One")
        assertEquals(before, bounds("Row 60") to player())
        for (own in listOf(PlainSkin, GlassSkin)) {
            skin =
                object : Skin by own {
                    override val spacing = own.spacing.copy(page = { it / 10 })
                }
            scrollTo(101)
            val (row, floats) = listOf("Row 99", "A row that floats").map(::bounds)
            val (first, last) = listOf("One", "Four").map(::bounds)
            val inset = own.spacing.tabs.inset
            val window = window()
            assertNear(window.width / 10, row.left)
            val loose = bounds("Loose")
            assertTrue(row.bottom <= loose.top && loose.bottom <= floats.top)
            assertTrue(floats.bottom <= first.top)
            assertNear(first.left - inset, floats.left)
            assertNear(last.right + inset, floats.right)
        }
    }

    @Test
    fun aBarThatStartsToFloatLeavesThePageInItsPlaceAndAllOfItInReach() {
        skin =
            object : Skin by PlainSkin {
                override val text = GlassSkin.text

                override fun recipe(kind: Kind, context: Context) = super.recipe(kind, context)
            }
        var count by mutableStateOf(3)
        var floats by mutableStateOf(emptyList<PageGroup>())
        compose.setContent {
            val own = listOf(ElementList(Id("Own"), listOf(action("Only on this tab"))))
            val inside = pageOf(rows(0..99), floats = own)
            Box(Modifier.requiredWidth(402.dp)) {
                val shown = tabs("Tab 0", inside, List(count) { "Tab $it" }, floats)
                Renderer(shown, skin, pictures, "Back") {}
            }
        }
        scrollTo(60)
        val before = bounds("Row 60")
        skin = GlassSkin
        assertEquals(before.top, bounds("Row 60").top)
        scrollTo(101)
        assertTrue(bounds("Row 99").bottom <= bounds("Tab 0").top - 4.dp)
        val middle = window().width.value / 2
        fun assertLie(tabs: Int, above: PageGroup, width: Float, step: Float) {
            count = tabs
            floats = listOf(above)
            for (at in 0 until tabs) {
                val tab = bounds("Tab $at")
                assertNear(width, tab.width)
                val place = middle + (at - (tabs - 1) / 2f) * step
                assertNear(place, (tab.left + tab.right) / 2)
            }
        }
        // The reading of iOS 26 for this width.
        val player = list(listOf(action("Player")))
        assertLie(3, buttons(listOf("Loose")), width = 94f, step = 86f)
        assertLie(1, player, width = 352f, step = 0f)
        assertLie(2, player, width = 176f, step = 176f)
        assertLie(3, player, width = 124f, step = 114f)
        assertLie(5, player, width = 77f, step = 68.75f)
        count = 9
        assertEquals(1, named("Tab 8").fetchSemanticsNode().words().lineCount)
    }

    @Test
    fun aGroupGoesToTheNextLineAsAWhole() {
        val names = listOf("First", "Second", "Third")
        val group = Toolbar(Id("group"), names.map(::action))
        val shown = pageOf(floats = listOf(buttons(listOf("Alone")), group))
        compose.setContent {
            Box(Modifier.requiredWidth(360.dp)) {
                Renderer(shown, GlassSkin, pictures, "Back") {}
            }
        }
        val top = names.map { bounds(it).top }.distinct().single()
        assertTrue(bounds("Alone").bottom <= top)
    }

    @Test
    fun aFingerChoosesTheTabWhereTheMarkGoesAndACancelledOneChoosesNone() {
        show({ GlassSkin }) { tabs("One", page()) }
        val apart = (bounds("The second tab").left - bounds("One").left).value.roundToInt()
        fun assertChosen(
            tab: String?,
            from: String,
            x: Int,
            y: Int = 0,
            at: Float = 0.5f,
            end: TouchInjectionScope.() -> Unit = { up() },
        ) {
            touch(from) {
                down(percentOffset(at, 0.5f))
                move(x, y)
                end()
            }
            heard(*listOfNotNull(tab).map { Tapped(Id(it)) }.toTypedArray())
        }
        assertChosen("The second tab", from = "One", apart, y = -200)
        assertChosen("The second tab", from = "One", apart) {
            move(apart, 0)
            up()
        }
        assertChosen(null, from = "One", apart) { cancel() }
        // The chosen one again, by a tap alone.
        assertChosen("One", from = "One", 3)
        assertChosen(null, from = "One", 5)
        assertChosen(null, from = "The second tab", -apart)
        // From just inside its edge.
        assertChosen(null, from = "One", 6, at = 0.99f)
        assertChosen("The second tab", from = "One", apart * 2 / 3, at = 0.99f)
    }

    @Test
    fun theMarkKeepsItsPlaceUnderTheFingerFromTabToTab() {
        var mark: () -> Rect? = { null }
        skin =
            object : Skin by GlassSkin {
                override fun Modifier.mark(
                    goal: () -> Rect?,
                    held: () -> Boolean,
                    appearance: Appearance,
                ) = also { mark = goal }
            }
        show { tabs("Tab 0", page(), List(3) { "Tab $it" }) }
        val apart = with(compose.density) { (bounds("Tab 2").left - bounds("Tab 0").left).toPx() }
        fun assertFollows(from: String, place: Float, way: Float) {
            touch(from) { down(percentOffset(place, 0.5f)) }
            val taken = mark()!!.left
            for (step in 1..20) {
                touch(from) { moveBy(Offset(way / 20, 0f)) }
                assertEquals(taken + way * step / 20, mark()!!.left, 1f)
            }
            touch(from) { up() }
        }
        assertFollows(from = "Tab 2", place = 0.9f, -apart)
        assertFollows(from = "Tab 0", place = 0.1f, apart)
    }

    @Test
    fun theOneTitleAndItsSurfaceMoveWithThePageAndDockInTheBar() {
        // A long title beside no button, then a short one beside a few lines of them, right to
        // left.
        val right = { direction == LayoutDirection.Rtl }
        show({ Marked }) {
            val header =
                buttons(if (right()) List(3) { "A wide button, number $it" } else emptyList())
            val title = if (right()) "A title" else "A title that is wider than the window"
            Screen(Id("page"), title, listOf(header), listOf(rows(0..99)))
        }
        val title = compose.onNode(hasText("A title", true) and isHeading())
        val heading = named("List title")
        val surface = compose.onAllNodesWithTag("${Kind.Bar}", true).onFirst()
        fun boxes() = listOf(heading, title, surface).map { it.seen() }
        val space = with(compose.density) { PlainSkin.spacing.edge.toPx() }
        for (side in LayoutDirection.entries) {
            direction = side
            scrollTo(0)
            val (first, large, behind) = boxes()
            assertEquals(large.bottom + space, behind.bottom, 1f)
            val node = title.fetchSemanticsNode()
            val words = node.words()
            assertEquals(1, words.lineCount)
            assertTrue(large.right < first.right + 1)
            // The words fill their box, or they would not stand at its start.
            if (right()) assertEquals(node.size.width.toFloat(), words.getLineRight(0), 1f)
            stopClock()
            scrollBy(large.top)
            val steps =
                List(60) {
                    nextFrame()
                    boxes()
                }
            startClock()
            // Laid out once.
            assertSame(words.multiParagraph, title.fetchSemanticsNode().words().multiParagraph)
            val (_, docked, bar) = steps.last()
            assertTrue(bar.bottom < behind.bottom)
            assertTrue(docked.height < large.height)
            for ((page, title, surface) in steps) {
                assertEquals(bar, surface.copy(bottom = bar.bottom))
                assertTrue(surface.bottom > maxOf(title.bottom + space, bar.bottom) - 1)
                assertEquals(maxOf(large.top + page.top - first.top, docked.top), title.top, 1f)
                if (right()) assertEquals(page.right, title.right, 1f)
                else assertEquals(page.left, title.left, 1f)
            }
        }
    }

    /** Android draws every weight that a font has, and Compose lays it out in each. */
    @Test
    fun aTextThatChangesOnlyGetsBolderAndWiderAndKeepsItsLines() {
        val look = GlassSkin.text.run { { far: Float -> GlassSkin.between(body, title, far) } }
        var far by mutableStateOf(0f)
        compose.setContent {
            // Alone, the first look would have a word more on its first line.
            Box(Modifier.requiredWidth(208.dp)) {
                Changing(
                    "Words that need more than one line",
                    look,
                    { far },
                    { Color.Black },
                    Modifier,
                )
            }
        }
        val steps =
            List(21) {
                far = it / 20f
                compose.onNodeWithText("Words", true).fetchSemanticsNode().words()
            }
        assertEquals(1, steps.distinctBy { it.getLineEnd(0) }.size)
        val weights = steps.map { it.layoutInput.style.fontWeight!!.weight }
        val ends = steps.map { it.getLineRight(1) }
        assertEquals(weights.distinct().sorted(), weights)
        assertEquals(ends.distinct().sorted(), ends)
    }

    @Test
    fun thePagePassesUnderTheBarsWhichKeepTheirTouchesAndHideNoFocusedRow() {
        show { tabs("One", pageOf(list(actions(0..99)))) }
        takeKeys()
        scrollTo(50)
        val top = bounds("Row 48").top
        assertTrue(bounds("Row 47").top < bounds("Page").bottom)
        tap("Page")
        // Between two tabs.
        touch("The second tab") { click(centerLeft - Offset(4.dp.toPx(), 0f)) }
        heard()
        named("Row 47").requestFocus()
        assertEquals(top, bounds("Row 47").top)
        val low = (48..99).first { bounds("Row $it").bottom > bounds("One").top }
        named("Row $low").requestFocus()
        assertNear(bounds("One").top, bounds("Row $low").bottom)
    }

    @Test
    fun theScrollThumbRunsBetweenTheBarsAndEndsWithThePage() {
        val rows = list(actions(0..29))
        show({ Marked }) { tabs("One", pageOf(rows)) }
        scrollTo(2)
        val top = bounds("Row 0").top
        fun thumbAfter(way: Float): DpRect {
            scrollBy(way)
            return barBox()
        }
        val start = thumbAfter(-10000f)
        val end = thumbAfter(10000f)
        assertNear(start.top - top, bounds("One").top - end.bottom)
        assertTrue(thumbAfter(-20f).bottom < end.bottom)
    }

    private val all = mutableListOf<Bars>()

    /** Glass that keeps the bars of each page in [all], over [rows] with this fill. */
    private fun over(rows: Shade?) =
        object :
            Skin by GlassSkin.changed({ kind, _ ->
                if (kind == Kind.Text) copy(fill = rows ?: fill) else this
            }) {
            override fun bars(appearance: Appearance, last: Bars?) =
                GlassSkin.bars(appearance, last).also { all += it }
        }

    private val black = Shade(Color.Black, Color.Black)

    /** Needs Android 13, and a phone that does not ask for solid surfaces. */
    @Test
    @Category(Measures::class)
    fun theWordsOfTheStatusBarTurnWithTheTitleAndBackAtTheTopAndOnAnotherPage() {
        skin = over(black)
        var name by mutableStateOf("page")
        show { Screen(Id(name), "Page", content = listOf(rows(0..99))) }
        val window = compose.activity.window
        val system = WindowCompat.getInsetsController(window, window.decorView)
        for (place in listOf(0, 50, 0, 50, null)) {
            if (place == null) name = "another page" else scrollTo(place)
            compose.waitUntil(10_000) { system.isAppearanceLightStatusBars == (place != 50) }
        }
    }

    /** Compose stops what a page moves once it is covered. Needs what the test above needs. */
    @Test
    @Category(Measures::class)
    fun aPageComesBackWithTheLookItWasTurningTo() {
        skin = over(black)
        var covered by mutableStateOf(false)
        show {
            val opens = if (covered) further("Next") else null
            Screen(Id("first"), "First", opens = Further(pageOf(rows(0..99), opens = opens)))
        }
        stopClock()
        scrollTo(50)
        val title = all.last().title
        compose.waitUntil(10_000) {
            nextFrame()
            title.dark in 0.1f..0.9f
        }
        covered = true
        clock.advanceTimeBy(1_000)
        covered = false
        repeat(60) {
            nextFrame()
            assertEquals(1f, title.dark)
        }
    }

    /**
     * Compose empties a layer of a drawing cache when what that read changes. Needs what the test
     * above needs.
     */
    @Test
    @Category(Measures::class)
    fun aBrightPageKeepsItsVeilWhilePagesPassAndAreDescribedAnew() {
        skin = over(rows = null)
        var count by mutableStateOf(0)
        show {
            val opens = if (count / 40 % 2 == 0) null else further("Next")
            tabs(
                "One",
                Screen(Id("page"), "Page $count", content = listOf(rows(0..99)), opens = opens),
            )
        }
        scrollTo(50)
        stopClock()
        repeat(400) {
            count++
            nextFrame()
            assertEquals("$count", 0f, all.maxOf { it.title.dark })
        }
    }

    /** Needs what the test above needs. */
    @Test
    fun thePageIsSofterTheNearerItIsToItsBarsAndSharpBetweenThem() {
        skin = Sharp
        // Few words, so that the page is bright enough for the veil in both.
        val words = list(listOf(Text(Id("words"), "Words on\n".repeat(500))))
        show { tabs("One", pageOf(words)) }
        scrollBy(2000f)
        // At an even pixel and at an odd one.
        val places =
            List(2) {
                scrollBy(1f)
                listOf(Sharp, GlassSkin).map {
                    skin = it
                    picture()
                }
            }
        val pictures = places.first()
        // The lines of the two edges, by the title and the tab in their bars.
        val top = bounds("Page").run { top + bottom } / 2 + 17.dp
        val low = bounds("One").top - 4.dp
        val near = pictures.left(top - 24.dp, top)
        val far = listOf(pictures.left(top, top + 16.dp), pictures.left(low - 16.dp, low))
        assertTrue("$near $far", far.all { near < it && it < 1 })
        pictures.assertSame(top + 17.dp, low - 17.dp)
        // Where the blur ends it has hardly a radius. A pixel there is that of the page, or of its
        // copy of half the size, which is scaled up evenly.
        val ends = rows(top + 6.dp, top + 18.dp) + rows(low - 18.dp, low - 6.dp)
        for ((page, soft) in places) {
            fun block(x: Int, y: Int) =
                List(4) { page[2 * x + it % 2, 2 * y + it / 2].green }.average()
            fun copy(x: Int, y: Int) =
                0.75 * block(x / 2, y) + 0.25 * block(x / 2 + x % 2 * 2 - 1, y)
            for (y in ends) for (x in 2 until page.width / 4) {
                val own = page[x, y].green.toDouble()
                val all = listOf(own, copy(x, y / 2), copy(x, y / 2 + y % 2 * 2 - 1))
                val found = soft[x, y].green.toDouble()
                assertEquals("$x $y", found.coerceIn(all.min(), all.max()), found, 0.02)
            }
        }
    }

    @Test
    fun theScrollThumbCatchesAPageThatMovesAndLeavesItTheRestOfTheEdge() {
        val rows = list(actions(0..99))
        show({ Marked }) { pageOf(rows) }
        stopClock()
        front.performTouchInput { swipeUp(startY = centerY) }
        nextFrame(4)
        val caught = barAt()
        touchBar {
            down(center)
            move(0, 5)
        }
        nextFrame()
        assertEquals(caught + 5, barAt(), 1f)
        touchBar {
            up()
            down(center - Offset(44.dp.toPx(), 0f))
            move(0, 60)
        }
        nextFrame()
        assertTrue(barAt() < caught + 5)
        touchBar { up() }
    }

    @Test
    fun theScrollThumbLiesInFrontOfTheHeadersSurfaceOnItsWay() {
        show({ Marked }) { page() }
        fun colorsAfter(way: Dp): Set<Int> {
            scrollBy(with(compose.density) { way.toPx() })
            return bar.captureToImage().toPixelMap().buffer.toSet()
        }
        // Half of the room of the title, then more than all of it.
        val halfway = colorsAfter(30.dp)
        assertEquals(colorsAfter(100.dp), halfway)
    }

    @Test
    @Category(Corners::class)
    fun theMarkHasNoSeam() {
        // Only rounding makes a seam, so it takes many, scaled as a held bar is. Their middles lie
        // in the middle of a pixel, and half a step of the GPU, 1/256 of a pixel, beside it.
        val swell = 1.03f
        val middles =
            List(1104) {
                val beside = 22.5f + (it % 3 - 1) / 512f
                Offset(it % 24 * 44 + beside, it / 24 * 44 + beside)
            }
        compose.setContent {
            val behind = rememberGraphicsLayer()
            val swells =
                Modifier.graphicsLayer(swell, swell, transformOrigin = TransformOrigin(0f, 0f))
            Box(Modifier.fillMaxSize().background(Color.Gray).then(swells)) {
                middles.forEachIndexed { index, middle ->
                    val size = Size(28f + index % 11, 28f + index % 13)
                    val goal = Rect((middle - size.center) / swell, size / swell)
                    val tone = if (index % 2 == 0) Tone.Light else Tone.Dark
                    val look = Appearance(tone, solid = false, behind)
                    Box(with(GlassSkin) { Modifier.mark({ goal }, { false }, look) })
                }
            }
        }
        val pixels = picture()
        val seams = middles.filter {
            val x = it.x.toInt()
            val y = it.y.toInt()
            (-12..12)
                .flatMap { way -> listOf(pixels[x + way, y], pixels[x, y + way]) }
                .distinct()
                .size > 1
        }
        assertEquals(emptyList<Offset>(), seams)
    }

    @Test
    fun theShadowOfGlassHasNoBands() {
        compose.setContent {
            val behind = rememberGraphicsLayer()
            val look = Appearance(Tone.Light, solid = false, behind)
            val page =
                Modifier.fillMaxSize().drawBehind {
                    behind.record { drawRect(Color.White) }
                    drawLayer(behind)
                }
            Box(page, Alignment.Center) {
                val glass =
                    with(GlassSkin.materials.floating) { Modifier.rest(CircleShape, null, look) }
                Box(glass.size(200.dp, 56.dp))
            }
        }
        val pixels = picture()
        val below = pixels.height / 2 + with(compose.density) { 30.dp.roundToPx() }
        val rows =
            (below until pixels.height).map { y ->
                List(40) { pixels[pixels.width / 2 + it, y] }.distinct()
            }
        // A band is many rows of one and the same color, other than the page's.
        val bands =
            rows.windowed(6).filter { it.distinct().size == 1 && it[0].size == 1 }.map { it[0][0] }
        assertEquals(emptySet<Color>(), bands.toSet() - Color.White)
    }

    /** Compose moves a layer, and draws all around it, without drawing anew what it holds. */
    @Test
    fun whatIsRecordedGoesAsFarAsWhatHoldsIt() {
        var way by mutableStateOf(0f)
        compose.setContent {
            val kept = rememberGraphicsLayer()
            val around = Modifier.drawWithContent {
                kept.record {}
                drawContent()
                // If it is recorded again, this shows it on the left.
                kept.translationX = -2 * way
                drawLayer(kept)
            }
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = way }.then(around)) {
                Box(Modifier.recorded(kept).size(20.dp).background(Color.Red))
            }
        }
        for (goal in listOf(0, 30)) {
            way = goal.toFloat()
            val pixels = picture()
            assertEquals(goal, (0 until pixels.width).first { pixels[it, 0] == Color.Red })
        }
    }

    private fun holdSwitch() {
        stopClock()
        touch("Switch") { down(centerRight - Offset(40.dp.toPx(), 0f)) }
    }

    /** The colors that the shadow of iOS gives the page 4 and 10 below a lens. */
    @Test
    fun theShadowOfAHeldSwitchHasItsHueAndFollowsIt() {
        show({ GlassSkin }) { page(switch(false)) }
        val row = named("Switch").seen()
        fun below(): List<Color> {
            nextFrame()
            clock.advanceTimeBy(1000)
            val pixels = picture()
            return listOf(4f, 10f).map { far ->
                val y = row.center.y + (38.33f / 2 + far) * compose.density.density
                val end = (row.right * 3 / 4).toInt() until row.right.toInt()
                val colors = end.map { pixels[it, y.toInt()] }
                colors.maxBy { abs(it.green - colors.last().green) }
            }
        }
        val shades =
            listOf(0xEDEDED, 0xF7F7F7, 0xEBEFEC, 0xF7F8F7, 0x0D0D10, 0x060607, 0x0C110D, 0x050706)
        val found =
            shades.indices.chunked(4).flatMap {
                holdSwitch()
                val off = below()
                touch("Switch") { moveBy(Offset(40.dp.toPx(), 0f)) }
                val all = off + below()
                touch("Switch") { up() }
                startClock()
                compose.waitForIdle()
                night = true
                picture()
                all
            }
        for ((shade, color) in shades.map { Color(it) }.zip(found)) {
            val apart =
                listOf(color.red - shade.red, color.green - shade.green, color.blue - shade.blue)
            assertTrue("$found", apart.all { abs(it) < 2.5f / 255 })
        }
    }

    @Test
    fun aSwitchHasNoHardEdgeInItsLensOnTheWayAndLeavesNothingBehind() {
        show({ GlassSkin }) { page(switch(true)) }
        fun row() = named("Switch").captureToImage()
        val rest = row().toPixelMap().buffer
        holdSwitch()
        nextFrame()
        clock.advanceTimeBy(1000)
        touch("Switch") { cancel() }
        nextFrame()
        // By then its spring has let the lift fall to about a quarter.
        clock.advanceTimeBy(160)
        val row = row()
        val (wide, high) = with(compose.density) { 26.dp.roundToPx() to 8.dp.roundToPx() }
        val end = with(compose.density) { 24.dp.roundToPx() }
        val lens = row.toPixelMap(row.width - end - wide, (row.height - high) / 2, wide, high)
        val step =
            (0 until high).maxOf { y ->
                (1 until wide).maxOf { abs(lens[it, y].red - lens[it - 1, y].red) }
            }
        // By computation it is 0.02, and 0.16 or more without the blur.
        assertTrue("$step", step < 0.1f)
        startClock()
        assertArrayEquals(rest, row().toPixelMap().buffer)
    }

    /** Its surface is drawn anew before the layer in which it lies. */
    @Test
    fun aLensThatIsHeldBeforeItWasDrawnIsDrawn() {
        val source = MutableInteractionSource()
        var tone: Tone by mutableStateOf(Tone.Light)
        compose.setContent {
            val look = Appearance(Tone.Light, solid = false, rememberGraphicsLayer())
            val page = GlassSkin.materials.content
            val context = Context(GroupKind.List, Kind.Page)
            val thumb = GlassSkin.recipe(Kind.SliderThumb, context).material
            val touch = Modifier.indication(source, thumb?.touch(look.copy(tone = tone)))
            Box(with(page) { Modifier.rest(RectangleShape, null, look) }.graphicsLayer()) {
                Box(Modifier.graphicsLayer().then(touch).size(50.dp))
            }
        }
        val window = compose.activity.window.decorView
        fun draw() = window.draw(RenderNode("window").beginRecording(window.width, window.height))
        compose.runOnIdle(::draw)
        stopClock()
        tone = Tone.Dark
        compose.waitForIdle()
        // The phone draws nothing in between.
        compose.runOnUiThread {
            clock.advanceTimeByFrame()
            source.tryEmit(DragInteraction.Start())
            clock.advanceTimeBy(100)
            draw()
        }
    }

    @Test
    fun backScrollsToTheTopBeforeItLeavesTheScreen() {
        var left = 0
        compose.setContent {
            BackHandler { left++ }
            Renderer(pageOf(rows(0..99)), PlainSkin, pictures, "Back") {}
        }
        fun page() = front.getUnclippedBoundsInRoot()
        val whole = page()
        val top = bounds("Row 0")
        val next = compose.onAllNodes(hasText("Row", true)).fetchSemanticsNodes().size
        scrollTo(60)
        assertEquals(whole, page())
        stopClock()
        pressBack()
        nextFrame()
        // From afar it travels one page: what follows the first page is already in view.
        has("Row $next")
        startClock()
        assertEquals(top, bounds("Row 0"))
        scrollTo(1)
        val near = bounds("Row 0")
        stopClock()
        pressBack()
        // The travel starts from where the page is.
        nextFrame()
        assertEquals(near, bounds("Row 0"))
        startClock()
        assertEquals(top, bounds("Row 0"))
        assertEquals(0, left)
        pressBack()
        assertEquals(1, left)
    }
}

class RendererTest : Shown() {
    /** What the one event says, after a drag of 18 dp raised a slider from [value]. */
    private fun raised(value: Float): Float {
        val changed = (events.single() as Changed).value
        assertEquals(value + 0.04f, changed, 0.03f)
        return changed
    }

    @Test
    @Category(LinesAhead::class)
    fun aLongListIsAskedOnlyForPlacesNearbyAndForIdsWithoutElements() {
        val named = mutableSetOf<Int>()
        val built = mutableSetOf<Int>()
        class Rows(val first: Int) : AbstractList<Element>() {
            override val size = 50_000

            fun idAt(place: Int): Id {
                named += place
                return Id("${first + place}")
            }

            override fun get(index: Int): Element {
                built += index
                return owner("${first + index}")
            }
        }
        var rows by mutableStateOf(Rows(0))
        show({ Marked }) {
            pageOf(ElementList(Id("list"), rows, columns = Live(slider) { 4 }, idAt = rows::idAt))
        }
        val places = listOf(0, rows.lastIndex, rows.size / 2)
        scrollTo(places.last())
        scrollBy(1f)
        touchBar {
            down(center)
            move(0, 5000)
            up()
        }
        waitFor("${rows.lastIndex}")
        scrollTo(places.last())
        // The owner of an open menu is looked for nearby too, also when its place changes.
        tap("${places.last() + 5}")
        rows = Rows(1)
        has("Copy")
        rows = Rows(1000)
        compose.waitForIdle()
        // It is forgotten, so it does not open again with its owner.
        rows = Rows(0)
        lacks("Copy")
        fun Set<Int>.beyond(way: Int) = filter { place -> places.none { abs(it - place) <= way } }
        assertTrue("$built", built.containsAll(places))
        assertEquals(emptyList<Int>(), named.beyond(500))
        // A window shows far fewer than 100 tiles.
        assertTrue("$named", named.beyond(100).any())
        assertEquals(emptyList<Int>(), built.beyond(100))
    }

    @Test
    fun aBlockLiesBetweenItsTitleAndItsDescription() {
        val block = Section(Id("Block"), texts(1..2), "Title", "Description")
        show({ GlassSkin }) { pageOf(block, Section(Id("Next"), texts(3..3))) }
        val words = listOf("Title", "Row 1", "Row 2", "Description", "Row 3").map(::bounds)
        val side = GlassSkin.spacing.page(window().width)
        for (it in words) assertNear(side * 2, it.left)
        val between = words.zipWithNext { upper, lower -> (lower.top - upper.bottom).value }
        for ((asked, found) in listOf(25f, 30f, 23f, 38.5f).zip(between)) {
            assertEquals("$between", asked, found, 1f)
        }
    }

    @Test
    fun aRowStaysWhereItIsWhenRowsComeAboveIt() {
        var first by mutableStateOf(0)
        show { pageOf(rows(first..99)) }
        scrollTo(60)
        val before = bounds("Row 60")
        first = -5
        assertEquals(before, bounds("Row 60"))
    }

    @Test
    fun eachThingIsReadWithItsRoleAndReportsATapOnce() {
        val header = Toolbar(Id("bar"), listOf(sign("Reset")))
        val content =
            arrayOf(
                toolbar(listOf(sign("Save"), Action(Id("Off"), "Off", enabled = false))),
                list(
                    listOf(
                        Switch(Id("Wi-Fi"), "Wi-Fi", selected = true),
                        slider.copy(steps = 4),
                        choice.copy(enabled = false),
                    )
                ),
            )
        show { tabs("One", pageOf(*content, bar = header)) }
        fun tap(words: String, role: Role, state: SemanticsMatcher) =
            compose
                .onNode(
                    (hasText(words) or hasContentDescription(words)) and
                        SemanticsMatcher.expectValue(SemanticsProperties.Role, role) and
                        state
                )
                .performTouchInput { click() }
        tap("Reset", Role.Button, isEnabled())
        tap("Save", Role.Button, isEnabled())
        tap("Off", Role.Button, isNotEnabled())
        // Its value is read with it.
        tap("Option 15", Role.DropdownList, isNotEnabled())
        // Its row takes no finger, but a screen reader's click.
        tap("Wi-Fi", Role.Switch, isOn()).performSemanticsAction(SemanticsActions.OnClick)
        tap("One", Role.Tab, isSelected())
        tap("The second tab", Role.Tab, isNotSelected())
        val range = hasProgressBarRangeInfo(ProgressBarRangeInfo(slider.value, 0f..1f, 3))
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
        show { pageOf(buttons(names)) }
        touch("One") { down(center) }
        names = listOf("Two")
        finger { up() }
        heard()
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
    }

    @Test
    fun aFingerThatStopsThePageTakesNoSlider() {
        show { sliders }
        stopClock()
        finger { swipeUp(startY = centerY) }
        nextFrame(4)
        val row = compose.onAllNodesWithText("Slider")[4]
        // It stops the page first, and then finds it at rest.
        for (count in 0..1) {
            row.performTouchInput { down(center) }
            nextFrame()
            row.performTouchInput { up() }
            assertEquals(count, events.size)
        }
    }

    @Test
    fun aControlWaitsForARestAndLeavesASteepFingerToThePage() {
        val steps = slider.copy(sort = Sort.Value, steps = 4)
        var control by mutableStateOf<Element>(steps)
        show { page(control, Following(Live(slider) { Text(Id("text"), "At $it") })) }
        for (element in listOf(steps, switch(false))) {
            control = element
            val before = bounds("Row 0").top
            // The second is slow: when the time is up, it has come half as far as the page needs.
            for (time in listOf(16L, 40L)) {
                fun TouchInjectionScope.climb() {
                    val quarter = viewConfiguration.touchSlop / 4
                    // Hardly less sideways.
                    moveBy(Offset(quarter - 1, -quarter), time)
                }
                touch(element.label) {
                    land()
                    repeat(3) { climb() }
                }
                has("At 0.5")
                touch(element.label) {
                    repeat(2) { climb() }
                    move(200, -90)
                }
                assertNear(before.value - 90 - slop / 4, bounds("Row 0").top)
                touch(element.label) { up() }
                scrollTo(0)
                // The thumb reaches down to the control, and would have the next finger.
                clock.advanceTimeBy(2000)
            }
            touch(element.label) {
                land()
                moveBy(Offset(0f, -1f), delayMillis = 200)
            }
            if (element == steps) has("At 1.0")
            touch(element.label) { move(0, -90) }
            assertEquals(before, bounds("Row 0").top)
            touch(element.label) { cancel() }
        }
        heard()
    }

    @Test
    fun aSliderThatItsValueMovesKeepsTheFinger() {
        val moved = slider.copy(sort = Sort.Value, steps = 4)
        show {
            page(
                Following(Live(moved) { Text(Id("text"), if (it < 1) "At" else "At\n\n\n") }),
                moved,
            )
        }
        val before = bounds("Slider").top
        touch("Slider") {
            land()
            pull(1)
        }
        assertTrue(bounds("Slider").top > before + 40.dp)
        finger { up() }
        heard(Changed(slider.id, 1f))
    }

    private fun thumb() =
        compose.onNodeWithTag("${Kind.SliderThumb}", true).getUnclippedBoundsInRoot().let {
            (it.left + it.right).value / 2
        }

    @Test
    fun aValueIsAtTheFingerAndATextFollows() {
        var shown by mutableStateOf(slider.copy(sort = Sort.Value))
        show({ Marked }) {
            page(
                shown,
                Following(Live(shown) { Text(Id("text"), "At ${(it * 100).roundToInt()}") }),
            )
        }
        fun reads(value: Int) = has("At $value")
        for (side in LayoutDirection.entries) {
            direction = side
            fun x(value: Float) = if (side == LayoutDirection.Rtl) 1 - value else value
            for (sort in listOf(Sort.Value, Sort.Progress)) {
                shown = slider.copy(sort = sort, steps = 4)
                touch("Slider") {
                    click(percentOffset(x(0.2f), 0.7f))
                    down(percentOffset(0.9f, 0.7f))
                    cancel()
                }
                heard(Changed(slider.id, 0.25f))
                reads(50)
            }
            shown = slider.copy(sort = Sort.Value)
            compose.waitForIdle()
            stopClock()
            touch("Slider") { down(percentOffset(x(0.8f), 0.7f)) }
            for (at in listOf(0.7f, 0.6f)) {
                touch("Slider") { moveTo(percentOffset(x(at), 0.7f)) }
                nextFrame()
                assertEquals(bounds("Slider").right.value * x(at), thumb(), 0.5f)
            }
            startClock()
            // What the app describes meanwhile waits until the finger is gone.
            val held = thumb()
            shown = shown.copy(value = 0f)
            assertEquals(held, thumb(), 0.5f)
            touch("Slider") { cancel() }
            reads(0)
        }
    }

    @Test
    @Category(LinesAhead::class)
    fun theScrollThumbTakesThePageToBothEndsAndLeavesTheTapToTheRow() {
        var count by mutableStateOf(0)
        var columns by mutableStateOf(1)
        val rows =
            object : AbstractList<Element>() {
                override val size
                    get() = count

                // The last one is taller than the window.
                override fun get(index: Int) =
                    Action(
                        Id("$index"),
                        "Row $index",
                        subtitle = "word ".repeat(2000).takeIf { index == count - 1 },
                    )
            }
        show({ Marked }) {
            val list = ElementList(Id("list"), rows, columns = Live(slider) { columns })
            tabs("One", pageOf(list))
        }
        val page = compose.onNode(hasScrollToIndexAction())
        // What fits has nothing to scroll.
        page.assertDoesNotExist()
        bar.assertDoesNotExist()
        for ((side, number) in LayoutDirection.entries.zip(listOf(4, 1))) {
            direction = side
            columns = number
            count = if (number == 1) 50_000 else 300
            page.performTouchInput { swipeUp(startY = centerY) }
            val before = barAt()
            stopClock()
            // A finger that rests is the row's, until it moves along the bar.
            val inward = if (side == LayoutDirection.Rtl) 1 else -1
            touchBar {
                click()
                down(center + Offset(inward * 36.dp.toPx(), 0f))
            }
            clock.advanceTimeBy(5000)
            touchBar { moveBy(Offset(0f, viewConfiguration.touchSlop + 5.dp.toPx())) }
            nextFrame()
            assertEquals(before + 5, barAt(), 1f)
            startClock()
            // The page arrives there too, but for tiles of different heights.
            touchBar { move(0, 40) }
            assertEquals(before + 45, barAt(), 10f)
            touchBar { move(0, 5000) }
            waitFor("Row ${count - 1}")
            // Past the end the page waits for the finger, also when rows come there.
            touchBar { move(0, -5) }
            // Half a gap below a tile is not its own.
            assertEquals(
                if (number == 1) 0f else 8f,
                (bounds("One").top - bounds("Row ${count - 1}").bottom).value,
                0.5f,
            )
            count *= 10
            touchBar { move(0, -5) }
            lacks("Row ${count - 1}")
            touchBar { move(60, -10000) }
            waitFor("Row 0")
            stopClock()
            touchBar { up() }
            // Between tiles nothing takes the tap.
            if (number == 1) events.single()
            events.clear()
            clock.advanceTimeBy(1000)
            bar.assertExists()
            clock.advanceTimeBy(5000)
            startClock()
            bar.assertDoesNotExist()
        }
    }

    @Test
    fun aSliderBelowTheScrollThumbKeepsItsTapAndItsSidewaysDrag() {
        show({ Marked }) { sliders }
        for (side in LayoutDirection.entries) {
            direction = side
            scrollTo(30)
            scrollBy(1f)
            // How far from the thumb of the bar the nearest thumb of a slider is.
            fun off() =
                compose
                    .onAllNodesWithTag("${Kind.SliderThumb}", true)
                    .fetchSemanticsNodes()
                    .map {
                        it.boundsInRoot.center.y - bar.seen().center.y
                    }
                    .minBy(::abs)
            scrollBy(off())
            val before = barAt()
            val inward = if (side == LayoutDirection.Rtl) 1 else -1
            fun drag(x: Int, y: Int): Float {
                touchBar {
                    down(center + Offset(inward * 32.dp.toPx(), off()))
                    move(inward * x, y)
                }
                return barAt().also { finger { up() } }
            }
            assertEquals(before, drag(0, 0), 1f)
            assertEquals(before, drag(40, 20), 1f)
            assertEquals(2, events.filterIsInstance<Changed>().size)
            events.clear()
            assertTrue(drag(20, 60) > before + 30)
            heard()
        }
    }

    @Test
    fun aScrollThumbOverWordsTakesTheFirstFingerAloneAndGoesFromRowsIntoTiles() {
        val tiles = ElementList(Id("tiles"), texts(40..99), columns = Live(slider) { 3 })
        var content by mutableStateOf(listOf(rows(0..39), tiles))
        show({ Marked }) { pageOf(*content.toTypedArray()) }
        scrollBy(1f)
        val before = barAt()
        stopClock()
        touchBar {
            down(center)
            move(0, 5)
        }
        nextFrame()
        assertEquals(before + 5, barAt(), 2f)
        finger {
            down(1, center)
            move(0, -90, finger = 1)
            up(0)
        }
        repeat(3) { finger { move(0, -5, finger = 1) } }
        nextFrame()
        assertEquals(before + 5, barAt(), 2f)
        startClock()
        touchBar {
            up(1)
            down(center)
            move(0, 5000)
        }
        waitFor("Row 99")
        // The page fits its window now, and its thumb cannot go.
        content = listOf(rows(0..0))
        finger { up() }
        waitFor("Row 0")
    }

    @Test
    fun rowsBecomeTilesUnderTheFingerAndTravel() {
        var shown by mutableStateOf(slider.copy(value = 0f, sort = Sort.Value, steps = 2))
        show({ Marked }) {
            pageOf(
                list(listOf(shown)),
                ElementList(
                    Id("tiles"),
                    texts(0..299),
                    columns = Live(shown) { 1 + (it * 2).roundToInt() },
                ),
            )
        }
        fun place(row: Int) = bounds("Row $row").let { it.left to it.top }
        val before = place(5)
        stopClock()
        touch("Slider") {
            down(percentOffset(0.1f, 0.7f))
            moveTo(percentOffset(1f, 0.7f))
        }
        nextFrame()
        assertEquals(before, place(5))
        startClock()
        assertEquals(place(2).first to place(3).second, place(5))
        assertTrue(bounds("List title").right > place(2).first)
        compose.onAllNodesWithTag("${Kind.Text}", true).onFirst().assertExists()
        touch("Slider") { cancel() }
        assertEquals(before, place(5))
        // Far down the list, a change from outside keeps what was at the top in the first line.
        scrollTo(61)
        val top = place(58).second
        shown = shown.copy(value = 1f)
        assertEquals(top, place(57).second)
    }

    @Test
    fun aSliderThatLosesItsFingerReturnsAndOneThatIsSwitchedOffKeepsItsValue() {
        var shown by mutableStateOf(slider)
        show { page(shown) }
        touch("Slider") {
            land()
            pull(70)
            cancel()
        }
        heard()
        touch("Slider") {
            land()
            pull(18)
        }
        shown = slider.copy(enabled = false)
        named("Slider").assertIsNotEnabled()
        touch("Slider") {
            up()
            land()
            pull(70)
            up()
        }
        val kept = raised(slider.value)
        events.clear()
        shown = slider.copy(value = kept)
        touch("Slider") {
            land()
            pull(18)
            up()
        }
        raised(kept)
    }

    @Test
    fun aSwitchCountsAWobbleAsATapAndADragByItsSide() {
        var on by mutableStateOf(false)
        show { page(switch(on)) }
        fun drag(out: Int, back: Int = 0, down: Int = 0) =
            touch("Switch") {
                land()
                pull(out)
                move(-back, down)
                up()
            }
        fun assertReported(vararg sides: Boolean) =
            heard(*sides.map { Switched(Id("Switch"), it) }.toTypedArray())
        touch("Switch") {
            // On its words, then just above what is drawn of it.
            click(percentOffset(0.1f, 0.5f))
            click(centerRight - Offset(24.dp.toPx(), 20.dp.toPx()))
        }
        drag(5)
        drag(16)
        assertReported(true, true, true)
        drag(5, down = 90)
        drag(16, back = 16)
        // Pushed further towards the side it has, and again below when it is on.
        drag(-16)
        assertReported()
        stopClock()
        on = true
        // Caught on its way, it is on the side its thumb is on.
        clock.advanceTimeBy(32)
        drag(16, back = 16)
        startClock()
        assertReported(false)
        drag(16)
        assertReported()
        drag(-16)
        assertReported(false)
    }

    @Test
    fun aFingerOnASwitchIsToldToItsThumbAndTheAppIsNot() {
        var on by mutableStateOf(false)
        val heard = mutableListOf<Interaction>()
        skin = Hearing(heard, Kind.SwitchThumb)
        show { page(switch(on)) }
        fun told(act: () -> Unit): List<Any> {
            heard.clear()
            act()
            on = !on
            compose.waitForIdle()
            return heard.map { it::class }
        }
        val drag = listOf(DragInteraction.Start::class, DragInteraction.Stop::class)
        val tap = told {
            touch("Switch") {
                land()
                up()
            }
        }
        assertEquals(drag, tap)
        assertEquals(emptyList<Any>(), told { touch("Switch") { click(centerLeft) } })
    }

    @Test
    fun whatDependsOnASwitchFollowsItsThumb() {
        val switch = switch(true)
        val sync = Following(Live(switch) { Action(Id("Sync"), "Sync", enabled = it) })
        show({ Marked }) { page(switch, sync) }
        fun on(it: Boolean) {
            compose
                .onNode(hasText("Sync") and if (it) isEnabled() else isNotEnabled())
                .assertExists()
            compose
                .onAllNodesWithTag("${Kind.SwitchTrack}", true)
                .assertCountEquals(if (it) 1 else 0)
        }
        touch("Switch") {
            land()
            pull(-16)
        }
        on(false)
        touch("Switch") { move(16, 0) }
        on(true)
        touch("Switch") { move(-16, 0) }
        on(false)
        touch("Switch") { cancel() }
        on(true)
        heard()
    }

    /** What a lens takes from outside its picture is black. */
    @Test
    fun aSwitchIsALensWithoutAnEdgeOfItsPictureOnThePageAndOnGlass() {
        fun list(name: String) = list(listOf(Switch(Id(name), name, false)))
        val content = listOf(list("On glass"))
        val sheet = Screen(Id("Sheet"), "Sheet", content = content).opens(Kind.Sheet)
        show({ GlassSkin }) { pageOf(list("On the page"), opens = open) }
        for (name in listOf("On the page", "On glass")) {
            stopClock()
            touch(name) { down(centerRight - Offset(40.dp.toPx(), 0f)) }
            val darkest =
                List(40) {
                    if (it == 20) touch(name) { up() }
                    nextFrame()
                    val row = named(name).captureToImage()
                    val end = row.width / 4
                    row.toPixelMap(row.width - end, width = end).buffer.minOf { Color(it).green }
                }
            // By computation the edge light over the track is the darkest, with 0.49. A picture
            // that Android cuts at the lens gives 0.22, and the track without a lens 0.7.
            assertTrue("$name $darkest", darkest.all { it > 0.35f })
            assertTrue("$name $darkest", darkest.any { it < 0.65f })
            startClock()
            open = sheet
            // Without a finger the lens comes to rest.
            compose.waitForIdle()
        }
    }

    @Test
    fun largeWordsAreWholeInANarrowWindow() {
        val names = (1..4).map { "Button $it" }
        val text = Text(Id("text"), "Words that need more than one line")
        val long = Choice(Id("choice"), text.label, listOf("A value as long as its label"), 0)
        val page = pageOf(buttons(names), list(listOf(text, long)))
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides large) {
                Box(Modifier.requiredWidth(360.dp)) {
                    Renderer(tabs("One", page), PlainSkin, pictures, "Back") {}
                }
            }
        }
        val places = names.map(::bounds)
        assertTrue("$places", places.distinctBy { it.top }.size > 1)
        val read = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        for (node in compose.onAllNodes(read, true).fetchSemanticsNodes()) {
            val layout = node.words()
            assertFalse("${layout.layoutInput.text}", layout.didOverflowHeight)
        }
    }
}

class NotAvailableTest : Shown() {
    /** All of [row] lies halfway between what it [was] and its corner, and its [words] stay. */
    private fun assertHalfway(row: PixelMap, was: PixelMap, words: (Int, Int) -> Boolean) {
        val parts = listOf(Color::red, Color::green, Color::blue)
        for (y in 0 until row.height) for (x in 0 until row.width) {
            val below = if (words(x, y)) was[x, y] else was[0, 0]
            val far = parts.maxOf { abs(it(row[x, y]) - (it(was[x, y]) + it(below)) / 2) }
            // Each blend on the edge of a thumb is rounded.
            assertTrue("$far at $x, $y", far < 4f / 255)
        }
    }

    @Test
    fun aSwitchThatIsSwitchedOffUnderItsFingerReportsNothing() {
        var enabled by mutableStateOf(true)
        show { page(switch(false).copy(enabled = enabled)) }
        touch("Switch") {
            land()
            pull(16)
        }
        enabled = false
        named("Switch").assertIsNotEnabled()
        touch("Switch") { up() }
        heard()
    }

    /** Compose draws what lies in a layer of the canvas as one picture. */
    @Test
    fun aControlThatIsNotAvailableIsOnePictureAtOnce() {
        var enabled by mutableStateOf(true)
        val names = listOf("Slider", "On", "Off")
        show {
            val switches = names.drop(1).map { Switch(Id(it), it, it == "On", enabled = enabled) }
            val line = slider.copy(sort = Sort.Value, enabled = enabled)
            page(Text(Id("Text"), "Text"), line, *switches.toTypedArray())
        }
        fun rows() = names.map { named(it).captureToImage().toPixelMap() }
        for (own in listOf(PlainSkin, GlassSkin)) for (dark in listOf(false, true)) {
            skin = own
            night = dark
            enabled = true
            val full = rows()
            enabled = false
            frames(1)
            val weak = rows()
            startClock()
            for ((first, last) in weak.zip(rows())) assertArrayEquals(first.buffer, last.buffer)
            val (line) = weak
            val across = List(line.height) { line[line.width / 2, it] } - line[0, 0]
            // Of the 24 of the thumb, the line would take at least 6.
            val thumb = across.groupingBy { it }.eachCount().values.max()
            assertTrue("$thumb", thumb > with(compose.density) { 20.dp.toPx() })
            if (own == PlainSkin) continue
            for ((row, was) in weak.zip(full)) {
                assertHalfway(row, was) { x, y ->
                    x < row.width / 4 && (row !== line || y < row.height / 2)
                }
            }
        }
    }
}

class GlassScrollBarTest : Shown() {
    @Test
    fun theScrollBarIsThereInTheFirstFrameOfADragAndGoesAfterItsTime() {
        var last by mutableStateOf(0)
        show({ Glassy }) { pageOf(rows(0..last)) }
        bar.assertDoesNotExist()
        last = 99
        compose.waitForIdle()
        stopClock()
        front.performTouchInput {
            down(center)
            move(0, -60)
        }
        nextFrame()
        bar.assertExists()
        front.performTouchInput {
            advanceEventTime(200)
            up()
        }
        clock.advanceTimeBy(900)
        bar.assertExists()
        clock.advanceTimeBy(600)
        bar.assertDoesNotExist()
    }

    @Test
    fun theScrollThumbIsHeldAfterARest() {
        showLong()
        startClock()
        val before = barAt()
        fun TouchInjectionScope.beside() = topCenter - Offset(36.dp.toPx(), 15.dp.toPx())
        touchBar { click(beside()) }
        assertEquals(1, events.size)
        // A finger that moves at once has the page, which hardly moves its thumb.
        touchBar {
            down(beside())
            move(0, 60)
            advanceEventTime(200)
            up()
        }
        assertEquals(before, barAt(), 1f)
        touchBar {
            down(beside())
            advanceEventTime(200)
            move(0, 40)
        }
        assertNear(8f, barBox().width)
        assertEquals(before + 40, barAt(), 1f)
        touchBar {
            advanceEventTime(200)
            up()
        }
        assertEquals(1, events.size)
    }

    private fun showLong(count: Int = 10_000) {
        val rows = list(actions(0 until count))
        show({ Glassy }) { pageOf(rows) }
        scrollTo(count / 2)
        stopClock()
        scrollBy(1f)
        nextFrame()
    }

    /**
     * Lets go of the thumb in one go with its [way], so that the page is still where it was. The
     * [last] two moves may be others.
     */
    private fun throwThumb(way: Int, last: Int = way) = touchBar {
        down(center)
        advanceEventTime(200)
        repeat(3) { move(0, way) }
        repeat(2) { move(0, last) }
        up()
    }

    private fun places() =
        List(5) {
            nextFrame()
            scrolled()
        }

    @Test
    fun aPageBehindItsThumbGoesOnWithItInEachFrameAfterTheLift() {
        showLong()
        for (way in listOf(16, -16)) {
            val start = barAt()
            val before = scrolled()
            throwThumb(way)
            assertEquals(start + 5 * way, barAt(), 1f)
            val places = listOf(before) + places()
            val steps = places.zipWithNext { last, next -> (next - last) * way }
            assertTrue("$places", steps.all { it > 0 })
            clock.advanceTimeBy(1000)
            assertTrue((barAt() - start) * way.sign > 180)
        }
    }

    @Test
    fun aTouchAtAnyTimeAfterTheLiftStopsThePageAndNothingElse() {
        showLong()
        for (frames in 0..3) {
            val start = barAt()
            throwThumb(8)
            nextFrame(frames)
            front.performTouchInput { click() }
            assertEquals(1, places().distinct().size)
            assertTrue(barAt() > start + 39)
        }
        heard()
    }

    @Test
    fun aPageStaysAfterAFingerThatSlowedDown() {
        showLong()
        throwThumb(16, last = 1)
        nextFrame()
        assertEquals(1, places().distinct().size)
    }

    /** Where the last row is, in pixels, or null out of view. */
    private fun lastAt() =
        compose
            .onAllNodesWithText("Row 49999")
            .fetchSemanticsNodes()
            .firstOrNull()
            ?.positionInRoot
            ?.y

    /** Compose ends the drag of the page once the bar has the finger, and that brings it back. */
    @Test
    fun aFlightIntoTheEndBouncesAsInIosRestsExactlyThereAndIsHeldByATouch() {
        showLong(50_000)
        scrollTo(49_999)
        nextFrame()
        val rest = lastAt()!!
        scrollTo(25_000)
        nextFrame()
        throwThumb(32)
        val places =
            List(100) {
                nextFrame()
                lastAt()
            }
        assertEquals(100f, (rest - places.filterNotNull().min()) / compose.density.density, 3f)
        assertEquals(rest, places.last())
        repeat(2) {
            throwThumb(32)
            nextFrame(8)
        }
        finger { down(center) }
        nextFrame()
        val held = lastAt()!!
        assertTrue(held < rest)
        nextFrame(9)
        assertEquals(held, lastAt())
    }
}

/** Past the end a page is where Compose lays it out, and hears of it from an overscroll effect. */
class PastTest : Shown() {
    private fun top(words: String) = bounds(words).top.value

    /**
     * Slides a finger past the slop and then by [way] dp, and gives the way of a page past its end.
     */
    private fun pull(way: Int): Float {
        finger {
            down(center)
            move(0, slop.roundToInt() * way.sign)
            move(0, way)
        }
        nextFrame()
        return followed(way.toFloat(), window().height.value)
    }

    private fun showStill(screen: () -> Screen) {
        show({ Glassy }, screen)
        stopClock()
    }

    private fun settle() = clock.advanceTimeBy(2000)

    @Test
    fun aPullTakesThePageWithALensPastItsTopAndALiftBringsItBack() {
        showStill { page(switch(false)) }
        val thumb = compose.onNodeWithTag("${Kind.SwitchThumb}", true)
        fun places() =
            listOf(top("Row 0"), thumb.getUnclippedBoundsInRoot().run { top + bottom }.value / 2)
        val before = places()
        touch("Switch") {
            land()
            up()
        }
        val by = pull(100)
        for ((was, now) in before zip places()) assertEquals(was + by, now, 1f)
        fun length() = barBox().height.value
        val short = length()
        finger { up() }
        clock.advanceTimeBy(1000)
        assertEquals(short + by, length(), 1f)
        assertEquals(before, places())
    }

    @Test
    fun aFlingGoesPastTheEndAndComesBackAndATouchHoldsItThereAndTapsNothing() {
        showStill { pageOf(list(actions(0..99))) }
        val rest = top("Row 0")
        fun fling() {
            finger { swipeDown(startY = centerY, durationMillis = 50) }
            nextFrame(6)
        }
        fling()
        assertTrue(top("Row 0") > rest + 20)
        settle()
        assertEquals(rest, top("Row 0"))
        fling()
        finger { down(center) }
        nextFrame()
        val held = top("Row 0")
        assertTrue(held > rest + 20)
        nextFrame(9)
        assertEquals(held, top("Row 0"))
        finger { move(0, 1) }
        nextFrame()
        assertEquals(held, top("Row 0"), 1f)
        finger { up() }
        settle()
        assertEquals(rest, top("Row 0"))
        heard()
    }

    @Test
    fun aPageThatFitsMovesAtBothEndsAndAMenuAndADialogThatFitDoNot() {
        showStill { pageOf(list(listOf(owner("Row"))), opens = open) }
        val rest = top("Row")
        for (way in listOf(100, -100)) {
            assertEquals(rest + pull(way), top("Row"), 1f)
            finger { up() }
            settle()
            assertEquals(rest, top("Row"))
        }
        fun assertStays(words: String) {
            nextFrame()
            settle()
            val place = top(words)
            touch(words) {
                down(center)
                move(0, 60)
            }
            nextFrame()
            assertEquals(place, top(words))
            touch(words) { cancel() }
            settle()
        }
        tap("Row")
        assertStays("Copy")
        touch("Copy")
        settle()
        open = opened(Kind.Dialog)
        assertStays("OK")
    }

    @Test
    fun aPageThatFitsStaysInThePlainSkin() {
        show { pageOf(list(actions(0..0))) }
        val rest = top("Row 0")
        pull(100)
        assertEquals(rest, top("Row 0"))
    }
}

class TilesTest : Shown() {
    private val names = List(4) { "$it word".repeat(20) }

    @Test
    fun tilesAreEquallyWideAsFarApartAsTheSkinSaysAndKeepTheMargin() {
        skin =
            object : Skin by PlainSkin {
                override val spacing =
                    PlainSkin.spacing.copy(page = { 20.dp }, tiles = { DpSize(12.dp, 30.dp) })
            }
        var columns by mutableStateOf(2)
        val tiles = List(4) { if (it < 2) Text(Id("$it"), names[it]) else action(names[it]) }
        show {
            pageOf(ElementList(Id("tiles"), tiles, columns = Live(slider) { columns }))
        }
        val window = window().width
        for (side in LayoutDirection.entries) for (number in 2..3) {
            direction = side
            columns = number
            val places = names.map { named(it, alone = true).getUnclippedBoundsInRoot() }
            val line = places.take(number).sortedBy { it.left }
            assertNear(20f, line.first().left)
            assertNear(20f, window - line.last().right)
            assertNear(30f, places[number].top - line.first().bottom)
            for ((tile, next) in line.zipWithNext()) {
                assertNear(12f, next.left - tile.right)
                assertNear(tile.width, next.width)
            }
        }
    }

    /** Compose gives a click none of the room that comes before it in a chain of modifiers. */
    @Test
    fun aFingerBetweenTilesOrBesideThemTakesNone() {
        show({ GlassSkin }) {
            pageOf(ElementList(Id("tiles"), names.map(::action), columns = Live(slider) { 2 }))
        }
        val (first, beside, below) = names.map { named(it).seen() }
        for (gap in
            listOf(
                first.centerRight + beside.centerLeft,
                first.bottomCenter + below.topCenter,
                first.centerLeft + Offset(0f, first.center.y),
            )) finger { click(gap / 2f) }
        heard()
        finger { click(first.center) }
        heard(Tapped(Id(names[0])))
    }
}

class OpensTest : Shown() {
    init {
        skin = Found(Place.Beside)
    }

    /** Marks what opens and its veil, so that they are found while they close and are not read. */
    private class Found(
        override val menu: Place,
        override val shapes: Shapes = PlainSkin.shapes,
        still: Boolean = false,
    ) : Skin by PlainSkin {
        override val spacing =
            Marked.spacing.run {
                copy(
                    menu =
                        menu.copy(edge = 20.dp, beside = 12.dp, mirrored = menu.mirrored && !still)
                )
            }
        override val materials =
            PlainSkin.materials.run {
                copy(opened = Tagged(opened, "thing"), veil = Tagged(veil, "veil"))
            }

        override fun sheet(window: Window) = Low(shapes.sheet)

        // That of the plain skin reads its own materials, not these.
        override fun recipe(kind: Kind, context: Context) = defaultRecipe(this, kind, context)
    }

    private fun showOpen() = show {
        val at = Live(slider) { action("Row 0").copy(detail = "At ${(it * 100).roundToInt()}") }
        val rows = (1..59).map { owner("Row $it") }
        val list = ElementList(Id("page list"), listOf(Following(at)) + rows)
        val bar = toolbar(listOf(owner("Bar")))
        tabs("One", pageOf(list, bar = bar, opens = open))
    }

    private fun describe(next: Presentation?, frames: Int = 1) {
        open = next
        frames(frames)
    }

    private fun thing() = compose.onNodeWithTag("thing").getUnclippedBoundsInRoot()

    private fun tap(at: DpRect.() -> DpOffset) = finger {
        thing().at().run { click(Offset(x.toPx(), y.toPx())) }
    }

    @Test
    fun aSheetTurnsRoundWhereItIs() {
        showOpen()
        val tops = mutableListOf<Float>()
        val steps = mutableListOf<Float>()
        val veils = mutableSetOf<Int>()
        fun step(next: Presentation?) {
            describe(next)
            tops += thing().top.value
            steps += abs(tops.last() - tops.first())
            veils += compose.onNodeWithTag("veil").fetchSemanticsNode().id
        }
        step(opened())
        repeat(5) { step(open) }
        // The new travel starts one frame later, with the speed the old one had.
        repeat(2) { step(null) }
        assertEquals("$steps", steps.sorted(), steps)
        assertEquals("$steps", 3, steps.drop(5).distinct().size)
        repeat(3) { step(null) }
        repeat(2) { step(opened()) }
        assertEquals("$steps", steps.drop(8).sortedDescending(), steps.drop(8))
        assertEquals("$steps", 3, steps.drop(10).distinct().size)
        // The veil is the same one all along, so it turns round where it is too.
        assertEquals(1, veils.size)
    }

    @Test
    fun withoutASourceAThingComesWholeFromBelow() {
        showOpen()
        for (kind in bothKinds) {
            describe(opened(kind))
            val seen =
                List(60) {
                    nextFrame()
                    thing() to bounds("OK")
                }
            val (rest, ok) = seen.last()
            val way = if (kind == Kind.Sheet) rest.height else skin.spacing.edge
            assertEquals(way.value, (seen.first().first.top - rest.top).value, 3f)
            for ((box, words) in seen) {
                assertEquals((ok.top - rest.top).value, (words.top - box.top).value, 0.1f)
            }
            describe(null, 60)
        }
    }

    @Test
    fun whatLiesBehindTakesNoTouchAndAClosingThingPassesNoneOn() {
        showOpen()
        val before = bounds("Row 1")
        for (kind in bothKinds) {
            describe(opened(kind), 4)
            // Both are whole from the start, but a dialog answers only once it stands.
            tap("OK")
            if (kind == Kind.Sheet) heard(Tapped(Id("OK"))) else heard()
            describe(open, 60)
            tap("OK")
            heard(Tapped(Id("OK")))
            // From above it, but below the bar, which would keep the finger.
            finger {
                swipeUp(startY = (thing().top - 8.dp).toPx())
            }
            touch("Slider") {
                land()
                pull(-18)
            }
            describe(null, 2)
            lacks("OK")
            finger { move(-18, 0) }
            nextFrame()
            has("At 50")
            finger { up() }
            tap { DpOffset(left + 24.dp, top + 8.dp) }
            heard()
            assertEquals(before, bounds("Row 1"))
            tap("Row 0")
            heard(Tapped(Id("Row 0")))
            describe(null, 60)
        }
    }

    @Test
    fun anOpenThingIsAPaneAndBackClosesItFirst() {
        showOpen()
        for ((next, name) in
            listOf(opened(opens = opened(Kind.Dialog)) to "Dialog", opened() to "Sheet")) {
            describe(next)
            lacks("Row 1")
            // What a thing covers is not read either, so there is one button.
            has("OK")
            val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, name)
            compose.onNode(pane).performSemanticsAction(SemanticsActions.Dismiss)
            pressBack()
            heard(Dismissed(Id(name)), Dismissed(Id(name)))
        }
        startClock()
        tap("Menu")
        lacks("OK")
        pressBack()
        has("OK")
    }

    /** Compose finds a page where its layer is drawn, and gives no child what its parent took. */
    @Test
    fun aPageThatComesAnswersAndNeitherACoveredNorALeavingOneDoes() {
        showOpen()
        describe(further("Further"), 2)
        lacks("Bar")
        // The covered page is seen beside the one that comes.
        finger { click(centerLeft + Offset(8.dp.toPx(), 0f)) }
        heard()
        tap("Row 3")
        heard(Tapped(Id("Row 3")))
        describe(open, 60)
        describe(null, 2)
        lacks("Row 60")
        finger { click() }
        heard()
    }

    /**
     * Compose keeps the scroll place of a page that is not drawn, until it is told to forget it.
     */
    @Test
    fun aCoveredPageKeepsItsPlaceUntilItIsGone() {
        showOpen()
        open = further("First")
        scrollTo(60)
        val before = bounds("Row 60")
        open = further("First", further("Second"))
        has("Row 0")
        touch("Back")
        pressBack()
        heard(Dismissed(Id("Second")), Dismissed(Id("Second")))
        open = further("First")
        assertEquals(before, bounds("Row 60"))
        open = null
        compose.waitForIdle()
        open = further("First")
        has("Row 0")
    }

    @Test
    fun theTitleAndTheFinalActionsStayWhileTheRestScrolls() {
        showOpen()
        // A tab ends at the system's bar.
        val end = bounds("One").bottom
        for (kind in bothKinds) {
            open = opened(kind, 40)
            val ends = { listOf("$kind", "OK").map(::bounds) }
            val before = ends()
            scrollBy(100_000f)
            assertEquals(before, ends())
            assertTrue(bounds("OK").bottom <= end)
            assertTrue(bounds("Slider").bottom <= bounds("OK").top)
            tap("OK")
            heard(Tapped(Id("OK")))
            // Another in its place starts at its own top, and its size travels.
            open = opened(kind, 40, "Next")
            has("Next")
            val top = thing().top
            describe(opened(kind))
            assertEquals(top, thing().top)
            startClock()
            assertTrue(thing().top > top)
            // The dialog keeps away from the edge of the window, and the sheet does not.
            val window = window()
            assertEquals(kind == Kind.Sheet, thing().bottom == window.bottom)
            // As far from the side as from below, so its corner shares a center (P2.9).
            val no = bounds("No")
            val below = minOf(thing().bottom, end) - no.bottom
            assertNear(no.left - thing().left, below)
        }
    }

    @Test
    fun aPullAtTheTopMovesNoRowOfAThing() {
        // The title of a sheet would be room above its first row.
        skin = skin.changed { kind, _ -> copy(parts = parts.takeIf { kind != Kind.Sheet }) }
        showOpen()
        val place = { (bounds("Row 100").top - thing().top).value }
        for (kind in bothKinds) {
            describe(opened(kind, 40), 60)
            val before = place()
            front.performTouchInput { swipeDown(startY = centerY) }
            nextFrame()
            assertEquals("$kind", before, place(), 0.1f)
            describe(null, 60)
        }
    }

    @Test
    fun aThingWithFinalActionsAloneIsAsWideAsOneWithRows() {
        showOpen()
        for (kind in bothKinds) {
            open = Screen(Id("alone"), "Alone").opens(kind)
            val width = thing().width
            open = opened(kind)
            assertEquals(thing().width, width)
        }
    }

    @Test
    fun finalActionsShareARowOrAreStackedWithTheLastOnTop() {
        showOpen()
        for (yes in listOf("Yes", "Words that are too long for one half")) {
            open = Screen(Id("ask"), "Ask").opens(Kind.Dialog, action(yes))
            val (first, last) = listOf("No", yes).map(::bounds)
            assertNear(first.width, last.width)
            val room = listOf(first.left - thing().left, thing().right - last.right)
            for (side in room) assertNear(skin.spacing.edge, side)
            assertEquals(yes == "Yes", first.right < last.left)
            assertEquals(first.left == last.left, last.bottom < first.top)
        }
    }

    @Test
    fun whatOpensKeepsOneRoomAroundItsLettersThatFollowsItsCorner() {
        var screen by mutableStateOf(Screen(Id("none"), "None"))
        show { screen }
        val square = PlainSkin.shapes.copy(sheet = RectangleShape, dialog = RectangleShape)
        for ((shapes, widest) in listOf(PlainSkin.shapes to 23f, square to 16f)) {
            skin = Found(Place.Beside, shapes)
            for ((kind, answers) in
                listOf(Kind.Sheet, Kind.Dialog, Kind.Notice).map { it to false } +
                    (Kind.Notice to true)) {
                // The corner of a sheet is 28, and that of the others 40.
                val room = if (kind == Kind.Sheet) minOf(widest, 19.5f) else widest
                val name = "H $kind $room $answers".uppercase()
                val text = ElementList(Id("Text"), texts(0..0))
                val content = listOf(text, rows(1..2))
                val shows = Screen(Id(name), name, content = content)
                screen =
                    if (kind == Kind.Notice)
                        pageOf(notice = Notice(Id(name), name, answers = answers))
                    else pageOf(opens = shows.opens(kind))
                val node = named(name, alone = true)
                val pixels = node.captureToImage().toPixelMap()
                val inked =
                    (0 until pixels.height).filter { y ->
                        (0 until pixels.width).any { pixels[it, y] != pixels[0, 0] }
                    }
                val (box, words) = thing() to node.getUnclippedBoundsInRoot()
                val (above, below) =
                    with(compose.density) {
                        inked.first().toDp() to (pixels.height - 1 - inked.last()).toDp()
                    }
                val rooms =
                    listOf(
                        words.left - box.left,
                        box.right - words.right,
                        words.top + above - box.top,
                        box.bottom - words.bottom + below,
                    )
                val spare = PlainSkin.spacing.touch - (box.bottom - box.top - rooms[2] - rooms[3])
                val high = if (answers) maxOf(room, spare.value / 2) else room
                // Final actions end a sheet and a dialog.
                val asked = listOf(room, room, high, high).take(if (kind == Kind.Notice) 4 else 3)
                for ((least, side) in asked.zip(rooms)) assertEquals(name, least, side.value, 1f)
                if (kind == Kind.Notice) continue
                fun between(upper: String, lower: String) = bounds(lower).top - bounds(upper).bottom
                val gap = PlainSkin.spacing.gap
                assertNear(gap, between(name, "Row 0"))
                assertNear(gap, between("List title", "Row 1"))
                assertNear(gap, between("Row 1", "Row 2"))
                assertTrue(between("Row 2", "OK") > gap * 2)
            }
        }
    }

    @Test
    fun aMenuReportsOnlyWhatWasChosenAndBackGoesUpOneStep() {
        showOpen()
        // It opens when the finger lifts, however long that takes.
        touch("Row 2") { down(center) }
        clock.advanceTimeBy(5000)
        lacks("Copy")
        touch("Row 2") { up() }
        lacks("Row 2")
        compose.onNodeWithTag("veil").assertDoesNotExist()
        tap("More")
        lacks("Copy")
        pressBack()
        has("Copy")
        tap("More")
        tap("Move")
        heard(Tapped(Id("Row 2 move")))
    }

    @Test
    fun theTitleOfASubmenuAndTheMenuLeadBackAndATapBesideBothClosesThem() {
        showOpen()
        tap("Row 2")
        val onTitle = { tap("More") }
        val onMenu = { tap { DpOffset(left + 8.dp, top + 8.dp) } }
        for (back in listOf(onTitle, onMenu)) {
            tap("More")
            lacks("Copy")
            val title = named("More").fetchSemanticsNode()
            assertEquals("Back", title.config[SemanticsActions.OnClick].label)
            back()
            has("Copy")
        }
        tap("More")
        tap { DpOffset(left, top - 8.dp) }
        has("Row 2")
        heard()
    }

    /** Where the words of an item or a title lie, without the room around them. */
    private fun words(name: String) =
        compose.onAllNodesWithText(name, useUnmergedTree = true).onLast().getUnclippedBoundsInRoot()

    /** Opens the submenu, and stops in its first frame. */
    private fun expand() {
        stopClock()
        named("More").performSemanticsAction(SemanticsActions.Expand)
        nextFrame()
    }

    private fun mark(kind: Kind) =
        compose.onAllNodesWithTag("$kind", true).onLast().getUnclippedBoundsInRoot()

    private fun DpRect.at(start: Boolean) =
        if (start == (direction == LayoutDirection.Ltr)) left else right

    @Test
    fun aMenuStandsInColumnsAndTheTitleOfASubmenuLiesWhereItsItemWas() {
        show({ Marked }) { page(owner("Row")) }
        val icon = PlainSkin.spacing.icon * 0.5f
        for (side in LayoutDirection.entries) {
            direction = side
            fun assertColumns(marked: String, other: String) {
                val mark = mark(Kind.SubmenuMark)
                assertNear(icon, mark.width)
                val gap = (bounds(marked).at(start = false) - mark.at(start = false)).value
                // The room in a corner of 24 dp.
                assertEquals(18.3f, abs(gap), 1f)
                assertEquals(words(other).at(start = true), words(marked).at(start = true))
            }
            tap("Row")
            val item = bounds("More")
            assertColumns("More", "Copy")
            expand()
            repeat(60) {
                nextFrame()
                assertNear(item.top, bounds("More").top)
            }
            startClock()
            assertColumns("More", "Move")
            pressBack()
            pressBack()
        }
    }

    @Test
    fun aRowThatLeadsToAFurtherPageEndsWithAMarkAndAnItemOfAMenuThatDoesShowsNone() {
        val leads = action("Leads").copy(further = true)
        val item = leads.copy(id = Id("Item"))
        show({ Marked }) { page(leads, action("Row").copy(menu = listOf(item))) }
        val mark = compose.onNodeWithTag("${Kind.SubmenuMark}", true)
        mark.getUnclippedBoundsInRoot().run {
            assertNear(PlainSkin.spacing.icon * 0.5f, width)
            assertNear(bounds("Leads").right - PlainSkin.spacing.edge, right)
        }
        tap("Row")
        mark.assertExists()
    }

    @Test
    fun aMenuIsAsWideAsItsWidestItemUntilTheSkinsMostAndTheTitleOfASubmenuCoversItsItem() {
        var label by mutableStateOf("A longer label")
        show({ PlainSkin }) {
            val leads = action(label).copy(menu = listOf(action("B")))
            page(action("Row").copy(menu = listOf(action("A"), leads)))
        }
        tap("Row")
        val most = PlainSkin.spacing.menu.width.endInclusive
        assertTrue(bounds("A").width < most)
        assertNear(bounds("A").height, bounds(label).height)
        label = List(20) { label }.joinToString()
        assertNear(most, bounds("A").width)
        val item = bounds(label)
        assertTrue(item.height > bounds("A").height)
        tap(label)
        assertNear(item.width, bounds(label).width)
        assertNear(item.height, bounds(label).height)
    }

    @Test
    fun aMenuAndItsSubmenuHaveTheWidthAndThePlacesThatTheSkinGivesThem() {
        var icon by mutableStateOf<Icon?>(null)
        show({ GlassSkin }) {
            val (copy, first, last) =
                listOf("Copy", "First", "Last").map { action(it).copy(image = icon) }
            val more = action("More").copy(image = icon, menu = listOf(first, last))
            page(action("Row").copy(menu = listOf(copy, more)), choice)
        }
        fun assertLies(name: String, before: Float, top: Float, high: Float = 42f) {
            val item = bounds(name)
            assertNear(250f, item.width)
            assertNear(high, item.height)
            assertNear(top, item.top - box().top)
            assertNear(before, words(name).left - item.left)
        }
        fun assertHigh(high: Float) = assertNear(high, box().height)
        for (before in listOf(28f, 64f)) {
            tap("Row")
            assertLies("Copy", before, 10f)
            assertLies("More", before, 52f)
            assertHigh(104f)
            val item = words("More").top
            expand()
            assertNear(item, words("More").top)
            startClock()
            assertLies("More", before, 0f, high = 62f)
            // The room above an item chooses nothing, and the title leads back from its edge too.
            touch("First") { click(Offset(centerX, -1.dp.toPx())) }
            assertLies("First", before, 72f)
            assertLies("Last", before, 114f)
            assertHigh(166f)
            touch("More") { click(percentOffset(0.5f, 0.03f)) }
            pressBack()
            icon = bin
        }
        tap("Choice")
        assertLies("Option 14", 43f, 197f)
        assertHigh(520f)
    }

    /**
     * Compose moves a mark past its column to the other side from right to left, and Android makes
     * a long length of text grow less than a short one.
     */
    @Test
    fun aCheckMarkAndTheWordsBesideItLieAsInIosAtEverySize() {
        show({ Glassy }) { page(choice) }
        // Android makes 23.5 of 17 at the last.
        for ((size, grown) in listOf(0.8f to 0.8f, 1f to 1f, 1.5f to 1.38f)) {
            large = size
            for (side in LayoutDirection.entries) {
                direction = side
                tap("Choice")
                val row = bounds("Option 15")
                val edge = row.at(start = true)
                listOf(
                        maxOf(42f, 42 * grown) to row.height,
                        6 * grown to
                            named("Option 15").getAlignmentLinePosition(FirstBaseline) -
                                row.height / 2,
                        28 + 15 * grown to words("Option 15").at(start = true) - edge,
                        14 + 13.5f * grown to mark(Kind.ChoiceMark).run { left + right } / 2 - edge,
                    )
                    .forEach { (far, found) -> assertEquals(far, abs(found.value), 0.5f) }
                pressBack()
            }
        }
    }

    /** The arrow of each has a color of its own here. */
    @Test
    fun theTitleOfASubmenuStandsForItsItemInEveryFrame() {
        val arrows = GlassSkin.changed { kind, context ->
            val color = if (context.selected) Color.Red else Color.Blue
            if (kind == Kind.SubmenuMark) copy(fill = Shade(color, color)) else this
        }
        show({ arrows }) { page(owner("Row")) }
        tap("Row")
        // Whether it is the title that is drawn, and the item not, or the other way round. Every
        // seventh pixel is enough to hit an arrow.
        fun titled() =
            picture().buffer.run {
                val tones = List(size / 7) { Color(this[it * 7]).run { red - blue } }
                (tones.max() + tones.min()).also { assertEquals(1f, abs(it), 0.1f) } > 0
            }
        expand()
        val seen =
            List(80) {
                if (it == 20) pressBack()
                titled().also { nextFrame() }
            }
        assertTrue("$seen", seen.lastIndexOf(true) in 20..<seen.indexOf(false))
    }

    @Test
    fun theTitleOfASubmenuStaysAndLeadsBackWhileItsItemsScrollBelowIt() {
        val more = action("More").copy(menu = actions(0..29))
        show({ GlassSkin }) { page(action("Row").copy(menu = listOf(more))) }
        tap("Row")
        tap("More")
        val title = bounds("More")
        named("Row 29").performScrollTo()
        assertEquals(title, bounds("More"))
        tap("More")
        lacks("Row 29")
    }

    /** Compose does not cut what a row draws below itself. */
    @Test
    fun theLineBelowTheTitleOfASubmenuLiesInTheRoomAboveItsItems() {
        show({ GlassSkin }) { page(owner("Row")) }
        tap("Row")
        tap("More")
        val box = box()
        val picture = picture()
        fun step(x: Dp) =
            with(compose.density) {
                val (above, line, below) =
                    listOf(60.dp, 62.5.dp, 65.dp).map {
                        picture[(box.left + x).roundToPx(), (box.top + it).roundToPx()].red
                    }
                abs(line - (above + below) / 2)
            }
        val steps = listOf(20.dp, 28.dp, 222.dp, 230.dp).map(::step)
        assertTrue("$steps", steps.map { it > 0.03f } == listOf(false, true, true, false))
    }

    @Test
    fun theMenuOfAChoiceCoversItsValueAndStartsAtTheChosenOption() {
        var options by mutableStateOf(4)
        fun choice(at: Int) =
            Choice(Id("Choice $at"), "Choice $at", List(options) { "$at-$it" }, options / 2)
        show { page(*Array(7, ::choice)) }
        val (_, _, right) = window()
        for ((at, side) in LayoutDirection.entries.flatMap { listOf(0 to it, 6 to it) }) {
            direction = side
            val value = named("$at-2", alone = true).getUnclippedBoundsInRoot()
            tap("Choice $at")
            val box = thing()
            val end = if (side == LayoutDirection.Ltr) right - box.right else box.left
            assertNear(PlainSkin.spacing.edge, end)
            if (at == 0) assertNear(value.top, box.top) else assertNear(value.bottom, box.bottom)
            val option = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
            compose.onNode(option and isSelected()).performTouchInput { click() }
            heard()
            tap("Choice $at")
            tap("$at-0")
            heard(Chosen(Id("Choice $at"), 0))
        }
        options = 40
        tap("Choice 0")
        val (chosen, box) = bounds("0-20") to thing()
        assertEquals((box.top + box.bottom).value, (chosen.top + chosen.bottom).value, 2f)
    }

    @Test
    fun aMenuRestsInsideTheWindowWhereTheSkinSays() {
        showOpen()
        val (_, _, right) = window()
        val low = (2..59).first { bounds("Row $it").bottom > bounds("One").top } - 1
        // A tab ends at the system's bar.
        val end = bounds("One").bottom
        for (side in LayoutDirection.entries) {
            direction = side
            for (name in listOf("Bar", "Row 2", "Row $low")) {
                val by = bounds(name)
                val still = name == "Row 2"
                skin = Found(Place.Beside, still = still)
                tap(name)
                val box = thing()
                assertNear(12f, maxOf(box.top - by.bottom, by.top - box.bottom))
                assertNear(10f, bounds("Copy").top - box.top)
                assertNear(10f, box.bottom - bounds("More").bottom)
                // The button is at the end of the bar, and a mirrored menu at the start.
                val left = (side == LayoutDirection.Ltr || still) != (name == "Bar")
                assertNear(PlainSkin.spacing.edge, if (left) box.left else right - box.right)
                skin = Found(Place.Over)
                val over = thing()
                assertTrue("$name $over", over.left <= by.left && over.right >= by.right)
                assertTrue("$name $over", over.top <= by.top && over.bottom >= by.bottom)
                assertTrue("$name $over", over.top == by.top || over.bottom == by.bottom)
                skin = Found(Place.Fixed(BiasAlignment(0f, 1f)))
                val fixed = thing()
                assertNear(fixed.left, right - fixed.right)
                assertNear(20f, end - fixed.bottom)
                pressBack()
            }
        }
    }

    private fun tops() =
        compose.onAllNodesWithTag("thing").fetchSemanticsNodes().map {
            it.boundsInRoot.top / it.layoutInfo.density.density
        }

    /** Opens a menu while another finger holds the page at the row that is given back. */
    private fun openHeld() =
        bounds("Row 6").top.also {
            finger { down(1, Offset(centerX, it.toPx())) }
            tap("Row 2")
        }

    @Test
    fun aMenuStaysWhereItOpenedWhenAnotherFingerScrollsThePage() {
        showOpen()
        // Another row takes over the layout of its owner.
        for (place in listOf(30, 0)) scrollTo(place)
        val low = openHeld()
        val rest = tops()
        finger { repeat(9) { move(0, -5, finger = 1) } }
        // Another skin lays it out anew.
        skin = Found(Place.Beside)
        assertEquals(rest, tops())
        stopClock()
        // On its row, which does not get the tap.
        tap { DpOffset(left, top - 8.dp) }
        var last = 0f
        while (tops().isNotEmpty()) {
            last = tops().single()
            nextFrame()
        }
        heard()
        assertTrue(bounds("Row 6").top < low)
        assertEquals(bounds("Row 2").top.value, last, 5f)
    }

    @Test
    fun aMenuOverItsRowKeepsItsSizeWhenTheRowLeavesTheView() {
        showOpen()
        skin = Found(Place.Over)
        openHeld()
        val wide = thing().right
        finger { repeat(60) { move(0, -8, finger = 1) } }
        // Another skin lays it out anew.
        skin = Found(Place.Over)
        assertEquals(wide, thing().right)
        // Its row is out of view, so it fades where it is.
        val rest = tops()
        stopClock()
        tap { DpOffset(left, bottom + 8.dp) }
        describe(null, 3)
        assertEquals(rest, tops())
    }
}

/** What a finger does in a dialog or a menu of the glass skin, among whose things it can slide. */
class RoamingTest : Shown() {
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

/** The buttons of a header, while pages move and while they stay. */
class FrontTest : Shown() {
    init {
        skin = GlassSkin
    }

    private var first by mutableStateOf(groups("Old", "Same"))
    private var next by mutableStateOf<List<Toolbar>?>(null)
    private var last by mutableStateOf<Screen?>(null)
    private var other by mutableStateOf<List<Toolbar>?>(null)

    /** A surface for each button. One that is called longer is still the same. */
    private fun groups(vararg names: String) = names.map {
        Toolbar(Id("in $it"), listOf(Action(Id(it.substringBefore(' ')), it)), it)
    }

    /** Whether the buttons float at the bottom, the last one first, and are not in the header. */
    private var low = false

    private fun page(name: String, buttons: List<Toolbar>, opens: Screen? = null): Screen {
        val floats = if (low) buttons.reversed() else emptyList()
        return Screen(
            Id(name),
            name,
            buttons - floats,
            listOf(rows(0..99)),
            null,
            floats,
            opens?.let(::Further),
        )
    }

    private fun headers() = page("Page", first, next?.let { page("Further", it, last) })

    private fun showHeaders() = show { headers() }

    /** The second tab is in view while there is an [other] header. */
    private fun showTabs() = show {
        other?.let { tabs("The second tab", Screen(Id("other"), "Other", it)) }
            ?: tabs("One", headers(), floats = listOf(list(listOf(action("Player")))))
    }

    /** The button [name] is in its place in every frame after what [leaves] with it [returns]. */
    private fun assertComesBack(name: String, leaves: () -> Unit, returns: () -> Unit) {
        val before = bounds(name)
        leaves()
        frames(next, 60) {}
        returns()
        assertEquals(setOf(before), frames(next, 60) { bounds(name) })
    }

    /** What [seen] is in each of so many [frames] after a further page has this [header]. */
    private fun <T> frames(header: List<Toolbar>?, frames: Int, seen: () -> T): Set<T> {
        stopClock()
        next = header
        return List(frames) {
                nextFrame()
                seen()
            }
            .toSet()
    }

    private fun backs() =
        compose.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size

    private fun assertStays() {
        showTabs()
        fun stay() = listOf("Same", "Player", "One").map(::bounds)
        val before = bounds("Old") to stay()
        val further = groups("New", "Same")
        val there = { Triple(bounds("New"), stay(), backs()) }
        val here = { Triple(bounds("Old"), stay(), backs()) }
        // The names are not equally wide, but all end at the same place.
        val comes = frames(further, 5, there).single()
        assertEquals(before.second to 1, comes.second to comes.third)
        val back = Triple(before.first, before.second, 0)
        assertEquals(setOf(back), frames(null, 5, here))
        assertEquals(setOf(comes), frames(further, 60, there))
        assertEquals(setOf(back), frames(null, 60, here))
    }

    @Test fun aButtonStaysInItsPlaceInEveryFrameWhilePagesGoAndTurnRound() = assertStays()

    @Test
    fun aToolbarStaysAboveThePlayerAndTheTabsInEveryFrameWhilePagesGoAndTurnRound() {
        low = true
        assertStays()
        // Compose finds what is drawn first.
        compose.onAllNodes(hasText("Old") or hasText("Player"))[0].assertTextEquals("Old")
    }

    /** Compose measures the slots of a page that was never in front only if they are marked. */
    @Test
    fun aPageThatWasNeverInFrontHasItsButtonsInTheFirstFrameOfTheWayBack() {
        showHeaders()
        val between = groups("New", "Same")
        val before = frames(between, 60) { bounds("New") }.single()
        frames(null, 60) {}
        last = page("Last", groups("Top"))
        frames(between, 5) {}
        last = null
        assertEquals(setOf(before), frames(between, 60) { bounds("New") })
    }

    /** Compose can place the buttons before the new slots of a header that comes back. */
    @Test
    fun aButtonOfOneTabComesBackWithIt() {
        showTabs()
        assertComesBack("Old", { other = emptyList() }, { other = null })
    }

    @Test
    fun aButtonOfTwoTabsComesBackWithTheFirst() {
        showTabs()
        assertComesBack("Same", { other = groups("Same") }, { other = null })
    }

    @Test
    fun aButtonOfAFurtherPageComesBackWithItsTab() {
        next = groups("New", "Same")
        showTabs()
        assertComesBack("New", { other = groups("Same") }, { other = null })
    }

    @Test
    fun aButtonComesBackToAPageThatStays() {
        val all = first
        showHeaders()
        assertComesBack("Old", { first = groups("Same") }, { first = all })
    }

    @Test
    fun aButtonComesBackWithTheSkin() {
        showHeaders()
        assertComesBack("Old", { skin = PlainSkin }, { skin = GlassSkin })
    }

    /** What floats has slots of its own, which Compose can place after the buttons as well. */
    @Test
    fun aToolbarComesBackWithItsTabAndWithItsSkin() {
        low = true
        showTabs()
        assertComesBack("Old", { other = emptyList() }, { other = null })
        assertComesBack("Old", { skin = PlainSkin }, { skin = GlassSkin })
    }

    @Test
    fun inThePlainSkinAButtonGoesWithItsPage() {
        skin = PlainSkin
        showHeaders()
        assertTrue(frames(groups("New", "Same"), 5) { bounds("Same") }.size > 1)
    }

    /** Compose measures a slot again only if it is marked, and tells of a state a frame later. */
    @Test
    fun theHeaderHasTheRoomForItsButtonsInTheFrameInWhichTheyChange() {
        showHeaders()
        fun titles() =
            compose.onAllNodesWithText("Page").run {
                List(fetchSemanticsNodes().size) { get(it).getUnclippedBoundsInRoot() }
            }
        val old = titles()
        val end = bounds("Old").right
        for (names in listOf("Old and longer" to "Same", "Another" to "Same")) {
            first = groups(names.first, names.second)
            val seen = frames(null, 60) { titles() to bounds(names.first) }.single()
            assertNotEquals(old, seen.first)
            assertEquals(end, seen.second.right)
        }
    }

    /** The button New is there while the pages have what [shows] gives them. */
    private fun assertLeaves(shows: (List<Toolbar>?) -> Unit) {
        first = groups("Same")
        shows(null)
        showHeaders()
        // The list may keep another number of rows, each of which is one text.
        val other = !hasText("Row", substring = true)
        fun nodes() =
            compose.onAllNodes(other, true).fetchSemanticsNodes().map {
                it.boundsInRoot
            }
        val before = nodes()
        shows(groups("New", "Same"))
        frames(next, 60) {}
        val tap = named("New").seen().center
        shows(null)
        frames(next, 2) { lacks("New") }
        finger { click(tap) }
        heard()
        // The page has left by now, and the button has not.
        frames(next, 28) {}
        assertTrue((nodes() - before.toSet()).any { tap in it })
        frames(next, 20) {}
        assertEquals(before, nodes())
    }

    @Test fun aButtonThatGoesIsNotReadTakesATapAndLeavesInTheEnd() = assertLeaves { next = it }

    /** With it the room at the bottom goes at once. */
    @Test
    fun aToolbarThatGoesKeepsItsPlaceIsNotReadTakesATapAndLeavesInTheEnd() {
        low = true
        assertLeaves { first = it.orEmpty() }
    }

    @Test
    fun aButtonFormsUnlessItWasThereWhenItsPagesWereFirstShown() {
        val goals = mutableListOf<Float>()
        skin = Watched(kinds = Kind.entries) { goals += it.goal() }
        showHeaders()
        assertEquals(setOf(1f), goals.toSet())
        goals.clear()
        frames(groups("Same"), 2) {}
        assertTrue(0f in goals)
    }

    /**
     * What the program for glass that forms leaves must be what that for glass that stands draws.
     */
    @Test
    fun glassThatHasFormedLooksAsGlassThatWasThere() {
        showHeaders()
        val before = picture()
        frames(groups("New"), 5) { picture() }
        startClock()
        next = null
        val after = picture()
        for (y in 0 until before.height) for (x in 0 until before.width) {
            assertEquals("$x $y", before[x, y], after[x, y])
        }
    }
}

class ChangeTest : Shown() {
    private var chosen by mutableStateOf("One")

    /** Each tab has a row of its own in the same place, and the same button with a menu. */
    private fun showTabs(skin: Skin = GlassSkin) =
        show({ skin }) {
            val menu = listOf(toolbar(listOf(owner("Menu"))))
            val content = listOf(list(listOf(action("In $chosen"))))
            tabs(chosen, Screen(Id("page of $chosen"), "Page", menu, content))
        }

    private fun goTo(tab: String, frames: Int) {
        chosen = tab
        frames(frames)
    }

    /** Compose gives a finger to the box that is placed on top, not to the one drawn last. */
    @Test
    fun aTapDuringAChangeReachesTheNewTabOnlyAndTheOldOneIsGoneInTheEnd() {
        showTabs()
        val all = SemanticsMatcher("all") { true }
        fun nodes() = compose.onAllNodes(all, true).fetchSemanticsNodes().size
        val before = nodes()
        val row = named("In One").seen().center
        val taps =
            listOf("The second tab", "One", "The second tab", "One").map {
                // This finger does nothing more.
                finger { down(row) }
                goTo(it, frames = 5)
                assertTrue(nodes() > before)
                finger {
                    up()
                    click(row)
                }
                Tapped(Id("In $it"))
            }
        goTo(chosen, frames = 40)
        assertEquals(taps, events.toList())
        assertEquals(before, nodes())
        // Its button was in two tabs, and Compose does not say again where the one that stays lies.
        startClock()
        tap("Menu")
        has("Copy")
    }

    /** Compose takes each new place of a row for a move. */
    @Test
    fun inTheFirstFrameOfAnotherSkinEveryRowLiesWhereItStays() {
        val blocks = List(10) { Section(Id("B$it"), texts(it * 10..it * 10 + 9), "T$it", "D$it") }
        show { pageOf(*blocks.toTypedArray(), opens = open) }
        fun places() =
            compose
                .onAllNodes(hasText("", true))
                .fetchSemanticsNodes()
                .filter { it.layoutInfo.isPlaced }
                .associate { it.id to it.boundsInRoot }
        for (kind in bothKinds + null) {
            open = kind?.let { Screen(Id("$it"), "", content = blocks).opens(it) }
            for (row in listOf(0, 60)) {
                scrollTo(row)
                for (next in listOf(GlassSkin, PlainSkin)) {
                    val before = scrolled()
                    skin = next
                    frames(1)
                    val first = places()
                    startClock()
                    assertEquals(first to before, places() to scrolled())
                }
            }
        }
    }

    @Test
    fun theTabBarKeepsItsToneWhenAnotherTabComes() {
        var tone: Tone = Tone.Dark
        val seen = mutableListOf<Float>()
        showTabs(
            object : Skin by GlassSkin {
                override fun bars(appearance: Appearance, last: Bars?) =
                    GlassSkin.bars(appearance.copy(tone = tone), last).also { seen += it.tabs.dark }
            }
        )
        tone = Tone.Light
        goTo("The second tab", frames = 1)
        assertEquals(1f, seen.last())
    }
}

class SheetTest : Shown() {
    init {
        open = opened(rows = 40)
    }

    private fun showSheet(vararg behind: PageGroup) {
        show { pageOf(*behind, opens = open) }
        stopClock()
    }

    private val top
        get() = box().top.value

    private fun settle() = nextFrame(90)

    private val ways = mutableListOf<Way>()

    private fun showWatched() {
        skin = Watched(kinds = listOf(Kind.Sheet)) { ways += it }
        showSheet()
    }

    /** How far from its place the sheet is in each of these [frames], also while it leaves. */
    private fun went(frames: Int) = List(frames) { nextFrame().let { ways.last().pull().y } }

    /** Slides a finger on [words] past the slop and then by each of [steps], in dp. */
    private fun drag(words: String, vararg steps: Int, up: Boolean = false) {
        val start = slop.roundToInt() * steps.first().sign
        touch(words) {
            down(center)
            for (step in listOf(start) + steps.asList()) move(0, step)
            if (up) lift()
        }
        nextFrame()
    }

    /** After a stop, so nothing is thrown. */
    private fun TouchInjectionScope.lift() {
        advanceEventTime(200)
        up()
    }

    /** A finger that has gone moves nothing on. What it moves up, past its place, gets higher. */
    private fun assertMoves(expected: Int, words: String, vararg steps: Int) {
        val (rest, end) = top to pane.seen().bottomLeft
        drag(words, *steps, up = true)
        // The spring starts only with the next frame.
        assertEquals(words, expected.toFloat(), top - rest, 1f)
        repeat(90) {
            val off = (pane.seen().bottomLeft - end).getDistance()
            if (expected < 0) assertEquals(words, 0f, off, 0.5f)
            nextFrame()
        }
        assertEquals(rest, top)
    }

    @Test
    fun aFingerLeadsTheSheetFromItsEndsAndFromAListAtItsTop() {
        showSheet()
        val row = bounds("Row 100").top
        for (words in listOf("Sheet", "OK", "Row 100")) assertMoves(60, words, 60)
        // Up again, the list scrolls by what is left when the sheet is back.
        assertMoves(0, "Row 100", 60, -100)
        assertEquals(-40f, (bounds("Row 100").top - row).value, 3f)
        assertMoves(0, "Row 103", 100)
        assertEquals(row, bounds("Row 100").top)
        // Too soon after the list has moved it still means the list.
        drag("Row 103", -60, up = true)
        drag("Row 103", 90, up = true)
        assertMoves(0, "Row 103", 60)
        clock.advanceTimeBy(400)
        assertMoves(60, "Row 103", 60)
        scrollTo(20)
        assertMoves(60, "Sheet", 60)
        skin = GlassSkin
        settle()
        for (words in listOf("No", "Sheet", "OK")) assertMoves(60, words, 60)
        heard()
    }

    @Test
    fun theBarOfASheetHasItsSignsItsTitleAndWhatFollowsAtTheirPlaces() {
        skin = GlassSkin
        open = words(1)
        showSheet()
        val (no, ok, title) = listOf("No", "OK", "S").map { named(it).seen() }
        val window = compose.onRoot().seen()
        val box = pane.seen()
        val dp = compose.density.density
        for (gap in listOf(box.left, window.right - box.right, window.bottom - box.bottom)) {
            assertEquals(8 * dp, gap, 0.5f)
        }
        // All of it is laid out as wide as the window, and drawn smaller.
        val small = dp * box.width / window.width
        val room = if (window.width > 402 * dp) 20 else 16
        val tops =
            listOf(
                    no.top,
                    ok.bottom - 44 * small,
                    title.center.y - 22 * small,
                    named("Words on end").seen().top - 54 * small,
                )
                .map { it - box.top }
        for (each in tops + (no.left - box.left) + (box.right - ok.right)) {
            assertEquals(room * small, each, 1f)
        }
        assertEquals(box.center.x, title.center.x, 1f)
    }

    /**
     * Compose: a layer that draws smaller takes the finger to what is seen below it, and one that
     * cuts leaves its corners to what it would meet if that were larger, the nearest first.
     */
    @Test
    fun aButtonThatFloatsTakesAFingerInAllOfItsGlassAndNowhereElse() {
        val glass = Tapped(Id("Glass"))
        val hears =
            Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(false, PointerEventPass.Initial)
                    events += glass
                }
            }
        skin = GlassSkin.changed { kind, _ ->
            if (kind == Kind.Float) copy(material = Tagged(material!!, hears)) else this
        }
        fun icons(vararg names: String) = toolbar(names.map(::sign))
        show {
            pageOf(rows(0..99), bar = icons("A", "B"), floats = listOf(icons("C")), opens = open)
        }
        for ((one, other) in listOf("OK" to "OK", "A" to "B", "C" to "C")) {
            val all = Rect(named(one).seen().topLeft, named(other).seen().bottomRight)
            fun around(vararg edges: Float) = edges.flatMap { listOf(it - 1, it + 1) }
            val xs = around(all.left, all.center.x, all.right)
            val points =
                around(all.top, all.center.y, all.bottom).flatMap { y -> xs.map { Offset(it, y) } }
            for (at in points) {
                finger { click(at) }
                val button = Tapped(Id(if (at.x < all.center.x) one else other))
                if (at in all) heard(glass, button) else heard()
            }
            open = null
        }
    }

    @Test
    fun whateverClosesASheetIsOneEventAndTheCheckMarkConfirms() {
        skin = GlassSkin
        open = opened()
        showSheet()
        touch("No")
        pressBack()
        pane.performSemanticsAction(SemanticsActions.Dismiss)
        finger { click(topCenter + Offset(0f, 50.dp.toPx())) }
        drag("Sheet", box().height.value.roundToInt() / 2 + 9, up = true)
        assertEquals(List(5) { Dismissed(Id("Sheet")) }, events.toList())
        settle()
        touch("OK")
        assertEquals(Tapped(Id("OK")), events.last())
        open = opened().shows.opens(Kind.Sheet, action("OK").copy(enabled = false))
        nextFrame()
        named("OK").assertIsNotEnabled().performTouchInput { click() }
        assertEquals(6, events.size)
    }

    /** Compose: a finger taken in the first pass is not one for the drag of the sheet around it. */
    @Test
    fun aFingerOnTheThumbOfASheetMovesItsContentAndNotTheSheet() {
        showSheet()
        for (step in
            listOf({ skin = Marked }, { skin = Glassy }, { drag("Sheet", -500, up = true) })) {
            step()
            settle()
            val rest = top
            // At its top, where a finger on the content would take the sheet after this time.
            drag("Row 103", -60, 60, up = true)
            clock.advanceTimeBy(500)
            fun end() = barBox().top
            val thumb = end()
            assertTrue(thumb >= bounds("Sheet").bottom)
            pullBar(90)
            nextFrame()
            assertEquals(90f, (end() - thumb).value, 2f)
            assertEquals(rest, top)
            touchBar { lift() }
            settle()
            assertEquals(rest, top)
            lacks("Row 100")
            scrollTo(0)
        }
    }

    /** How far the sheet is from the sides of the window. */
    private val gap
        get() = box().left.value

    /** Where the sheet goes by itself after a finger has slid by [way] on [words]. */
    private fun sent(way: Int, words: String = "Sheet"): Float {
        drag(words, way, up = true)
        settle()
        return top
    }

    /** Shows a sheet of the glass skin, grown by a finger, and says where its two stops are. */
    private fun showGrown(): Pair<Float, Float> {
        skin = GlassSkin
        showSheet()
        settle()
        val stops = top.let { it to sent(-it.roundToInt()) }
        assertEquals(window().bottom, box().bottom)
        return stops
    }

    private fun throws(words: String, way: Int, millis: Long) =
        touch(words) { swipe(center, center + Offset(0f, way.dp.toPx()), millis) }

    /** Compose: a drag goes on when what it scrolls gets another size and another scale. */
    @Test
    fun aFingerMakesASheetGrowBeforeItsContentScrollsAndTheSameWayBack() {
        val (rest, highest) = showGrown()
        assertEquals(rest, sent(300))
        // Where a row lies in the sheet, in the sheet's own dp.
        fun row() = (bounds("Row 103").top.value - top) / (1 - gap * 2 / window().width.value)
        val row = row()
        fun assertLies(place: Float, scrolled: Float, near: Float = 1f) {
            assertEquals(place, top, near)
            assertEquals(8 * (place - highest) / (rest - highest), gap, near / 2)
            assertEquals(row - scrolled, row(), 1f)
        }
        fun goes(way: Int) =
            repeat(20) {
                finger { move(0, way / 20) }
                nextFrame()
            }
        assertLies(rest, scrolled = 0f)
        drag("Row 103", -200)
        assertLies(rest - 200, scrolled = 0f)
        goes(-360)
        assertLies(highest, scrolled = 560 - (rest - highest), near = 0f)
        goes(360)
        assertLies(rest - 200, scrolled = 0f)
        finger { lift() }
        settle()
        assertTrue(top in listOf(rest, highest))
        heard()
    }

    @Test
    fun aSheetThatIsLetGoStaysAtTheNearerStopAndAThrowTakesItToTheNext() {
        val (rest, highest) = showGrown()
        fun thrown(way: Int): Float {
            throws("Row 103", way, 60)
            settle()
            return top
        }
        val half = ((rest - highest) / 2).roundToInt()
        assertEquals(highest, sent(half - 9))
        assertEquals(rest, sent(half + 9))
        assertEquals(rest, sent(9 - half))
        assertEquals(highest, thrown(-90))
        assertEquals(rest, thrown(90))
        // What was scrolled goes on by itself, and the sheet stays.
        scrollBy(1f)
        settle()
        assertEquals(rest, thrown(-90))
        lacks("Row 100")
        heard()
    }

    /** Compose: one event of a late frame has all that the finger did since the last. */
    @Test
    @OptIn(ExperimentalTestApi::class)
    fun aThrowInOneLateEventCountsUnlessTheFingerRestsBeforeItsLift() {
        val (rest, highest) = showGrown()
        assertEquals(rest, sent(300))
        for ((waits, stop) in listOf(50L to rest, 0L to highest)) {
            // A history is in the pixels of the window.
            val start = named("Row 103").seen().center
            finger {
                down(start)
                val ways = listOf(-30, -60, -90).map { start + Offset(0f, it.dp.toPx()) }
                updatePointerTo(0, ways.last())
                moveWithHistory(listOf(-40L, -20L), ways.dropLast(1), 60)
                advanceEventTime(waits)
                up()
            }
            settle()
            assertEquals(stop, top)
        }
    }

    @Test
    fun aGrownSheetThatStaysDescribedGoesWhereTheFingerSendsIt() {
        val (rest, highest) = showGrown()
        assertEquals(rest, sent(window().height.value.roundToInt() * 3 / 4))
        heard(Dismissed(Id("Sheet")))
        for (close in listOf({ touch("No") }, { pressBack() })) {
            assertEquals(highest, sent(-rest.roundToInt()))
            close()
            heard(Dismissed(Id("Sheet")))
            settle()
            assertEquals(highest, top)
        }
    }

    /** Compose: a drag goes on under the finger while what it could scroll begins to fit. */
    @Test
    fun aSheetGrowsIfItsContentFitsOnlyTheHigherStopAndNotIfItFitsTheLower() {
        open = opened(rows = 12)
        val (rest, highest) = showGrown()
        assertEquals(rest, sent(400, "Row 103"))
        drag("Row 103", -150)
        finger { move(0, -400) }
        nextFrame()
        assertEquals(0f, gap)
        finger { lift() }
        settle()
        assertEquals(highest, top, 1f)
        open = opened()
        settle()
        assertTrue(top > rest)
    }

    /** Compose: what only a layout, a layer or a picture reads composes nothing anew. */
    @Test
    fun theSkinHearsHowFarASheetHasGrownAndIsAskedOnlyOnce() {
        showWatched()
        settle()
        val asked = ways.size
        fun grown() = ways.last().grown()
        val rest = top
        val way = rest - sent(-rest.roundToInt())
        sent(300)
        drag("Sheet", -(way * 0.4f).roundToInt())
        assertEquals(0.4f, grown(), 0.02f)
        finger { move(0, -(way * 0.2f).roundToInt()) }
        nextFrame()
        assertEquals(0.6f, grown(), 0.02f)
        assertEquals(asked, ways.size)
        finger { lift() }
        nextFrame()
        assertEquals(1f, grown())
        settle()
        touch("No")
        open = null
        val went = went(30)
        assertEquals(0f, grown())
        assertEquals(went.sorted(), went)
        assertTrue("$went", went[2] == 0f && went.last() > 0)
    }

    @Test
    fun aShortSheetFollowsWithoutAScrollBarAndASliderHasOnlyWhatGoesSideways() {
        skin = Glassy
        open = opened()
        showSheet()
        assertMoves(60, "Slider", 60)
        assertMoves(-34, "Slider", -100)
        val rest = top
        touch("Slider") {
            land()
            pull(-18)
            move(0, 60)
        }
        nextFrame()
        assertEquals(rest, top)
        touch("Slider") { up() }
        // The first finger leads until it is lifted, also from past the highest stop.
        drag("Slider", -300)
        bar.assertDoesNotExist()
        finger {
            move(0, 340)
            down(1, center)
            move(0, 50, finger = 1)
        }
        nextFrame()
        assertEquals(rest + 40, top, 2f)
        bar.assertDoesNotExist()
    }

    /** Compose: what a layer draws smaller keeps its lower edge while it is laid out higher. */
    @Test
    fun aSheetPulledPastItsHighestStopGetsTallerAndItsLowerEdgeStays() {
        showGrown()
        for (gives in listOf(listOf(7, 9, 9), listOf(21, 34, 60))) {
            for ((way, more) in listOf(50, 100, 300) zip gives) assertMoves(-more, "Sheet", -way)
            open = opened()
            settle()
        }
    }

    @Test
    fun aSheetClosesPastItsHalfAndComesBackIfItIsStillDescribed() {
        showSheet()
        val (rest, row) = top to bounds("Row 101").top
        val half = (box().height.value / 2).roundToInt()
        drag("Sheet", half - 9, up = true)
        heard()
        settle()
        drag("Sheet", half + 9, up = true)
        heard(Dismissed(Id("Sheet")))
        settle()
        assertEquals(rest, top)
        throws("Sheet", 90, 50)
        assertEquals(1, events.size)
        // A list that is held in a sheet that comes back does not go on.
        throws("Row 101", -30, 40)
        settle()
        assertEquals(rest, top)
        assertEquals(row, bounds("Row 101").top)
        // Another in its place is dismissed under its own id.
        open = opened(rows = 40, name = "Next")
        settle()
        drag("Next", half + 9, up = true)
        assertEquals(Dismissed(Id("Next")), events.last())
        open = null
        settle()
        pane.assertDoesNotExist()
    }

    /** Compose: what moves by itself gets one more frame before the recomposition that stops it. */
    @Test
    fun aSheetIsAtRestFromTheStartOrComesAndIsCaught() {
        val first = open
        showWatched()
        assertEquals(0f, went(90).max())
        for (words in listOf("Sheet", "Row 101")) for (next in listOf(first, null)) {
            open = null
            settle()
            open = first
            val before = went(9).last()
            touch(words) {
                down(center)
                moveBy(Offset(0f, 200f), 0)
            }
            val held = went(30).distinct().single()
            assertTrue(held > before)
            touch(words) { up() }
            open = next
            // The spring starts only with the second frame.
            val on = went(5)
            assertEquals("$on", held, on[1])
            assertEquals(4, on.distinct().size)
            assertEquals(next == null, on.last() > held)
        }
    }

    /**
     * How far from the ink, black or at [night] white, the pixel is that is nearest to it, around
     * [x] of the window from [top] to [bottom].
     */
    private fun PixelMap.pale(top: Dp, bottom: Dp, x: Float): Float {
        val middle = (width * x).toInt()
        val ink = if (night) 1f else 0f
        return rows(top, bottom).minOf { y ->
            (middle - 4..middle + 4).minOf { abs(this[it, y].luminance() - ink) }
        }
    }

    @Test
    fun whatScrollsFadesBelowTheEndsOfASheetAndIsCutInADialog() {
        showSheet()
        val each =
            listOf(PlainSkin to Kind.Sheet, PlainSkin to Kind.Dialog, GlassSkin to Kind.Dialog)
        for ((own, kind) in each) for (dark in listOf(false, true)) {
            skin = own
            night = dark
            open = filled("\u2588".repeat(4000)).opens(kind, action("Yes"))
            settle()
            fun seen(x: Float): List<Float> {
                val title = bounds("S")
                val (button, box) = bounds("Yes") to box()
                val middle = (title.bottom + button.top) / 2
                val all = picture()
                return listOf(
                    all.pale(box.top + 8.dp, title.bottom - 8.dp, x),
                    all.pale(middle - 9.dp, middle + 9.dp, x),
                    all.pale(button.top + 8.dp, button.bottom, x),
                    all.pale(button.top - 60.dp, button.top - 24.dp, x),
                )
            }
            val name = "$own $kind, night: $night"
            val still = seen(0.5f)
            // A gap is between the two buttons, and beside the words lies nothing.
            val beside = seen(0.03f)
            scrollBy(1000f)
            settle()
            val (above, middle, below) = seen(0.5f)
            if (kind == Kind.Sheet) {
                assertTrue(name, middle < above && above < still[0])
                assertTrue(name, middle < below && below < beside[2])
                // Its blur may round the glass there by a level.
                assertArrayEquals(name, beside.toFloatArray(), seen(0.03f).toFloatArray(), 0.01f)
            } else assertEquals(name, listOf(still[0], still[2]), listOf(above, below))
            scrollBy(100_000f)
            settle()
            // The last line is clear of the buttons, and as strong as any.
            val gap = if (kind == Kind.Sheet) seen(0.03f)[2] else still[2]
            assertEquals(name, listOf(gap, middle), seen(0.5f).drop(2))
            open = null
            settle()
        }
    }

    /** A sheet with this many lines of words, which leave most of the glass free. */
    private fun words(lines: Int) =
        filled(List(lines) { "Words on end" }.joinToString("\n")).opens(Kind.Sheet)

    private fun filled(words: String) =
        Screen(
            Id("S"),
            "S",
            content = listOf(ElementList(Id("List"), listOf(Text(Id("words"), words)))),
        )

    /** The pictures with sharp edges and with soft ones, each after it was made [ready]. */
    private fun pictures(ready: () -> Unit) =
        listOf(Sharp, GlassSkin).map {
            skin = it
            settle()
            ready()
            settle()
            picture()
        }

    /** The edge below the bar has its line where the buttons end. */
    private fun line() = named("No").end()

    /** Where this ends as it is seen. Its unclipped bounds have the size from before its scale. */
    private fun SemanticsNodeInteraction.end() = with(compose.density) { seen().bottom.toDp() }

    /** That the words are softer in the second of two pictures the nearer they are to the bar. */
    private fun List<PixelMap>.assertSofter() {
        val line = line()
        val (near, far) = left(line - 16.dp, line) to left(line, line + 16.dp)
        assertTrue("$near $far", near < far && far < 1)
    }

    /** How light the darkest of the words is between two heights, beside the button. */
    private fun PixelMap.ink(from: Dp, to: Dp) =
        rows(from, to).minOf { y -> (width / 6 until width / 4).minOf { this[it, y].green } }

    /** That in two pictures the glass beside the words is the same, but for two rounded levels. */
    private fun List<PixelMap>.assertGlass() {
        val (sharp, soft) = this
        for (y in rows(bounds("S").top, pane.end())) {
            for (x in sharp.width / 2..sharp.width * 3 / 4) {
                assertEquals("$x $y", sharp[x, y].green, soft[x, y].green, 2.5f / 255)
            }
        }
    }

    /** Needs what a blur by pixel needs: Android 13, and no wish for solid surfaces. */
    @Test
    fun wordsInASheetAreSofterAndWeakerAtItsBarAndTheGlassIsNot() {
        open = words(500)
        showSheet(rows(0..99))
        scrollBy(2000f)
        val pictures = pictures {}
        val line = line()
        pictures.assertSofter()
        pictures.assertGlass()
        pictures.assertSame(line + 17.dp, pane.end())
        val (near, far) =
            pictures.last().run { ink(line - 16.dp, line) to ink(line + 54.dp, line + 70.dp) }
        assertTrue("$near $far", near > far + 0.2f)
        // Compose tells an edge also of a finger that the list did not take. This one leads a sheet
        // on its way back, and is still down in the picture.
        pane.performTouchInput { down(center) }
        pictures {
            pane.performTouchInput { lift() }
            drag("S", 60, up = true)
            pane.performTouchInput {
                down(center)
                repeat(9) { move(0, 15) }
            }
        }
            .assertSofter()
    }

    /** Compose measures and draws the glass anew, and has to show it in what the edge has kept. */
    @Test
    fun aSheetThatGrowsHasItsNewGlassInItsEdge() {
        showSheet(rows(0..99))
        val pictures = pictures {
            open = words(3)
            settle()
            open = words(500)
            settle()
            scrollBy(2000f)
        }
        pictures.assertSofter()
        pictures.assertGlass()
        // Without the glass below them, the soft words would not hide the sharp ones.
        val (sharp, soft) = pictures.map { it.ink(line() - 16.dp, line()) }
        assertTrue("$sharp $soft", sharp < soft)
    }
}

class GlassMenuTest : Shown() {
    /** What lies below its menus is seen. */
    private val unseen = Watched(drawn = false)

    private fun place(words: String) = named(words, alone = true).seen()

    /** A choice that shows its option [first] until another is chosen. */
    private fun showChoice(first: Int, skin: Skin) =
        show({ skin }) {
            page(choice.copy(chosen = (events.lastOrNull() as? Chosen)?.place ?: first))
        }

    /** How far the darkest pixel in this box is from the lightest. */
    private fun Rect.contrast(): Float {
        val all = compose.onRoot().captureToImage()
        val box = all.toPixelMap(left.toInt(), top.toInt(), width.toInt(), height.toInt())
        val tones = box.buffer.map { Color(it).luminance() }
        return tones.max() - tones.min()
    }

    /** Compose lays out and places a size that travels in the same frame. */
    @Test
    fun aMenuHangsFromOneEdgeInEveryFrameWhileItsItemsChange() {
        var count by mutableStateOf(9)
        show {
            val menu = List(count) { action("Item $it".repeat(1 + 9 / count)) }
            val rows = List(13) { action("Row $it").copy(menu = menu) }
            val bar = Toolbar(Id("Bar"), rows.take(1))
            pageOf(list(rows.drop(1)), bar = bar)
        }
        for (own in listOf(PlainSkin, GlassSkin)) for (side in LayoutDirection.entries) {
            skin = Watched(own = own)
            direction = side
            // Below its button or over it, below a row, and above one.
            for (place in listOf(0, 6, 12)) {
                tap("Row $place")
                val boxes =
                    listOf(9, 2, 30, 9).flatMap {
                        count = it
                        List(40) {
                            frames(1)
                            compose.onNodeWithTag("watched").seen()
                        }
                    }
                fun places(edge: (Rect) -> Float) = boxes.distinctBy(edge).size
                assertEquals(1, places(if (place == 12) Rect::bottom else Rect::top))
                assertEquals(1, minOf(places(Rect::left), places(Rect::right)))
                assertTrue(places(Rect::height) > 30)
                pressBack()
                startClock()
            }
        }
    }

    @Test
    fun onlyAMenuThatScrollsHasAScrollBarAndNoFingerTakesItsThumb() {
        show({ Glassy }) { pageOf(list(listOf(owner("Row"), choice))) }
        fun slide(words: String, way: Int) {
            touch(words) {
                down(center)
                move(0, way)
            }
            frames(1)
        }
        tap("Row")
        slide("Copy", -60)
        bar.assertDoesNotExist()
        touch("Copy") { up() }
        startClock()
        pressBack()
        tap("Option 15")
        slide("Option 15", -60)
        val menu = bounds("Option 15")
        val before = barAt()
        assertTrue(barBox().right <= menu.right)
        touch("Option 15") { up() }
        pullBar(40)
        frames(1)
        // The finger has the entries, so the thumb goes the other way.
        assertTrue(barAt() < before)
        assertEquals(3f, barBox().width.value, 0.5f)
    }

    @Test
    fun aMenuOfTheGlassSkinTakesWhatItGrowsOutOf() {
        val buttons = toolbar(listOf(owner("Button")))
        val bar = Toolbar(Id("Bar"), listOf(owner("In the header")))
        val section = Section(Id("Section"), listOf(owner("In a section")))
        skin = unseen
        show { pageOf(buttons, list(listOf(owner("Row"), choice)), section, bar = bar) }
        for (name in listOf("In the header", "Button", "Row", "Option 15", "In a section")) {
            val place = place(name)
            val before = place.contrast()
            touch(name)
            frames(3)
            assertEquals(name, 0f, place.contrast(), before / 4)
            startClock()
            assertEquals(name, 0f, place.contrast(), before / 4)
            pressBack()
            assertEquals(name, before, place.contrast(), before / 10)
        }
        // A skin that takes nothing leaves the row where it is, on a page that is dimmed.
        skin = Watched(drawn = false, solid = true)
        for (name in listOf("Row", "In a section")) {
            val place = place(name)
            val before = place.contrast()
            tap(name)
            assertFalse(name, compose.onNodeWithTag("watched").seen().overlaps(place))
            assertTrue(name, place.contrast() > before / 2)
            pressBack()
        }
    }

    @Test
    fun theGrayOfAMenuComesInItsPlaceAndTurnsRoundOnItsWayWithoutAJump() {
        fun row(top: Float) = Rect(0f, top, 900f, top + 100)
        var goal by mutableStateOf<Rect?>(null)
        compose.setContent {
            val look = Appearance(Tone.Light, solid = false, rememberGraphicsLayer())
            val slides = GlassSkin.roams(Kind.Menu)!!
            val page = Modifier.fillMaxSize().background(Color.White)
            Box(with(slides) { page.look({ goal }, look) })
        }
        fun tops(next: Rect?, count: Int): List<Int> {
            goal = next
            return (1..count).mapNotNull {
                frames(1)
                val pixels = picture()
                (0 until pixels.height).find { pixels[450, it] != Color.White }
            }
        }
        assertEquals(listOf(500), tops(row(500f), 9).distinct())
        val way = tops(row(900f), 5)
        val back = tops(row(500f), 60)
        // The speed it has takes it on for a moment.
        assertTrue(back[0] > way.last())
        assertTrue((way + back).zipWithNext().all { (last, next) -> abs(next - last) < 100 })
        assertEquals(listOf(500), tops(null, 17).distinct())
        // It comes in its place too where the last one is nearly gone.
        assertEquals(listOf(900), tops(row(900f), 9).distinct())
    }

    /** Only where it is solid, for glass is brighter around a finger. */
    @Test
    fun theGrayOfAHeldTitleIsThatOfAHeldItem() {
        skin = Watched(solid = true)
        show { page(owner("Row")) }
        tap("Row")
        tap("More")
        /** The color in the middle, and where it begins and ends at [x], below the top. */
        fun gray(words: String, x: Dp) =
            with(compose.density) {
                val box = bounds(words)
                touch(words) { down(center) }
                clock.advanceTimeBy(1000)
                val held = picture()
                finger { cancel() }
                val all = rows(box.top, box.bottom).map { held[(box.left + x).roundToPx(), it] }
                val color = all[all.size / 2]
                color to listOf(all.indexOf(color), all.lastIndexOf(color)).map { it.toDp().value }
            }
        // In the round corner, and between the words and the arrow.
        for (x in listOf(13.dp, 125.dp)) {
            val (color, places) = gray("Move", x)
            val (ours, lies) = gray("More", x)
            assertEquals(color, ours)
            for ((item, title) in places zip lies) assertEquals("$x", item + 10, title, 1f)
        }
    }

    private val button = pageOf(toolbar(listOf(owner("Button"))))

    /** What can interrupt the way of a menu. In the header its button shares its glass. */
    private inner class Interrupted {
        var from = ""
        val ways = mutableMapOf<Source, Way>()
        val own = Watched { way -> way.source?.let { ways[it] = way } }
        var skin by mutableStateOf<Skin>(own)
        var screen by mutableStateOf(button)

        /** Whether the first menu has its button in each frame, and where it ends then. */
        val taken = mutableListOf<Boolean>()
        val ends = mutableListOf<Offset>()

        private fun group(names: List<String>): PageGroup =
            if (from == "value")
                ElementList(
                    Id("Values"),
                    names.map { Choice(Id(it), it, listOf("Value", "More"), 0) },
                )
            else toolbar(names.map { owner(it).copy(image = bin) })

        fun app(
            tab: String = "One",
            names: List<String> = listOf("Button", "Other"),
            opens: Presentation? = null,
        ): Screen {
            val group = listOf(group(names)).filter { names.isNotEmpty() }
            val header = group.filterIsInstance<Toolbar>().filter { from == "header" }
            val content = group - header + rows(0..99)
            return tabs(tab, Screen(Id(tab), "Page", header, content, opens = opens))
        }

        fun tap(words: String) = place(words).center.let { finger { click(it) } }

        fun isOpen() = ways.values.any { it.goal() == 1f }

        /** Looks at each of so many frames, but draws only the last, for a phone takes its time. */
        fun watch(count: Int) =
            // From another thread a place may be one that Compose is just working out.
            compose.runOnIdle {
                repeat(count) {
                    clock.advanceTimeByFrame()
                    for ((source, way) in ways.entries.take(1)) {
                        taken += source.taken
                        if (way.goal() == 0f && source.taken) ends += way.other()!!.center
                    }
                }
            }

        /** What opens lies over the menu. In the glass skin a sheet has signs for its answers. */
        fun brings(kind: Kind) {
            screen = app(opens = opened(kind))
            watch(9)
            compose
                .onAllNodes(hasTestTag("watched") or hasText("Slider"), true)
                .onLast()
                .assertTextEquals("Slider")
        }

        val cases =
            listOf<() -> Unit>(
                {
                    repeat(5) {
                        tap("Button")
                        frames(2)
                    }
                },
                { tap("Other") },
                { tap("More") },
                {
                    brings(Kind.Sheet)
                    events.clear()
                    tap("OK")
                    heard(Tapped(Id("OK")))
                },
                { brings(Kind.Dialog) },
                { screen = app("The second tab", emptyList()) },
                {
                    screen = app("The second tab", emptyList())
                    frames(5)
                    screen = app()
                },
                { screen = app(opens = further("Next")) },
                { screen = app(names = listOf("Other")) },
                { if (!isOpen()) scrollTo(50) },
                { night = true },
                { skin = PlainSkin },
                { skin = Watched(solid = true, told = own.told) },
                { screen = app(names = emptyList()) },
            )

        /** Case [at], so many frames after the menu began to open or, below zero, to close. */
        fun walk(at: Int, count: Int) {
            skin = own
            night = false
            screen = app()
            frames(1)
            scrollTo(0)
            // The button of the last one is in a sheet, which closes.
            if (at == cases.lastIndex)
                screen =
                    app(
                        names = emptyList(),
                        opens = pageOf(group(listOf("Button"))).opens(Kind.Sheet),
                    )
            watch(60)
            ways.clear()
            tap("Button")
            if (count < 0) {
                watch(100)
                pressBack()
            }
            watch(abs(count))
            taken.clear()
            taken += true
            ends.clear()
            cases[at]()
            repeat(9) { watch(1) }
            assertEquals(ways.size, ways.keys.distinctBy { it.picture }.size)
            repeat(3) {
                watch(100)
                if (isOpen()) pressBack()
            }
            assertTrue(ends.zipWithNext().all { (last, next) -> (next - last).getDistance() < 100 })
            assertEquals(1, taken.zipWithNext().count { it == true to false })
            compose.onNodeWithTag("watched").assertDoesNotExist()
        }
    }

    @Test
    fun aMenuEndsAtItsButtonWithoutAJumpWhateverInterruptsIt() {
        val way = Interrupted()
        show({ way.skin }) { way.screen }
        for (from in listOf("list", "header", "value")) for (at in way.cases.indices) {
            way.from = from
            for (count in listOf(1, 12, 100, -1, -12)) {
                runCatching { way.walk(at, count) }
                    .onFailure { throw AssertionError("Case $at, $from, $count", it) }
            }
        }
    }

    @Test
    fun aMenuOfASheetStartsOnItsRowAsThatIsSeen() {
        lateinit var way: Way
        skin = Watched { way = it }
        show { pageOf(opens = opened()) }
        val row = named("Menu").seen()
        tap("Menu")
        compose.runOnIdle { assertEquals(row, way.other()) }
    }

    @Test
    fun aMenuOfAValueFliesHomeToALongerOne() {
        lateinit var way: Way
        showChoice(9, Watched { way = it })
        tap("Choice")
        stopClock()
        tap("Option 10")
        frames(9)
        assertTrue(way.source!!.taken)
        val lands = way.other()!!
        startClock()
        val words = place("Option 10")
        val room = with(compose.density) { Offset(12.dp.toPx(), 7.dp.toPx()) }
        assertEquals(words.left - room.x, lands.left, 1f)
        assertTrue(lands.top <= words.top - room.y + 1 && lands.bottom >= words.bottom + room.y - 1)
    }

    @Test
    fun aButtonClosesItsMenuThatHasHardlyLeftItAndOpensOneAgainThatCloses() {
        show({ GlassSkin }) { button }
        val at = place("Button").center
        stopClock()
        for ((frames, chosen) in
            listOf(2 to listOf<Event>(), 60 to listOf(Tapped(Id("Button copy"))))) {
            for (next in listOf(frames, 3, 60)) {
                finger { click(at) }
                frames(next)
                if (next == 3) lacks("Copy") else has("Copy")
            }
            heard(*chosen.toTypedArray())
            pressBack()
            frames(60)
        }
    }

    /**
     * Compose gives a touch to the upper one of two that lie over each other if anything there
     * takes one, and ends it with that.
     */
    @Test
    fun aMenuThatClosesLeavesEveryTouchToWhatLiesBelowUntilItTurnsRound() {
        show {
            // So long that the last item lies over a row.
            val button = owner("Button").run { copy(menu = List(2) { action("Item $it") } + menu) }
            pageOf(toolbar(listOf(button)), list(actions(0..39)))
        }
        val cases = listOf(PlainSkin to 1, PlainSkin to 4, GlassSkin to 1, GlassSkin to 40)
        for ((own, count) in cases) {
            skin = Watched(own = own)
            frames(60)
            val button = place("Button").center
            val rows =
                (0..9).associate {
                    Id("Row $it") to named("Row $it").seen()
                }
            fun close() {
                pressBack()
                frames(count)
                compose.onAllNodesWithTag("watched").onFirst().assertExists()
            }
            finger { click(button) }
            frames(60)
            // In the glass skin nothing lies below the first of them.
            val items = listOf("Item 1", "More").map { place(it).center }
            val item = items.last()
            close()
            for (at in items) finger { click(at) }
            val below = items.mapNotNull { at -> rows.keys.find { at in rows.getValue(it) } }
            heard(*below.map(::Tapped).toTypedArray())
            finger { click(button) }
            frames(60)
            // This finger does nothing more, also when the menu turns round.
            val first = place("Item 0").center
            finger { down(1, first) }
            close()
            finger { click(button) }
            frames(1)
            finger { up(1) }
            // That of the plain skin has to grow again before a finger finds its rows.
            if (own == PlainSkin) frames(60)
            // The row also answers under a submenu that closes.
            repeat(2) {
                finger { click(item) }
                frames(60)
                has("Move")
                pressBack()
                frames(count)
            }
            finger { down(1, first) }
            close()
            // It keeps the page when the other one lifts, and when the menu is gone.
            finger { down(2, item) }
            frames(2)
            finger { up(1) }
            frames(60)
            finger {
                repeat(9) { move(0, -20, 2) }
                up(2)
            }
            frames(60)
            assertTrue(place("Row 9").top < rows.getValue(Id("Row 9")).top)
            heard()
            scrollTo(0)
        }
    }

    /** Compose ends a gesture with its node, and then nothing would let go of the glass. */
    @Test
    fun theGlassOfAMenuThatClosesLetsGoOfTheFingerThatWasOnIt() {
        show({ GlassSkin }) { button }
        val at = place("Button").center
        tap("Button")
        val before = picture().buffer
        val copy = place("Copy").center
        frames(0)
        finger {
            down(1, copy)
            moveBy(1, Offset(0f, 200f))
        }
        frames(9)
        pressBack()
        frames(9)
        finger { click(at) }
        finger { up(1) }
        startClock()
        assertArrayEquals(before, picture().buffer)
    }

    /** All glass shares its program, and Android keeps in that what the last flight told it. */
    @Test
    fun aMenuThatFlewStandsAsOneThatGrew() {
        show { pageOf(toolbar(listOf(owner("Button"))), list(listOf(choice))) }
        for (name in listOf("Button", "Choice")) {
            val (grew, flew) =
                listOf(Watched(alone = true), Watched()).map {
                    skin = it
                    touch(name)
                    if (!it.alone) {
                        frames(5)
                        picture()
                        startClock()
                    }
                    val pixels = picture().buffer
                    pressBack()
                    pixels
                }
            assertArrayEquals(name, grew, flew)
        }
    }

    /** Compose gives what draws the flight the new size of what it lies on. */
    @Test
    fun aMenuWithNewItemsFliesHomeAsOneThatOpenedWithThem() {
        var count by mutableStateOf(2)
        show({ GlassSkin }) {
            val button = action("Button").copy(menu = List(count) { action("Item $it") })
            pageOf(toolbar(listOf(button)))
        }
        val (same, new) =
            listOf(2, 9).map {
                startClock()
                count = it
                tap("Button")
                count = 2
                compose.waitForIdle()
                frames(0)
                pressBack()
                frames(9)
                picture().buffer
            }
        assertArrayEquals(same, new)
    }

    @Test
    fun aSolidMenuAnswersAlsoWhereItLiesOverItsButton() {
        skin = Watched(solid = true)
        show { button }
        val at = place("Button").center
        tap("Button")
        finger { click(at) }
        heard(Tapped(Id("Button copy")))
    }

    @Test
    fun aNewValueIsWholeWhenTheMenuOfTheGlassSkinHasClosed() {
        showChoice(15, unseen)
        val place = place("Option 15")
        val before = place.contrast()
        tap("Choice")
        stopClock()
        tap("Option 14")
        nextFrame()
        assertEquals(0f, place.contrast(), before / 4)
        startClock()
        assertEquals(place.width, place("Option 14").width, 2f)
        assertEquals(before, place.contrast(), before / 10)
    }

    /**
     * A layer shows wherever Compose draws it what it got last, and so below all that covers it. It
     * is as large as what draws it, and a sheet is drawn smaller than it is. Compose lets go of the
     * picture of a page with that, and the glass of the menu draws it.
     */
    @Test
    fun aMenuThatClosesHidesNothing() {
        val values = list(List(2) { choice.copy(id = Id("Choice $it"), chosen = it) })
        val tiles = Section(Id("Section"), List(30) { owner("Tile $it") })
        fun app(tab: String, content: PageGroup, opens: Presentation? = null) =
            tabs(tab, Screen(Id(tab), tab, content = listOf(content), opens = opens))
        var screen by mutableStateOf(app("One", tiles))
        show({ GlassSkin }) { screen }
        val all = compose.onRoot().seen()
        fun assertSeen(
            before: Screen,
            button: String,
            box: Rect = all,
            after: Int = 16,
            comes: () -> Unit,
        ) {
            val (never, closes) =
                listOf(false, true).map { opens ->
                    // Closes what the last one opened.
                    screen = pageOf()
                    compose.waitForIdle()
                    screen = before
                    if (opens) named(button).performSemanticsAction(SemanticsActions.OnClick)
                    compose.waitForIdle()
                    frames(1)
                    if (opens) pressBack()
                    nextFrame(2)
                    comes()
                    nextFrame(after)
                    picture().also { clock.autoAdvance = true }
                }
            for (y in box.top.toInt() until box.bottom.toInt()) {
                for (x in box.left.toInt() until box.right.toInt()) {
                    assertEquals(button, never[x, y].green, closes[x, y].green, 0.01f)
                }
            }
        }
        val tab = place("The second tab")
        val tile = (0..29).first { named("Tile $it").seen().overlaps(tab) }
        assertSeen(screen, "Tile $tile", tab) {}
        val page = app("One", values)
        assertSeen(page, "Option 0") { screen = app("One", values, further("Next")) }
        assertSeen(page, "Option 0") { screen = app("The second tab", tiles) }
        assertSeen(page, "Option 1", after = 30) { tap("Option 0") }
        // A value that is built anew is there in its first frame.
        val further =
            app("One", tiles, Further(Screen(Id("Next"), "Next", content = listOf(values))))
        assertSeen(further, "Option 0", after = 1) {
            screen = app("One", tiles)
            nextFrame(35)
            screen = further
        }
        fun bar(vararg names: String) =
            pageOf(bar = Toolbar(Id("Bar"), names.map { owner(it).copy(image = bin) }))
        assertSeen(bar("New", "Same"), "New", after = 45) { screen = bar("Same") }
        screen = pageOf(opens = opened())
        assertSeen(screen, "Menu", place("Menu"), after = 28) {}
    }
}

class NoticeTest : Shown() {
    private val deleted = Notice(Id("Deleted"), "Deleted", action("Undo"))

    private val answers = Notice(deleted.id, deleted.title, deleted.action, answers = true)

    private var notice by mutableStateOf<Notice?>(deleted)

    private val stays = PlainSkin.motion.noticeStays.inWholeMilliseconds

    /** A phone that is set to give twice the time to act. */
    private val patient =
        object : AccessibilityManager {
            override fun calculateRecommendedTimeoutMillis(
                originalTimeoutMillis: Long,
                containsIcons: Boolean,
                containsText: Boolean,
                containsControls: Boolean,
            ) = if (containsControls) 2 * originalTimeoutMillis else originalTimeoutMillis
        }

    private fun showNotice() = compose.setContent {
        CompositionLocalProvider(LocalAccessibilityManager provides patient) {
            val rows = list(List(60) { owner("Row $it") })
            val page = pageOf(rows, opens = open)
            val app = tabs("One", page)
            Renderer(
                Screen(app.id, app.title, navigation = app.navigation, notice = notice),
                Marked,
                pictures,
                "Back",
            ) {
                events += it
            }
        }
    }

    /** What is said by itself. */
    private val spoken =
        compose.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        )

    private fun said() = spoken.getUnclippedBoundsInRoot()

    /** Where the notice is, also while it leaves and is not read. */
    private fun at() =
        compose.onNodeWithTag("${Kind.Notice}").getUnclippedBoundsInRoot().run {
            Offset(left.value, top.value)
        }

    /**
     * Slides a finger by each of [steps] in dp, and looks where the notice is. It starts on
     * [words], or [from] dp below their middle.
     */
    private fun slide(
        vararg steps: Pair<Int, Int>,
        stops: Boolean = true,
        words: String = "Undo",
        from: Int = 0,
    ): Offset {
        settle()
        stopClock()
        touch(words) {
            down(center + Offset(0f, from.dp.toPx()))
            for ((x, y) in steps) move(x, y)
        }
        if (stops) clock.advanceTimeBy(100)
        nextFrame()
        return at()
    }

    private fun settle() {
        startClock()
        compose.waitForIdle()
    }

    private fun pass(time: Long, vararg heard: String) {
        compose.waitForIdle()
        clock.advanceTimeBy(time)
        assertEquals(heard.map { Dismissed(Id(it)) }, events.toList())
    }

    @Test
    fun theTimeOfANoticeCountsOnceAndAnotherHasItsOwn() {
        showNotice()
        pass(stays)
        notice = Notice(deleted.id, "In other words", deleted.action)
        pass(stays / 2)
        pass(stays, "Deleted")
        notice = Notice(Id("Next"), "Next")
        pass(stays * 2, "Deleted", "Next")
    }

    @Test
    fun aNoticeBlocksNothingAndHidesNeitherTheTabsNorTheEndOfThePage() {
        showNotice()
        assertTrue(said().bottom < bounds("One").top)
        tap("One")
        scrollBy(100_000f)
        assertTrue(bounds("Row 59").bottom <= said().top)
        assertTrue(barBox().bottom <= said().top)
        // Back brings the page to its top.
        pressBack()
        tap("Undo")
        tap("Row 1")
        has("Copy")
        heard(Tapped(Id("One")), Tapped(Id("Undo")))
    }

    @Test
    fun aNoticeHasTheSidesOfWhatFloatsBelowItInEachSkin() {
        val page = pageOf(floats = listOf(list(actions(0..0))), notice = deleted)
        val app =
            Screen(Id("app"), "App", navigation = tabs("One", page).navigation, notice = deleted)
        var screen by mutableStateOf(page)
        show { screen }
        for (own in listOf(PlainSkin, GlassSkin)) for (shown in listOf(page, app)) {
            skin = own
            screen = shown
            val (floats, said) = bounds("Row 0") to said()
            assertNear(floats.left, said.left)
            assertNear(floats.right, said.right)
        }
    }

    @Test
    fun whatOpensLiesOverANoticeInThePlaceItHasWithoutOne() {
        showNotice()
        val undo = bounds("Undo").run { DpOffset((left + right) / 2, (top + bottom) / 2) }
        val ways =
            listOf(
                "OK" to { open = opened(rows = 40) },
                "OK" to { open = opened(Kind.Dialog, 40) },
                "Copy" to
                    {
                        scrollBy(100_000f)
                        tap("Row 59")
                    },
            )
        for ((name, opens) in ways) {
            opens()
            lacks("Undo")
            val rests = bounds(name)
            for (next in listOf(null, deleted)) {
                notice = next
                assertEquals(rests, bounds(name))
            }
            finger { click(undo.run { Offset(x.toPx(), y.toPx()) }) }
            assertFalse(Tapped(Id("Undo")) in events)
            open = null
        }
    }

    @Test
    fun theButtonOfANoticeStaysWhileItsWordsScroll() {
        val words = "word ".repeat(2000)
        notice = Notice(deleted.id, words, deleted.action)
        showNotice()
        val button = bounds("Undo")
        scrollBy(100f, list = 1)
        assertTrue(bounds(words).top < said().top)
        assertEquals(button, bounds("Undo"))
    }

    @Test
    fun theTimeOfANoticeStandsStillWhileSomethingIsOpen() {
        open = opened()
        showNotice()
        pass(stays * 3)
        open = null
        pass(stays)
        tap("Row 1")
        pass(stays * 3)
        pressBack()
        pass(stays / 2)
        pass(stays, "Deleted")
    }

    @Test
    fun aNoticeFollowsAFingerAndLeavesTheWayItWasSentFarOrFastEnough() {
        notice = answers
        showNotice()
        val rests = at()
        // On the button, on the words, which answer too, and beside both.
        val ways = mapOf(0 to (-1 to 0), -45 to (1 to 0), 32 to (0 to 1))
        for ((from, to) in ways) for (third in listOf(15, 17)) {
            val step = (third + slop / 3).roundToInt()
            val (x, y) = to
            val way = Offset(x.toFloat(), y.toFloat())
            val held = slide(*Array(3) { x * step to y * step }, stops = third == 17, from = from)
            assertEquals(0f, (rests + way * (3 * step - slop) - held).getDistance(), 1f)
            touch("Undo") { up() }
            heard(Dismissed(deleted.id))
            notice = null
            nextFrame(5)
            val gone = at() - held
            assertTrue("$gone", gone.x * x + gone.y * y > 0)
            settle()
            events.clear()
            notice = answers
            assertEquals(rests, at())
        }
        // Further down than it is high.
        notice = Notice(Id("Next"), "Next")
        val held = slide(*Array(4) { 0 to 30 }, words = "Next")
        touch("Next") { up() }
        notice = null
        nextFrame(5)
        assertTrue(at().y > held.y)
    }

    @Test
    fun aButtonShowsAtOnceUnlessSomethingCouldTakeItsFinger() {
        var rows by mutableStateOf(0)
        val heard = mutableListOf<Interaction>()
        skin = Hearing(heard)
        val high = action("High").copy(subtitle = "word ".repeat(100))
        val notice = Notice(Id("Notice"), "Notice", action("Undo"), answers = true)
        show {
            pageOf(list(listOf(high) + texts(0 until rows)), notice = notice)
        }
        fun assertShows(atOnce: Boolean, words: String) {
            compose.waitForIdle()
            stopClock()
            heard.clear()
            touch(words) { down(bottomCenter - Offset(0f, 4.dp.toPx())) }
            nextFrame()
            assertEquals(words, atOnce, heard.isNotEmpty())
            startClock()
            touch(words) {
                move(0, -40)
                up()
            }
        }
        assertShows(true, "High")
        heard(Tapped(high.id))
        assertShows(false, "Notice")
        assertShows(false, "Undo")
        rows = 60
        assertShows(false, "High")
        heard()
    }

    @Test
    fun aNoticeComesBackFromAShortSlideAndDoesNotGoUp() {
        showNotice()
        val rests = at()
        assertEquals(rests, slide(5 to 0))
        touch("Undo") { cancel() }
        assertEquals(40 - slop, (slide(20 to 0, 20 to 0) - rests).x, 1f)
        touch("Undo") { up() }
        slide(60 to 0, -9 to 0, stops = false)
        touch("Undo") { up() }
        slide(60 to 0)
        touch("Undo") { cancel() }
        assertEquals(rests, slide(0 to -20))
        touch("Undo") { up() }
        settle()
        assertEquals(rests, at())
        heard()
    }

    @Test
    fun theTimeOfANoticeWaitsForEveryFingerAndThenCountsWhole() {
        showNotice()
        pass(stays)
        touch("Deleted") { down(0, center) }
        pass(stays * 2)
        touch("Deleted") {
            down(1, center)
            up(0)
        }
        pass(stays * 2)
        touch("Deleted") { up(1) }
        pass(stays * 3 / 2)
        pass(stays, "Deleted")
    }

    @Test
    fun aNoticeCanAnswerATapAndAScreenReaderCanSendItAway() {
        notice = answers
        showNotice()
        tap("Deleted")
        tap("Undo")
        spoken.performSemanticsAction(SemanticsActions.Dismiss)
        heard(Tapped(deleted.id), Tapped(Id("Undo")), Dismissed(deleted.id))
    }
}
