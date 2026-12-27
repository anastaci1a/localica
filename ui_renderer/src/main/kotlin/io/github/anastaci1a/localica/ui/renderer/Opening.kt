package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.PresentationKind
import kotlin.math.roundToInt

/** The closed end of a travel: the [box] of its [source], and whether it still [follows] it. */
internal data class Origin(val source: Id?, val box: Rect?, val follows: Boolean)

/**
 * The closed end one frame after [last], which is null before the first frame of a travel. It
 * follows [source] while that is [seen]. A source that leaves or is replaced during a travel leaves
 * the end where it was, and none is taken up again before the travel ends, so the end never jumps
 * (P5.1).
 */
internal fun origin(last: Origin?, source: Id?, seen: Rect?): Origin =
    when {
        last == null -> Origin(source, seen, seen != null)
        last.follows && last.source == source && seen != null -> last.copy(box = seen)
        else -> last.copy(follows = false)
    }

/** The whole box of the element [id], or null when nothing of it is in view. */
private fun Stage.seen(id: Id?): Rect? =
    places[id]?.takeIf { it.isAttached && !it.boundsInWindow().isEmpty }.whole()

/**
 * What a menu keeps to along one axis: its start edge or, if it [ends] there, its end edge at [at].
 */
internal data class Edge(val at: Float, val ends: Boolean) {
    /** Where a menu of [size] starts, as near as the [room] allows. */
    fun start(size: Int, room: Int): Float =
        (if (ends) at - size else at).coerceIn(0f, maxOf(room - size, 0).toFloat())
}

/** The first of these that a menu of [size] can keep to in the [room], or else the first. */
internal fun List<Edge>.fit(size: Int, room: Int): Edge =
    find { it.start(size, room) == if (it.ends) it.at - size else it.at } ?: first()

/**
 * Rests a menu beside its [owner], inside the room it is given: its start edge on the owner's, else
 * its end edge; below the owner, else above. What it keeps to is chosen once and held in [spot], so
 * neither another size nor a page that scrolls makes it jump (P5).
 */
private fun Modifier.beside(spot: Ref<Pair<Edge, Edge>>, owner: () -> Rect?): Modifier =
    layout { measurable, constraints ->
        val menu = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val (wide, tall) = constraints.run { maxWidth to maxHeight }
        fun choose(room: LayoutCoordinates): Pair<Edge, Edge> {
            val by = (owner() ?: Rect.Zero).translate(-room.positionInWindow())
            val sides = listOf(Edge(by.left, false), Edge(by.right, true))
            val across = if (layoutDirection == LayoutDirection.Ltr) sides else sides.reversed()
            val down = listOf(Edge(by.bottom, false), Edge(by.top, true))
            return across.fit(menu.width, wide) to down.fit(menu.height, tall)
        }
        layout(wide, tall) {
            val (x, y) = spot.value ?: coordinates?.let(::choose) ?: return@layout
            spot.value = x to y
            val left = x.start(menu.width, wide)
            menu.place(left.roundToInt(), y.start(menu.height, tall).roundToInt())
        }
    }

/** Takes every touch inside a thing, and lets none do anything while it is [closing] (P6.3). */
private fun Modifier.dead(closing: Boolean): Modifier =
    pointerInput(closing) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (closing) event.changes.forEach { it.consume() }
            }
        }
    }

/** A pane that a screen reader can dismiss as a tap [beside] it does, or nothing without that. */
private fun Modifier.read(title: String, beside: (() -> Unit)?): Modifier =
    if (beside == null) clearAndSetSemantics {}
    else
        semantics {
            paneTitle = title
            dismiss {
                beside()
                true
            }
        }

/**
 * What tells the things that open apart: the outline, the width, and where in the window it rests,
 * which is [menu] for a menu.
 */
@Composable
private fun rests(
    kind: PresentationKind,
    menu: Modifier?,
    skin: Skin,
): Pair<Shape, Modifier> {
    val safe = Modifier.safeDrawingPadding().padding(skin.spacing.edge)
    return when {
        menu != null -> skin.shapes.menu to safe.then(menu).width(skin.spacing.menu)
        kind == PresentationKind.Dialog ->
            skin.shapes.dialog to safe.wrapContentSize().width(skin.spacing.dialog)
        else -> {
            val sides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            val room = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
            val bottom = room.wrapContentSize(Alignment.BottomCenter)
            skin.shapes.sheet to bottom.width(skin.spacing.sheet)
        }
    }
}

/**
 * The one way anything opens and closes (P7.1). It shows the screen that is [wanted], coming from
 * its source, and keeps showing it while it closes, until [onClosed]. A [menu] rests beside its
 * source, shows no title and dims nothing. What is [covered] is not read. See docs/opening.md.
 */
@Composable
internal fun Opening(
    wanted: Presentation?,
    stage: Stage,
    covered: Boolean,
    menu: Boolean = false,
    onClosed: () -> Unit = {},
) {
    var kept by remember { mutableStateOf(wanted) }
    // What is described from the start is shown at rest. A menu never is.
    var open by remember { mutableStateOf(wanted != null && !menu) }
    // After the frame that first shows it, so a new thing is first shown closed and then travels.
    SideEffect {
        if (wanted != null) kept = wanted
        open = wanted != null
    }
    val opened = wanted ?: kept ?: return
    val shown = opened.shows
    val from = opened.source
    val skin = stage.skin
    val goal = { if (open) 1f else 0f }
    val closed = remember { Ref<Origin>() }
    val spot = remember { Ref<Pair<Edge, Edge>>() }
    val way =
        Way(
            other = { origin(closed.value, from, stage.seen(from)).also { closed.value = it }.box },
            goal = goal,
            onRest = {
                closed.value = null
                if (it == 0f && wanted == null) {
                    kept = null
                    onClosed()
                }
            },
        )
    val beside = wanted?.let { { stage.onEvent(Dismissed(shown.id)) } }
    Veil(!menu, stage, goal, beside)
    val (shape, place) =
        rests(opened.kind, Modifier.beside(spot) { stage.seen(from) }.takeIf { menu }, skin)
    val surface =
        with(skin.materials.floating) {
            Modifier.fillMaxSize().then(place).appear(shape, stage.appearance, skin.motion, way)
        }
    Page(
        shown,
        key(shown.id.value) { rememberLazyGridState() },
        stage,
        skin.materials.floating,
        PaddingValues(vertical = skin.spacing.gap),
        surface
            .dead(wanted == null)
            .read(shown.title, beside.takeUnless { covered })
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        if (menu) ({}) else null,
    )
}

/** Takes the touches beside a thing: [onTap], or none while closing. It [dims] what lies behind. */
@Composable
private fun Veil(dims: Boolean, stage: Stage, goal: () -> Float, onTap: (() -> Unit)?) {
    val tap by rememberUpdatedState(onTap)
    val own = remember { Ref<LayoutCoordinates>() }
    val way = Way({ own.value.whole() }, goal)
    val dim =
        if (!dims) Modifier.fillMaxSize()
        else
            with(stage.skin.materials.veil) {
                Modifier.fillMaxSize()
                    .onPlaced { own.value = it }
                    .appear(RectangleShape, stage.appearance, stage.skin.motion, way)
            }
    // One box for both, so that the veil turns round where it is.
    Box(
        if (onTap == null) dim
        else
            dim.pointerInput(Unit) { detectTapGestures { tap?.invoke() } }
                // Takes a drag, which would count as a tap where it ends: RendererTest.
                .pointerInput(Unit) { detectDragGestures { _, _ -> } }
    )
}
