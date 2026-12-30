package io.github.anastaci1a.localica.ui.renderer

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Low
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.skin.Window
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What sets one kind that opens apart: where in the window it rests, and how wide it is at most. If
 * [titled], it shows its title and dims what lies behind. If it [blocks], a tap beside it dismisses
 * it, and it is read as a pane. One that [waits] answers only once it stands. One that is [low]
 * slides in as a sheet. What scrolls in one that [cuts] ends at its title and its final actions,
 * and else goes on below them.
 */
internal class Manner(
    val place: Place,
    val width: Dp = Dp.Infinity,
    val titled: Boolean = false,
    val blocks: Boolean = true,
    val waits: Boolean = false,
    val low: Boolean = false,
    val cuts: Boolean = false,
)

private val bottom = Place.Fixed(BiasAlignment(0f, 1f))

/**
 * How a thing lies in its window: in this [shape], as far on its way as [goal] says, [pull]ed from
 * its place, with what is laid inside its [box], and with the layer of what [dims] the page. For a
 * sheet it says how [low].
 */
internal class Lies(
    val shape: Shape,
    val goal: () -> Float,
    val pull: () -> Offset,
    val box: Modifier,
    val dims: Modifier = Modifier,
    val low: Low? = null,
)

/**
 * A screen that is open [on] a thing of that kind, the element it opened from, and its look and
 * manner in [skin]. It keeps them while it closes, when what it lay on may be gone. The menu of a
 * [choice] lies over its value in every skin, and a submenu [over] its menu. That of a [button]
 * [flies] with the glass of it, if its surface hides that. One that rests at a spot keeps [sides]
 * beside it.
 */
internal class Opened(
    val kind: Kind,
    val shows: Screen,
    on: Kind,
    val skin: Skin,
    source: Id? = null,
    choice: Boolean = false,
    val over: Opened? = null,
    button: Boolean = false,
    val sides: Dp = skin.spacing.edge,
) {
    val recipe = skin.recipe(kind, Context(shows.ground, on))

    /** Where it lies is kept under this id, for that of its screen may be that of its source. */
    val box = Id("${shows.id.value}.box")

    /** What lies on it lies on this. */
    val surface = recipe.material ?: skin.materials.content

    val flies = button && over == null && surface.hidesSource

    val source = if (flies) source?.glass else source

    val manner =
        when (kind) {
            Kind.Menu -> Manner(if (choice || flies) Place.Over else skin.menu)
            Kind.Sheet -> Manner(bottom, skin.spacing.sheet, titled = true, low = true)
            Kind.Notice -> Manner(skin.notice, skin.spacing.notice, blocks = false)
            else ->
                Manner(skin.dialog, skin.spacing.dialog, titled = true, waits = true, cuts = true)
        }

    /** How its title looks, or null for a menu and a notice, which show none. */
    val title = recipe.parts?.title.takeIf { manner.titled }

    /** How a text in it looks, or null for a menu, which has none. */
    val texts = recipe.parts?.run { copy(title = quiet) }

    /**
     * How it lies, which for all but a sheet is as [others] do. A sheet that [rests] is there from
     * the start. A finger can [dismiss] it, and without that it leaves and is [gone].
     */
    @Composable
    fun lies(
        others: Lies,
        rests: Boolean,
        dismiss: ((Offset?) -> Unit)?,
        gone: () -> Unit,
    ): Lies {
        if (!manner.low) return others
        val density = LocalDensity.current
        val safe = WindowInsets.safeDrawing.asPaddingValues()
        val window =
            Window(
                LocalWindowInfo.current.containerDpSize,
                safe.calculateTopPadding(),
                safe.calculateBottomPadding(),
                corner,
            )
        val low = skin.sheet(window)
        val sliding = remember(density, skin) { Sliding(density, low, rests) }
        sliding.Goes(leaves = dismiss == null, skin.motion, gone)
        val sent by rememberUpdatedState { dismiss?.invoke(null) }
        val box = with(sliding) { Modifier.led(dismiss != null) { sent() } }
        val dims = Modifier.graphicsLayer {
            alpha = sliding.come()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        // It stands at its place from the start, and its slide alone moves it.
        return Lies(low.shape, { 1f }, sliding::at, box, dims, low)
    }

    /**
     * The room its words keep on every side: the corner of the words is a `spacing.edge` from the
     * round one of its [shape], as a button is. Without one radius at the top it is that edge.
     */
    @Composable
    fun room(shape: Shape): Dp {
        val corner = (shape as? CornerBasedShape)?.run { topStart.takeIf { it == topEnd } }
        val radius = with(LocalDensity.current) { corner?.toPx(Size.Zero, this)?.toDp() ?: 0.dp }
        val edge = skin.spacing.edge
        return edge + (radius - edge).coerceAtLeast(0.dp) * (1 - 1 / sqrt(2f))
    }

    /**
     * The way to the edge that it rests near, which in the middle is the one below. It is as long
     * as the room it keeps to an edge.
     */
    @Composable
    fun edge(): Offset {
        val (x, y) = (manner.place as? Place.Fixed)?.spot ?: return Offset.Zero
        val down = if (x == 0f && y == 0f) 1f else y
        val across = if (LocalLayoutDirection.current == LayoutDirection.Ltr) x else -x
        return Offset(across, down) * with(LocalDensity.current) { skin.spacing.edge.toPx() }
    }

    /**
     * What a tap [at] a place in this does if its button, the [source], lies there. A menu that has
     * hardly left that is [dismiss]ed, and one that closes opens [again].
     */
    fun below(
        stage: Stage,
        source: Source?,
        again: () -> Unit,
        dismiss: ((Offset?) -> Unit)?,
        at: Offset,
    ): (() -> Unit)? {
        val window = stage.places.getValue(box).localToWindow(at)
        return when {
            source == null || stage.seen(this.source)?.contains(window) != true -> null
            dismiss == null -> again
            else -> ({ dismiss(null) }).takeIf { source.leads }
        }
    }

    /**
     * The closed end of its travel on [stage] in this frame, which [last] keeps. For a submenu it
     * is as much higher than its item as lets the title lie on that.
     */
    fun end(stage: Stage, last: Ref<Origin>, density: Density): Rect? {
        val end = origin(last.value, source, stage.seen(source))
        last.value = end
        val title = over?.let { stage.places[shows.content.first().elements.first().id] }
        if (title == null) return end.box
        val ends = with(density) { skin.spacing.menu.ends.toPx() }
        return end.box?.run {
            val more = ends + (title.size.height - height) / 2
            Rect(left, top - more, right, bottom + more)
        }
    }

    /**
     * Where a submenu starts on [stage] in a room that starts at [from]: a step from the end at
     * which its menu opened, or as much above its item, once the menu lies behind. It has none when
     * the menu is gone.
     */
    fun start(stage: Stage, density: Density, from: Float): Edge? = over?.let {
        val step = with(density) { skin.spacing.menu.step.toPx() }
        val menu = stage.seen(it.box) ?: return@let null
        val button = stage.seen(it.source) ?: menu
        val row = (stage.seen(source) ?: menu).top - menu.top
        if (button.center.y > menu.center.y) Edge(menu.bottom - from - step, true)
        else Edge(menu.top - from + maxOf(step, row * skin.spacing.menu.behind - step), false)
    }
}

/** The radius of the corners of the screen, which are alike. */
internal val corner: Dp
    @Composable
    get() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0.dp
        val insets = LocalView.current.rootWindowInsets
        val radius = insets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius
        return with(LocalDensity.current) { (radius ?: 0).toDp() }
    }

