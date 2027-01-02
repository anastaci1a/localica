package io.github.anastaci1a.localica.ui.renderer

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as Composes
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat.SEGMENT_FREQUENT_TICK
import androidx.core.view.ViewCompat
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Stacked
import io.github.anastaci1a.localica.ui.skin.Way
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlin.math.sqrt

/**
 * What sets one kind that opens apart. The part that opens it makes it. If [titled], it shows its
 * title and dims what lies behind. If it [blocks], a tap beside it dismisses it, and it is read as
 * a pane. One that [waits] answers only once it stands. What scrolls in one that [cuts] ends at its
 * title and its final actions, and else goes on below them. A tap beside it, at a place, or Back
 * dismisses it alone, or what it [leaves] with.
 */
internal class Manner(
    val titled: Boolean = false,
    val blocks: Boolean = true,
    val waits: Boolean = false,
    val cuts: Boolean = false,
    val leaves: Stage.(Offset?) -> Opened? = { null },
    val lies: @Composable Stage.(Opened, Held) -> Lies,
)

/**
 * What a thing is told of its [Opening]: its [goal], 1 while it is open, which a travel reads
 * without another composition, what [dismiss]es it while it is wanted, and whom one that moves
 * itself tells that it is [gone]. A finger can keep [dismiss], for that does what is newest.
 */
internal class Held(
    val goal: () -> Float,
    val dismiss: ((Offset?) -> Unit)?,
    val gone: () -> Unit,
)

/**
 * How a thing lies in its window: in this [shape], where it [rests], and as far on its way as
 * [goal] says, from the box at its [end] or, without one, from the edge near its [place]. It is
 * [pull]ed from its place, and [box] is laid inside its own. The layer of what dims the page is as
 * strong as [dims] says. The skin is told of its [source], and [onRest] hears that a travel is
 * over. A touch that begins where something else is [below] does what that says. A finger leads one
 * that is [sliding]. The first row of one that is [stacked] stands for its source, and is as high
 * as its [title] says.
 */
internal class Lies(
    val shape: Shape,
    val rests: Modifier,
    val goal: () -> Float,
    val pull: () -> Offset = { Offset.Zero },
    val place: Place = Place.Beside,
    val box: Modifier = Modifier,
    val dims: (() -> Float)? = null,
    val end: () -> Rect? = { null },
    val source: Source? = null,
    val below: (Offset) -> (() -> Unit)? = { null },
    val onRest: () -> Unit = {},
    val sliding: Sliding? = null,
    val stacked: Stacked? = null,
    val title: Ref<Int>? = null,
) {
    fun grown() = sliding?.grown ?: 0f

    /** Whether its source is gone, while it is [open] or still closes. */
    fun hides(open: Boolean) = open || stacked != null
}

/**
 * A screen that is open [on] a thing of that kind, with its look in [skin] and its [manner]. It
 * keeps them while it closes, when what it lay on may be gone. It is answered by what is called
 * [cancel] and by what [confirm]s it, if any. Its surface tells which element is its [source], if
 * any.
 */
internal class Opened(
    val kind: Kind,
    val shows: Screen,
    val skin: Skin,
    val manner: Manner,
    on: Kind = Kind.Page,
    val cancel: String? = null,
    val confirm: Action? = null,
    source: (Material) -> Id? = { null },
) {
    val recipe = skin.recipe(kind, Context(shows.ground, on))

    /** Where it lies is kept under this id, for that of its screen may be that of its source. */
    val box = Id("${shows.id.value}.box")

    /**
     * Its final actions. What cancels it has the id of its screen, and is the main one if it stands
     * alone (P2.11).
     */
    val answers =
        listOfNotNull(
            cancel?.let {
                val role = if (confirm == null) Role.Primary else Role.Normal
                Action(shows.id, it, role = role)
            },
            confirm,
        )

    /** What lies on it lies on this. */
    val surface = recipe.material ?: skin.materials.content

    val source = source(surface)

    /** How its title looks, or null for one that shows none. */
    val title = recipe.parts?.title.takeIf { manner.titled }

    /** How a text in it looks, or null for one that has none. */
    val texts = recipe.parts?.run { copy(title = quiet) }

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
     * The way to the edge near the [place] where it rests, which in the middle is the one below. It
     * is as long as the room it keeps to an edge.
     */
    @Composable
    fun edge(place: Place): Offset {
        val (x, y) = (place as? Place.Fixed)?.spot ?: return Offset.Zero
        val down = if (x == 0f && y == 0f) 1f else y
        val across = if (LocalLayoutDirection.current == LayoutDirection.Ltr) x else -x
        return Offset(across, down) * with(LocalDensity.current) { skin.spacing.edge.toPx() }
    }
}

