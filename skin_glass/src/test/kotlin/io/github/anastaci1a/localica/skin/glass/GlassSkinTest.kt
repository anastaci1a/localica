package io.github.anastaci1a.localica.skin.glass

import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Switch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSkinTest {
    @Test
    fun `the look that was kept gives the glass its glaze, and any other value is Clear`() {
        fun look(vararg kept: Pair<String, Float>) =
            glassSkin(mapOf(*kept)).run {
                (options.last() as Choice).chosen to (skin.materials.floating as Glass).glaze
            }
        assertEquals(1 to tintedGlaze, look("glass.look" to 1f))
        for (kept in listOf("glass.look" to 0f, "glass.look" to 7f, "gone" to 1f)) {
            assertEquals("$kept", 0 to clearGlaze, look(kept))
        }
        assertEquals(0 to clearGlaze, look())
    }

    @Test
    fun `the switch that was kept makes the skin solid, and its look is no choice then`() {
        for ((kept, solid) in listOf(null to false, 0f to false, 7f to false, 1f to true)) {
            val offer = glassSkin(kept?.let { mapOf("glass.solid" to it) }.orEmpty())
            val (reduce, look) = offer.options
            assertEquals("$kept", solid, offer.skin.solid)
            assertEquals("$kept", solid, (reduce as Switch).selected)
            assertEquals("$kept", solid, !(look as Choice).enabled)
            assertEquals("glass.solid", reduce.id.value)
        }
    }

    @Test
    fun `the page behind the menu of a row dims on one spring and comes back on another`() {
        var goal = 1f
        val dims = Dims { goal }
        assertEquals(swing<Float>(damping = 0.8f, response = 0.32f), dims.fade<Float>())
        goal = 0f
        assertEquals(swing<Float>(damping = 0.85f, response = 0.35f), dims.fade<Float>())
    }

    @Test
    fun `the page, a block, a picture, a slider, a switch and a scroll bar have the colors of iOS`() {
        fun track(kind: Kind, on: Boolean) =
            GlassSkin.recipe(kind, Context(GroupKind.List, Kind.Page, selected = on)).fill!!
        fun section(kind: Kind, on: Kind = Kind.Page) =
            GlassSkin.recipe(kind, Context(GroupKind.Section, on)).fill!!
        val shades =
            listOf(
                systemBackground,
                section(Kind.Page),
                section(Kind.Group),
                section(Kind.Group, Kind.Sheet),
                section(Kind.Line),
                section(Kind.Picture),
                track(Kind.SliderTrack, on = true),
                track(Kind.SwitchTrack, on = true),
                track(Kind.SwitchTrack, on = false),
                track(Kind.ScrollThumb, on = false),
            )
        assertEquals(
            listOf(
                "ffffffff ff000000",
                "fff2f2f7 ff000000",
                "ffffffff ff1c1c1e",
                "ffffffff ff2c2c2e",
                "1f3c3c43 80545458",
                "1a000000 1affffff",
                "ff0088ff ff0091ff",
                "ff34c759 ff30d158",
                "4d3c3c43 4debebf5",
                "59000000 80ffffff",
            ),
            shades.map { "%08x %08x".format(it.light.toArgb(), it.dark.toArgb()) },
        )
    }

    @Test
    fun `a switch and a slider that are not available are half as strong, and their words as they are`() {
        val rows = listOf(GroupKind.List, GroupKind.Section).map { Context(it, Kind.Page) }
        val parts = listOf(Kind.SwitchTrack, Kind.SwitchThumb, Kind.SliderTrack, Kind.SliderThumb)
        fun Recipe.seen() = copy(material = null) to material?.javaClass
        for (context in rows + rows.map { it.copy(selected = true) }) {
            for (kind in parts + Kind.Switch + Kind.Slider) {
                val full = GlassSkin.recipe(kind, context)
                val weak = GlassSkin.recipe(kind, context.copy(enabled = false))
                val opacity = if (kind in parts) 0.5f else 1f
                assertEquals("$kind", full.copy(opacity = opacity).seen(), weak.seen())
            }
        }
    }

    // The reading of iOS 26 for a window of 402.
    @Test
    fun `so many tabs that fill their bar are as wide as in iOS`() {
        val widths = mapOf(1 to 352.dp, 2 to 176.dp, 3 to 124.dp, 5 to 77.dp)
        assertEquals(widths, widths.mapValues { GlassSkin.spacing.tabs.share(it.key, 352.dp) })
    }

    @Test
    fun `a page flies on from the thumb of its scroll bar as in iOS`() {
        // A page of 3000 with 199 for its bars, in a window of 874.
        val speeds = listOf(240f, 1000f, 3000f, -5000f).map { GlassSkin.motion.lift(it) }
        assertArrayEquals(
            floatArrayOf(0f, 2415.7f, 7247.2f, -7247.2f),
            speeds.map { it * 3199 / 874 }.toFloatArray(),
            1f,
        )
        // It ends with 5 of the 1000 still to come.
        assertEquals(995f, GlassSkin.motion.flight.calculateTargetValue(0f, 2002f), 1f)
    }

    @Test
    fun `a picture has the corner of iOS in a row, a tile and a list that floats`() {
        val row = Context(GroupKind.List, Kind.Page)
        assertEquals(
            listOf(5.dp, 8.dp, 5.5.dp).map(::RoundedCornerShape),
            listOf(row, row.copy(tile = true), row.copy(on = Kind.Float)).map {
                GlassSkin.recipe(Kind.Picture, it).shape
            },
        )
    }

    @Test
    fun `the arrow of a row has the color of iOS wherever it lies, and marks grow with the text`() {
        val row = Context(GroupKind.Section, Kind.Page)
        for (place in listOf(row, row.copy(enabled = false), row.copy(on = Kind.Sheet))) {
            assertEquals(iosColors.disabled, GlassSkin.recipe(Kind.SubmenuMark, place).fill)
        }
        // Android makes 23.5 of 17 there.
        assertEquals(23.5f / 17, GlassSkin.spacing.grown(Density(1f, fontScale = 1.5f)), 0.001f)
    }

    @Test
    fun `a sheet has the height and the corners of iOS`() {
        fun seen(wide: Int, high: Int, top: Int, corner: Int, vararg sheets: Int): List<Float> {
            val low = GlassSkin.sheet(Window(DpSize(wide.dp, high.dp), top.dp, 34.dp, corner.dp))
            // What is read is drawn smaller than it is laid out.
            val scale = 1 - 16f / wide
            return listOf(low.most.value, low.tall.value) +
                sheets.map {
                    val size = Size(wide.toFloat(), it.toFloat())
                    (low.shape as RoundedCornerShape).run {
                        assertEquals(36.5f, topStart.toPx(size, Density(1f)) * scale, 0.1f)
                        bottomStart.toPx(size, Density(1f)) * scale
                    }
                }
        }
        val rows =
            listOf(
                seen(393, 852, 59, 55, 453, 300, 100) to listOf(453f, 783f, 47.1f, 44.5f, 41.1f),
                seen(402, 874, 62, 62, 464, 300, 100) to listOf(464f, 802f, 53.9f, 51.1f, 47.8f),
            )
        for ((seen, model) in rows) assertArrayEquals(
            model.toFloatArray(),
            seen.toFloatArray(),
            0.6f,
        )
        for ((wide, high) in listOf(874 to 402, 820 to 1180)) {
            val window = Window(DpSize(wide.dp, high.dp), 24.dp, 20.dp, 0.dp)
            assertEquals(0.dp, GlassSkin.sheet(window).tall)
        }
    }

    @Test
    fun `a row in a list that floats is that of the small player`() {
        val row = Context(GroupKind.List, Kind.Float)
        val list = GlassSkin.recipe(Kind.Float, row.copy(on = Kind.Page))
        val (_, title, second) = GlassSkin.recipe(Kind.Action, row).parts!!
        assertEquals(RoundedCornerShape(24.dp), list.shape)
        assertEquals(30.dp, GlassSkin.spacing.floatPicture)
        assertEquals(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), title.room)
        assertEquals(
            listOf(FontWeight.Medium, FontWeight.Normal).map { Triple(15.sp, it, iosColors.text) },
            listOf(title, second).map { (style, color) ->
                Triple(style.fontSize, style.fontWeight, color)
            },
        )
    }
}
