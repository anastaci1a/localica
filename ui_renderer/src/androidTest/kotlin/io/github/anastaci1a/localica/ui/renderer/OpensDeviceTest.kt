package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso.pressBack
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Shapes
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.skin.defaultRecipe
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Section
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpensDeviceTest : Shown() {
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

class SheetDeviceTest : Shown() {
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
        // What was scrolled goes on by itself, and the sheet stays.
        assertEquals(rest, sent(300))
        scrollBy(1f)
        settle()
        throws("Row 103", -90, 60)
        settle()
        assertEquals(rest, top)
        lacks("Row 100")
        heard()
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
        assertMoves(-9, "Sheet", -300)
        open = opened()
        settle()
        assertMoves(-60, "Sheet", -300)
    }

    @Test
    fun aSheetClosesPastItsHalfAndComesBackIfItIsStillDescribed() {
        showSheet()
        val (rest, row) = top to bounds("Row 101").top
        val half = (box().height.value / 2).roundToInt()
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
        val (sharp, soft) = pictures.map { it.ink(line(), line() + 12.dp) }
        assertTrue("$sharp $soft", sharp < soft)
    }
}

class GlassMenuDeviceTest : Shown() {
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

class NoticeDeviceTest : Shown() {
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
