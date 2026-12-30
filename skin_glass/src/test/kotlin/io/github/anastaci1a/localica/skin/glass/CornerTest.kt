package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class CornerTest {
    // The table of "2.21" in the model: the size and the corner, then how much of a circle that is
    // along the width and the height.
    @Test
    fun `a soft corner is a part of a circle where it has no room`() {
        val rows =
            listOf(
                floatArrayOf(320f, 150f, 34f, 0f, 0f),
                floatArrayOf(130f, 120f, 32f, 0f, 0f),
                floatArrayOf(320f, 80f, 34f, 0f, 0.67f),
                floatArrayOf(200f, 62f, 31f, 0f, 1f),
                floatArrayOf(44f, 44f, 22f, 1f, 1f),
            )
        for (row in rows) {
            val (width, height, corner) = row
            val rim = Rim(Size(width, height), corner)
            val seen = floatArrayOf(rim.round(width), rim.round(height))
            assertArrayEquals(row.drop(3).toFloatArray(), seen, 0.005f)
        }
    }
}
