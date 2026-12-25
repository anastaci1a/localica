package io.github.anastaci1a.localica.ui

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidPath
import kotlin.math.max
import kotlin.math.min

/** A small compound control shares one outline, optical field and shadow union.
 * Keep display and sampled-resolution geometry separately; translating a control
 * never rebuilds its field. Distance pixels are only created if optics need them. */
internal data class GlassSilhouetteGeometry(val bodies: List<RoundRect>, val fieldWeight: Float = 1f,
    val circles: Pair<Offset, Offset>? = null, val rimSplit: Float = 0f, val splitInner: Float? = null,
    val corner: Float? = null)

/** With [slots] it is a flight: two bodies written at every draw into one retained frame, in display pixels and free to leave the surface. */
internal class GlassSilhouette(private val slots: ((FloatArray) -> Unit)? = null, private val describe: (Size) -> GlassSilhouetteGeometry) {
    private val frames = mutableListOf<GlassSilhouetteFrame>()
    val flight = slots != null
    /** How much further than at rest the lens must record around the surface for a flight, in pixels. */
    var overhang by mutableFloatStateOf(0f)
    /** The lens records at a [resolution] of its own, in a [size] rounded up to whole pixels. Another frame is described at that size; a flight stays in the display pixels of its [surface], so its frame has to know both. */
    fun frame(size: Size, resolution: Float = 1f, surface: Size = size): GlassSilhouetteFrame {
        if (slots != null) return (frames.firstOrNull() ?: GlassSilhouetteFrame(describe(size), true).also { frames += it }).also { it.resolution = resolution; it.spare = Offset(size.width - surface.width * resolution, size.height - surface.height * resolution); it.fly(slots) }
        val next = describe(size)
        frames.firstOrNull { it.description == next }?.let { return it }
        return GlassSilhouetteFrame(next).also {
            frames += it
            if (frames.size > 2) frames.removeAt(0)
        }
    }
}

internal class GlassSilhouetteFrame(val description: GlassSilhouetteGeometry, private val flight: Boolean = false) {
    /** A flight's two bodies, six numbers each: left, top, right, bottom, corner and scale. [parts] are their paths. */
    val slots = FloatArray(if (flight) 12 else 0)
    private val written = slots.copyOf()
    val parts = List(if (flight) 2 else 0) { Path() }
    /** The slot that holds the other and so is the whole outline, or -1 while both show. */
    var outer = -1; private set
    var failedUnions = 0; private set
    val bodies: List<RoundRect> get() = if (!flight) description.bodies else (0..1).filter { shows(it) }.map { slot -> val i = slot * 6
        RoundRect(slots[i], slots[i + 1], slots[i + 2], slots[i + 3], CornerRadius(slots[i + 4])) }
    val path = description.bodies.fold(Path()) { combined, body ->
        Path.combine(PathOperation.Union, combined, Path().apply { addRoundRect(body) })
    }
    private val settled = path.getBounds().let { LensGeometry(it, description.corner ?: (it.height / 2f)) }
    var resolution = 1f; var spare: Offset = Offset.Zero
    val bounds: Rect get() = if (!flight) settled.bounds else slots.let { s -> Rect(min(s[0], s[6]), min(s[1], s[7]), max(s[2], s[8]), max(s[3], s[9])) }
    /** The lens keeps one rounded rectangle: a flight's is its bounds with the corner of the larger body, both at the lens's [resolution]. Its far edges take the [spare] that a surface at rest fills. */
    val geometry: LensGeometry get() = if (!flight) settled else slots.let { s ->
        val larger = if ((s[2] - s[0]) * (s[3] - s[1]) >= (s[8] - s[6]) * (s[9] - s[7])) 4 else 10
        LensGeometry(bounds.let { Rect(it.left * resolution, it.top * resolution, it.right * resolution + spare.x, it.bottom * resolution + spare.y) }, s[larger] * resolution)
    }
    fun shows(slot: Int) = outer < 0 || outer == slot
    /** Whether the body at [a] contains the one at [b], its rounded corners included. */
    private fun holds(a: Int, b: Int): Boolean {
        val s = slots
        val x = max(s[a] - s[b], s[b + 2] - s[a + 2]); val y = max(s[a + 1] - s[b + 1], s[b + 3] - s[a + 3])
        val r = max(s[a + 4] - s[b + 4], 0f); val cx = max(x + r, 0f); val cy = max(y + r, 0f)
        return x <= 0f && y <= 0f && (cx == 0f || cy == 0f || cx * cx + cy * cy <= r * r)
    }
    /** Rewrites the retained paths, whose contents every recorded draw has already copied. Allocates nothing. */
    fun fly(write: (FloatArray) -> Unit) {
        write(written)
        if (written.contentEquals(slots)) return
        written.copyInto(slots)
        for (slot in 0..1) {
            val i = slot * 6; val part = parts[slot].asAndroidPath()
            part.rewind()
            part.addRoundRect(slots[i], slots[i + 1], slots[i + 2], slots[i + 3], slots[i + 4], slots[i + 4], android.graphics.Path.Direction.CW)
        }
        outer = if (holds(0, 6)) 0 else if (holds(6, 0)) 1 else -1
        val outline = path.asAndroidPath(); val first = parts[0].asAndroidPath(); val second = parts[1].asAndroidPath()
        if (outer >= 0) outline.set(if (outer == 0) first else second)
        else if (!outline.op(first, second, android.graphics.Path.Op.UNION)) {
            // Both contours wind the same way, so together they still fill the union.
            failedUnions++; outline.set(first); outline.addPath(second)
        }
    }
    val field by lazy { if (!flight && description.fieldWeight > 0f && description.splitInner == null) LensDistanceMap.create(path) else null }
}