/**
 * The room around what scrolls: that of [sides], with a [top] and a [bottom] that are read while it
 * is laid out.
 */
internal class Room(
    sides: PaddingValues = PaddingValues(),
    private val top: () -> Dp = sides::calculateTopPadding,
    private val bottom: () -> Dp = sides::calculateBottomPadding,
) : PaddingValues by sides {
    override fun calculateTopPadding() = top()

    override fun calculateBottomPadding() = bottom()
}

/**
 * A page and what rests at its lower edge, both by [content]. That tells its height to [low] first,
 * for the page reads it while it is measured:
 * aTabKeepsItsPlaceAndEndsAboveWhatFloatsOnEachAsWideAsTheBar.
 */
@Composable
internal fun Resting(
    low: MutableState<Dp>,
    modifier: Modifier,
    content: @Composable () -> Unit,
) =
    Layout(content, modifier) { (page, rests), constraints ->
        val below = rests.measure(constraints.copy(minHeight = 0))
        low.value = below.height.toDp()
        val whole = page.measure(constraints)
        layout(whole.width, whole.height) {
            whole.place(0, 0)
            below.place(0, whole.height - below.height)
        }
    }

/** The radius of the corners of the screen, which are alike. */
internal val corner: Dp
    @Composable
    get() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0.dp
        val radius =
            LocalView.current.rootWindowInsets
                ?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
                ?.radius
        return with(LocalDensity.current) { (radius ?: 0).toDp() }
    }

/**
 * Takes every touch inside a thing, and lets none do anything while it is [deaf] (P6.3, P6.8), or
 * takes none if it [yields]. One that begins where something else is [below] does what that says,
 * if it ends inside too.
 */
