package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * It is the only composable an app calls. Both may change at any moment. See docs/ui_renderer.md.
 */
@Composable
fun Renderer(screen: Screen, skin: Skin, onEvent: (Event) -> Unit) {
    val appearance = Appearance(if (isSystemInDarkTheme()) Tone.Dark else Tone.Light)
    val live = remember { mutableStateMapOf<Id, Float>() }
    val stage = remember(skin, appearance, onEvent) { Stage(skin, appearance, live, onEvent) }
    val screens = generateSequence(screen) { it.inside }.toList()
    val shown = screens.last()
    val small = Lettering(skin.text.title, skin.colors.text)
    val page = skin.materials.content
    val floating = skin.materials.floating
    val places = rememberSaveableStateHolder()
    Column(with(page) { Modifier.fillMaxSize().rest(RectangleShape, null, appearance) }) {
        // Compose keeps the scroll place of a screen that is not shown: RendererTest.
        places.SaveableStateProvider(shown.id.value) {
            val list = rememberLazyGridState()
            // Read in the layer, so a scroll draws the bar again and composes nothing.
            val fade = Modifier.graphicsLayer {
                val title = list.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
                val offset = list.firstVisibleItemScrollOffset
                alpha = collapse(list.firstVisibleItemIndex, offset, title)
            }
            BackToTop(list, skin)
            Bar(WindowInsetsSides.Top, skin, appearance, fade) {
                Words(shown.title, small, appearance, fade.weight(1f).head(skin))
                for (group in shown.header) Strip(group, floating, stage)
            }
            ScrollBar(list, stage, Modifier.weight(1f)) { Page(shown, list, stage) }
        }
        Bar(WindowInsetsSides.Bottom, skin, appearance, Modifier) {
            for (group in screens.flatMap { it.navigation }) {
                Strip(group, floating, stage)
            }
        }
    }
}

private fun Modifier.head(skin: Skin) = padding(skin.spacing.edge).semantics { heading() }

/** The title and the groups of [screen], as rows or as tiles, scrolled as [list] says. */
@Composable
private fun Page(screen: Screen, list: LazyGridState, stage: Stage) {
    val skin = stage.skin
    val page = skin.materials.content
    val large = Lettering(skin.text.largeTitle, skin.colors.text)
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    // Derived, so a finger on a slider lays the page out only when it changes the number.
    val columns by
        remember(screen) {
            derivedStateOf {
                screen.content.firstNotNullOfOrNull { it.columns }?.now(stage.live) ?: 1
            }
        }
    fun <T> move() = skin.motion.move<T>()
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        Modifier.fillMaxSize(),
        list,
        contentPadding =
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues(),
    ) {
        fun line(key: Any, content: @Composable (Modifier) -> Unit) =
            item(key, { GridItemSpan(maxLineSpan) }) {
                content(Modifier.animateItem(move(), move(), move()))
            }
        line(screen.id.value) { Words(screen.title, large, stage.appearance, it.head(skin)) }
        for (group in screen.content) {
            group.title?.let { title ->
                line(group.id.value) {
                    Words(title, heading, stage.appearance, it.head(skin))
                }
            }
            if (group.kind == GroupKind.Toolbar) {
                line(group.id.value to group.kind) {
                    Box(it.padding(horizontal = skin.spacing.edge)) { Strip(group, page, stage) }
                }
            } else {
                val tile = columns > 1 && group.columns != null
                // Compose asks for the keys a few hundred places around what is in view:
                // RendererTest.
                items(
                    group.elements.size,
                    { group.elements[it].id.value },
                    { GridItemSpan(if (tile) 1 else maxLineSpan) },
                ) {
                    ElementView(
                        group.elements[it],
                        Context(group.kind, page, tile = tile),
                        stage,
                        Modifier.animateItem(move(), move(), move()),
                    )
                }
            }
        }
    }
}

/**
 * What floats at one [side] of the window. Its surface reaches under the system's bar, and
 * [modifier] is for the surface alone.
 */
@Composable
private fun Bar(
    side: WindowInsetsSides,
    skin: Skin,
    appearance: Appearance,
    modifier: Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val insets = WindowInsets.safeDrawing.only(side + WindowInsetsSides.Horizontal)
    Box {
        Box(
            with(skin.materials.floating) {
                Modifier.matchParentSize().then(modifier).rest(skin.shapes.bar, null, appearance)
            }
        )
        FlowRow(
            Modifier.fillMaxWidth().windowInsetsPadding(insets),
            Arrangement.End,
            itemVerticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