@Composable internal fun rememberGlassSilhouette(bodies: (Size) -> List<RoundRect>): GlassSilhouette {
    val latest by rememberUpdatedState(bodies)
    return remember { GlassSilhouette { GlassSilhouetteGeometry(latest(it)) } }
}

/** Inner corners round first, narrowing the shared neck before a gap opens. */
internal fun splitPillBodies(size: Size, progress: Float): List<RoundRect> {
    val p = progress.coerceIn(0f, 1f)
    val radius = size.height / 2f
    // B1: two bodies from rest, the second a zero-width neck, so following the phase never adds one.
    if (p == 0f) return listOf(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius)), RoundRect(size.width / 2f, 0f, size.width / 2f, size.height))
    val gap = size.height / 6f * ((p - .5f) * 2f).coerceIn(0f, 1f)
    val half = (size.width - gap) / 2f
    // Finish closing the neck before separating the bodies. Opening a gap while
    // their inner edges are still straight would erase a finite bridge in a frame.
    val inner = CornerRadius(radius * (p * 2f).coerceIn(0f, 1f))
    val outer = CornerRadius(radius)
    return listOf(RoundRect(0f, 0f, half, size.height, outer, inner, inner, outer),
        RoundRect(half + gap, 0f, size.width, size.height, inner, outer, outer, inner))
}

/** Draw-space deformation shared by a compound body's shadow and its surface. */
internal fun RoundRect.deformed(shape: GlassShape, pivot: Offset, translation: Offset = Offset.Zero): RoundRect {
    val sx = shape.scaleX(); val sy = shape.scaleY()
    fun x(value: Float) = pivot.x + (value - pivot.x) * sx + translation.x
    fun y(value: Float) = pivot.y + (value - pivot.y) * sy + translation.y
    fun CornerRadius.scaled() = CornerRadius(this.x * sx, this.y * sy)
    return RoundRect(x(left), y(top), x(right), y(bottom), topLeftCornerRadius.scaled(),
        topRightCornerRadius.scaled(), bottomRightCornerRadius.scaled(), bottomLeftCornerRadius.scaled())
}
