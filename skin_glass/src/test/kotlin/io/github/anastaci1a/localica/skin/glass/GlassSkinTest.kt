package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.graphics.toArgb
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSkinTest {
    @Test
    fun `the page, a block, a slider and a switch have the colors of iOS`() {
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
                "ff0088ff ff0091ff",
                "ff34c759 ff30d158",
                "4d3c3c43 4debebf5",
            ),
            shades.map { "%08x %08x".format(it.light.toArgb(), it.dark.toArgb()) },
        )
    }
}
