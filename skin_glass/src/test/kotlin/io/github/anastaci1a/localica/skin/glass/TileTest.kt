package io.github.anastaci1a.localica.skin.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Tone
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TileTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a pressed tile fades as a whole, and nothing shows between its picture and its words`() {
        val picture = Color(200, 40, 0)
        val words = Color(0, 80, 160)
        val recipe = GlassSkin.recipe(Kind.Action, Context(GroupKind.List, Kind.Page, tile = true))
        val material = recipe.material ?: GlassSkin.materials.content
        val source = MutableInteractionSource()
        var tone by mutableStateOf<Tone>(Tone.Light)
        compose.setContent {
            Box(Modifier.fillMaxSize().background(systemBackground.at(tone))) {
                val behind = rememberGraphicsLayer()
                val touch = material.touch(Appearance(tone, solid = true, behind))
                val tile = Modifier.padding(20.dp).indication(source, touch)
                Column(tile, Arrangement.spacedBy(20.dp)) {
                    // Each hangs out of the tile, as some letters do.
                    val lies = Modifier.offset((-2).dp).size(20.dp)
                    for (part in listOf(picture, words)) Box(lies.background(part))
                }
            }
        }
        fun shows(left: Float) {
            val page = systemBackground.at(tone)
            val drawn = compose.runOnIdle { compose.activity.picture() }
            for ((at, part) in listOf(picture, page, words).withIndex()) {
                val found =
                    with(compose.density) {
                        drawn.getPixel(19.dp.roundToPx(), (30.dp + 20.dp * at).roundToPx())
                    }
                for (color in listOf(Int::red, Int::green, Int::blue)) {
                    val wanted = lerp(color(page.toArgb()), color(part.toArgb()), left)
                    assertEquals("$tone $at", wanted.toFloat(), color(found).toFloat(), 1f)
                }
            }
        }
        for ((next, left) in listOf(Tone.Light to 0.2f, Tone.Dark to 0.4f)) {
            tone = next
            shows(1f)
            val press = PressInteraction.Press(Offset.Zero)
            compose.runOnIdle { source.tryEmit(press) }
            shows(left)
            compose.runOnIdle { source.tryEmit(PressInteraction.Release(press)) }
            shows(1f)
        }
    }
}
