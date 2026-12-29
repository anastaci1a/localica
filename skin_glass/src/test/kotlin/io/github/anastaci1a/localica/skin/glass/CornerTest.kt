package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class CornerTest {
    // The table of "2.21" in the model: the size and the corner, then how much of a circle that is
    // along the width and the height, and the least and the greatest distance on the drawn path.
    @Test
    fun `the drawn corner is the one the programs compute`() {
        val rows =
            listOf(
                floatArrayOf(320f, 150f, 34f, 0f, 0f, 0f, 0.154f),
                floatArrayOf(130f, 120f, 32f, 0f, 0f, 0f, 0.145f),
                floatArrayOf(320f, 80f, 34f, 0f, 0.67f, -0.048f, 0.154f),
                floatArrayOf(200f, 62f, 31f, 0f, 1f, 0f, 0.141f),
                floatArrayOf(44f, 44f, 22f, 1f, 1f, 0f, 0f),
            )
        for (row in rows) {
            val (width, height, corner) = row
            val rim = Rim(Size(width, height), corner)
            val drawn =
                rim.points
                    .chunked(10)
                    .flatMap { it.windowed(4, 3) }
                    .flatMap { cubic -> List(101) { cubic.at(it / 100f) } }
            val away = drawn.map { rim.distance(it) }
            val seen = floatArrayOf(rim.round(width), rim.round(height), away.min(), away.max())
            assertArrayEquals(row.drop(3).toFloatArray(), seen, 0.005f)
        }
    }

    private fun List<Offset>.at(way: Float): Offset =
        if (size == 1) first() else zipWithNext { a, b -> lerp(a, b, way) }.at(way)

    /** What `edge` in Glass.kt computes, near the edge and outward. */
    private fun Rim.distance(at: Offset): Float {
        val x = abs(at.x - size.width / 2) - size.width / 2
        val y = abs(at.y - size.height / 2) - size.height / 2
        fun past(by: Float) = maxOf(x + by, 0f) to maxOf(y + by, 0f)
        val round = past(corner).let { (x, y) -> hypot(x, y) } - corner
        val (across, down) = past(begins)
        val far = hypot(across, down) / begins
        val t = minOf(across, down) / maxOf(across, down)
        val bends =
            (((3.15600991f - 0.926054f * t) * t - 3.64122009f) * t + 1.26803005f) * t + 0.26853099f
        val soft = begins * (far - 1 / (1 - t * t * minOf(far, 1f) * bends))
        val side = (if (across > down) 1.5f - t else t - 0.5f).coerceIn(0f, 1f)
        return lerp(soft, round, lerp(round(size.width), round(size.height), side))
    }
}