/** The closed end of a travel: the [box] of its [source], and whether it still [follows] it. */
internal data class Origin(val source: Id?, val box: Rect?, val follows: Boolean)

/**
 * The closed end one frame after [last], which is null before the first frame of a travel. It
 * follows [source] while that is [seen]. A source that leaves or is replaced during a travel leaves
 * the end where it was, and none is taken up again before the travel ends, so the end never jumps
 * (P5.1).
 */
internal fun origin(last: Origin?, source: Id?, seen: Rect?): Origin =
    when {
        last == null -> Origin(source, seen, seen != null)
        last.follows && last.source == source && seen != null -> last.copy(box = seen)
        else -> last.copy(follows = false)
    }

/** The whole box of the element [id], or null when nothing of it is in view. */
private fun Stage.seen(id: Id?): Rect? =
    places[id]?.takeIf { it.isAttached && !it.boundsInWindow().isEmpty }.whole()

/**
 * Dismisses [opened], and the menu under a submenu too unless a finger taps on that, [at] a place.
 */
private fun Stage.dismiss(opened: Opened, at: Offset?) {
    val menu = opened.over?.takeIf { at != null && seen(it.box)?.contains(at) != true }
    onEvent(Dismissed((menu ?: opened).shows.id))
}

/**
 * What a menu keeps to along one axis: its start edge or, if it [ends] there, its end edge at [at].
 */
internal data class Edge(val at: Float, val ends: Boolean) {
    /** Where a menu of [size] starts, as near as the [room] allows. */
    fun start(size: Int, room: Int): Float =
        (if (ends) at - size else at).coerceIn(0f, maxOf(room - size, 0).toFloat())
}

/** The first of these that a menu of [size] can keep to in the [room], or else the first. */
internal fun List<Edge>.fit(size: Int, room: Int): Edge =
    find { it.start(size, room) == if (it.ends) it.at - size else it.at } ?: first()

