package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Toolbar

/** Compose keeps seven elements of each type to use them again. So many types keep a window. */
private const val TYPES = 3

/**
 * The groups in the [content] of [screen] on [surface], as rows or as tiles, scrolled as [list]
 * says: the page, and what scrolls in a sheet, a dialog and a notice. It leaves [room] around them,
 * and [top] comes first. While it [passes], no line in view stays. Its rows may be the [first] or
 * the [last] of a thing.
 */
@Composable
internal fun Page(
    screen: Screen,
    list: LazyGridState,
    stage: Stage,
    room: PaddingValues,
    modifier: Modifier,
    passes: () -> Boolean = { false },
    surface: Material = stage.skin.materials.content,
    content: List<PageGroup> = screen.content,
    first: Boolean = false,
    last: Boolean = false,
    top: @Composable () -> Unit = {},
) {
    val skin = stage.skin
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    // Derived, so a finger on a slider lays the page out only when it changes the number.
    val columns by
        remember(screen) {
            derivedStateOf {
                screen.content
                    .firstNotNullOfOrNull { (it as? ElementList)?.columns }
                    ?.now(stage.live) ?: 1
            }
        }
    fun <T> move() = skin.motion.move<T>()
    val arrival = arrival(list, skin, stage.appearance, passes)
    val own = remember(stage, arrival) { stage.copy(arrival = arrival) }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier.filtered(arrival),
        list,
        contentPadding = room,
    ) {
        fun line(key: Any, content: @Composable (Modifier) -> Unit) =
            item(key, { GridItemSpan(maxLineSpan) }) {
                content(Modifier.animateItem(move(), move(), move()))
            }
        // Not the id alone, which in a notice is also that of its words.
        line(screen.id.value to null) { top() }
        for (group in content) {
            group.title?.let { words ->
                line(group.id.value) {
                    Words(
                        words,
                        heading,
                        stage.appearance,
                        it.padding(stage.room, skin.spacing.edge).semantics { heading() },
                    )
                }
            }
            if (group is Toolbar) {
                line(group.id.value to GroupKind.Toolbar) {
                    Box(it.padding(horizontal = skin.spacing.edge)) { Strip(group, surface, own) }
                }
            } else {
                val tile = columns > 1 && (group as? ElementList)?.columns != null
                // Compose asks for the keys a few hundred places around what is in view:
                // RendererTest.
                items(
                    group.elements.size,
                    { group.elements[it].id.value },
                    { GridItemSpan(if (tile) 1 else maxLineSpan) },
                    { it % TYPES },
                ) {
                    val place = Context(GroupKind.List, surface, tile = tile)
                    ElementView(
                        group,
                        it,
                        place,
                        own,
                        Modifier.animateItem(move(), move(), move()),
                        first && group == content.first() && it == 0,
                        last && group == content.last() && it == group.elements.lastIndex,
                    )
                }
            }
        }
    }
}
