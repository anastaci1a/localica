package io.github.anastaci1a.localica.ui.engine

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import io.github.anastaci1a.localica.ui.spec.*
import kotlin.math.*

/** #920: a popup's one stored takeover phase (SPEC.md section 2); every takeover flag is a view of it. */
internal enum class PopupTakeover { Closed, Admitting, InWindow, Restoring }
/** A retained presentation owns takeover; its trigger and shared content borrow the current view. */
internal interface PopupTakeoverOwner {
    val takeover: PopupTakeover
    val expanded: Boolean get() = takeover == PopupTakeover.InWindow
}

/** #854: the surface kind of the enclosing popup; retained faces inside it (rememberFaceExpansion) inherit its motion. */
internal val LocalPopupKind = staticCompositionLocalOf { PopupKind.Legacy }

/** The native presenter owns one expansion and one measured rectangle. A native
 * receipt releases its gate; changing the envelope rebases those same edges. */
@Stable internal class PopupWindowMotion(
    private val clock: UiClock, spec: ExpansionSpec, key: Any, prepared: Boolean, quiet: Boolean, val kind: PopupKind = PopupKind.Legacy
) {
    val expansion = ExpandCollapse(clock, spec, false, key).also { it.usePopupLaw(clock.spec.popupMotion, kind) }
    private val model = clock.spec.popupMotion
    /** Whether this window runs the #854 spring model rather than the Legacy v0.33.21 popup law. */
    val spring = expansion.popupLaw != null
    /** #1083: whether the phase carries Fluid's g and the companions fly beside it. */
    val fluid = expansion.popupLaw?.variant == PopupMotionVariant.Fluid
    private val gate = if (!prepared) 0f else if (spring) model.preparedRamp else .25f
    // #854 §1.5: prepared origins ramp C1 off the gate and pass the overshoot; quiet row menus leave the trigger at once.
    // A Fluid flight starts at the gate: g = (phase - gate) / (1 - gate), read only while the window owns the surface.
    val geometryCurve = if (fluid) Curve.linear(-gate / (1f - gate), 1f) else if (prepared) (if (spring) Curve.ramp(model.preparedRamp, model.rampBlend) else Curve.window(.25f, 1f))
        else if (quiet && !spring) Curve.window(.14f, 1f) else Curve.linear(0f, 1f)
    val popupCurve = if (prepared) geometryCurve else Curve.linear(0f, 1f)
    val quietStrength=if(fluid) Curve.constant(1f) else Curve.window(0f,.14f)
    val quietContent=if(fluid) Curve.constant(1f) else Curve.window(0f,.25f)
    val foreground=if(fluid) Curve.linear(0f,1f) else Curve.window(.18f,.83f)
    /** Detached Pages and anchorless dialogs fade their layer late in the same phase, following v0.33's perceived fade:
     * opaque above .85, visibly fading through the middle, and gone below .05. */
    val detachedOpacity=Curve.window(.05f,.85f)
    val homeWeight=if(fluid) Curve.constant(0f) else Curve.constant(1f)+Curve.window(0f,.5f).scaled(-1f)
    val face=Curve.linear(1f,if(fluid) 0f else 1f-1f/.55f)
    /** A [plain] icon has no glass to blur into a flight, so it is gone earlier. */
    fun faceOpacity(p: Float, plain: Boolean) = (if (fluid && plain) (1f - p) / requireNotNull(model.fluid).opacityKnee else face.at(p)).coerceIn(0f, 1f)
    fun crossBlur(p: Float) = requireNotNull(model.fluid).crossBlur(p)
    /** How much a flight enlarges the content of a menu [height] dp tall, and the dp by which it blurs both slots together. */
    fun zoom(height: Float) = 1f + (requireNotNull(model.fluid).zoom(height) - 1f) * expansion.companions[3].value()
    fun lens() = requireNotNull(model.fluid).contentBlur * max(0f, expansion.companions[3].value())
    val preparationCurve = Curve.window(0f, .25f).scaled(.68359375f) +
        Curve.window(.25f, .75f).scaled(.31640625f)
    private val ranges = requireNotNull(clock.spec.geometry).maxViewportDiagonalPx.let { EdgeRanges(it, it, it, it) }
    private var rectangle by mutableStateOf<MotionRect?>(null)
    /** The surface's layout rectangle. Under Fluid it is the menu's envelope from placement to disposal: [slots] fly in and around it. */
    val bounds: MotionRectView? get() = rectangle
    /** Writes the flight's two bodies and their melt at this frame, in pixels from the corner of the placed [menu]; [home] and [origin] share one space. */
    fun slots(home: Rect, corner: Float, menu: MotionPixelRect, origin: Offset, density: Float, out: FloatArray) {
        val fly = expansion.companions
        requireNotNull(model.fluid).slots(home, corner, menu, origin, density, geometryCurve.at(expansion.phase.value()),
            fly[0].value(), fly[1].value(), fly[4].value(), out)
        out[12] = fly[2].value() * density
    }
    /** The intent: what [show] last asked for. Foreground semantics follow it, so Hide releases them at its event. */
    var shown by mutableStateOf(false); private set
    val openAtRest get() = expansion.retirementReady && expansion.boundedProgress(popupCurve) == 1f
    val moving get() = if (shown) expansion.boundedProgress(popupCurve) != 1f else !expansion.retirementReady
    private var holding = false
    private var openingEnvelope: Rect? = null
    private var nativeWindow: java.lang.ref.WeakReference<Any>? = null
    private var firstNativeMeasurement = false
    private var nativeHost: java.lang.ref.WeakReference<ShadowPlane>? = null
    init { expansion.nativeGate(gate) }
    fun attached(window: Any, host: ShadowPlane) {
        nativeHost = java.lang.ref.WeakReference(host)
        if (nativeWindow?.get() !== window) {
            firstNativeMeasurement = rectangle != null
            nativeWindow = java.lang.ref.WeakReference(window)
        }
    }
    fun show(visible: Boolean) { shown = visible; if (rectangle != null) expansion.target(visible) }
    fun hold() { holding = true; if (rectangle != null) expansion.hold() }
    fun release() { holding = false; expansion.release() }
    fun place(home: Rect, envelope: Rect, density: Float, detached: Boolean = false, corner: Float = 0f) {
        if (shown || openingEnvelope == null) openingEnvelope = envelope
        val capturedEnvelope = requireNotNull(openingEnvelope)
        // A detached window can present beyond its root viewport; its duration never exceeds the admitted travel.
        val basis = ExpansionBasis(home, capturedEnvelope, density, if (detached) minOf(maxOf(capturedEnvelope.width,
            capturedEnvelope.height), requireNotNull(clock.spec.geometry).maxViewportDiagonalPx) else null)
        // The lane ends as a part of the pixels the menu is drawn on, so its corner at rest is the static one.
        if (fluid && capturedEnvelope.width > 0f) expansion.cornerRatio = corner / popupPixelBounds(capturedEnvelope).width
        if (rectangle == null) {
            expansion.setBasis(basis)
            val rect = MotionRect(clock, if (fluid) capturedEnvelope else home, ranges, expansion)
            expansion.bind(rect, if (fluid) Curve.constant(1f) else geometryCurve)
            rectangle = rect
        } else {
            val initialized = !holding && firstNativeMeasurement && nativeHost?.get()?.let { expansion.initializeNativeHome(basis, it) } == true
            if (!initialized) expansion.setBasis(basis)
        }
        firstNativeMeasurement = false
        expansion.target(shown)
        if (holding) expansion.hold()
    }
    fun updateSpec(spec: ExpansionSpec) = expansion.updateSpec(spec)
    fun dispose() = expansion.dispose()
}

