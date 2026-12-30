package io.github.anastaci1a.localica.skin.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSkinTest {
    @Test
    fun `the page, a block, a picture, a slider and a switch have the colors of iOS`() {
        fun track(kind: Kind, on: Boolean) =
            GlassSkin.recipe(
                    kind,
                    Context(GroupKind.List, GlassSkin.materials.content, selected = on),
                )
                .fill!!
        fun section(kind: Kind, surface: Material = GlassSkin.materials.content) =
            GlassSkin.recipe(kind, Context(GroupKind.Section, surface)).fill!!
        val shades =
            listOf(
                systemBackground,
                section(Kind.Page),
                section(Kind.Group),
                section(Kind.Group, GlassSkin.materials.opened),
                section(Kind.Line),
                section(Kind.Picture),
                track(Kind.SliderTrack, on = true),
                track(Kind.SwitchTrack, on = true),
                track(Kind.SwitchTrack, on = false),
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
            ),
            shades.map { "%08x %08x".format(it.light.toArgb(), it.dark.toArgb()) },
        )
    }

    @Test
    fun `a picture has the corner of iOS in a row, a tile and a list that floats`() {
        val row = Context(GroupKind.List, GlassSkin.materials.content)
        val floating = GlassSkin.recipe(Kind.Float, row).material!!
        assertEquals(
            listOf(5.dp, 8.dp, 7.dp).map(::RoundedCornerShape),
            listOf(row, row.copy(tile = true), row.copy(surface = floating)).map {
                GlassSkin.recipe(Kind.Picture, it).shape
            },
        )
    }
}
