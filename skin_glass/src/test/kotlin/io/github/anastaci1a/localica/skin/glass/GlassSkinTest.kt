package io.github.anastaci1a.localica.skin.glass

import androidx.compose.ui.graphics.toArgb
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSkinTest {
    @Test
    fun `the page, a slider and a switch have the colors of iOS`() {
        fun track(kind: Kind, on: Boolean) =
            GlassSkin.recipe(
                    kind,
                    Context(GroupKind.List, GlassSkin.materials.content, selected = on),
                )
                .fill!!
        val shades =
            listOf(
                systemBackground,
                track(Kind.SliderTrack, on = true),
                track(Kind.SwitchTrack, on = true),
                track(Kind.SwitchTrack, on = false),
            )
        assertEquals(
            listOf(
                "ffffffff ff000000",
                "ff0088ff ff0091ff",
                "ff34c759 ff30d158",
                "4d3c3c43 4debebf5",
            ),
            shades.map { "%08x %08x".format(it.light.toArgb(), it.dark.toArgb()) },
        )
    }
}
