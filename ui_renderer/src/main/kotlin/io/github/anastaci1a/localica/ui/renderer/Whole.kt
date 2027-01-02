package io.github.anastaci1a.localica.ui.renderer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The page of [leaf] in its [chain], with its header and its scroll bar in front of it. The skin
 * moves it, and only the one in front takes a finger (P6.3), is read and answers Back, which
 * [closes] what is open, if anything. The [room] says what lies at the bottom, and [tabs] how high
 * a tab bar there is. The header comes first, for the page reads its height while it is measured:
 * RendererTest.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Whole(
    leaf: Leaf,
    chain: Chain,
    room: PaddingValues,
    tabs: State<Dp>?,
    closes: (() -> Unit)?,
) {
    val shown = leaf.page.shows
    val stage = leaf.stage
    val trail = remember { Trail() }
    val list = rememberLazyGridState(prefetchStrategy = trail)
    val past = list.past(stage.skin.motion)
    val front = chain.chosen && leaf == chain.front
    if (front) {
        Back(list, stage.skin, closes)
        Status(stage.bars.title)
    }
    var top by remember { mutableStateOf(0.dp) }
    val own = remember(room) { Room(room, top = { top }) }
    val moves =
        if (chain.leaves.size == 1) Modifier
        else {
            val screen = RoundedCornerShape(corner)
            with(stage.skin) { Modifier.passes(screen, leaf.page::at) }.dead(!front)
        }
    val read =
        if (!front) Modifier.clearAndSetSemantics {}
        else if (leaf.back == null) Modifier else Modifier.semantics { paneTitle = shown.title }
    val inside = remember(stage) { stage.copy(floors = listOf(leaf.floor)) }
    val things =
        @Composable {
            ScrollBar(past, trail, stage) { fingers ->
                val paper = fingers.grips(past, trail, stage).paper(shown, past, inside, own, tabs)
                val flown = paper.nestedScroll(trail, trail.flight)
                Page(shown, past, inside, own, flown, trail::passes) {
                    Large(shown, past, inside, own)
                }
                Header(shown, past, stage, leaf.back, leaf.slots)
            }
        }
    CompositionLocalProvider(LocalBringIntoViewSpec provides clear(own)) {
        // Inside what moves, so that no slot moves with the page.
        val still = Modifier.onPlaced { leaf.slots.page = it }
        Layout(things, moves.then(read).then(still)) { (page, header, thumb), constraints ->
            val above = header.measure(constraints.copy(minHeight = 0))
            top = above.height.toDp()
            val whole = page.measure(constraints)
            val end = own.calculateEndPadding(layoutDirection).roundToPx()
            val below = own.calculateBottomPadding().roundToPx()
            val size = IntSize(whole.width - end, whole.height)
            val bar = bar(thumb, stage.shape, size, above.height, below)
            layout(whole.width, whole.height) {
                whole.place(0, 0)
                above.place(0, 0)
                bar()
            }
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

/** Gives the system's bar at the top the tone of the [words] below it. */
@Composable
private fun Status(words: Tone) {
    val window = checkNotNull(LocalActivity.current).window
    LaunchedEffect(words) {
        val system = WindowCompat.getInsetsController(window, window.decorView)
        // Android has only the two, and goes from one to the other in 120 ms by itself.
        snapshotFlow { words.dark.roundToInt() }
            .collect { system.isAppearanceLightStatusBars = it == 0 }
    }
}

/**
 * The surface of the page [shown], which [scroll] moves. The skin lets it fade at the header, which
 * is as high as [room] says at the top, and at a tab bar, which is as high as [tabs] does. It is
 * recorded, with all that lies on it. What closes into it goes below the fade only where that is
 * seen, for what shows the page apart from that stands still then. Of more than one all do, or two
 * that overlap could change their order.
 */
private fun Modifier.paper(
    shown: Screen,
    scroll: ScrollableState,
    stage: Stage,
    room: PaddingValues,
    tabs: State<Dp>?,
): Modifier {
    val bottom = { tabs?.value ?: 0.dp }
    val skin = stage.skin
    val recipe = skin.recipe(Kind.Page, stage.asks(shown.ground))
    val floor = stage.floors.last()
    fun DrawScope.fades(): Boolean {
        fun reaches(bar: Dp) =
            if (bar > 0.dp) (bar + stage.bars.reach).toPx() else Float.NEGATIVE_INFINITY
        val top = reaches(room.calculateTopPadding())
        val low = size.height - reaches(bottom())
        return derivedStateOf {
            stage.flights(floor).any { it.lies.top < top || it.lies.bottom > low }
        }
            .value
    }
    val (behind, flown) = stage.appearance.run { behind to flown }
    val page = recorded(flown).lands(floor, stage) { !fades() }.recorded(behind)
    return with(stage.bars) { page.fade(recipe, room::calculateTopPadding, bottom, scroll) }
        .lands(floor, stage) { fades() }
        .recorded(floor)
        .surface(recipe, stage)
        .fillMaxSize()
}
