package io.github.anastaci1a.localica.skin.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow

// The source of every value here is in docs/glass_flight.md. A pixel here is one of iOS.

private const val PIXELS = 3f // in a dp
private const val APART = 4f // the pixels between two points

// How far around the glass the picture goes, and how many melts beyond it iOS begins its pixels.
private const val AROUND = 48 * PIXELS
private const val BEYOND = 2.8f

// The variance from which a melt is a large one.
private const val MUCH = 100

// The variance up to which one round of the blur goes, and that up to which it is the small one.
private const val ROUND = 37.21f
private const val SMALL = 0.6f
private const val LIGHTEST = 0.002f // the least that two pixels of a round count

/**
 * What a pixel is made of: a weight for each pixel on one side of its middle, and the same on the
 * other. The first lies [shift] of a pixel from the middle. If that is none, it counts twice.
 */
private class Row(private val shift: Float) {
    val side = FloatArray(size = 64)
    val last
        get() = side.indexOfLast { it > 0 }

    /** Takes this [weight] on each side [at] a place, mixed of the two pixels around that. */
    fun take(at: Float, weight: Float) = apply {
        val place = max(abs(at) - shift, 0f)
        side[place.toInt()] += weight * (1 - place % 1)
        side[place.toInt() + 1] += weight * (place % 1)
    }

    /**
     * This row of pixels so [large], each [made] of others, told in those that lie so far [apart].
     */
    fun of(made: Row, large: Float, apart: Float = 1f): Row {
        val all = Row(if (apart == 1f) shift else 0f)
        for (i in 0..last) for (j in 0..made.last) {
            val weight = side[i] * made.side[j]
            all.take(((i + shift) * large + j + made.shift) / apart, weight)
            all.take(((i + shift) * large - j - made.shift) / apart, weight)
        }
        return all
    }
}

private val itself = Row(shift = 0f).take(at = 0f, weight = 0.5f)

/** A bell curve of this [variance] over so [many] pixels on each side. */
private fun bell(variance: Float, many: Int, shift: Float) =
    Row(shift).apply {
        for (i in 0 until many) side[i] = exp(-(i + shift).pow(2) / (2 * variance))
        if (shift == 0f) side[0] /= 2f
        val all = 2 * side.sum()
        for (i in 0 until many) side[i] /= all
    }

/** The blur of this [variance] in the smallest picture. */
private fun blur(variance: Float): Row {
    if (variance <= SMALL) {
        val beside = 2 * exp(-1 / (2 * variance))
        return Row(shift = 0f).take(at = 2 * beside / (1 + beside).pow(2), weight = 0.5f)
    }
    val rounds = ceil(variance / ROUND)
    val once = bell(variance / rounds, many = 14, shift = 0f)
    val side = once.side
    for (i in 2..once.last step 2) if (side[i] + side[i + 1] < LIGHTEST) side.fill(0f, i, i + 2)
    // The first two have what is left.
    val more = 1 + (1 - 2 * side.sum()) / (2 * (side[0] + side[1]))
    side[0] *= more
    side[1] *= more
    return if (rounds == 1f) once else once.of(once, large = 1f)
}

/**
 * The passes for a [melt], multiplied out: [first] of points into pixels so [large], [then] these.
 */
private class Passes(melt: Float) {
    val large: Float
    val first: Row
    val then: Row

    init {
        var left = melt * melt
        val much = left > MUCH
        var size = 1f
        var made = itself
        fun most(large: Float, small: Float) = if (much) large else small
        fun shrink(by: Int, variance: Float, many: Int) {
            made = bell(variance, many, shift = 0.5f).of(made, size)
            left = (left - variance) / (by * by)
            size *= by
        }
        while (left > most(large = 137.64f, small = 73.64f)) shrink(
            by = 4,
            variance = 17.64f,
            many = 13,
        )
        while (left > most(large = 56.25f, small = 12.25f)) shrink(
            by = 2,
            variance = 10.24f,
            many = 7,
        )
        val blur = blur(left)
        // What is two points large or more costs less if it is blurred on its own.
        val apart = size > APART
        large = max(size, APART)
        first = (if (apart) itself else blur).of(made, size, APART)
        then = if (apart) blur else itself
    }
}

