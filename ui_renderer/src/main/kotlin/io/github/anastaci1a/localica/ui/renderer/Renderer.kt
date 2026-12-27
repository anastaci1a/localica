package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Screen

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * It is the only composable an app calls. Both may change at any moment. See docs/ui_renderer.md.
 */
@Composable
fun Renderer(screen: Screen, skin: Skin, onEvent: (Event) -> Unit) {
    val appearance = Appearance(if (isSystemInDarkTheme()) Tone.Dark else Tone.Light)
    val screens = generateSequence(screen) { it.inside }.toList()
    val shown = screens.last()
    val title = Lettering(skin.text.largeTitle, skin.colors.text)
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    val heads = Modifier.padding(skin.spacing.edge).semantics { heading() }
    val page = skin.materials.content
    val places = rememberSaveableStateHolder()
    Column(with(page) { Modifier.fillMaxSize().rest(RectangleShape, null, appearance) }) {
        Bar(shown.header, WindowInsetsSides.Top, skin, appearance, onEvent)
        // Compose keeps the scroll place of a screen that is not shown: RendererTest.
        places.SaveableStateProvider(shown.id.value) {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding =
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues(),
            ) {
                item(shown.id.value) { Words(shown.title, title, appearance, heads) }
                for (group in shown.content) {
                    group.title?.let {
                        item(group.id.value) { Words(it, heading, appearance, heads) }
                    }
                    if (group.kind == GroupKind.Toolbar) {
                        item(group.id.value to group.kind) {
                            Box(Modifier.padding(horizontal = skin.spacing.edge)) {
                                Strip(group, page, skin, appearance, onEvent)
                            }
                        }
                    } else {
                        // Compose asks for the keys a few hundred places around what is in view:
                        // RendererTest.
                        items(group.elements.size, { group.elements[it].id.value }) {
                            val place = Context(group.kind, page)
                            ElementView(group.elements[it], place, skin, appearance, onEvent)
                        }
                    }
                }
            }
        }
        Bar(
            screens.flatMap { it.navigation },
            WindowInsetsSides.Bottom,
            skin,
            appearance,
            onEvent,
        )
    }
}

/** What floats at one [side] of the window, on a surface that reaches under the system's bar. */
@Composable
private fun Bar(
    groups: List<Group>,
    side: WindowInsetsSides,
    skin: Skin,
    appearance: Appearance,
    onEvent: (Event) -> Unit,
) {
    val floating = skin.materials.floating
    val insets = WindowInsets.safeDrawing.only(side + WindowInsetsSides.Horizontal)
    Column(
        with(floating) { Modifier.fillMaxWidth().rest(skin.shapes.bar, null, appearance) }
            .windowInsetsPadding(insets),
        horizontalAlignment = Alignment.End,
    ) {
        for (group in groups) Strip(group, floating, skin, appearance, onEvent)
    }
}
