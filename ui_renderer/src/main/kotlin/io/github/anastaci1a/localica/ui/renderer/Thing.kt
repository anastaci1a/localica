package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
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

/** The room that a title and final actions take from what goes on below them. */
private class Room : PaddingValues by PaddingValues() {
    var top by mutableStateOf(0.dp)
    var bottom by mutableStateOf(0.dp)

    override fun calculateTopPadding() = top

    override fun calculateBottomPadding() = bottom
}

/** How many pixels are left below what is in view, if that reaches the last item. */
private fun LazyGridState.left(): Int = layoutInfo.run {
    val end = visibleItemsInfo.lastOrNull()?.takeIf { it.index == totalItemsCount - 1 }
    end?.run { offset.y + size.height - viewportEndOffset } ?: Int.MAX_VALUE
}

/**
 * What lies in a sheet, a dialog and a notice, [thing]: its title if it shows one, what scrolls,
 * and its final actions.
 */
// Kotlin 2.1 takes no reference to a composable function.
@OptIn(ExperimentalFoundationApi::class)
internal val Thing: @Composable (Opened, Stage, Modifier) -> Unit = { thing, stage, modifier ->
    val screen = thing.shows
    val title = thing.title
    val skin = stage.skin
    val edge = skin.spacing.edge
    val last = (screen.content.lastOrNull() as? Toolbar)?.takeIf { it.elements.any() }
    val list = key(screen.id.value) { rememberLazyGridState() }
    val room = remember { Room() }
    val density = LocalDensity.current
    // What lies below the title and the final actions gets no finger that is on them.
    val takes = Modifier.pointerInput(Unit) {}
    Layout(
        {
            CompositionLocalProvider(LocalBringIntoViewSpec provides clear(room)) {
                Page(
                    screen,
                    list,
                    stage,
                    room,
                    with(stage.bars) {
                        if (thing.manner.cuts) Modifier.cut { with(density) { list.left().toDp() } }
                        else {
                            val bottom = { if (last == null) 0.dp else room.bottom }
                            Modifier.fade(null, room::top, bottom, list)
                        }
                    },
                    surface = thing.surface,
                    content = screen.content - listOfNotNull(last),
                    first = title == null,
                    last = last == null,
                )
            }
            Box {
                if (title != null)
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
                if (last != null) {
                    val scroll = rememberScrollState()
                    Layout(
                        {
                            for (at in last.elements.indices) {
                                key(last.elements[at].id) {
                                    val place = Context(GroupKind.Toolbar, thing.surface)
                                    ElementView(last, at, place, stage)
                                }
                            }
                        },
                        // A button at the bottom corner is as far from below as from the side
                        // (P2.9).
                        takes.verticalScroll(scroll, enabled = stage.scrolls(scroll)).padding(edge),
                        Finals(skin.spacing.gap),
                    )
                }
            }
        },
        modifier,
    ) { (page, head, foot), constraints ->
        val free = constraints.copy(minHeight = 0)
        val above = head.measure(free)
        val below = foot.measure(free.offset(vertical = -above.height))
        val ends = above.height + below.height
        val cuts = thing.manner.cuts
        if (!cuts) {
            room.top = above.height.toDp()
            room.bottom = below.height.toDp()
        }
        val whole = page.measure(if (cuts) free.offset(vertical = -ends) else free)
        val tall = if (cuts) whole.height + ends else whole.height
        layout(constraints.maxWidth, tall) {
            whole.place(0, if (cuts) above.height else 0)
            above.place(0, 0)
            below.place(0, tall - below.height)
        }
    }
}
