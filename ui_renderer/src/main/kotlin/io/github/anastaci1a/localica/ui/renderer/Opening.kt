package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.Ref
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen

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

/** A pane that a screen reader can dismiss as a tap [beside] it does, or nothing while closing. */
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
 * The one way anything opens and closes (P7.1). It shows the screen that is [wanted], coming from
 * the element named with it, and keeps showing it while it closes. See docs/ui_renderer.md.
 */
@Composable
internal fun Opening(wanted: Pair<Screen, Id?>?, stage: Stage) {
    var kept by remember { mutableStateOf(wanted) }
    var open by remember { mutableStateOf(wanted != null) }
    // After the frame that first shows it, so a new thing is first shown closed and then travels.
    SideEffect {
        if (wanted != null) kept = wanted
        open = wanted != null
    }
    val (shown, from) = wanted ?: kept ?: return
    val skin = stage.skin
    val goal = { if (open) 1f else 0f }
    val closed = remember { Ref<Origin>() }
    val way =
        Way(
            other = { origin(closed.value, from, stage.seen(from)).also { closed.value = it }.box },
            goal = goal,
            onRest = {
                closed.value = null
                if (it == 0f && wanted == null) kept = null
            },
        )
    val beside = wanted?.let { { stage.onEvent(Dismissed(shown.id)) } }
    Veil(stage, goal, beside)
    val surface =
        with(skin.materials.floating) {
            Modifier.fillMaxSize()
                .safeDrawingPadding()
                .padding(skin.spacing.edge)
                .wrapContentSize()
                .width(skin.spacing.dialog)
                .appear(skin.shapes.dialog, stage.appearance, skin.motion, way)
        }
    Page(
        shown,
        rememberLazyGridState(),
        stage,
        skin.materials.floating,
        PaddingValues(vertical = skin.spacing.gap),
        surface.dead(wanted == null).read(shown.title, beside),
    )
}

/**
 * Dims what lies behind a thing and takes the touches beside it: [onTap], or none while closing.
 */
@Composable
private fun Veil(stage: Stage, goal: () -> Float, onTap: (() -> Unit)?) {
    val tap by rememberUpdatedState(onTap)
    val own = remember { Ref<LayoutCoordinates>() }
    val way = Way({ own.value.whole() }, goal)
    val dim =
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
