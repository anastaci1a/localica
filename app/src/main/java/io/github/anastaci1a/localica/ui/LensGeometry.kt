package io.github.anastaci1a.localica.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.*

/** The outline and the optical crown are independent: a small outline corner must
 * never turn an expanded lens into a flat plate with a bevel around its perimeter. */
internal data class LensGeometry(val bounds: Rect, val corner: Float) {
    val span get() = min(bounds.width, bounds.height) / 2f

    /** A single smooth membrane across the face, constrained by its rectangular
     * sides and circular corners. A radial gauge partitions a box into directional
     * wedges: even continuous normals then leave visible changes in curvature. */
    fun field(point: Offset): LensField {
        val p = point - bounds.center
        if (span <= 0f || p.getDistanceSquared() < .0000001f) return LensField(span, Offset.Zero)
        val r = corner.coerceIn(0f, span)
        val half = Offset(bounds.width / 2f, bounds.height / 2f)
        val core = half - Offset(r, r)
        val q = Offset(max(abs(p.x) - core.x, 0f), max(abs(p.y) - core.y, 0f))
        val outside = max(max(abs(p.x) - half.x, abs(p.y) - half.y), q.getDistance() - r)
        val sx = (1f - p.x * p.x / (half.x * half.x)).coerceAtLeast(0f)
        val sy = (1f - p.y * p.y / (half.y * half.y)).coerceAtLeast(0f)
        val rectangle = sx * sy
        val rectangleGradient = Offset(-2f * p.x * sy / (half.x * half.x), -2f * p.y * sx / (half.y * half.y))
        val roundWeight = r * r / (half.x * half.y)
        val rounded = if (r > 0f) (1f - q.getDistanceSquared() / (r * r)).coerceAtLeast(0f) else 1f
        val roundedGradient = if (r > 0f) Offset(-2f * sign(p.x) * q.x, -2f * sign(p.y) * q.y) / (r * r) else Offset.Zero
        // Weighted harmonic mean preserves either boundary's zero without a min,
        // max or angular switch across the interior. A circle stays exactly radial.
        val denominator = (1f - roundWeight) * rounded + roundWeight * rectangle
        val potential: Float
        val gradient: Offset
        if (denominator > .0000001f) {
            potential = rectangle * rounded / denominator
            gradient = (rectangleGradient * ((1f - roundWeight) * rounded * rounded) +
                roundedGradient * (roundWeight * rectangle * rectangle)) / (denominator * denominator)
        } else {
            potential = 0f
            // At a shared side both vanish; take their inward limiting derivative.
            val a = rectangleGradient.getDistance()
            val b = roundedGradient.getDistance()
            gradient = if (a > 0f && b > 0f) (rectangleGradient / a + roundedGradient / b) *
                (.5f * a * b / ((1f - roundWeight) * b + roundWeight * a)) else rectangleGradient
        }
        val radial = sqrt((1f - potential).coerceAtLeast(.0000001f))
        return LensField(if (outside > 0f) -outside else span * (1f - radial), gradient * (span / (2f * radial)))
    }
}
internal data class LensField(val distance: Float, val inward: Offset)

/** Precision noise in coordinate subtraction must not rebuild a silhouette while
 * its content simply translates. The origin retains full subpixel precision. */
internal fun localLensRegions(regions: List<SelectionRegion>, origin: Offset,
    previous: List<SelectionRegion>? = null): List<SelectionRegion> {
    var result: MutableList<SelectionRegion>? = if(previous?.size==regions.size)null else ArrayList(regions.size)
    fun stable(value: Float) = round(value * 64f) / 64f
    for(i in regions.indices) {
        val region=regions[i];val bounds=region.bounds
        val l=stable(bounds.left-origin.x);val t=stable(bounds.top-origin.y)
        val r=stable(bounds.right-origin.x);val b=stable(bounds.bottom-origin.y)
        val old=previous?.getOrNull(i)
        if(old!=null && old.bounds.left.toBits()==l.toBits() && old.bounds.top.toBits()==t.toBits() &&
            old.bounds.right.toBits()==r.toBits() && old.bounds.bottom.toBits()==b.toBits() && old.corner==region.corner) {
            result?.add(old)
        } else {
            if(result==null)result=ArrayList<SelectionRegion>(regions.size).also { next -> for(j in 0 until i)next.add(previous!![j]) }
            result.add(SelectionRegion(Rect(l,t,r,b),region.corner))
        }
    }
    return result ?: previous ?: emptyList()
}
