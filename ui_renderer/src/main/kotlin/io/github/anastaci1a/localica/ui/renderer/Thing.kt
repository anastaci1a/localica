package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Toolbar

/**
 * Lays the final actions of a thing that opened over its whole width: two in a row if the words of
 * each fit its half, else one on the other with the last on top. See docs/opening.md.
 */
private class Finals(val gap: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val gap = gap.roundToPx()
        val whole = constraints.maxWidth
        val half = (whole - gap) / 2
        val row =
            measurables.size == 2 &&
                measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val pills = measurables.map { it.measure(Constraints.fixedWidth(if (row) half else whole)) }
        val tall = if (row) pills.maxOf { it.height } else pills.sumOf { it.height + gap } - gap
        return layout(whole, tall) {
            var top = 0
            if (row) pills.forEachIndexed { at, pill -> pill.placeRelative(at * (half + gap), 0) }
            else
                for (pill in pills.asReversed()) {
                    pill.place(0, top)
                    top += pill.height + gap
                }
        }
    }
}

/** How many pixels are left below what is in view, if that reaches the last item. */
private fun LazyGridState.left(): Int = layoutInfo.run {
    val end = visibleItemsInfo.lastOrNull()?.takeIf { it.index == totalItemsCount - 1 }
    end?.run { offset.y + size.height - viewportEndOffset } ?: Int.MAX_VALUE
}

/**
 * A sheet lies at the bottom of the window. A finger can make it grow there and dismiss it, and
 * without that it leaves and is gone.
 */