/** The edge a menu keeps to, the [top] it opened at, and the size it is at [least]. */
private class Spot(val x: Edge, val top: Float, val least: IntSize)

/**
 * Rests a menu at its [owner], inside the room it is given: below it, else above, with its start
 * edge on the owner's, else its end edge. One that lies [over] its whole box grows from the edges
 * that are nearer to those of the room, toward the middle, or a submenu from what it [starts] at.
 * If it [covers] that, it is at least as large. What it keeps to is chosen once and held in [spot],
 * so neither another size nor a page that scrolls makes it jump (P5).
 */
private fun Modifier.at(
    spot: Ref<Spot>,
    over: Boolean,
    covers: Boolean,
    starts: (Float) -> Edge?,
    owner: () -> Rect?,
) = layout { measurable, constraints ->
    val box = owner() ?: Rect.Zero
    val free = constraints.copy(minWidth = 0, minHeight = 0)
    val least =
        spot.value?.least ?: if (covers) free.constrain(box.roundToIntRect().size) else IntSize.Zero
    val menu = measurable.measure(free.copy(minWidth = least.width, minHeight = least.height))
    val (wide, tall) = constraints.run { maxWidth to maxHeight }
    fun choose(room: LayoutCoordinates): Spot {
        val from = room.positionInWindow()
        val by = box.translate(-from)
        val sides = listOf(Edge(by.left, false), Edge(by.right, true))
        val (below, above) = if (over) by.top to by.bottom else by.bottom to by.top
        val ends = listOf(Edge(below, false), Edge(above, true))
        val right = if (over) by.center.x > wide / 2f else layoutDirection == LayoutDirection.Rtl
        val across = if (right) sides.reversed() else sides
        val tops = if (over && by.center.y > tall / 2f) ends.reversed() else ends
        val end = starts(from.y) ?: tops.fit(menu.height, tall)
        return Spot(across.fit(menu.width, wide), end.start(menu.height, tall), least)
    }
    layout(wide, tall) {
        val at = spot.value ?: coordinates?.let(::choose) ?: return@layout
        spot.value = at
        val left = at.x.start(menu.width, wide)
        val top = Edge(at.top, false).start(menu.height, tall)
        menu.place(left.roundToInt(), top.roundToInt())
    }
}

/**
 * Takes every touch inside a thing, and lets none do anything while it is [deaf] (P6.3, P6.8). One
 * that begins where something else is [below] does what that says, if it ends inside too.
 */
@Composable
internal fun Modifier.dead(
    deaf: Boolean,
    below: (Offset) -> (() -> Unit)? = { null },
): Modifier {
    val taps by rememberUpdatedState(below)
    return pointerInput(deaf) {
        awaitPointerEventScope {
            var tap: (() -> Unit)? = null
            while (true) {
                for (change in awaitPointerEvent(PointerEventPass.Initial).changes) {
                    if (change.changedToDown()) tap = taps(change.position)
                    if (change.isOutOfBounds(size, Size.Zero)) tap = null
                    if (change.changedToUp()) tap?.invoke()
                    if (deaf || tap != null) change.consume()
                }
            }
        }
    }
}

/**
 * What a screen reader is told of [opened]: a pane, or words that it says by itself. It can
 * [dismiss] either alone. Without that it is told nothing.
 */
private fun Modifier.read(opened: Opened, dismiss: ((Offset?) -> Unit)?): Modifier =
    if (dismiss == null) clearAndSetSemantics {}
    else
        semantics {
            if (opened.manner.blocks) paneTitle = opened.shows.title
            else liveRegion = LiveRegionMode.Polite
            dismiss {
                dismiss(null)
                true
            }
        }

/**
 * Lays [opened] where it rests, above the [floor]. It keeps away from the edges of the safe area,
 * but not from its source when it lies over that. A [low] sheet goes on below that area.
 */
@Composable
private fun Modifier.rests(
    opened: Opened,
    low: Low?,
    floor: PaddingValues,
    spot: Ref<Spot>,
    stage: Stage,
): Modifier {
    val spacing = opened.skin.spacing
    val density = LocalDensity.current
    val owner = { stage.seen(opened.source) }
    val starts = { from: Float -> opened.start(stage, density, from) }
    val above = fillMaxSize().padding(floor).consumeWindowInsets(floor)
    val safe = above.safeDrawingPadding()
    val rests =
        when (val place = opened.manner.place) {
            Place.Beside -> {
                val over = opened.over != null
                safe.padding(spacing.edge).at(spot, over, covers = over, starts, owner)
            }
            Place.Over -> safe.at(spot, over = true, covers = !opened.flies, starts, owner)
            is Place.Fixed -> {
                val sides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                val edge = above.windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
                if (low == null)
                    safe.padding(opened.sides, spacing.edge).wrapContentSize(place.spot)
                else edge.wrapContentSize(place.spot).padding(low.gap).heightIn(max = low.most)
            }
        }
    return rests.widthIn(max = opened.manner.width)
}