/** The pixels along one side of the picture, for glass from [least] to [most]. */
private class Side(least: Float, most: Float, middle: Float?, melt: Float, large: Float) {
    /** Where the first is: in the [middle] of one piece alone, as beyond that all is the same. */
    val start =
        middle
            ?: (floor(least - BEYOND * melt) + large / 2).let {
                it + floor((least - AROUND - it) / large) * large
            }
    val count = ceil((most + AROUND - start) / large) + 1
}

/**
 * The [picture] of a melt. The first of its so many pixels is [start] from the middle of the glass,
 * and one is so [large], both in dp. The shadow of the glass has the layer [shade].
 */
internal class Melted(
    val picture: GraphicsLayer,
    val shade: GraphicsLayer,
    val start: Offset,
    val large: Float,
    val count: Offset,
)

/**
 * Blurs the distance to the nearer of two pieces of glass as iOS does, on the graphics chip, in
 * three or five passes for each frame. The programs of the glass read it.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Melt(layer: () -> GraphicsLayer) {
    private val sums = layer()

    // Android would run the passes anew for each clip this is drawn in, and cut all to that.
    private val picture = layer().apply { compositingStrategy = CompositingStrategy.Offscreen }
    private val shade = layer()

    /** The picture for this [glass], if it melts. */
    fun DrawScope.melted(glass: Rim): Melted? {
        val other = glass.other
        if (other == null || glass.melt == 0f) return null
        val pixel = density / PIXELS
        val melt = glass.melt / pixel
        val passes = Passes(melt)
        val large = passes.large
        fun box(of: Rim) =
            (of.size / pixel).let { Rect((of.away - glass.away) / pixel - it.center, it) }
        val one = box(glass)
        val two = box(other)
        val alone = if (glass.holds(other)) one else two.takeIf { other.holds(glass) }
        val left = minOf(one.left, two.left)
        val top = minOf(one.top, two.top)
        val x = Side(left, maxOf(one.right, two.right), alone?.center?.x, melt, large)
        val y = Side(top, maxOf(one.bottom, two.bottom), alone?.center?.y, melt, large)
        val start = Offset(x.start, y.start)
        val count = Offset(x.count, y.count)

        val apart = large / APART
        val blurred = passes.then.takes(count, apart = 1f)
        val points = passes.first.takes(blurred, apart)
        val before = passes.then.last * large + passes.first.last * APART
        val from = (start - Offset(before, before)) / PIXELS
        distances.outline(glass, Offset.Zero, density, Offset(1f, 1f))
        distances.setFloatUniform("from", from.x, from.y)
        var all =
            RenderEffect.createRuntimeShaderEffect(distances, "blurred")
                .summed(passes.first, blurred, apart)
        if (passes.then !== itself) all = all.summed(passes.then, count, apart = 1f)
        sums.renderEffect = all.asComposeRenderEffect()
        val size = IntSize(filled(points.x), filled(points.y))
        sums.record(size) { drawRect(Color.Black) }
        picture.record(size) { drawLayer(sums) }
        return Melted(picture, shade, start / PIXELS, large / PIXELS, count)
    }

    /** How many numbers it takes along each side for so many sums, so far [apart]. */
    private fun Row.takes(count: Offset, apart: Float) =
        (count * apart).let {
            Offset(it.x - apart, it.y - apart) + Offset(1f + 2 * last, 1f + 2 * last)
        }

    /** So many sums of what this gives, across and then down. */
    private fun RenderEffect.summed(row: Row, count: Offset, apart: Float): RenderEffect {
        sum.setFloatUniform("weights", row.side)
        sum.setFloatUniform("last", row.last.toFloat())
        sum.setFloatUniform("apart", apart)
        fun RenderEffect.along(x: Float, y: Float, tall: Float): RenderEffect {
            sum.setFloatUniform("along", x, y)
            sum.setFloatUniform("count", count.x, tall)
            val next = RenderEffect.createRuntimeShaderEffect(sum, "blurred")
            return RenderEffect.createChainEffect(next, this)
        }
        return along(x = 1f, y = 0f, row.takes(count, apart).y).along(x = 0f, y = 1f, count.y)
    }

    private companion object {
        val distances = RuntimeShader(EDGE + INPUT + SPLIT + DISTANCES)
        val sum = RuntimeShader(INPUT + SPLIT + SUM)
    }
}

