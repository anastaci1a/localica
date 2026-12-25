package io.github.anastaci1a.localica.ui

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asAndroidPath
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A small compound control shares one outline, optical field and shadow union.
 * Keep display and sampled-resolution geometry separately; translating a control
 * never rebuilds its field. Distance pixels are only created if optics need them. */
internal data class GlassSilhouetteGeometry(val bodies: List<RoundRect>, var fieldWeight: Float = 1f,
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
    /** A flight's two bodies, six numbers each: left, top, right, bottom, corner and scale. [parts] are their paths. The last number is
     * the melt: the outline is where the union of the bodies, blurred by a Gaussian of that radius, is still at least half covered. */
    val slots = FloatArray(if (flight) 13 else 0)
    private val written = slots.copyOf()
    val parts = List(if (flight) 2 else 0) { Path() }
    /** The slot that holds the other, or -1 while both show. */
    var outer = -1; private set
    /** Whether [path] is the contour of the melt. It is the plain union when the melt is too small for the samples to carry. */
    var melted = false; private set
    /** The slot whose own path is the whole outline, or -1. */
    val sole get() = if (melted) -1 else outer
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
        LensGeometry(bounds.let { Rect(it.left * resolution, it.top * resolution, it.right * resolution + spare.x, it.bottom * resolution + spare.y) }, s[larger + 4] * resolution)
    }
    private val larger get() = slots.let { s -> if ((s[2] - s[0]) * (s[3] - s[1]) >= (s[8] - s[6]) * (s[9] - s[7])) 0 else 6 }
    private val span get() = slots.let { s -> min(max(s[2], s[8]) - min(s[0], s[6]), max(s[3], s[9]) - min(s[1], s[7])) / 2f }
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
        shape()
    }
    private fun shape() {
        charted = false
        for (slot in 0..1) {
            val i = slot * 6; val part = parts[slot].asAndroidPath()
            part.rewind()
            part.addRoundRect(slots[i], slots[i + 1], slots[i + 2], slots[i + 3], slots[i + 4], slots[i + 4], android.graphics.Path.Direction.CW)
        }
        outer = if (holds(0, 6)) 0 else if (holds(6, 0)) 1 else -1
        layOut()
        val outline = path.asAndroidPath(); val first = parts[0].asAndroidPath(); val second = parts[1].asAndroidPath()
        if (melted) { sample(); trace(outline) }
        else if (outer >= 0) outline.set(if (outer == 0) first else second)
        else if (!outline.op(first, second, android.graphics.Path.Op.UNION)) {
            // Both contours wind the same way, so together they still fill the union.
            failedUnions++; outline.set(first); outline.addPath(second)
        }
    }

    /** The flat spans of both axes, at most three each, x before y: a start and a length. The melt is sampled on the bodies [squeezed]
     * together without them, for nothing changes along a flat span, and is stretched back. */
    val cuts = FloatArray(if (flight) 12 else 0)
    private val squeezed = slots.copyOf()
    /** The first sample's x and y, the step, and the columns and rows; [lensGrid] is the same over the whole union. */
    val grid = FloatArray(if (flight) 5 else 0)
    val lensGrid = grid.copyOf()
    /** At each sample the distance to the union and to the melt, both negative inside. */
    private val near = FloatArray(if (flight) 4096 else 0); private val melt = near.copyOf(); private val passed = near.copyOf()
    private val seen = BooleanArray(near.size); private val weights = FloatArray(if (flight) 13 else 0)
    private fun layOut() {
        val sigma = slots[12]
        var margin = 3f * sigma
        // A corner also keeps three samples to itself, whose step only a first layout can tell.
        repeat(2) {
            cut(margin, if (lensed) max(margin, span) else margin)
            for (i in 0..11) squeezed[i] = if (i % 6 < 4) squeeze(slots[i], i % 2) else slots[i]
            meltGrid(squeezed, sigma, grid)
            margin = max(margin, 3f * grid[2])
        }
        melted = sigma * sigma - grid[2] * grid[2] / 12f > 0f
    }
    /** Cuts what is further than [outside] and [inside] from every corner. */
    private fun cut(outside: Float, inside: Float) {
        cuts.fill(0f)
        for (axis in 0..1) {
            var at = axis * 6; var end = Float.NEGATIVE_INFINITY
            while (true) {
                var from = Float.POSITIVE_INFINITY; var to = end
                for (zone in 0..3) {
                    val body = zone / 2 * 6; val corner = slots[body + 4] + inside
                    val a = if (zone % 2 == 0) slots[body + axis] - outside else slots[body + axis + 2] - corner
                    val b = if (zone % 2 == 0) slots[body + axis] + corner else slots[body + axis + 2] + outside
                    if (b > end && a < from) { from = a; to = b }
                }
                if (to == end) break
                if (from > end && end > Float.NEGATIVE_INFINITY) { cuts[at++] = end; cuts[at++] = from - end }
                end = to
            }
        }
    }
    private fun squeeze(v: Float, axis: Int): Float { var out = v; for (i in axis * 6..axis * 6 + 4 step 2) out -= min(cuts[i + 1], max(0f, v - cuts[i])); return out }
    private fun stretch(v: Float, axis: Int): Float { var out = v; for (i in axis * 6..axis * 6 + 4 step 2) if (out > cuts[i]) out += cuts[i + 1]; return out }
    private fun distance(body: Int, x: Float, y: Float): Float {
        val s = squeezed; val r = s[body + 4]
        val qx = abs(x - (s[body] + s[body + 2]) / 2f) - (s[body + 2] - s[body]) / 2f + r
        val qy = abs(y - (s[body + 1] + s[body + 3]) / 2f) - (s[body + 3] - s[body + 1]) / 2f + r
        val ox = max(qx, 0f); val oy = max(qy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
    }
    private fun sample() {
        val sigma = slots[12]; val h = grid[2]; val nx = grid[3].toInt(); val ny = grid[4].toInt()
        for (q in 0 until nx * ny) {
            val x = grid[0] + q % nx * h; val y = grid[1] + q / nx * h
            val a = distance(0, x, y); val b = distance(6, x, y)
            var d = min(a, b); var cover = (.5f - d / h).coerceIn(0f, 1f)
            // The distance to one edge cannot tell how much of the cell a seam between two leaves open.
            if (melted && abs(a) < h && abs(b) < h) {
                cover = 0f
                for (k in 0..3) { val u = x + (k % 2 - .5f) * h / 2f; val v = y + (k / 2 - .5f) * h / 2f
                    cover += (.5f - 2f * min(distance(0, u, v), distance(6, u, v)) / h).coerceIn(0f, 1f) / 4f }
                if (cover > .5f) d = min(d, h * (.5f - cover))
            }
            near[q] = d; melt[q] = if (melted) cover else d
        }
        if (!melted) return
        // The coverage of a cell is a box filter already, and the blur leaves its variance out.
        val variance = sigma * sigma - h * h / 12f; val reach = min(12, ceil(3f * sqrt(variance) / h).toInt()); var sum = 0f
        for (k in 0..reach) { weights[k] = exp(-k * h * k * h / (2f * variance)); sum += if (k == 0) weights[k] else 2f * weights[k] }
        for (k in 0..reach) weights[k] /= sum
        blur(melt, passed, reach, nx, 1, ny, nx)
        blur(passed, melt, reach, ny, nx, nx, 1)
        for (q in 0 until nx * ny) {
            val x = -sigma * probit(melt[q])
            melt[q] = x + (near[q] - x) * ((abs(x) - 2f * sigma) / (.5f * sigma)).coerceIn(0f, 1f)
        }
    }
    private fun blur(from: FloatArray, to: FloatArray, reach: Int, count: Int, stride: Int, lines: Int, line: Int) {
        for (j in 0 until lines) for (i in 0 until count) {
            var sum = 0f
            for (k in max(-reach, -i)..min(reach, count - 1 - i)) sum += weights[abs(k)] * from[j * line + (i + k) * stride]
            to[j * line + i * stride] = sum
        }
    }
    /** Marching squares, followed along each contour with a sample outside the melt on its left and the one inside on its right, so every
     * contour closes. Each has such a pair side by side in a row somewhere, and starts there. */
    private fun trace(outline: android.graphics.Path) {
        val h = grid[2]; val nx = grid[3].toInt(); val m = melt
        outline.rewind(); seen.fill(false)
        for (start in 0 until nx * grid[4].toInt() - 1) {
            if (seen[start] || start % nx == nx - 1 || m[start] < 0f || m[start + 1] >= 0f) continue
            var l = start; var r = start + 1
            do {
                val t = m[l] / (m[l] - m[r])
                val x = stretch(grid[0] + (l % nx + (r % nx - l % nx) * t) * h, 0)
                val y = stretch(grid[1] + (l / nx + (r / nx - l / nx) * t) * h, 1)
                if (l == start && r == start + 1) outline.moveTo(x, y) else outline.lineTo(x, y)
                if (r == l + 1) seen[l] = true
                val ahead = when (r - l) { 1 -> -nx; nx -> 1; -1 -> nx; else -> -1 }
                val a = l + ahead; val b = r + ahead
                if (m[a] < 0f && (m[b] < 0f || (m[l] + m[b]) + (m[r] + m[a]) < 0f)) r = a else if (m[b] < 0f) { l = a; r = b } else l = b
            } while (l != start || r != start + 1)
            outline.close()
        }
    }

    private val still by lazy { if (description.fieldWeight > 0f && description.splitInner == null) LensDistanceMap.create(path) else null }
    /** Two, because the lens binds a field again only when it is another bitmap. */
    private val maps by lazy { List(2) { LensDistanceMap.retained() } }
    private var turn = 0; private var charted = false
    /** Once a lens has asked for a flight's field, its corners also keep the lens's whole span. */
    private var lensed = false
    /** A flight has none while one body is its whole outline: there the lens's own rounded rectangle is exact. With each new field the
     * [description] says how much of it the lens takes: all of it once the melt is a pixel away from that rectangle. */
    val field: LensDistanceMap? get() {
        if (flight && !lensed) { lensed = true; shape() }
        return if (!flight) still else if (sole >= 0) null else { if (!charted) chart(); maps[turn].also { it.place(lensGrid, resolution) } }
    }
    private fun chart() {
        if (!melted) sample()
        charted = true; turn = 1 - turn; var weight = 0f
        val h = grid[2]; val nx = grid[3].toInt(); val ny = grid[4].toInt(); val depth = span; val body = larger; val m = melt; val g = lensGrid
        for (q in 0 until nx * ny) weight = min(1f, max(weight, abs(m[q].coerceIn(-depth, 0f) - distance(body, grid[0] + q % nx * h, grid[1] + q / nx * h).coerceIn(-depth, 0f))))
        description.fieldWeight = weight
        meltGrid(slots, slots[12], g)
        for (row in 0 until g[4].toInt()) for (column in 0 until g[3].toInt()) {
            val x = (squeeze(g[0] + column * g[2], 0) - grid[0]) / h; val y = (squeeze(g[1] + row * g[2], 1) - grid[1]) / h
            val i = x.toInt().coerceIn(0, nx - 2); val j = y.toInt().coerceIn(0, ny - 2); val q = j * nx + i
            val top = m[q + 1] - m[q]; val slope = top + (m[q + nx + 1] - m[q + nx] - top) * (y - j)
            val left = m[q + nx] - m[q]; val fall = left + (m[q + nx + 1] - m[q + 1] - left) * (x - i)
            maps[turn].put(column, row, -(m[q] + top * (x - i) + fall * (y - j)), -slope / h, -fall / h)
        }
        maps[turn].show(g[3].toInt(), g[4].toInt())
    }
}