internal val sheets =
    Manner(titled = true) { opened, held ->
        val skin = opened.skin
        val density = LocalDensity.current
        val safe = WindowInsets.safeDrawing
        val room = safe.asPaddingValues()
        val window =
            Window(
                LocalWindowInfo.current.containerDpSize,
                room.calculateTopPadding(),
                room.calculateBottomPadding(),
                corner,
            )
        val low = skin.sheet(window)
        val sliding =
            remember(density, skin, window) {
                Sliding(density, low, window, rests = held.goal() == 1f)
            }
        sliding.Goes(leaves = held.dismiss == null, skin.motion, held.gone)
        Lies(
            low.shape,
            Modifier.fillMaxSize()
                .windowInsetsPadding(
                    safe.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
                .wrapContentSize(Alignment.BottomCenter)
                .graphicsLayer {
                    scaleX = sliding.scale
                    scaleY = scaleX
                    translationY = size.height * (1 - scaleX) / 2 - sliding.gap.toPx()
                }
                .layout { sheet, all ->
                    val it = sheet.measure(sliding.room(all))
                    layout(it.width, it.height) { it.place(0, 0) }
                }
                .widthIn(max = skin.spacing.sheet),
            // It stands at its place from the start, and its slide alone moves it.
            goal = { 1f },
            pull = sliding::at,
            box =
                with(sliding) { Modifier.led(held.dismiss != null) { held.dismiss?.invoke(null) } },
            dims = sliding::come,
            sliding = sliding,
        )
    }

/**
 * Rests it at a [place] of the safe area, at most so [wide], as far as [edge] from that above and
 * below it, and as [sides] beside it.
 */
internal fun Modifier.at(place: Place.Fixed, wide: Dp, edge: Dp, sides: Dp = edge): Modifier =
    fillMaxSize()
        .safeDrawingPadding()
        .padding(sides, edge)
        .wrapContentSize(place.spot)
        .widthIn(max = wide)

/** A dialog lies where the skin says. */
internal val dialogs =
    Manner(titled = true, waits = true, cuts = true) { opened, held ->
        val skin = opened.skin
        Lies(
            opened.recipe.shape,
            Modifier.at(skin.dialog, skin.spacing.dialog, skin.spacing.edge),
            held.goal,
            place = skin.dialog,
        )
    }

/**
 * What lies in a sheet, a dialog and a notice, [thing]: its title if it shows one, what scrolls,
 * and its final actions, or the bar of a sheet that has signs for both.
 */
// Kotlin 2.1 takes no reference to a composable function.
@OptIn(ExperimentalFoundationApi::class)
internal val Thing: @Composable (Opened, Stage, Modifier) -> Unit = { thing, stage, modifier ->
    val screen = thing.shows
    val title = thing.title
    val cuts = thing.manner.cuts
    val skin = stage.skin
    val edge = skin.spacing.edge
    val wide = LocalWindowInfo.current.containerDpSize.width
    val signs = if (thing.kind == Kind.Sheet) skin.signs(wide) else null
    val last = Toolbar(thing.box, thing.answers.takeIf { signs == null }.orEmpty())
    val own = stage.own()
    val (cancels, dismissed) = Tapped(screen.id) to Dismissed(screen.id)
    val answers = stage.copy(onEvent = { stage.onEvent(if (it == cancels) dismissed else it) })
    val trail = remember(screen.id.value) { Trail() }
    val list = key(screen.id.value) { rememberLazyGridState(prefetchStrategy = trail) }
    val past = list.past(skin.motion)
    SideEffect { stage.sliding?.list = list }
    // The room that the title and the final actions take from what goes on below them.
    var top by remember { mutableStateOf(0.dp) }
    var bottom by remember { mutableStateOf(0.dp) }
    val room = remember { Room(top = { top }, bottom = { bottom }) }
    val density = LocalDensity.current
    // What lies below the title and the final actions gets no finger that is on them.
    val takes = Modifier.pointerInput(Unit) {}
    Layout(
        {
            CompositionLocalProvider(LocalBringIntoViewSpec provides clear(room)) {
                ScrollBar(past, trail, stage) { fingers ->
                    val held = fingers.grips(past, trail, stage)
                    val ends =
                        with(own.bars) {
                            if (cuts) held.cut { with(density) { list.left().toDp() } }
                            else {
                                val foot = { if (last.elements.any()) bottom else 0.dp }
                                val look = own.appearance
                                held.lies(look.behind).fade(null, look, { top }, foot, past)
                            }
                        }
                    Page(
                        screen,
                        past,
                        stage,
                        room,
                        ends.nestedScroll(trail, trail.flight),
                        trail::passes,
                        first = title == null,
                        last = last.elements.isEmpty(),
                    )
                }
            }
            Box {
                if (signs != null) {
                    // Its buttons look as those over a page.
                    val bar = own.at(room = skin.spacing.page(wide)).on(Kind.Page, stage.surface)
                    Signed(thing, signs, past, bar)
                } else if (title != null)
                    Words(
                        screen.title,
                        title,
                        stage.appearance,
                        takes
                            .fillMaxWidth()
                            .paddingFromBaseline(top = stage.room + title.style.capital())
                            .then(
                                title.room
                                    ?: Modifier.padding(
                                        stage.room,
                                        0.dp,
                                        stage.room,
                                        skin.spacing.gap,
                                    )
                            )
                            .semantics {
                                heading()
                                // Or it is read after the list, which begins above it.
                                traversalIndex = -1f
                            },
                    )
            }
            val safe = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
            Box(Modifier.windowInsetsPadding(safe)) {
                if (last.elements.any()) {
                    val scroll = rememberScrollState()
                    Layout(
                        {
                            for (at in last.elements.indices) {
                                key(last.elements[at].id) {
                                    val place = stage.asks(GroupKind.Toolbar)
                                    ElementView(last, at, place, answers)
                                }
                            }
                        },
                        // A button at the bottom corner is as far from below as from the side
                        // (P2.9).
                        takes
                            .scrolls(scroll.past(skin.motion), enabled = stage.scrolls(scroll))
                            .padding(edge),
                        Finals(skin.spacing.gap),
                    )
                }
            }
        },
        modifier,
    ) { parts, constraints ->
        val (page, thumb) = parts
        val (head, foot) = parts.drop(2)
        val free = constraints.copy(minHeight = 0)
        val above = head.measure(free)
        val below = foot.measure(free.offset(vertical = -above.height))
        val ends = above.height + below.height
        if (!cuts) {
            top = above.height.toDp()
            bottom = below.height.toDp()
        }
        val whole = page.measure(if (cuts) free.offset(vertical = -ends) else free)
        val tall = maxOf(if (cuts) whole.height + ends else whole.height, constraints.minHeight)
        val bar =
            bar(thumb, stage.shape, IntSize(constraints.maxWidth, tall), above.height, below.height)
        layout(constraints.maxWidth, tall) {
            whole.place(0, if (cuts) above.height else 0)
            bar()
            above.place(0, 0)
            below.place(0, tall - below.height)
        }
    }
}
