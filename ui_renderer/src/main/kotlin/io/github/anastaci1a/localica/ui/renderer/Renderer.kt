package io.github.anastaci1a.localica.ui.renderer

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * What leads back from a submenu is called [back]. It is the only composable an app calls. All of
 * these may change at any moment. See docs/ui_renderer.md.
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
    // The open menu, which the description does not show (P3.1).
    var menu by remember { mutableStateOf<MenuOpen?>(null) }
    val stage =
        stage(skin, pictures, onEvent) { owner, group, at -> menu = MenuOpen(owner, group, at) }
    val screens = generateSequence(screen) { it.navigation?.inside }.toList()
    val shown = screens.last()
    val over = stage.over()
    val (above, top) = List(2) { stage.over() }
    val page = skin.materials.content
    val places = rememberSaveableStateHolder()
    val sheet = (shown.opens as? Sheet)?.let { Opened(Kind.Sheet, it.shows, page, skin) }
    val small = (sheet?.shows ?: shown).opens as? Dialog
    val dialog = small?.let { Opened(Kind.Dialog, it.shows, sheet?.surface ?: page, skin) }
    val innermost = dialog ?: sheet
    val open = menu?.under(innermost?.let { listOf(it.shows) } ?: screens, stage.live)
    SideEffect { menu = open }
    val closes =
        if (open != null) ({ menu = menu?.up() })
        else innermost?.let { { onEvent(Dismissed(it.shows.id)) } }
    // What something covers is not read.
    val read = if (closes == null) Modifier else Modifier.clearAndSetSemantics {}
    val tabs = remember { mutableStateOf(0.dp) }
    val hears: (Event) -> Unit = { event ->
        menu?.after(event)?.let { (next, heard) ->
            menu = next
            heard?.let(onEvent)
        }
    }
    val margin = skin.spacing.margin(screens)
    val floor = innermost?.surface ?: page
    Box {
        Box(Modifier.recorded(top.appearance.behind)) {
            Box(Modifier.recorded(above.appearance.behind)) {
                Box(read.recorded(over.appearance.behind)) {
                    Noticed(screen.notice, stage, margin, waits = closes != null) { room ->
                        // Compose keeps the scroll place of a screen that is not shown:
                        // RendererTest.
                        places.SaveableStateProvider(shown.id.value) {
                            val trail = remember { Trail() }
                            val list = rememberLazyGridState(prefetchStrategy = trail)
                            Back(list, skin, closes)
                            CompositionLocalProvider(LocalBringIntoViewSpec provides clear(room)) {
                                ScrollBar(list, trail, stage, room) { fingers ->
                                    val paper = fingers.paper(screens, list, stage, room, tabs)
                                    Page(shown, list, stage, room, paper, trail::passes) {
                                        Large(shown, list, stage, room)
                                    }
                                    Header(shown, list, stage)
                                }
                            }
                        }
                        Floats(screens, stage, margin, tabs)
                    }
                }
                Opening(sheet, over, covered = menu != null || dialog != null, inside = Thing)
            }
            above.Menus(open?.copy(submenu = null), back, floor, open?.submenu != null, hears)
        }
        top.Menus(open?.takeIf { it.submenu != null }, back, floor, onEvent = hears)
        Opening(dialog, above, covered = menu != null, inside = Thing)
    }
}

