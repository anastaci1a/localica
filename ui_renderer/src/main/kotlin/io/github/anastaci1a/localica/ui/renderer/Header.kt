package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Spacing
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt

/**
 * How far the header has collapsed, from 0 to 1, when the page starts with its item [first],
 * scrolled by [offset], which is below 0 past the top. The room of the large title is item 0 and
 * [room] high, or 0 before the first layout.
 */
internal fun collapse(first: Int, offset: Int, room: Int): Float =
    if (first > 0) 1f else (offset.toFloat() / maxOf(room, 1)).coerceAtMost(1f)

private fun Past<LazyGridState>.collapsed(): Float = state.run {
    val room = layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
    collapse(firstVisibleItemIndex, firstVisibleItemScrollOffset - by.roundToInt(), room)
}

/**
 * The large place of the title that is docked at [docked]: [grown] times as large, with its top at
 * [top] and its start edge at [start], which is the [right] edge where the phone reads from the
 * right.
 */
internal fun large(docked: Rect, grown: Float, top: Float, start: Float, right: Boolean): Rect {
    val size = docked.size * grown
    return Rect(Offset(if (right) start - size.width else start, top), size)
}

/**
 * The bar at the top, with the one title of [shown], and before it what leads [back], if anything.
 * If the bar has no surface to bear them, it has [slots] for its buttons, which [Front] shows. The
 * title is laid out docked, on one line. The skin carries it to its large place in the room at the
 * top of the page, and back as [past] is scrolled; the surface of the bar, if it has one, comes
 * with it (P2.2).
 */
@Composable
internal fun Header(
    shown: Screen,
    past: Past<LazyGridState>,
    stage: Stage,
    back: String?,
    slots: Slots,
) {
    val skin = stage.skin
    val grown = skin.text.largeTitle.fontSize.value / skin.text.title.fontSize.value
    val bar = remember { Ref<LayoutCoordinates>() }
    val docked = remember { Ref<LayoutCoordinates>() }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val right = direction == LayoutDirection.Rtl
    val margin = with(density) { stage.room.roundToPx() }
    val (above, left, end) =
        WindowInsets.safeDrawing.run {
            Triple(getTop(density), getLeft(density, direction), getRight(density, direction))
        }
    // Read by the skin in a layer, so a scroll draws the header again and composes nothing.
    val goal = past::collapsed
    // The large place while the page is at its top. The goal alone carries the title up with it.
    val page = {
        bar.value.whole()?.let { bar ->
            val start = if (right) bar.right - end - margin else bar.left + left + margin
            docked.value.whole()?.let { own ->
                large(own, grown, own.top + bar.height - above, start, right)
            }
        }
    }
    val edge = with(density) { skin.spacing.edge.toPx() }
    // Behind the large title and what is above it.
    val behind = {
        page()?.let { title -> bar.value.whole()?.copy(bottom = title.bottom + edge) }
    }
    with(skin) {
        val surface =
            Modifier.onPlaced { bar.value = it }
                .travel(Way(behind, goal))
                .travel(Way({ null }, goal))
        Bar(WindowInsetsSides.Top, GroupKind.Toolbar, stage, surface) { floor ->
            val own = floor.at(stage.bars.header)
            val empty = slots.takeIf { floor.on == Kind.Page }
            if (back != null) {
                if (empty != null) Slot(empty, key = null)
                else Leaves(back, own) { stage.onEvent(Dismissed(shown.id)) }
            }
            val place = Modifier.weight(1f)
            val small = title?.invoke(place, true, stage.room, past, goal)
            // As wide as its words, and narrow enough to fit the page when it is large.
            val docks =
                place
                    .padding(stage.room, spacing.edge)
                    .wrapContentWidth(Alignment.Start)
                    .fillMaxWidth(1 / grown)
                    .wrapContentWidth(Alignment.Start)
                    .onPlaced { docked.value = it }
                    .travel(Way(page, goal))
            val on = stage.at(stage.bars.title)
            if (small != null) Heading(shown, text.title, on, small)
            else {
                val far = { 1 - goal() }
                Heading(shown, text.title, on, docks, text.largeTitle, far, TextOverflow.Clip)
            }
            for (group in shown.header) Pieces(group, spacing.header, own, Modifier.early(), empty)
        }
    }
}

/**
 * The [room] of the large title at the top of the page. It is as high as the bar without the
 * system's part. If the skin has two titles, the large one lies at the bottom of it.
 */
@Composable
internal fun Large(
    shown: Screen,
    past: Past<LazyGridState>,
    stage: Stage,
    room: PaddingValues,
) {
    val above = WindowInsets.safeDrawing
    val large = stage.skin.title?.invoke(Modifier, false, stage.room, past, past::collapsed)
    val shifted = with(past) { Modifier.shifted() }
    val style = stage.skin.text.largeTitle
    Layout({ large?.let { Heading(shown, style, stage, it) } }, shifted) { things, width ->
        val title = things.firstOrNull()?.measure(width)
        // Read while measured, so never late.
        val height = room.calculateTopPadding().roundToPx() - above.getTop(this)
        layout(width.maxWidth, height) { title?.place(0, height - title.height) }
    }
}

/** The title of [shown], on one line, as [far] as that on its way from its [style] to another. */
@Composable
private fun Heading(
    shown: Screen,
    style: TextStyle,
    stage: Stage,
    modifier: Modifier,
    to: TextStyle = style,
    far: () -> Float = { 0f },
    cut: TextOverflow = TextOverflow.Ellipsis,
) =
    Changing(
        shown.title,
        { stage.skin.between(style, to, it) },
        far,
        { stage.skin.colors.text.at(stage.appearance.tone) },
        modifier.semantics {
            heading()
            traversalIndex = -1f
        },
        lines = 1,
        cut,
    )

