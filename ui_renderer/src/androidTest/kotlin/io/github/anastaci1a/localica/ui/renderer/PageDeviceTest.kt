package io.github.anastaci1a.localica.ui.renderer

import android.content.res.Configuration
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Dialog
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

internal fun page(vararg elements: Element) = pageOf(list(elements.asList() + texts(0..99)))

internal fun list(elements: List<Element>) = ElementList(Id("List"), elements, "List title")

internal fun toolbar(actions: List<Action>) = Toolbar(Id("Toolbar"), actions, "Toolbar title")

internal fun action(name: String) = Action(Id(name), name)

internal fun buttons(names: List<String>) = toolbar(names.map(::action))

internal fun texts(places: IntRange) = places.map { Text(Id("$it"), "Row $it") }

internal fun rows(places: IntRange) = list(texts(places))

internal fun actions(places: IntRange) = places.map { action("Row $it") }

internal val bin = Icon("delete")

internal fun sign(name: String) = Action(Id(name), name, bin)

internal val choice = Choice(Id("Choice"), "Choice", (0..29).map { "Option $it" }, chosen = 15)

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

internal fun switch(on: Boolean) = Switch(Id("Switch"), "Switch", on)

internal val slider = Slider(Id("Slider"), "Slider", 0.5f, Sort.Level)

/** Each is at its end, which lies below the scroll thumb. */
private val sliders =
    page(*Array(60) { slider.copy(id = Id("a$it"), value = 1f, sort = Sort.Value) })

internal fun Screen.opens(kind: Kind, confirm: Action? = action("OK")) =
    if (kind == Kind.Sheet) Sheet(this, "No", confirm) else Dialog(this, "No", confirm)

internal fun assertNear(expected: Float, found: Dp) = assertEquals(expected, found.value, 1f)

internal fun assertNear(expected: Dp, found: Dp) = assertNear(expected.value, found)

internal val bothKinds = listOf(Kind.Sheet, Kind.Dialog)

internal fun opened(
    kind: Kind = Kind.Sheet,
    rows: Int = 0,
    name: String = "$kind",
    opens: Presentation? = null,
): Presentation {
    val content = listOf(list(texts(100..99 + rows) + owner("Menu") + slider))
    return Screen(Id(name), name, content = content, opens = opens).opens(kind)
}

internal fun further(name: String, opens: Presentation? = null): Presentation {
    val rows = list(actions(0..99))
    return Further(Screen(Id(name), name, content = listOf(rows), opens = opens))
}