/**
 * Tells a program where the picture is if the glass has [melted]: so far [down] in what it reads.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun RuntimeShader.reads(melted: Melted?, down: Float) {
    if (melted == null) return setFloatUniform("grid", 0f)
    setFloatUniform("grid", melted.large)
    setFloatUniform("start", melted.start.x, melted.start.y)
    setFloatUniform("count", melted.count.x, melted.count.y)
    setFloatUniform("down", down)
}

internal const val INPUT = "uniform shader blurred;"

/**
 * A distance from -512 to 512 dp in the 24 bits of three colors, as a layer has 8 for each. Some
 * phones go on in 16 bits with what a picture gives, unless it becomes a whole number. So it does,
 * and no number here is too large for 16 bits.
 */
private const val SPLIT =
    """
    half4 pack(float distance) {
        float all = distance + 1.0 / 32768;
        float high = floor(all / 4);
        float rest = (all - high * 4) * 64;
        float low = floor(rest);
        return half4(float4(high + 128, low, floor((rest - low) * 256), 255) / 255);
    }

    float unpack(float2 pixel) {
        int3 bytes = int3(float3(blurred.eval(pixel).rgb) * 255 + 0.5);
        return dot(float3(bytes) - float3(128, 0, 0), float3(4, 1.0 / 64, 1.0 / 16384));
    }
    """

/** The distance to the nearer piece at each point, less than 0 inside. */
private const val DISTANCES =
    """
    uniform float2 from;

    half4 main(float2 pixel) {
        float2 at = from + floor(pixel) * 1.3333333;
        return pack(-max(edge(at).z, edge(at - other.xy, other.zw, bends).z));
    }
    """

private const val SUM =
    """
    uniform float weights[64];
    uniform float last;
    uniform float apart;
    uniform float2 along;
    uniform float2 count;

    half4 main(float2 pixel) {
        if (pixel.x > count.x || pixel.y > count.y) return half4(0, 0, 0, 1);
        float2 middle = mix(pixel, floor(pixel) * apart + last + 0.5, along);
        float sum = 0;
        for (int at = 0; at < 64; at++) {
            if (float(at) > last) break;
            float2 away = along * float(at);
            sum += weights[at] * (unpack(middle - away) + unpack(middle + away));
        }
        return pack(sum);
    }
    """

/**
 * The outline of one piece of glass, or of two: the way out, the depth, and how fast that changes
 * along the way. A picture is read between its pixels by hand, as no filter may mix split numbers.
 */
internal const val OUTLINE =
    SPLIT +
        """
    uniform float grid; // how far the pixels of the picture lie apart, or 0 without a melt
    uniform float2 start; // where the first lies
    uniform float2 count;
    uniform float down;

    // Before the first pixel lies the second again, as beyond the middle of one piece alone.
    float far(float2 pixel) {
        return unpack(min(abs(pixel), count - 1) + float2(0.5, down + 0.5));
    }

    // Beyond the edge and deeper than asked there is no way.
    float4 outline(float2 at, float deepest) {
        if (grid == 0) {
            float3 near = edge(at);
            if (other.z == 0) return float4(near, 1);
            float3 second = edge(at - other.xy, other.zw, bends);
            return float4(second.z > near.z ? second : near, 1);
        }
        float2 from = (at - start) / grid;
        float2 pixel = floor(abs(from));
        float2 part = abs(from) - pixel;
        float4 each = float4(1 - part.x, part.x, 1 - part.x, part.x)
            * float4(1 - part.yy, part.yy);
        float2 x = float2(1, 0);
        float2 y = float2(0, 1);
        float4 here = float4(far(pixel), far(pixel + x), far(pixel + y), far(pixel + 1));
        float depth = -dot(each, here);
        if (depth < -1 || depth > deepest) return float4(0, 0, depth, 1);
        float4 left = float4(far(pixel - x), here.x, far(pixel - x + y), here.z);
        float4 right = float4(here.y, far(pixel + 2 * x), here.w, far(pixel + 2 * x + y));
        float4 above = float4(far(pixel - y), far(pixel - y + x), here.xy);
        float4 below = float4(here.zw, far(pixel + 2 * y), far(pixel + 2 * y + x));
        float2 way = float2(dot(each, right - left), dot(each, below - above)) * sign(from);
        float steep = max(length(way), 0.0001);
        return float4(way / steep, depth, steep / (2 * grid));
    }
    """