/** #1083: a Fluid flight's two drawn bodies at [g], in pixels from [menu]'s corner. Slot 0 brings the menu out of a square on its trigger,
 * slot 1 takes the trigger to a droplet in the menu. [home] shares [menu]'s space once [origin] is taken off; the laws round in dp. */
internal fun FluidMotion.slots(home: Rect, homeCorner: Float, menu: MotionPixelRect, origin: Offset, density: Float,
    g: Float, kick: Float, companion: Float, lane: Float, out: FloatArray) {
    val w = menu.width / density; val h = menu.height / density; val left = menu.left / density; val top = menu.top / density
    val homeW = home.width / density; val homeH = home.height / density
    val x = (home.left - origin.x) / density; val y = (home.top - origin.y) / density
    val midX = x + homeW / 2; val midY = y + homeH / 2; val ds = min(homeW, homeH)
    fun to(start: Float, end: Float) = start * (1f - g) + end * g
    // On this grid edge + corner is exact. Off it a path reads back unequal corners, and the GPU draws those with a softer edge than the menu at rest.
    fun px(dp: Float) = round(dp * density * 1024f) / 1024f
    fun body(at: Int, cx: Float, cy: Float, width: Float, height: Float, corner: Float, scale: Float, amount: Float) {
        val halfW = width * scale / 2; val halfH = height * scale / 2; val y0 = cy + fluidKick(amount, midY, top, h) * scale
        out[at] = px(cx - halfW - left); out[at + 1] = px(y0 - halfH - top); out[at + 2] = px(cx + halfW - left); out[at + 3] = px(y0 + halfH - top)
        out[at + 4] = px(corner.coerceIn(0f, min(width, height) / 2) * scale); out[at + 5] = scale
    }
    body(0, to(fluidPivotOrigin(midX, homeW, x, x + homeW, w) + w / 2, left + w / 2), to(fluidPivotOrigin(midY, homeH, y, y + homeH, w) + w / 2, top + h / 2),
        w, to(w, h), lane * w, to(pivotScale(homeH, w, h), 1f), kickAmount * kick)
    body(6, to(midX, companionOrigin(midX, left + w / 2, left, left + w, ds) + ds / 2), to(midY, companionOrigin(midY, top + h / 2, top, top + h, ds) + ds / 2),
        to(homeW, ds), to(homeH, ds), to(homeCorner / density, ds / 2), to(1f, companionScale), companionKick * companion)
}