/** Lays the melt's samples, centred, over the union of [s] and the room its blur takes: at most 4096, and 128 along either side. */
internal fun meltGrid(s: FloatArray, sigma: Float, out: FloatArray) {
    val left = min(s[0], s[6]) - 2.5f * sigma; val w = max(s[2], s[8]) + 2.5f * sigma - left
    val top = min(s[1], s[7]) - 2.5f * sigma; val h = max(s[3], s[9]) + 2.5f * sigma - top
    val step = max(max(2f, sigma / 4f), max(w * h / (sqrt((w + h) * (w + h) + 4092f * w * h) - (w + h)), max(w, h) / 126f))
    val nx = (w / step).toInt() + 2; val ny = (h / step).toInt() + 2
    out[0] = left - ((nx - 1) * step - w) / 2f; out[1] = top - ((ny - 1) * step - h) / 2f; out[2] = step
    out[3] = nx.toFloat(); out[4] = ny.toFloat()
}

/** The inverse of the normal distribution between -2.6 and 2.6, integrated outwards from its middle. */
private val probits: FloatArray = FloatArray(256).also { table ->
    var x = 0.0
    fun rise(at: Double) = NormalSpan / 255 / 64 * sqrt(2 * Math.PI) * exp(at * at / 2)
    for (i in 128..255) {
        repeat(if (i == 128) 32 else 64) { x += rise(x + rise(x) / 2) }
        table[i] = x.toFloat(); table[255 - i] = -table[i]
    }
}
private const val NormalSpan = .990677624
private fun probit(p: Float): Float {
    val at = ((p - .5f) / NormalSpan.toFloat() * 255f + 127.5f).coerceIn(0f, 255f); val i = min(at.toInt(), 254)
    return probits[i] + (probits[i + 1] - probits[i]) * (at - i)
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
