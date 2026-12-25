package io.github.anastaci1a.localica.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class LensGeometryTest {
    @Test fun circularCrownRetainsItsRadialProfile() {
        val shape = LensGeometry(Rect(0f, 0f, 100f, 100f), 50f)
        for (radius in 1..49) for (angle in 0..360 step 15) {
            val radians = angle * kotlin.math.PI.toFloat() / 180f
            val p = Offset(kotlin.math.cos(radians), kotlin.math.sin(radians)) * radius.toFloat()
            val field = shape.field(shape.bounds.center + p)
            assertEquals(50f - radius, field.distance, .0002f)
            assertEquals(-p.x / radius, field.inward.x, .0003f)
            assertEquals(-p.y / radius, field.inward.y, .0003f)
        }
    }

    @Test fun boundaryNormalsSurviveMeshRounding() {
        val shape = LensGeometry(Rect(0f, 0f, 320f, 400f), 24f)
        for (y in listOf(40f, 120f, 200f)) {
            val inside = shape.field(Offset(319.999f, y))
            val boundary = shape.field(Offset(320f, y))
            val outside = shape.field(Offset(320.00003f, y))
            assertEquals(inside.inward.x, boundary.inward.x, .003f)
            assertEquals(boundary.inward.x, outside.inward.x, .003f)
        }
    }

    @Test fun roundedPanelGradientMatchesItsContinuousHeightCoordinate() {
        val shape = LensGeometry(Rect(0f, 0f, 320f, 400f), 24f)
        for (x in 30..290 step 13) for (y in 30..370 step 17) {
            val p = Offset(x.toFloat(), y.toFloat())
            val field = shape.field(p)
            val dx = (shape.field(p + Offset(.05f, 0f)).distance - shape.field(p - Offset(.05f, 0f)).distance) / .1f
            val dy = (shape.field(p + Offset(0f, .05f)).distance - shape.field(p - Offset(0f, .05f)).distance) / .1f
            assertEquals(dx, field.inward.x, .004f)
            assertEquals(dy, field.inward.y, .004f)
        }
    }


    @Test fun scrollingKeepsGeometryStableAtFractionalCoordinates() {
        val expected = listOf(SelectionRegion(Rect(0f, 0f, 300f, 64f)), SelectionRegion(Rect(0f, 72f, 300f, 136f)))
        for (i in 0..240) {
            val origin = Offset(13.123f, -i / 3f + .124f)
            val translated = expected.map { it.copy(bounds = it.bounds.translate(origin)) }
            assertEquals(expected, localLensRegions(translated, origin))
        }
    }
}
