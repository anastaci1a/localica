package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Screen

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * It is the only composable an app calls. Both may change at any moment. See docs/ui_renderer.md.
 */
@Composable
fun Renderer(screen: Screen, skin: Skin, onEvent: (Event) -> Unit) {
    val appearance = Appearance(if (isSystemInDarkTheme()) Tone.Dark else Tone.Light)
    val shown = generateSequence(screen) { it.inside }.last()
    val title = Lettering(skin.text.largeTitle, skin.colors.text)
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    val heads = Modifier.padding(skin.spacing.edge).semantics { heading() }
    LazyColumn(
        with(skin.materials.content) {
            Modifier.fillMaxSize().rest(RectangleShape, null, appearance)
        },
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
    ) {
        item(shown.id.value) { Words(shown.title, title, appearance, heads) }
        for (group in shown.content) {
            group.title?.let { item(group.id.value) { Words(it, heading, appearance, heads) } }
            // Compose asks for the keys a few hundred places around what is in view: RendererTest.
            items(group.elements.size, { group.elements[it].id.value }) {
                ElementRow(group.elements[it], skin, appearance, onEvent)
            }
        }
    }
}