/** How much further than the lens's own margin a flight from [home] may leave the [menu], in pixels. The 32 dp cover a reversal's overshoot:
 * with that margin, up to 53 dp around a menu over its trigger. Even, so the lens's half resolution samples the scene where it does at rest. */
internal fun flightOverhang(home: Rect, menu: MotionPixelRect, density: Float) = ceil((maxOf(menu.left - home.left, home.right - menu.right,
    maxOf(menu.top - home.top, home.bottom - menu.bottom), 0f) + 32f * density) / 2f) * 2f

/** The effect radius of a Gaussian [sigma] wide, both in pixels: 0 where the effect would change nothing. */
internal fun blurRadius(sigma: Float) = max(0f, (sigma - .5f) / .57735f)
internal fun blurEffect(radius: Float) = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
/** [presentedAlpha] with a blur [sigma] dp wide in the same layer. */
internal inline fun Modifier.presentedContent(crossinline alpha: () -> Float, crossinline sigma: () -> Float) =
    graphicsLayer { this.alpha = alpha(); renderEffect = blurEffect(blurRadius(sigma() * density)) }

/** #854: a popup's kind follows its placement and its trigger's role, which bind after the first composition, but it changes only
 * while the popup is not present. One owner then serves a whole presentation: its native gate coroutine, window attachment and faces
 * never hold a disposed owner, and a kind that settles while open (a menu first composed visible before its trigger is measured)
 * applies from the next presentation. */
internal class PopupKindLatch(private var committed: PopupKind) {
    fun settle(derived: PopupKind, present: Boolean): PopupKind = if (present) committed else derived
    fun commit(kind: PopupKind) { committed = kind }
}

/** The kind of [key]'s popup this composition: [derived] while not [present], else the kind its present owner was built with.
 * The latch commits only applied compositions. */
@Composable internal fun settledPopupKind(key: Any, derived: PopupKind, present: Boolean): PopupKind {
    val latch = remember(key) { PopupKindLatch(derived) }
    val kind = latch.settle(derived, present)
    SideEffect { latch.commit(kind) }
    return kind
}

/** The Engine owns construction, spec updates and disposal; hosts borrow its view. */
@Composable internal fun rememberPopupWindowMotion(key: Any, prepared: Boolean, quiet: Boolean, kind: PopupKind = PopupKind.Legacy): PopupWindowMotion {
    val clock = ownerClock()
    val spec = io.github.anastaci1a.localica.ui.spec.LocalUiSpec.current.spec.expansion
    // [kind] is settled (settledPopupKind): it changes only at closed rest, and a changed kind is a new owner, never a retarget.
    val motion = remember(clock, key, kind) { PopupWindowMotion(clock, spec, key, prepared, quiet, kind) }
    SideEffect { motion.updateSpec(spec) }
    DisposableEffect(motion) { onDispose { motion.dispose() } }
    return motion
}
