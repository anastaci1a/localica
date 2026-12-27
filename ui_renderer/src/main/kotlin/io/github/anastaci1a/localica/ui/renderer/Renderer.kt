package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.PresentationKind
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Toolbar

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * It is the only composable an app calls. Both may change at any moment. See docs/ui_renderer.md.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Renderer(screen: Screen, skin: Skin, onEvent: (Event) -> Unit) {
    val appearance = Appearance(if (isSystemInDarkTheme()) Tone.Dark else Tone.Light)
    val live = remember { mutableStateMapOf<Id, Float>() }
    val spots = remember { mutableMapOf<Id, LayoutCoordinates>() }
    val menu = remember { mutableStateOf<MenuOpen?>(null) }
    val stage =
        remember(skin, appearance, onEvent) { Stage(skin, appearance, live, spots, menu, onEvent) }
    val screens = generateSequence(screen) { it.navigation?.inside }.toList()
    val shown = screens.last()
    val page = skin.materials.content
    val floating = skin.materials.floating
    val places = rememberSaveableStateHolder()
    val sheet = shown.opens?.takeIf { it.kind == PresentationKind.Sheet }
    val dialog = (sheet?.shows ?: shown).opens
    val innermost = (dialog ?: sheet)?.shows
    val open = menu.value?.under(innermost ?: shown, live)
    SideEffect { menu.value = open }
    val closes =
        if (open != null) ({ menu.value = menu.value?.up() })
        else innermost?.let { { onEvent(Dismissed(it.id)) } }
    // What something covers is not read.
    val read = if (closes == null) Modifier else Modifier.clearAndSetSemantics {}
    Framed(with(page) { read.fillMaxSize().rest(RectangleShape, null, appearance) }) { room ->
        // Compose keeps the scroll place of a screen that is not shown: RendererTest.
        places.SaveableStateProvider(shown.id.value) {
            val trail = remember { Trail() }
            val list = rememberLazyGridState(prefetchStrategy = trail)
            Back(list, skin, closes)
            CompositionLocalProvider(LocalBringIntoViewSpec provides clear(room)) {
                ScrollBar(list, trail, stage, room) {
                    Page(shown, list, stage, page, room, Modifier.fillMaxSize()) {
                        // The room of the large title is as high as the bar, so the title is docked
                        // when the page has moved by it. Read while measured, so it is never late.
                        val above = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                        Layout { _, _ ->
                            layout(
                                0,
                                room.calculateTopPadding().roundToPx() - above.getTop(this),
                            ) {}
                        }
                    }
                }
            }
            Header(shown, list, stage)
        }
        Bar(WindowInsetsSides.Bottom, skin, appearance, Modifier) {
            for (tabs in screens.mapNotNull { it.navigation }) Strip(tabs, floating, stage)
        }
    }
    Opening(sheet, stage)
    Menus(open, stage)
    Opening(dialog, stage)
}

/**
 * Compose brings a focused row into the whole window. This keeps it clear of the bars in [room].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun clear(room: PaddingValues): BringIntoViewSpec {
    val density = LocalDensity.current
    return remember(room, density) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
                with(density) {
                    val top = room.calculateTopPadding().toPx()
                    val free = containerSize - top - room.calculateBottomPadding().toPx()
                    super.calculateScrollDistance(offset - top, size, free)
                }
        }
    }
}

private fun Modifier.head(skin: Skin) = padding(skin.spacing.edge).semantics { heading() }

/** Compose keeps seven elements of each type to use them again. So many types keep a window. */
private const val TYPES = 3

/**
 * The title and the groups of [screen] on [surface], as rows or as tiles, scrolled as [list] says:
 * the page, and each thing that opens. It leaves [room] around them, and [top] stands in for the
 * title.
 */
@Composable
internal fun Page(
    screen: Screen,
    list: LazyGridState,
    stage: Stage,
    surface: Material,
    room: PaddingValues,
    modifier: Modifier = Modifier,
    top: (@Composable () -> Unit)? = null,
) {
    val skin = stage.skin
    val title = Lettering(skin.text.title, skin.colors.text)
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
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier,
        list,
        contentPadding = room,
    ) {
        fun line(key: Any, content: @Composable (Modifier) -> Unit) =
            item(key, { GridItemSpan(maxLineSpan) }) {
                content(Modifier.animateItem(move(), move(), move()))
            }
        // Not the id alone, which in a submenu is also that of its first row.
        line(screen.id.value to null) {
            if (top != null) top() else Words(screen.title, title, stage.appearance, it.head(skin))
        }
        for (group in screen.content) {
            group.title?.let { words ->
                line(group.id.value) {
                    Words(words, heading, stage.appearance, it.head(skin))
                }
            }
            if (group is Toolbar) {
                line(group.id.value to GroupKind.Toolbar) {
                    Box(it.padding(horizontal = skin.spacing.edge)) { Strip(group, surface, stage) }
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
                    ElementView(
                        group,
                        it,
                        Context(GroupKind.List, surface, tile = tile),
                        stage,
                        Modifier.animateItem(move(), move(), move()),
                    )
                }
            }
        }
    }
}

/**
 * Lays the first thing in [content] over the whole window, and the other two over it, at the top
 * and at the bottom. The first is given the room to leave for them.
 */
@Composable
private fun Framed(modifier: Modifier, content: @Composable (room: PaddingValues) -> Unit) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var top by remember { mutableStateOf(0.dp) }
    var bottom by remember { mutableStateOf(0.dp) }
    val room =
        remember(sides) {
            object : PaddingValues by sides {
                override fun calculateTopPadding() = top

                override fun calculateBottomPadding() = bottom
            }
        }
    Layout({ content(room) }, modifier) { (page, header, tabs), constraints ->
        // The page reads the room while it is measured, so the bars come first: RendererTest.
        val above = header.measure(constraints.copy(minHeight = 0))
        val below = tabs.measure(constraints.copy(minHeight = 0))
        top = above.height.toDp()
        bottom = below.height.toDp()
        val whole = page.measure(constraints)
        layout(whole.width, whole.height) {
            whole.place(0, 0)
            above.place(0, 0)
            below.place(0, whole.height - below.height)
        }
    }
}

/**
 * What floats at one [side] of the window, over the page, which gets no touch through it (P6.5).
 * Its surface reaches under the system's bar, and [modifier] is for the surface alone.
 */
@Composable
internal fun Bar(
    side: WindowInsetsSides,
    skin: Skin,
    appearance: Appearance,
    modifier: Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    val insets = WindowInsets.safeDrawing.only(side + WindowInsetsSides.Horizontal)
    Box(Modifier.pointerInput(Unit) {}) {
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
