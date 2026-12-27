package io.github.anastaci1a.localica.ui.renderer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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
    // The open menu, which the description does not show (P3.1).
    var menu by remember { mutableStateOf<MenuOpen?>(null) }
    val stage =
        remember(skin, appearance, onEvent) {
            Stage(skin, appearance, live, spots, onEvent) { owner, group, at ->
                menu = MenuOpen(owner, group, at)
            }
        }
    val screens = generateSequence(screen) { it.navigation?.inside }.toList()
    val shown = screens.last()
    val page = skin.materials.content
    val places = rememberSaveableStateHolder()
    val sheet = shown.opened(page, skin)?.takeIf { it.kind == Kind.Sheet }
    val dialog = (sheet?.shows ?: shown).opened(sheet?.surface ?: page, skin)
    val innermost = dialog ?: sheet
    val open = menu?.under(innermost?.shows ?: shown, live)
    SideEffect { menu = open }
    val closes =
        if (open != null) ({ menu = menu?.up() })
        else innermost?.let { { onEvent(Dismissed(it.shows.id)) } }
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
        Bar(WindowInsetsSides.Bottom, GroupKind.TabBar, stage, Modifier) { floor ->
            for (tabs in screens.mapNotNull { it.navigation }) Strip(tabs, floor, stage)
        }
    }
    Opening(sheet, stage, covered = menu != null || dialog != null)
    Menus(open, innermost?.surface ?: page, stage) { event ->
        menu?.after(event)?.let { (next, heard) ->
            menu = next
            heard?.let(onEvent)
        }
    }
    Opening(dialog, stage, covered = menu != null)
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
 * The one place that answers Back (P3.5): it [closes] the innermost open thing, else scrolls [list]
 * to the top while it is not there, else leaves Back to the system. See docs/ui_renderer.md.
 */
@Composable
private fun Back(list: LazyGridState, skin: Skin, closes: (() -> Unit)?) {
    val scope = rememberCoroutineScope()
    BackHandler(closes != null || list.canScrollBackward) {
        if (closes != null) closes()
        else
            scope.launch {
                // From further than one page the rest is cut, so the cost does not grow with the
                // list.
                val distance = -list.scrollBy(-list.layoutInfo.viewportSize.height.toFloat())
                list.scrollToItem(0, distance.roundToInt())
                list.animateScrollBy(-distance, skin.motion.move())
            }
    }
}
