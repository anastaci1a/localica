package io.github.anastaci1a.localica.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class GlassSplitGeometryTest {
    private fun optics(size: Size, p: Float) = splitPillOptics(splitPillBodies(size, p).filter { it.width > 0f }, size, p)

    @Test fun splitPivotCompensationPreservesEveryBoundaryAtTheCut() {
        val bodies = splitPillBodies(Size(120f, 60f), .5f)
        for (shape in listOf(GlassShape(.08f, -.16f), GlassShape(-.06f, .1f))) {
            bodies.forEachIndexed { index, body ->
                val joined = body.deformed(shape, Offset(60f, 30f))
                val side = if (index == 0) -1f else 1f
                val separate = body.deformed(shape, Offset((body.left + body.right) / 2f, 30f),
                    Offset(side * 30f * (shape.scaleX() - 1f), 0f))
                assertEquals(joined.left, separate.left, .00001f)
                assertEquals(joined.right, separate.right, .00001f)
                assertEquals(joined.top, separate.top, .00001f)
                assertEquals(joined.bottom, separate.bottom, .00001f)
                assertEquals(joined.topLeftCornerRadius, separate.topLeftCornerRadius)
            }
        }
    }

    @Test fun joinedOutlineAndSeparatedCirclesShareOuterEdges() {
        val diameter = 60f
        val (joined, neck) = splitPillBodies(Size(diameter * 2, diameter), 0f)
        assertEquals("B1: the second body rests as a zero-width neck", Rect(60f, 0f, 60f, 60f), Rect(neck.left, neck.top, neck.right, neck.bottom))
        assertEquals(0f, joined.left, 0f)
        assertEquals(120f, joined.right, 0f)
        val separated = splitPillBodies(Size(130f, diameter), 1f)
        assertEquals(2, separated.size)
        separated.forEach {
            assertEquals(diameter, it.width, .001f)
            assertEquals(diameter, it.height, .001f)
            assertEquals(30f, it.topLeftCornerRadius.x, .001f)
            assertEquals(it.topLeftCornerRadius, it.bottomRightCornerRadius)
        }
        assertEquals(10f, separated[1].left - separated[0].right, .001f)
    }

    @Test fun neckClosesCompletelyBeforeAVisibleGapOpens() {
        val touching = splitPillBodies(Size(120f, 60f), .5f)
        assertEquals(touching[0].right, touching[1].left, 0f)
        assertEquals("No finite straight bridge may be removed at separation", 60f,
            touching[0].topRightCornerRadius.y + touching[0].bottomRightCornerRadius.y, 0f)
        val separated = splitPillBodies(Size(120.002f, 60f), .5001f)
        assertTrue(separated[1].left > separated[0].right)
        assertEquals(touching[0].topRightCornerRadius, separated[0].topRightCornerRadius)
    }

    @Test fun endpointsUseTheOrdinaryAnalyticPillAndCircleFields() {
        val joined = optics(Size(120f, 60f), 0f)
        assertEquals(0f, joined.fieldWeight, 0f)
        assertNull(joined.circles)
        val split = optics(Size(130f, 60f), 1f)
        assertEquals(0f, split.fieldWeight, 0f)
        assertEquals(Offset(30f, 30f) to Offset(100f, 30f), split.circles)
    }

    @Test fun theIntermediateBoundaryHidesTheAnalyticEndpointHandoff() {
        assertEquals(1f, optics(Size(120f, 60f), .25f).fieldWeight, 0f)
        for (p in listOf(.24999f, .25001f)) {
            assertTrue(optics(Size(120f, 60f), p).fieldWeight > .9999f)
        }
        assertEquals(0f, optics(Size(120f, 60f), .5f).fieldWeight, 0f)
    }

    @Test fun reversingPreparationRetracesTheSameGeometryWithoutOverlap() {
        val forward = (1..100).map { step ->
            val p = step / 100f
            splitPillBodies(Size(120f + 10f * ((p - .5f) * 2f).coerceIn(0f, 1f), 60f), p)
        }
        forward.forEach { bodies ->
            assertTrue(bodies[0].right <= bodies[1].left)
            assertEquals(bodies[0].width, bodies[1].width, .001f)
            assertEquals(bodies[0].topRightCornerRadius, bodies[1].topLeftCornerRadius)
        }
        (100 downTo 1).forEach { step ->
            val p = step / 100f
            assertEquals(forward[step - 1], splitPillBodies(
                Size(120f + 10f * ((p - .5f) * 2f).coerceIn(0f, 1f), 60f), p))
        }
    }
}