/** The stage of a page, with the margin that it has in this window. */
@Composable
private fun stage(
    skin: Skin,
    pictures: Pictures,
    onEvent: (Event) -> Unit,
    opens: (Element, Id, Int) -> Unit,
): Stage {
    val appearance = appearance()
    val live = remember { mutableStateMapOf<Id, Float>() }
    val spots = remember { mutableMapOf<Id, LayoutCoordinates>() }
    val fades = remember { mutableStateMapOf<Id, State<Float>>() }
    val sources = remember { mutableStateMapOf<Id, Source>() }
    val bars = remember(skin, appearance) { skin.bars(appearance) }
    val window = LocalWindowInfo.current.containerDpSize.width
    val room = skin.spacing.page(window)
    val tiles = skin.spacing.tiles(window)
    return remember(bars, pictures, onEvent, room, tiles) {
        Stage(
            skin,
            appearance,
            bars,
            pictures,
            live,
            spots,
            fades,
            sources,
            onEvent,
            room = room,
            tiles = tiles,
            opens = opens,
        )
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
 * The surface of the page, which [list] moves. The skin lets it fade at the header, which is as
 * high as [room] says at the top, and at the tab bar, which is as high as [tabs], if [screens] have
 * one. It is recorded, with all that lies on it.
 */
private fun Modifier.paper(
    screens: List<Screen>,
    list: LazyGridState,
    stage: Stage,
    room: PaddingValues,
    tabs: State<Dp>,
): Modifier {
    val bottom = { if (screens.size > 1) tabs.value else 0.dp }
    val behind = stage.appearance.behind
    val skin = stage.skin
    val recipe = skin.recipe(Kind.Page, Context(screens.last().ground, skin.materials.content))
    val page =
        with(stage.bars) {
            recorded(behind).fade(recipe.fill, room::calculateTopPadding, bottom, list)
        }
    return page.surface(recipe, stage.appearance).fillMaxSize()
}

/**
 * Shows [notice] in front of the page in [content], which ends above it, with the [margin] of what
 * floats. It rests on what lies at the bottom there. Its time [waits] while something covers it.
 */
@Composable
private fun Noticed(
    notice: Notice?,
    stage: Stage,
    margin: Dp,
    waits: Boolean,
    content: @Composable (room: PaddingValues) -> Unit,
) {
    val skin = stage.skin
    val bar = remember { mutableStateOf(0.dp) }
    var tall by remember { mutableStateOf(0.dp) }
    val raised = if (notice == null) 0.dp else bar.value + skin.spacing.edge + tall
    val screen = notice?.run {
        val words = if (answers) Action(id, title) else Text(id, title)
        val button = action?.let { Toolbar(id, listOf(it)) }
        Screen(id, title, content = listOfNotNull(ElementList(id, listOf(words)), button))
    }
    val shown = screen?.let {
        Opened(Kind.Notice, it, skin.materials.content, skin, sides = margin)
    }
    // First read in the layout, for before that the bar has no height.
    val lift by remember { lazy { Animatable(bar.value, Dp.VectorConverter) } }
    LaunchedEffect(skin) {
        snapshotFlow { bar.value }.collect { launch { lift.animateTo(it, skin.motion.move()) } }
    }
    val floor = remember {
        object : PaddingValues by PaddingValues() {
            // The skin's spring may swing below 0, which no padding may.
            override fun calculateBottomPadding() = maxOf(lift.value, 0.dp)
        }
    }
    val density = LocalDensity.current
    val measured = Modifier.onSizeChanged { tall = with(density) { it.height.toDp() } }
    val slide = remember { Slide() }
    LaunchedEffect(slide.touched, notice == null) {
        if (!slide.touched) slide.goOn(leaves = notice == null, skin.motion.move())
    }
    val sent by rememberUpdatedState { notice?.let { stage.onEvent(Dismissed(it.id)) } }
    val held =
        if (notice == null) measured else measured.slides(slide, skin.spacing.touch) { sent() }
    val over = stage.over(scrolls = { true })
    // It stands still, and so sees each move of a finger. Compose drops one that nothing sees, and
    // the notice moves with the finger: RendererTest.
    Box(Modifier.pointerInput(Unit) {}) {
        Framed(Modifier.recorded(over.appearance.behind), bar, raised, skin.motion, content)
        Opening(shown, over, covered = false, held, floor, pull = { slide.by }, inside = Thing)
    }
    // One that a finger was on has its whole time again.
    if (notice != null && !slide.touched) Timed(notice, stage, waits)
}

/**
 * Reports once that the time of [notice] is up, however often it is described meanwhile. That time
 * stands still while it [waits].
 */
@Composable
private fun Timed(notice: Notice, stage: Stage, waits: Boolean) {
    val still by rememberUpdatedState(waits)
    val hears by rememberUpdatedState(stage.onEvent)
    val phone = LocalAccessibilityManager.current
    LaunchedEffect(notice.id) {
        val stays = stage.skin.motion.noticeStays.inWholeMilliseconds
        // The phone's setting for more time to read and to act.
        var left =
            phone?.calculateRecommendedTimeoutMillis(
                stays,
                containsText = true,
                containsControls = notice.answers || notice.action != null,
            ) ?: stays
        while (true) {
            snapshotFlow { still }.first { !it }
            val from = withFrameMillis { it }
            withTimeoutOrNull(left) { snapshotFlow { still }.first { it } } ?: break
            left -= withFrameMillis { it } - from
        }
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
    raised: Dp,
    motion: Motion,
    content: @Composable (room: PaddingValues) -> Unit,
) {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var top by remember { mutableStateOf(0.dp) }
    val lift by animateDpAsState(raised, motion.move())
    val room =
        remember(sides) {
            object : PaddingValues by sides {
                override fun calculateTopPadding() = top

                override fun calculateBottomPadding() = maxOf(bar.value, lift)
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
