package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.abs

/**
 * A toolbar or a tab bar on [surface]. What does not fit continues on the next line, but not in a
 * bar that floats. Tabs share the width.
 */
@Composable
internal fun Strip(group: Group, surface: Material, stage: Stage) {
    val spacing = stage.skin.spacing
    val tabs = spacing.tabs.takeIf { group is TabBar }
    val gap = Arrangement.spacedBy(tabs?.gap ?: spacing.gap)
    val boxes = remember { mutableStateMapOf<Id, Rect>() }
    val beside = if (tabs?.floats == false) stage.room else 0.dp
    val room = Modifier.padding(horizontal = beside)
    val inset = if (group is TabBar) room.chosen(group, boxes, stage) else room
    val kind = if (tabs == null) GroupKind.Toolbar else GroupKind.TabBar
    val elements: @Composable (Modifier) -> Unit = { share ->
        for (at in group.elements.indices) {
            key(group.elements[at].id) {
                val id = group.elements[at].id
                val lies = share.onPlaced { boxes[id] = it.boundsInParent() }
                Box(lies, propagateMinConstraints = true) {
                    ElementView(group, at, Context(kind, surface), stage)
                }
            }
        }
    }
    if (group is TabBar && spacing.tabs.floats)
        Floating(group, inset, stage) {
            elements(spacing.tabs.least.run { Modifier.sizeIn(width, height) })
        }
    else
        FlowRow(inset, gap, Arrangement.spacedBy(spacing.gap)) {
            elements(if (tabs == null) Modifier else Modifier.weight(1f))
        }
}

/**
 * The [tabs] of a [bar] that floats, equally wide and evenly from end to end. It fills its room or
 * not, as the skin says, and is on its way between the two when that changes. Only widths travel,
 * and the places follow (P5.3).
 */
@Composable
private fun Floating(
    bar: TabBar,
    modifier: Modifier,
    stage: Stage,
    tabs: @Composable () -> Unit,
) {
    val lie = stage.skin.spacing.tabs
    val count = bar.elements.size
    val fills = lie.fills(count, bar.inside.floats.any { it is ElementList })
    val filled by animateFloatAsState(if (fills) 1f else 0f, stage.skin.motion.move())
    Layout(tabs, modifier) { parts, within ->
        val room = within.maxWidth
        val share = lie.share(count, room.toDp()).roundToPx()
        val needs = parts.maxOf { it.maxIntrinsicWidth(within.maxHeight) }
        val hugged = needs * count + lie.gap.roundToPx() * (count - 1)
        val width = lerp(minOf(hugged, room), room, filled)
        val each = Constraints.fixedWidth(lerp(minOf(needs, share), share, filled))
        val placed = parts.map { it.measure(each) }
        layout(width, placed.maxOf { it.height }) {
            placed.forEachIndexed { at, tab ->
                tab.placeRelative((width - tab.width) * at / maxOf(count - 1, 1), 0)
            }
        }
    }
}

/** Lets a finger choose a tab of [bar], whose [boxes] lie inside this, and the skin mark it. */
@Composable
private fun Modifier.chosen(bar: TabBar, boxes: Map<Id, Rect>, stage: Stage): Modifier {
    val tabs by rememberUpdatedState(bar.elements)
    val hears by rememberUpdatedState(stage.onEvent)
    var held by remember { mutableStateOf<Rect?>(null) }
    val inset = stage.skin.spacing.tabs.inset
    val goal = { held ?: tabs.find { it.selected }?.let { boxes[it.id] } }
    return with(stage.skin) { padding(inset).mark(goal, { held != null }, stage.appearance) }
        .pointerInput(boxes, inset) {
            chooses(inset, { tabs.map { it to boxes.getValue(it.id) } }, { held = it }) { tab ->
                // One that is gone does nothing (P6.1).
                if (tabs.any { it.id == tab.id }) hears(Tapped(tab.id))
            }
        }
}

// How far a finger on the chosen tab goes at most to tap it.
private val still = 4.dp

/**
 * A finger on one of the [tabs] takes their mark along from its first sample on, as far as [inset]
 * beyond them, and the tab nearest to where the mark goes is [tapped] when it lifts. Only its way
 * sideways counts. The tabs still see it, and only the lift is taken from them.
 */
private suspend fun PointerInputScope.chooses(
    inset: Dp,
    tabs: () -> List<Pair<Pick, Rect>>,
    moves: (Rect?) -> Unit,
    tapped: (Pick) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
    val from = down.position
    // Where two lie over each other, the chosen one.
    var (tab, box) =
        tabs()
            .filter { (_, box) -> from.x in box.left..box.right }
            .minWithOrNull(compareBy({ abs(it.second.center.y - from.y) }, { !it.first.selected }))
            ?: return@awaitEachGesture
    val grip = (from.x - box.left) / box.width
    var furthest = 0f
    var change = down
    try {
        while (change.pressed) {
            val x = change.position.x
            furthest = maxOf(furthest, abs(x - from.x))
            val rim = inset.toPx()
            val left = (x - grip * box.width).coerceIn(-rim, size.width + rim - box.width)
            // Tabs in one line are equally wide, so their left edges do for their middles.
            val (next, its) =
                tabs()
                    .minWith(
                        compareBy({ abs(it.second.top - box.top) }, { abs(it.second.left - left) })
                    )
            tab = next
            box = its
            moves(Rect(Offset(left, box.top), box.size))
            change = awaitPointerEvent(PointerEventPass.Initial).changes.first { it.id == down.id }
        }
        // Taken away by the system, which says so with a lift.
        if (!change.isConsumed && (!tab.selected || furthest < still.toPx())) tapped(tab)
        change.consume()
    } finally {
        moves(null)
    }
}