/**
 * The one way anything opens and closes (P7.1). It shows the screen that is [wanted], coming from
 * its source or, without one, from the edge it rests near, and keeps showing it while it closes,
 * until [onClosed]. It looks and rests as the skin says for its kind. It lies above the [floor].
 * What is [covered] is not read. A tap on its button while it closes is told to [onAgain].
 * [modifier] is laid inside its box, which a finger may [pull] from its place, and [inside] lays
 * out what lies in it. See docs/opening.md.
 */
@Composable
internal fun Opening(
    wanted: Opened?,
    stage: Stage,
    covered: Boolean,
    modifier: Modifier = Modifier,
    floor: PaddingValues = PaddingValues(),
    pull: () -> Offset = { Offset.Zero },
    onAgain: () -> Unit = {},
    onClosed: () -> Unit = {},
    inside: @Composable (Opened, Stage, Modifier) -> Unit,
) {
    var kept by remember { mutableStateOf(wanted) }
    // What is described from the start is shown at rest. What has a source never is.
    var open by remember { mutableStateOf(wanted != null && wanted.source == null) }
    var stands by remember { mutableStateOf(open) }
    // After the frame that first shows it, so a new thing is first shown closed and then travels.
    SideEffect {
        if (wanted != null) kept = wanted
        open = wanted != null
    }
    val opened = wanted ?: kept ?: return
    val dismiss = wanted?.let { { at: Offset? -> stage.dismiss(it, at) } }
    val skin = stage.skin
    val gone = {
        kept = null
        onClosed()
    }
    stage.Fades(opened.source.takeIf { opened.surface.hidesSource }, open)
    val source = stage.source(opened.source.takeIf { opened.flies })
    val closed = remember { Ref<Origin>() }
    val spot = remember(skin.menu) { Ref<Spot>() }
    val density = LocalDensity.current
    val behind = animateFloatAsState(if (covered) 1f else 0f, skin.motion.stack(covered))
    val others = Lies(opened.recipe.shape, { if (open) 1f else 0f }, pull, modifier)
    val lies = opened.lies(others, rests = open, dismiss, gone)
    val way =
        Way(
            other = { opened.end(stage, closed, density) },
            goal = lies.goal,
            edge = opened.edge(),
            pull = lies.pull,
            covered = { behind.value },
            onRest = {
                closed.value = null
                stands = it == 1f
                if (it == 0f && wanted == null) gone()
            },
            source = source,
        )
    val over = stage.over()
    Veil(opened.title != null, stage, over, lies, dismiss.takeIf { opened.manner.blocks })
    val box =
        with(opened.surface) {
            Modifier.rests(opened, lies.low, floor, spot, stage)
                .appear(lies.shape, over.appearance, skin.motion, way)
        }
    inside(
        opened,
        stage.copy(
            on = opened.kind,
            surface = opened.surface,
            room = opened.room(lies.shape),
            texts = opened.texts,
        ),
        with(stage) { box.then(lies.box).placed(opened.box) }
            .dead(wanted == null || opened.manner.waits && !stands) {
                opened.below(stage, source, onAgain, dismiss, at = it)
            }
            .read(opened, dismiss.takeUnless { covered }),
    )
}

/**
 * Takes the touches beside a thing: [onTap], or none without that. It [dims] what lies behind, as
 * the thing [lies], and records the two for what lies [over] them.
 */
@Composable
private fun Veil(
    dims: Boolean,
    stage: Stage,
    over: Stage,
    lies: Lies,
    onTap: ((Offset) -> Unit)?,
) {
    val tap by rememberUpdatedState(onTap)
    val way = Way({ null }, lies.goal)
    val clear =
        Modifier.fillMaxSize().drawWithContent {
            over.appearance.behind.record {
                drawLayer(stage.appearance.behind)
                this@drawWithContent.drawContent()
            }
            drawContent()
        }
    val dim =
        if (!dims) clear
        else
            with(stage.skin.materials.veil) {
                clear
                    .then(lies.dims)
                    .appear(RectangleShape, stage.appearance, stage.skin.motion, way)
            }
    // One box for both, so that the veil turns round where it is.
    Box(
        if (onTap == null) dim
        else
            dim.pointerInput(Unit) { detectTapGestures { tap?.invoke(it) } }
                // Takes a drag, which would count as a tap where it ends: RendererTest.
                .pointerInput(Unit) { detectDragGestures { _, _ -> } }
    )
}