@Composable
internal fun Modifier.dead(
    deaf: Boolean,
    yields: Boolean = false,
    below: (Offset) -> (() -> Unit)? = { null },
): Modifier {
    if (yields) return this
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

/** The whole box in the window of what lies there, also of the part that is cut off. */
internal fun LayoutCoordinates?.whole(): Rect? =
    this?.takeIf { it.isAttached }?.boundsInWindow(clipBounds = false)

/**
 * The one way anything opens and closes (P7.1). It shows the screen that is [wanted], coming from
 * its source or, without one, from the edge it rests near, and keeps showing it while it closes,
 * until [onClosed]. It looks as the skin says for its kind, and lies as its manner does. What is
 * [covered] is not read, and [inside] lays out what lies in it. See docs/opening.md.
 */
@Composable
internal fun Opening(
    wanted: Opened?,
    stage: Stage,
    covered: Boolean,
    onClosed: () -> Unit = {},
    inside: @Composable (Opened, Stage, Modifier) -> Unit,
) {
    var kept by remember { mutableStateOf(wanted) }
    // What is described from the start is shown at rest. What has a source never is.
    var open by remember { mutableStateOf(wanted != null && wanted.source == null) }
    var stands by remember { mutableStateOf(open) }
    val opened = wanted ?: kept ?: return
    // After the frame that first shows it, so a new thing is first shown closed and then travels.
    SideEffect {
        kept = opened
        open = wanted != null
    }
    val manner = opened.manner
    val dismiss by rememberUpdatedState { at: Offset? ->
        if (wanted != null) stage.onEvent(Dismissed((manner.leaves(stage, at) ?: wanted).shows.id))
    }
    val dismisses = { at: Offset? -> dismiss(at) }.takeIf { wanted != null }
    val gone = {
        kept = null
        onClosed()
    }
    val behind = animateFloatAsState(if (covered) 1f else 0f, stage.skin.motion.stack(covered))
    val lies = manner.lies(stage, opened, Held({ if (open) 1f else 0f }, dismisses, gone))
    stage.Fades(opened.source.takeIf { opened.surface.hidesSource }, lies.hides(open))
    val floor = rememberGraphicsLayer()
    val way =
        Way(
            other = lies.end,
            goal = lies.goal,
            edge = opened.edge(lies.place),
            pull = lies.pull,
            covered = { behind.value },
            onRest = {
                lies.onRest()
                stands = it == 1f
                if (it == 0f && wanted == null) gone()
            },
            source = lies.source,
            grown = lies::grown,
            stacked = lies.stacked,
            home = Modifier.holds(floor, stage),
        )
    val over = stage.over()
    Veil(stage.skin.dims(opened, lies), stage, over, lies, dismisses.takeIf { manner.blocks })
    val deaf = wanted == null || manner.waits && !stands
    val looks =
        with(opened.surface) {
            lies.rests.appear(lies.shape, fill = null, over.appearance, stage.skin.motion, way)
        }
    val own = opened.stage(lies, stage, listOf(over.appearance.behind, floor), wanted == null)
    val box =
        with(stage) { looks.then(lies.box).placed(opened.box) }
            .dead(deaf, own.yields, lies.below)
            .roams(own.goals.takeUnless { deaf }, opened.box)
            .read(opened, dismisses.takeUnless { covered })
    inside(opened, own, box)
}

/** This [stage] for what is in this, which [lies] so on [floors] and may be one that [closes]. */
@Composable
private fun Opened.stage(lies: Lies, stage: Stage, floors: List<GraphicsLayer>, closes: Boolean) =
    stage.copy(
        floors = floors,
        on = kind,
        surface = surface,
        shape = lies.shape,
        room = room(lies.shape),
        texts = texts,
        goals = goals(),
        closes = closes,
        sliding = lies.sliding,
        stacked = lies.stacked,
        title = lies.title,
    )

/** What dims the page behind this [opened], which [lies] so. */
private fun Skin.dims(opened: Opened, lies: Lies) =
    if (opened.title != null) materials.veil
    else materials.held.takeIf { lies.source?.stays == true }

/** What a finger can slide among in this, where the skin lets it. */
@Composable
private fun Opened.goals(): Goals? {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val slides = skin.roams(kind) ?: return null
    val goals = remember {
        Goals(slides, scope) { ViewCompat.performHapticFeedback(view, SEGMENT_FREQUENT_TICK) }
    }
    goals.slides = slides
    return goals
}

/**
 * Takes the touches beside a thing: [onTap], or none without that. It draws what [dims] all behind,
 * as the thing [lies], and records the two for what lies [over] them. That of a flight shows its
 * floors instead, or it would show itself, and the dark as strong as its picture on top of them.
 */
@Composable
private fun Veil(
    dims: Material?,
    stage: Stage,
    over: Stage,
    lies: Lies,
    onTap: ((Offset) -> Unit)?,
) {
    val dark = rememberGraphicsLayer()
    dark.compositingStrategy = Composes.ModulateAlpha
    val clear =
        Modifier.fillMaxSize().drawWithContent {
            val flies = lies.source?.takeIf { it.flight != null }
            dark.alpha = flies?.above ?: 1f
            dark.record { this@drawWithContent.drawContent() }
            over.appearance.behind.record {
                for (floor in flies?.floors ?: listOf(stage.appearance.behind)) drawLayer(floor)
                drawLayer(dark)
            }
            drawContent()
        }
    val dim =
        if (dims == null) clear
        else
            with(dims) {
                val strong =
                    lies.dims?.let {
                        clear.graphicsLayer {
                            alpha = it()
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                    }
                val way = Way({ null }, lies.goal)
                (strong ?: clear).appear(
                    RectangleShape,
                    fill = null,
                    stage.appearance,
                    stage.skin.motion,
                    way,
                )
            }
    // One box for both, so that the veil turns round where it is.
    Box(
        if (onTap == null) dim
        else
            dim.pointerInput(Unit) { detectTapGestures(onTap = onTap) }
                // Takes a drag, which would count as a tap where it ends:
                // whatLiesBehindTakesNoTouchAndAClosingThingPassesNoneOn.
                .pointerInput(Unit) { detectDragGestures { _, _ -> } }
    )
}
