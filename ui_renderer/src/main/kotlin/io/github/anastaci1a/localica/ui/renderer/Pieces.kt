package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import io.github.anastaci1a.localica.ui.skin.Buttons
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.fits
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Toolbar

/** The places of buttons, cut into surfaces: each that is [alone], and each run between them. */
internal fun pieces(alone: List<Boolean>): List<IntRange> {
    val starts = alone.indices.filter { it == 0 || alone[it] || alone[it - 1] }
    return starts.zip(starts.drop(1) + alone.size) { from, next -> from until next }
}

/** Whether a button like [action] lies [on] a kind of thing with a material of its own. */
private fun alone(action: Action, skin: Skin, on: Kind): Boolean {
    val own = Context(GroupKind.Toolbar, on, role = action.role, icon = action.image is Icon)
    return skin.recipe(Kind.Action, own).material != null
}

/** The [pieces] of this group on [stage]. The first button of each names it. */
internal fun Toolbar.pieces(stage: Stage): List<IntRange> {
    val on = if (stage.bed.material == null) stage.on else Kind.Float
    return pieces(elements.map { alone(it, stage.skin, on) })
}

/**
 * The [pieces] of [group], set out as [buttons] says, or the room for them in [slots]. The group
 * goes to the next line as a whole, and breaks only if it is wider than its room.
 */
@Composable
internal fun Pieces(
    group: Toolbar,
    buttons: Buttons,
    stage: Stage,
    modifier: Modifier = Modifier,
    slots: Slots? = null,
) {
    val gap = Arrangement.spacedBy(buttons.apart)
    FlowRow(modifier, gap, gap) {
        for (piece in group.pieces(stage)) {
            val id = group.elements[piece.first].id
            key(id) {
                if (slots == null) Piece(group, piece, buttons, stage) else Slot(slots, id)
            }
        }
    }
}

/**
 * The buttons of [group] in one [piece], set out as [buttons] says. On the page, one whose recipe
 * has a material lies on that alone, and the others next to each other share a surface.
 */
@Composable
internal fun Piece(group: Toolbar, piece: IntRange, buttons: Buttons, stage: Stage) {
    val skin = stage.skin
    val floor = stage.on(Kind.Float, stage.bed.material)
    val first = group.elements[piece.first]
    val side =
        if (piece.first < piece.last) buttons.side
        else if (first.image is Icon) buttons.alone else skin.spacing.edge
    val own = remember(floor, side) { floor.copy(button = DpSize(side, buttons.height)) }
    val shares = stage.on == Kind.Page && !alone(first, skin, floor.on)
    val lying = if (shares) group.elements.slice(piece) else emptyList()
    val surface = with(stage) { Modifier.bears(lying, if (shares) bed else Recipe()) }
    Area(skin) {
        FlowRow(
            surface,
            Arrangement.spacedBy(buttons.gap),
            Arrangement.spacedBy(skin.spacing.gap),
        ) {
            for (at in piece) key(group.elements[at].id) {
                ElementView(group, at, floor.asks(GroupKind.Toolbar), own)
            }
        }
    }
}

/** What floats has every touch in its box, and the nearest button whose [Spacing.cell] it hits. */
@Composable
internal fun Area(skin: Skin, content: @Composable () -> Unit) {
    val cell = DpSize(skin.spacing.cell, skin.spacing.cell)
    val reach = Reach(LocalViewConfiguration.current, cell)
    CompositionLocalProvider(LocalViewConfiguration provides reach) {
        Box(Modifier.pointerInput(Unit) {}) { content() }
    }
}

private data class Reach(
    val phone: ViewConfiguration,
    override val minimumTouchTargetSize: DpSize,
) : ViewConfiguration by phone

/** The room left for the buttons that [Front] shows, by a key for each. */
internal class Slots {
    /**
     * How large each is. [Front] sets another map as it is composed, and fills it before the slots
     * are measured. So Compose measures each again, in the same frame:
     * theHeaderHasTheRoomForItsButtonsInTheFrameInWhichTheyChange.
     */
    var sizes by mutableStateOf(emptyMap<Id?, IntSize>(), referentialEqualityPolicy())
    val places = mutableMapOf<Id?, LayoutCoordinates>()
    var page: LayoutCoordinates? = null

    /** Places the buttons again. Compose does not where the slots alone are placed again. */
    var moved: () -> Unit = {}

    /** Where a button lies in the [page], which may itself be on its way, once it was placed. */
    fun at(key: Id?): IntOffset? =
        places[key]?.let { page?.localPositionOf(it, Offset.Zero)?.round() }
}

/** The room in [slots] for what has this [key]. */
@Composable
internal fun Slot(slots: Slots, key: Id?) {
    val room =
        remember(slots, key) {
            Modifier.onPlaced {
                    slots.places[key] = it
                    slots.moved()
                }
                .layout { _, _ ->
                    // A page that was never in front has none.
                    val (width, height) = slots.sizes[key] ?: IntSize.Zero
                    layout(width, height) {}
                }
        }
    // Compose can place the buttons before a header that comes back:
    // aButtonComesBackInItsPlaceWithItsTabAndItsPage.
    DisposableEffect(slots, key) { onDispose { slots.places -= key } }
    Spacer(room)
}

// The index of Back and the title is -1.
private const val AFTER_TITLE = -0.5f

/**
 * Has these buttons read after Back and the title, and before the list, which is as large as the
 * window and else comes first.
 */
internal fun Modifier.early(): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = AFTER_TITLE
}

/**
 * Lets another height of words in a page travel, and all that lies on them and below. Those of a
 * toolbar change their width. What iOS does in a thing that opened was not read.
 */
internal fun Modifier.grows(stage: Stage, container: GroupKind): Modifier =
    if (stage.on == Kind.Page && container != GroupKind.Toolbar) fits(stage.skin.motion.change)
    else this
