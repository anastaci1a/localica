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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Presentation
import io.github.anastaci1a.localica.ui.spec.PresentationKind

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
 * source, shows no title and dims nothing. See docs/opening.md.
 */
@Composable
internal fun Opening(
    wanted: Presentation?,
    stage: Stage,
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
    // Only the innermost thing is read.
    val covered = shown.opens != null || !menu && stage.menu.value != null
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
