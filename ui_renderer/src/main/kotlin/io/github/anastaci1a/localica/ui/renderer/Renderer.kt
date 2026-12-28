package io.github.anastaci1a.localica.ui.renderer

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * The row that leads back from a submenu is called [back]. It is the only composable an app calls.
 * All of these may change at any moment. See docs/ui_renderer.md.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Renderer(
    screen: Screen,
    skin: Skin,
    pictures: Pictures,
    back: String,
    onEvent: (Event) -> Unit,
) {
    val appearance = appearance()
    val live = remember { mutableStateMapOf<Id, Float>() }
    val spots = remember { mutableMapOf<Id, LayoutCoordinates>() }
    // The open menu, which the description does not show (P3.1).
    var menu by remember { mutableStateOf<MenuOpen?>(null) }
    val stage =
        remember(skin, appearance, pictures, back, onEvent) {
            Stage(skin, appearance, pictures, back, live, spots, onEvent) { owner, group, at ->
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
    Noticed(screen.notice, stage) { bar, raised ->
        Framed(read, bar, raised) { room ->
            // Compose keeps the scroll place of a screen that is not shown: RendererTest.
            places.SaveableStateProvider(shown.id.value) {
                val trail = remember { Trail() }
                val list = rememberLazyGridState(prefetchStrategy = trail)
                Back(list, skin, closes)
                CompositionLocalProvider(LocalBringIntoViewSpec provides clear(room)) {
                    ScrollBar(list, trail, stage, room) { fingers ->
                        Page(shown, list, stage, room, fingers.paper(stage), trail::passes) {
                            // The large title has a room as high as the bar, so it is docked when
                            // the page has moved by that. Read while measured, so never late.
                            val above = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                            Layout { _, _ ->
                                layout(
                                    0,
                                    room.calculateTopPadding().roundToPx() - above.getTop(this),
                                ) {}
                            }
                        }
                        Header(shown, list, stage)
                    }
                }
            }
            Bar(WindowInsetsSides.Bottom, GroupKind.TabBar, stage, Modifier) { floor ->
                Column { screens.forEach { it.navigation?.let { Strip(it, floor, stage) } } }
            }
        }
        Opening(sheet, stage, raised, covered = menu != null || dialog != null)
        Menus(open, innermost?.surface ?: page, stage, raised) { event ->
            menu?.after(event)?.let { (next, heard) ->
                menu = next
                heard?.let(onEvent)
            }
        }
        Opening(dialog, stage, raised, covered = menu != null)
    }
}

/** What the phone is set to, with room to record the page. */
@Composable
private fun appearance(): Appearance {
    val phone = LocalContext.current.contentResolver
    return Appearance(
        if (isSystemInDarkTheme()) Tone.Dark else Tone.Light,
        // What the phone's switch against blur sets.
        solid = Settings.Global.getInt(phone, "disable_window_blurs", 0) == 1,
        rememberGraphicsLayer(),
    )
}

/**
 * The surface of the page. It is recorded, with all that lies on it and its place in the window.
 */
private fun Modifier.paper(stage: Stage): Modifier =
    with(stage.skin.materials.content) {
        val layer = stage.appearance.behind
        onGloballyPositioned { layer.topLeft = it.positionInRoot().round() }
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                val (x, y) = layer.topLeft
                translate(-x.toFloat(), -y.toFloat()) { drawLayer(layer) }
            }
            .rest(RectangleShape, null, stage.appearance)
            .fillMaxSize()
    }

/**
 * Shows [notice] in front of [content]. It rests on `bar`, the height of the tab bar, which
 * [content] fills in. All else ends above `raised`, which reaches to the top of the notice.
 */
@Composable
private fun Noticed(
    notice: Notice?,
    stage: Stage,
    content: @Composable (bar: MutableState<Dp>, raised: PaddingValues) -> Unit,
) {
    val skin = stage.skin
    val bar = remember { mutableStateOf(0.dp) }
    var tall by remember { mutableStateOf(0.dp) }
    val lift by
        animateDpAsState(
            if (notice == null) 0.dp else bar.value + skin.spacing.edge + tall,
            skin.motion.move(),
        )
    val screen = notice?.run {
        val words = if (answers) Action(id, title) else Text(id, title)
        val button = action?.let { Toolbar(id, listOf(it)) }
        Screen(id, title, content = listOfNotNull(ElementList(id, listOf(words)), button))
    }
    val shown = screen?.let { Opened(Kind.Notice, it, null, skin.materials.content, skin) }
    val density = LocalDensity.current
    val measured = Modifier.onSizeChanged { tall = with(density) { it.height.toDp() } }
    val slide = remember { Slide() }
    LaunchedEffect(slide.touched, notice == null) {
        if (!slide.touched) slide.goOn(leaves = notice == null, skin.motion.move())
    }
    val sent by rememberUpdatedState { notice?.let { stage.onEvent(Dismissed(it.id)) } }
    val held =
        if (notice == null) measured else measured.slides(slide, skin.spacing.touch) { sent() }
    val above = remember { floor { bar.value } }
    // It stands still, and so sees each move of a finger. Compose drops one that nothing sees, and
    // the notice moves with the finger: RendererTest.
    Box(Modifier.pointerInput(Unit) {}) {
        // The skin's spring may swing below 0, which no padding may.
        content(bar, remember { floor { maxOf(lift, 0.dp) } })
        Opening(shown, stage, above, covered = false, held, pull = { slide.by })
    }
    // One that a finger was on has its whole time again.
    if (notice != null && !slide.touched) Timed(notice, stage)
}

/** Room at the bottom as high as [height], which is read while a thing is measured. */
private fun floor(height: () -> Dp): PaddingValues =
    object : PaddingValues by PaddingValues() {
        override fun calculateBottomPadding() = height()
    }

/** Reports once that the time of [notice] is up, however often it is described meanwhile. */
@Composable
private fun Timed(notice: Notice, stage: Stage) {
    val hears by rememberUpdatedState(stage.onEvent)
    val phone = LocalAccessibilityManager.current
    LaunchedEffect(notice.id) {
        val stays = stage.skin.motion.noticeStays.inWholeMilliseconds
        // The phone's setting for more time to read and to act.
        delay(
            phone?.calculateRecommendedTimeoutMillis(
                stays,
                containsText = true,
                containsControls = notice.answers || notice.action != null,
            ) ?: stays
        )
        hears(Dismissed(notice.id))
    }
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
 * Lays the things in [content] over each other: one that fills the window, one at the top, another
 * that fills the window, and one at the bottom. Those that fill it are given the room to leave for
 * the other two, and for what is [raised]. The height of the last is kept in [bar].
 */
@Composable
private fun Framed(
    modifier: Modifier,
    bar: MutableState<Dp>,
    raised: PaddingValues,
    content: @Composable (room: PaddingValues) -> Unit,
) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var top by remember { mutableStateOf(0.dp) }
    val room =
        remember(sides) {
            object : PaddingValues by sides {
                override fun calculateTopPadding() = top

                override fun calculateBottomPadding() =
                    maxOf(bar.value, raised.calculateBottomPadding())
            }
        }
    Layout({ content(room) }, modifier.fillMaxSize()) { things, constraints ->
        val (page, header, front) = things
        // The page reads the room while it is measured, so the bars come first: RendererTest.
        val above = header.measure(constraints.copy(minHeight = 0))
        val below = things.last().measure(constraints.copy(minHeight = 0))
        top = above.height.toDp()
        bar.value = below.height.toDp()
        val whole = page.measure(constraints)
        val over = front.measure(constraints)
        layout(whole.width, whole.height) {
            whole.place(0, 0)
            above.place(0, 0)
            over.place(0, 0)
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
