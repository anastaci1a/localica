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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.anastaci1a.localica.ui.skin.Forms
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id

/** What lies in [Front] under this [key]. It is there at once if it [stands], and else [forms]. */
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

/** What the header of this page bears, each under the key of its slot. Back has none, so null. */
private fun Leaf.bears(on: Stage): Map<Id?, @Composable (Stage) -> Unit> = buildMap {
    val shown = page.shows
    if (back != null) put(null) { Leaves(back, it) { it.onEvent(Dismissed(shown.id)) } }
    for (group in shown.header) for (piece in group.pieces(on)) {
        put(group.elements[piece.first].id) { Piece(group, piece, it.skin.spacing.header, it) }
    }
}

/**
 * The [pages] of [chain], and over them the buttons of the header in front, if its bar has no
 * surface to bear them. So a button that two pages have stays where it is, and the others form and
 * dissolve in their places. One that goes takes every touch, does nothing and is not read (P6.3).
 */
@Composable
internal fun Front(chain: Chain, pages: @Composable () -> Unit) {
    val stage = chain.around.at(chain.around.bars.header)
    val bar = stage.skin.recipe(Kind.Bar, stage.asks(GroupKind.Toolbar))
    val shown = if (bar.material == null) chain.front.bears(stage) else emptyMap()
    val kept = remember(chain.id) { Ref<List<Borne>>() }
    val last = kept.value?.filterNot { it.gone }
    val new = shown.keys - last.orEmpty().map { it.key }.toSet()
    val now = last.orEmpty() + new.map { Borne(it, last == null, stage.skin.spacing.header.forms) }
    SideEffect {
        kept.value = now
        for (held in now) {
            held.turns(shown[held.key])
        }
    }
    val slots = chain.front.slots
    val insets = WindowInsets.safeDrawing
    val things =
        @Composable {
            pages()
            for (held in now) key(held.key) {
                val shows = shown[held.key]
                val read =
                    if (shows == null) Modifier.dead(deaf = true).clearAndSetSemantics {}
                    else if (held.key == null) Modifier else Modifier.early()
                Box(read) {
                    (shows ?: held.shows)(remember(stage, held) { stage.copy(way = held.way) })
                }
            }
        }
    Layout(things, Follows(slots)) { all, constraints ->
        val sides = insets.getLeft(this, layoutDirection) + insets.getRight(this, layoutDirection)
        val most = constraints.maxWidth - sides - stage.room.roundToPx()
        val boxes = all.drop(1).map { it.measure(Constraints(maxWidth = most)) }
        // The pages read them while they are measured, so no title moves a frame late.
        for ((held, box) in now.zip(boxes)) {
            if (held.key in shown) slots.sizes[held.key] = IntSize(box.width, box.height)
        }
        val below = all.first().measure(constraints)
        layout(below.width, below.height) {
            below.place(0, 0)
            for ((held, box) in now.zip(boxes)) {
                val stays = held.key in shown
                if (stays) held.at = slots.at(held.key) ?: held.at
                box.place(held.at, zIndex = if (stays) 1f else 0f)
            }
        }
    }
}