/**
 * What floats at one [side] of the window, over the page, which gets no touch through it (P6.5).
 * Its surface reaches under the system's bar, unless the skin lets the tabs float. It holds the
 * tabs, and lies behind the buttons of the header, where [modifier] moves it alone. If it has none,
 * the buttons keep the margin themselves. The [content] is given the stage on it.
 */
@Composable
internal fun Bar(
    side: WindowInsetsSides,
    group: GroupKind,
    stage: Stage,
    modifier: Modifier,
    content: @Composable FlowRowScope.(Stage) -> Unit,
) {
    val recipe = stage.skin.recipe(Kind.Bar, stage.asks(group))
    val insets = WindowInsets.safeDrawing.only(side + WindowInsetsSides.Horizontal)
    val margin = stage.room
    val holds = group == GroupKind.TabBar
    val floats =
        if (!holds || !stage.skin.spacing.tabs.floats) Modifier
        else
            Modifier.windowInsetsPadding(insets.union(WindowInsets(bottom = margin)))
                .padding(horizontal = margin)
                .wrapContentWidth()
    val surface = modifier.surface(recipe, stage)
    val buttons = stage.skin.spacing.header
    val whole = floats.pointerInput(Unit) {}.then(if (holds) surface else Modifier)
    Box(whole, propagateMinConstraints = true) {
        if (!holds) Box(Modifier.matchParentSize().then(surface))
        FlowRow(
            Modifier.windowInsetsPadding(insets)
                .padding(end = if (recipe.material == null) margin else 0.dp),
            Arrangement.spacedBy(buttons.apart, Alignment.End),
            Arrangement.spacedBy(buttons.apart),
            itemVerticalAlignment = Alignment.CenterVertically,
            content = { content(stage.on(Kind.Bar, recipe.material)) },
        )
    }
}

/** What all that rests at the bottom of the last of [screens] keeps to its sides. */
internal fun Spacing.margin(screens: List<Screen>): Dp {
    val alone = screens.size == 1 && screens.last().floats.isNotEmpty()
    return bottom(if (alone) floats.height else tabs.least.height + tabs.inset * 2)
}

/**
 * The [groups] of one screen that float, side by side, or [slots] for the buttons. A list shows no
 * title.
 */
@Composable
private fun Beside(groups: List<PageGroup>, stage: Stage, slots: Slots?) {
    val skin = stage.skin
    val recipe = skin.recipe(Kind.Float, stage.asks(GroupKind.List))
    val floor = stage.on(Kind.Float, recipe.material)
    val buttons = skin.spacing.floats
    val gap = Arrangement.spacedBy(buttons.apart)
    val inside =
        remember(floor) {
            skin.spacing.run { floor.copy(room = edge, picture = floatPicture) }
        }
    FlowRow(Modifier, gap, gap) {
        for (group in groups) {
            key(group.id) {
                if (group is Toolbar) Pieces(group, buttons, stage, slots = slots)
                else {
                    // The page gets no touch through it (P6.5).
                    Column(Modifier.surface(recipe, stage).pointerInput(Unit) {}) {
                        for (at in group.elements.indices) {
                            ElementView(group, at, inside.asks(GroupKind.List), inside)
                        }
                    }
                }
            }
        }
    }
}

/**
 * What rests at the bottom of [screens], with this [margin]: what floats, that of the outermost
 * lowest, and below it the tab bar, which gets its height first and tells it to [tabs]. If the skin
 * lets the buttons form, [Front] of the [chain] shows them.
 */
@Composable
internal fun Floats(
    screens: List<Screen>,
    chain: Id,
    stage: Stage,
    margin: Dp,
    tabs: MutableState<Dp>,
) {
    val skin = stage.skin
    val bar = skin.spacing.tabs
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val buttons = skin.spacing.floats
    val slots = remember { Slots() }
    val empty = slots.takeIf { buttons.forms != null }
    val groups = screens.flatMap { it.floats }.filterIsInstance<Toolbar>()
    val shown = if (empty == null) emptyMap() else groups.bears(buttons, stage)
    slots.Front(chain, stage, buttons.forms, shown, margin * 2, over = true) {
        Column(Modifier.onPlaced { slots.page = it }) {
            val room = Modifier.weight(1f, fill = false).windowInsetsPadding(sides)
            val gap = Arrangement.spacedBy(buttons.apart)
            Column(room.padding(horizontal = margin), gap) {
                // On lines of its own, what floats on every tab keeps its place.
                for (screen in screens.asReversed()) {
                    if (screen.floats.isNotEmpty()) Beside(screen.floats, stage, empty)
                }
            }
            val below =
                when {
                    !bar.floats -> margin
                    screens.size == 1 -> 0.dp
                    else -> skin.spacing.gap
                }
            if (screens.any { it.floats.isNotEmpty() }) Spacer(Modifier.height(below))
            val density = LocalDensity.current
            val measured = Modifier.onSizeChanged {
                tabs.value = with(density) { it.height.toDp() }
            }
            Box(measured.fillMaxWidth(), propagateMinConstraints = true) {
                val own = stage.at(stage.bars.tabs, margin)
                Bar(WindowInsetsSides.Bottom, GroupKind.TabBar, own, Modifier) { floor ->
                    // Without the text size of the phone.
                    CompositionLocalProvider(LocalDensity provides Density(density.density)) {
                        Column {
                            for (screen in screens) {
                                val attached = screen.floats.any { it !is Toolbar }
                                screen.navigation?.let { Strip(it, floor, attached) }
                            }
                        }
                    }
                }
            }
        }
    }
}