internal fun SemanticsNode.words() = buildList {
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
internal fun TouchInjectionScope.land() = down(percentOffset(1f, 0.7f) - Offset(24.dp.toPx(), 0f))

/** Moves a finger sideways past the touch slop, and then by [x] dp. */
internal fun TouchInjectionScope.pull(x: Int) =
    moveBy(Offset(x.dp.toPx() + viewConfiguration.touchSlop * x.sign, 0f))

internal fun TouchInjectionScope.move(x: Int, y: Int, finger: Int = 0) =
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
internal class Watched(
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

/** Only a frame of the window has a page measured, and Robolectric draws none by itself. */
interface Measures : Phone

/** Only a GPU draws the corners of a round rectangle apart from its middle. */
interface Corners : Phone

/** Compose builds no line ahead of the page in Robolectric. */
interface LinesAhead : Phone

/** The glass skin, with the thumbs of its scroll bar and of a switch and its check mark tagged. */
internal val Glassy = GlassSkin.changed { kind, context ->
    when (kind) {
        Kind.ScrollThumb,
        Kind.ChoiceMark -> copy(material = Marked.recipe(kind, context).material)
        Kind.SwitchThumb -> copy(material = Tagged(material!!, "$kind"))
        else -> this
    }
}

/** The glass skin, with edges that do not blur. */
internal object Sharp : Skin by GlassSkin {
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

class BarsDeviceTest : Shown() {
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
        fun assertLie(above: PageGroup, width: Float, step: Float) {
            floats = listOf(above)
            for (at in 0 until count) {
                val tab = bounds("Tab $at")
                assertNear(width, tab.width)
                assertNear(middle + (at - 1) * step, (tab.left + tab.right) / 2)
            }
        }
        // The reading of iOS 26 for this width.
        assertLie(buttons(listOf("Loose")), width = 94f, step = 86f)
        assertLie(list(listOf(action("Player"))), width = 124f, step = 114f)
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
    fun aPageComesBackWithTheLookItWasTurningTo() {
        skin = over(black)
        var covered by mutableStateOf(false)
        show {
            val opens = if (covered) further("Next") else null
            Screen(Id("first"), "First", opens = Further(pageOf(rows(0..99), opens = opens)))
        }
        stopClock()
        scrollTo(50)
        // Robolectric draws only for a picture, and its time passes only in a sleep.
        picture()
        val title = all.last().title
        compose.waitUntil(10_000) {
            SystemClock.sleep(16)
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

    @Test
    fun aSwitchHasNoHardEdgeInItsLensOnTheWayAndLeavesNothingBehind() {
        show({ GlassSkin }) { page(switch(true)) }
        fun row() = named("Switch").captureToImage()
        val rest = row().toPixelMap().buffer
        stopClock()
        touch("Switch") { down(centerRight - Offset(40.dp.toPx(), 0f)) }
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

class ElementsDeviceTest : Shown() {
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

class NotAvailableDeviceTest : Shown() {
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

class TilesDeviceTest : Shown() {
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

/** The buttons of a header, while pages move and while they stay. */
class FrontDeviceTest : Shown() {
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
    private var low by mutableStateOf(false)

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

    /**
     * Compose can place the buttons before the new slots of a header that comes back, and those of
     * what floats after them.
     */
    @Test
    fun aButtonComesBackInItsPlaceWithItsTabAndItsPage() {
        val all = first
        showTabs()
        for (floats in listOf(false, true)) {
            low = floats
            frames(null, 60) {}
            assertComesBack("Old", { other = emptyList() }, { other = null })
            assertComesBack("Same", { other = groups("Same") }, { other = null })
            assertComesBack("Old", { first = groups("Same") }, { first = all })
            frames(groups("New", "Same"), 60) {}
            assertComesBack("New", { other = groups("Same") }, { other = null })
        }
    }

    @Test
    fun aButtonComesBackWithTheSkin() {
        showHeaders()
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

class ChangeDeviceTest : Shown() {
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

    /** Compose takes each new place of a row for a move, and shows others in rows that are gone. */
    @Test
    fun inTheFirstFrameOfAnotherSkinOrPlaceEveryRowLiesWhereItStays() {
        val blocks =
            List(10) { block ->
                val words = if (block % 2 == 0) "Words" else "Words\non two lines"
                val rows = List(10) { Text(Id("$block$it"), words) }
                Section(Id("B$block"), rows, "T$block", "D$block")
            }
        show { pageOf(*blocks.toTypedArray(), opens = open) }
        fun places() =
            compose
                .onAllNodes(hasText("", true))
                .fetchSemanticsNodes()
                .filter { it.layoutInfo.isPlaced }
                .associate { it.id to it.boundsInRoot }
        for (kind in bothKinds + null) {
            open = kind?.let { Screen(Id("$it"), "", content = blocks).opens(it) }
            compose.waitForIdle()
            for (row in listOf(0, 36, 60)) {
                stopClock()
                scrollTo(row)
                nextFrame()
                val shown = places()
                startClock()
                assertEquals(shown, places())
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

    /** Compose takes a place that follows from a height for a move too. */
    @Test
    fun whatLiesBelowARowGoesAlongWithItsHeightAndTravelsOnlyToAnotherPlace() {
        val rows = actions(0..3)
        var shown by mutableStateOf(rows)
        show({ GlassSkin }) { pageOf(Section(Id("Block"), shown)) }
        fun boxes() = rows.map { named(it.label).seen() }
        val before = boxes()
        /** How high the first row is in each of these [frames] once it is this [one]. */
        fun heights(one: Action, frames: Int): List<Float> {
            shown = listOf(one) + rows.drop(1)
            return List(frames) {
                nextFrame()
                for ((above, below) in boxes().zipWithNext()) assertEquals(above.bottom, below.top)
                boxes()[0].height
            }
        }
        stopClock()
        val grows = heights(rows[0].copy(subtitle = "Second line"), frames = 7)
        val goes = heights(rows[0], frames = 69)
        assertTrue("$grows $goes", grows[0] < grows[6] && goes[8] > goes[68])
        assertEquals(before, boxes())
        shown = rows.reversed()
        nextFrame()
        assertEquals(before, boxes())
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

class GlassScrollBarDeviceTest : Shown() {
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

    /** Lets go of the thumb in one go with its [way], so that the page is still where it was. */
    private fun throwThumb(way: Int) = touchBar {
        down(center)
        advanceEventTime(200)
        repeat(5) { move(0, way) }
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
class PastDeviceTest : Shown() {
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
