package io.github.anastaci1a.localica.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.anastaci1a.localica.ui.components.FaceExpansion
import io.github.anastaci1a.localica.ui.components.TriggerRole
import io.github.anastaci1a.localica.ui.components.rememberControlExpansion
import kotlin.math.roundToInt

/** A gesture owns its target. A removed target never leaves a cached rectangle for
 * the next scrub, and placement and pointer input read the same moving geometry. */
@Stable
internal class SeekCancelTargetState {
    var active by mutableStateOf(false)
        private set
    var host by mutableStateOf<LayoutCoordinates?>(null)
    var hostSize by mutableStateOf(IntSize.Zero)
    var hostOrigin by mutableStateOf(Offset.Zero)
    var growth by mutableStateOf<FaceExpansion?>(null)
    var size by mutableFloatStateOf(0f)
    var bottomInset by mutableFloatStateOf(0f)

    private var shown by mutableFloatStateOf(0f)
    private var placed by mutableStateOf(false)
    /** A cancelled target only fades, so it shrinks to where it is; every other presentation has its own smaller self. */
    internal var source by mutableStateOf(TriggerRole.Itself())
        private set
    internal val cancelled get() = source.anchor != null

    /** A circle carried over from the last gesture belongs to this one only after a frame of its own. */
    fun presented(width: Float, shownSinceOpening: Boolean) { shown = width; if (shownSinceOpening) placed = true }

    fun update(active: Boolean, cancelled: Boolean = false) {
        if (active != this.active) {
            this.active = active
            // Revoke hit geometry synchronously, but retain the exact drawn placement.
            // A new gesture must be presented before it can use this target.
            placed = false
            source = TriggerRole.Itself(if (!active && cancelled) Rect(Offset(size / 2f, size / 2f), shown / 2f) else null)
            // The source first: at rest it moves the start, in flight it keeps the live edges. Composition opens, so a gesture that ends first leaves nothing.
            growth?.run { measured(source, Rect(0f, 0f, size, size)); if (!active) request(false) }
        }
    }
    val placement: IntOffset get() {
        if (host?.isAttached != true) return IntOffset.Zero
        return IntOffset(((hostSize.width - size) / 2f).roundToInt(),
            (hostSize.height - size - bottomInset).roundToInt())
    }
    val bounds: Rect? get() {
        if (host?.isAttached != true) return null
        if (!active || !placed || shown <= 0f) return null
        val at = placement
        return Rect(hostOrigin + Offset(at.x + size / 2f, at.y + size / 2f), shown / 2f)
    }
}

@Composable
internal fun SeekCancelTarget(state: SeekCancelTargetState, hovered: Boolean, bottomInset: Dp, action: String = "seek", tag: String = "cancel-seek") {
    val density = LocalDensity.current
    val face = rememberControlExpansion(state.active)
    DisposableEffect(state, face) {
        state.growth = face
        onDispose { if (state.growth === face) { state.growth = null; state.host = null } }
    }
    SideEffect {
        state.size = with(density) { CompactControlSize.roundToPx().toFloat() }
        state.bottomInset = with(density) { bottomInset.toPx() }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned {
        state.host = it
        state.hostSize = it.size
        state.hostOrigin = it.positionInRoot()
    }) {
        if (face.retained(state.active)) DragCancelTarget(hovered || state.cancelled, action, Modifier.glassShadowOffset { state.placement }
            .then(face.body(CompactControlSize, { state.source }, state::presented)).glassShadowOpacity { face.progress }.testTag(tag))
    }
}
