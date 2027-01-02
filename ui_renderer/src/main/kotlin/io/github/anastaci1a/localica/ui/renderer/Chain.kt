package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.node.Ref
import androidx.compose.ui.unit.Dp
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlinx.coroutines.launch

/**
 * A page of a chain, the [way] it is in, from 0 to 1, and its [goal] there: 1 while it is
 * described. The pages [over] it, by their ways, are those that lay in front of it when it was last
 * described. See docs/ui_renderer.md.
 */
internal data class Passing(
    val shows: Screen,
    val way: Animatable<Float, AnimationVector1D> = Animatable(1f),
    val goal: Float = 1f,
    val over: List<Animatable<Float, AnimationVector1D>> = emptyList(),
) {
    /** Whether it is in, so that nothing behind it is seen. */
    val stands
        get() = goal == 1f && !way.isRunning && way.targetValue == 1f

    /** Whether it is out of view for good. */
    val left
        get() = goal == 0f && !way.isRunning && way.targetValue == 0f

    /** Where it is: 0 where it comes from, 1 at rest, 2 covered. */
    fun at() = way.value + (over.maxOfOrNull { it.value } ?: 0f)
}

/**
 * The described [pages], from back to front, and each that is gone but was in view in [last]. No
 * page in view jumps. So a new one comes in front of all, and lies in its place at once only where
 * another covers it.
 */
internal fun passing(last: List<Passing>, pages: List<Screen>): List<Passing> {
    val ids = pages.map { it.id }
    fun place(of: Screen) = last.indexOfFirst { it.shows.id == of.id }
    val stands = last.indexOfLast { it.stands }
    val gone = last.filterIndexed { at, page -> at >= stands && page.shows.id !in ids }
    val new = pages.takeLastWhile { place(it) < 0 }
    var front = 0
    // One that is gone stays as it is below the page that covers it.
    val known =
        pages.dropLast(new.size).flatMap { page ->
            val at = place(page)
            if (at < 0) return@flatMap listOf(Passing(page))
            val under = gone.filter { place(it.shows) in front..at }
            front = maxOf(front, at)
            under + last[at].copy(shows = page, goal = 1f)
        }
    val covered = last.isEmpty() || stands > front
    val comes = new.map { Passing(it, Animatable(if (covered) 1f else 0f)) }
    val leaves =
        gone.filter { place(it.shows) > front }.map { it.copy(goal = 0f) }.filterNot { it.left }
    val lies = known + if (covered) comes + leaves else leaves + comes
    return lies.mapIndexed { at, page ->
        if (page.shows.id !in ids) page else page.copy(over = lies.drop(at + 1).map { it.way })
    }
}

/** Those of these pages of which something is seen. */
internal fun List<Passing>.seen() = drop(maxOf(0, indexOfLast { it.stands }))

/** This screen, the page that it opens, the one that opens and so on. */
internal val Screen.pages
    get() = generateSequence(this) { (it.opens as? Further)?.shows }.toList()

/**
 * The pages that [next] makes of the last ones. Each travels to its goal as [moves] says, and one
 * that is gone for good [leaves].
 */
@Composable
internal fun kept(
    moves: (Passing) -> AnimationSpec<Float>,
    leaves: (Id) -> Unit,
    next: (last: List<Passing>) -> List<Passing>,
): List<Passing> {
    val kept = remember { Ref<List<Passing>>() }
    val scope = rememberCoroutineScope()
    val last = kept.value.orEmpty()
    val now = next(last)
    SideEffect {
        kept.value = now
        for (page in now) {
            // Started beside the old travel, which it ends: ended first, its speed is lost.
            if (page.way.targetValue != page.goal)
                scope.launch { page.way.animateTo(page.goal, moves(page)) }
        }
        for (id in last.map { it.shows.id } - now.map { it.shows.id }.toSet()) leaves(id)
    }
    return now
}

/**
 * A [page] on the [stage] that it has. If it is not the first, a button called [back] leaves it.
 * Its header may have only [slots] for its buttons. It is kept in [floor] without what closes into
 * it.
 */
internal class Leaf(
    val page: Passing,
    val stage: Stage,
    val back: String?,
    val slots: Slots,
    val floor: GraphicsLayer,
)

/**
 * What is drawn of the chain of the tab called [id], from back to front, and which of it is in
 * [front]. What floats over all of it does so on the stage [around] it. What [states] keeps of a
 * page goes with that. Only the [chosen] tab is read and answers Back.
 */
internal class Chain(
    val id: Id,
    val leaves: List<Leaf>,
    val front: Leaf,
    val around: Stage,
    val states: SaveableStateHolder,
    val chosen: Boolean,
)

/** The chain of the pages of [tab] on [stage]. */
@Composable
internal fun chain(
    tab: Screen,
    stage: Stage,
    back: String,
    states: SaveableStateHolder,
    chosen: Boolean,
): Chain {
    val now =
        kept({ stage.skin.motion.passes }, { states.removeState(tab.id.value to it.value) }) {
            passing(it, tab.pages)
        }
    // A covered page is not drawn, but keeps its bars with the look that they had.
    val all = now.map {
        key(it.shows.id) {
            val slots = remember { Slots() }
            val floor = rememberGraphicsLayer()
            if (it.shows.id == tab.id) Leaf(it, stage.page(floor), null, slots, floor)
            else Leaf(it, stage.own().page(floor), back, slots, floor)
        }
    }
    val leaves = all.takeLast(now.seen().size)
    val front = leaves.last { it.page.goal == 1f }
    val around = if (leaves.size == 1) front.stage else stage.over().copy(bars = front.stage.bars)
    return Chain(tab.id, leaves, front, around, states, chosen)
}

/** What the header of this page bears. Back has no id, so its key is null. */
private fun Leaf.bears(on: Stage): Map<Id?, @Composable (Stage) -> Unit> = buildMap {
    val shown = page.shows
    if (back != null)
        put(null) { Leaves(back, on.skin.shapes.leaves, it) { it.onEvent(Dismissed(shown.id)) } }
    putAll(shown.header.bears(on.skin.spacing.header, on, Modifier.early()))
}

/** The pages of [chain], each as [Whole] shows it, and what lies in [Front] of them. */
@Composable
internal fun Pages(chain: Chain, room: PaddingValues, tabs: State<Dp>?, closes: (() -> Unit)?) {
    val alone = chain.leaves.size == 1
    val stage = chain.around.at(chain.around.bars.header)
    val bar = stage.skin.recipe(Kind.Bar, stage.asks(GroupKind.Toolbar))
    // A bar with a surface bears its buttons itself.
    val shown = if (bar.material == null) chain.front.bears(stage) else emptyMap()
    chain.front.slots.Front(stage, stage.skin.spacing.header.forms, shown) {
        Box(
            if (alone) Modifier else Modifier.recorded(chain.around.appearance.behind),
            propagateMinConstraints = true,
        ) {
            for (leaf in chain.leaves) {
                val id = leaf.page.shows.id
                key(id) {
                    // Compose keeps the scroll place of a page that is not drawn:
                    // aCoveredPageKeepsItsPlaceUntilItIsGone.
                    chain.states.SaveableStateProvider(chain.id.value to id.value) {
                        Whole(leaf, chain, room, tabs, closes)
                    }
                }
            }
        }
    }
}
