package io.github.anastaci1a.localica.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Half
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** Raw half-float geometry, never color-managed: signed-distance data is not RGB. */
internal class LensDistanceMap(val bitmap: Bitmap, var origin: Offset, var scale: Float, var range: Float,
    private val distances: FloatArray) {
    private val texels by lazy { ByteBuffer.allocateDirect(bitmap.width * bitmap.height * 8).order(ByteOrder.nativeOrder()) }
    private var columns = 0; private var rows = 0
    /** Writes one sample of a [retained] map: its distance inside the outline in pixels, and that distance's slope. */
    fun put(column: Int, row: Int, distance: Float, gx: Float, gy: Float) {
        texels.position((row * bitmap.width + column) * 8)
        texels.putTexel(distance, gx, gy)
    }
    /** Hands the bitmap its new samples, and clears those of the last use that they do not cover. */
    fun show(columns: Int, rows: Int) {
        for (row in 0 until this.rows) for (column in (if (row < rows) columns else 0) until this.columns) put(column, row, 0f, 0f, 0f)
        this.columns = columns; this.rows = rows
        texels.rewind(); bitmap.copyPixelsFromBuffer(texels)
    }
    /** Moves the [grid]'s samples, which are in display pixels, to a lens that records at a [resolution] of its own. */
    fun place(grid: FloatArray, resolution: Float) {
        origin = Offset(grid[0] - grid[2] / 2f, grid[1] - grid[2] / 2f) * resolution
        scale = 1f / (grid[2] * resolution); range = resolution
    }
    fun sample(point: Offset): LensField {
        // Match the linear bitmap sampler: samples live at texel centers, and
        // normals interpolate with distance rather than jumping at each cell.
        val p = (point - origin) * scale - Offset(.5f, .5f)
        fun d(x: Int, y: Int) = distances[y.coerceIn(0, bitmap.height - 1) * bitmap.width + x.coerceIn(0, bitmap.width - 1)]
        val x = floor(p.x).toInt(); val y = floor(p.y).toInt()
        val fx = p.x - x; val fy = p.y - y
        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        val distance = mix(mix(d(x, y), d(x + 1, y), fx), mix(d(x, y + 1), d(x + 1, y + 1), fx), fy)
        fun gx(x: Int, y: Int) = ((d(x + 1, y) - d(x - 1, y)) * .5f).coerceIn(-1f, 1f)
        fun gy(x: Int, y: Int) = ((d(x, y + 1) - d(x, y - 1)) * .5f).coerceIn(-1f, 1f)
        return LensField(max(distance - .5f, 0f) / scale, Offset(
            mix(mix(gx(x, y), gx(x + 1, y), fx), mix(gx(x, y + 1), gx(x + 1, y + 1), fx), fy),
            mix(mix(gy(x, y), gy(x + 1, y), fx), mix(gy(x, y + 1), gy(x + 1, y + 1), fx), fy)))
    }
    companion object {
        /** A flight's map, as large as its grid can be. */
        fun retained() = LensDistanceMap(Bitmap.createBitmap(128, 128, Bitmap.Config.RGBA_F16), Offset.Zero, 1f, 1f, FloatArray(0))
        fun create(path: Path): LensDistanceMap {
            val bounds = path.getBounds()
            val scale = .5f
            val origin = Offset(floor(bounds.left) - 4, floor(bounds.top) - 4)
            val width = ceil((bounds.right - origin.x + 4) * scale).toInt().coerceAtLeast(1)
            val height = ceil((bounds.bottom - origin.y + 4) * scale).toInt().coerceAtLeast(1)
            val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(mask).apply {
                scale(scale, scale); translate(-origin.x, -origin.y)
                drawPath(path.asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
            }
            val pixels = IntArray(width * height)
            mask.getPixels(pixels, 0, width, 0, 0, width, height)
            mask.recycle()
            val distances = selectionDistances(pixels, width, height)
            val range = max(bounds.width, bounds.height).coerceAtLeast(1f)
            fun d(x: Int, y: Int) = distances[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]
            val buffer = ByteBuffer.allocateDirect(width * height * 8).order(ByteOrder.nativeOrder())
            for (y in 0 until height) for (x in 0 until width) {
                buffer.putTexel((d(x, y) - .5f) / (scale * range), (d(x + 1, y) - d(x - 1, y)) * .5f, (d(x, y + 1) - d(x, y - 1)) * .5f)
            }
            buffer.rewind()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGBA_F16)
            bitmap.copyPixelsFromBuffer(buffer)
            return LensDistanceMap(bitmap, origin, scale, range, distances)
        }
    }
}

private fun ByteBuffer.putTexel(distance: Float, gx: Float, gy: Float) {
    putHalf(max(distance, 0f)); putHalf((gx.coerceIn(-1f, 1f) + 1) * .5f); putHalf((gy.coerceIn(-1f, 1f) + 1) * .5f); putHalf(1f)
}

// Serialize binary16 bits, without numeric widening. Lint mistakes putShort's
// fluent ByteBuffer return type for a conversion of the half-float argument.
@android.annotation.SuppressLint("HalfFloat")
private fun ByteBuffer.putHalf(value: Float) { putShort(Half.toHalf(value)) }
