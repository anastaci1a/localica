package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.Ref
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.anastaci1a.localica.ui.skin.Buttons
import io.github.anastaci1a.localica.ui.skin.Forms
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Toolbar

/**
 * What lies in [Front] under this [key], [at] a place from its lower edge. It is there at once if
 * it [stands], and else [forms].
 */
private class Borne(val key: Id?, stands: Boolean, forms: Forms?) {
    var goal by mutableFloatStateOf(if (stands) 1f else 0f)
    var gone by mutableStateOf(false)
    var at = IntOffset.Zero
    var shows: @Composable (Stage) -> Unit = {}
    val way = Way({ null }, ::goal, onRest = { gone = it == 0f }, forms = forms)

    /** Has it come and show what is described [now], or go as it was. */
    fun turns(now: (@Composable (Stage) -> Unit)?) {
        goal = if (now == null) 0f else 1f
        shows = now ?: shows
    }
}

/** Has what lies in [Front] placed again when one of [slots] has moved. */
private data class Follows(val slots: Slots) : ModifierNodeElement<Following>() {
    override fun create() = Following().also(::update)

    override fun update(node: Following) {
        slots.moved = node::invalidatePlacement
    }
}

private class Following : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints) =
        measurable.measure(constraints).run { layout(width, height) { place(0, 0) } }
}

/**
 * What [Front] shows of these groups, set out as [buttons] says: each piece under the key of its
 * slot. A screen reader finds it where [read] says.
 */
internal fun List<Toolbar>.bears(
    buttons: Buttons,
    on: Stage,
    read: Modifier = Modifier,
): Map<Id?, @Composable (Stage) -> Unit> = buildMap {
    for (group in this@bears) for (piece in group.pieces(on)) {
        put(group.elements[piece.first].id) { Box(read) { Piece(group, piece, buttons, it) } }
    }
}

/**
 * The [page], and in these slots of it what is [shown] on [stage], this far from the [sides] of the
 * window in all. That lies over the page, unless the page lies [over] it. So a button that two
 * pages of the chain [id] have stays where it is, and the others come and go in their places as
 * [forms] says. One that goes takes every touch, does nothing and is not read (P6.3).
 */
@Composable
internal fun Slots.Front(
    id: Id,
    stage: Stage,
    forms: Forms?,
    shown: Map<Id?, @Composable (Stage) -> Unit>,
    sides: Dp = stage.room,
    over: Boolean = false,
    page: @Composable () -> Unit,
) {
    val kept = remember(id) { Ref<List<Borne>>() }
    val last = kept.value?.filterNot { it.gone }
    val new = shown.keys - last.orEmpty().map { it.key }.toSet()
    val now = last.orEmpty() + new.map { Borne(it, last == null, forms) }
    SideEffect {
        kept.value = now
        for (held in now) {
            held.turns(shown[held.key])
        }
    }
    val large = mutableMapOf<Id?, IntSize>()
    sizes = large
    val insets = WindowInsets.safeDrawing
    val things =
        @Composable {
            page()
            for (held in now) key(held.key) {
                val shows = shown[held.key]
                val read =
                    if (shows == null) Modifier.dead(deaf = true).clearAndSetSemantics {}
                    else Modifier
                Box(read) {
                    (shows ?: held.shows)(remember(stage, held) { stage.copy(way = held.way) })
                }
            }
        }
    Layout(things, Follows(this)) { all, constraints ->
        val beside = insets.getLeft(this, layoutDirection) + insets.getRight(this, layoutDirection)
        val most = constraints.maxWidth - beside - sides.roundToPx()
        val room = Constraints(maxWidth = most.coerceAtLeast(0))
        val boxes = all.drop(1).map { it.measure(room) }
        // The slots read them while they are measured, so nothing beside them moves a frame late.
        for ((held, box) in now.zip(boxes)) {
            if (held.key in shown) large[held.key] = IntSize(box.width, box.height)
        }
        val whole = all.first().measure(constraints)
        layout(whole.width, whole.height) {
            whole.place(0, 0, zIndex = if (over) 2f else 0f)
            // What floats changes its height, but its lower edge stays.
            val end = IntOffset(0, whole.height)
            for ((held, box) in now.zip(boxes)) {
                val stays = held.key in shown
                if (stays) held.at = at(held.key)?.minus(end) ?: held.at
                box.place(end + held.at, zIndex = if (stays) 1f else 0f)
            }
        }
    }
}
