package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.PageGroup
import kotlin.time.Duration
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What two bars leave free of a line, which is half of a bar. */
private const val GAP = 1 / 3f

/**
 * When a page lets in what belongs on it. While it [waits] it holds back what is there, and then
 * lets it in place by place. It [opens] its groups that were not [shown]. See docs/loading.md.
 */
internal class Arrival(
    private val list: LazyGridState,
    private val look: () -> Skin,
    val passes: () -> Boolean,
    private val shown: MutableSet<String> = mutableSetOf(),
) {
    val skin
        get() = look()

    /** The groups whose words wait too. No state, or its end would compose every element anew. */
    var opens = emptySet<String>()
        private set

    private var lists = emptyList<Id>()
    private var waits by mutableStateOf(false)

    /** What still has a cover, unless its picture is missing. */
    val covers = mutableStateListOf<Cover>()

    lateinit var page: LayoutCoordinates

    /** The skin's light, and how much of a wave it has gone in this frame. */
    var light by mutableStateOf<Pair<Brush, Float>?>(null)
        private set

    /** Where the page was when it began to wait. */
    private lateinit var from: Pair<Int, Int>

    private val at
        get() = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset

    /** The groups of [content] that open now. If no list stays, it is another view, at its top. */
    fun show(content: List<PageGroup>): Set<String> {
        val now = content.filterIsInstance<ElementList>().map { it.id }
        if (lists.isNotEmpty() && lists.none { it in now }) list.requestScrollToItem(0)
        lists = now
        opens = content.map { it.id.value }.toSet() - shown
        if (opens.isNotEmpty()) waits = true
        return opens
    }

    /** Waits whenever the page opens or lands, until all in view is there or the page moves. */
    suspend fun follow() =
        snapshotFlow(passes).collectLatest {
            if (it) waits = true
            else if (waits) {
                // Until then the list still tells what the last view had in it.
                withFrameNanos {}
                from = at
                withTimeoutOrNull(skin.motion.wait) {
                    snapshotFlow {
                        val seen = list.layoutInfo.visibleItemsInfo.map { it.key }
                        at != from ||
                            seen.isNotEmpty() && covers.all { it.ready || it.key !in seen }
                    }
                        .first { it }
                }
                waits = false
            }
            shown += opens
            opens = emptySet()
        }

    /** Waits for the turn of the element [key]. False if the page has moved. */
    suspend fun turn(key: Any): Boolean {
        if (!waits) return true
        snapshotFlow { waits }.first { !it }
        val seen = list.layoutInfo.visibleItemsInfo
        val first = seen.first().row
        val lines = seen.last().row - first + 1
        val columns = seen.maxOf { it.column } + 1
        val turn =
            seen
                .find { it.key == key }
                ?.run { skin.motion.turn(row - first, column, lines, columns) } ?: Duration.ZERO
        withTimeoutOrNull(turn * scale().toDouble()) { snapshotFlow { at }.first { it != from } }
        return at == from
    }

    /** Runs the one clock of the light, while something waits and the page rests. */
    suspend fun shine(appearance: Appearance) = snapshotFlow {
        // With the place, or a page that comes after its thumb would not count as moving.
        at.takeIf { covers.isNotEmpty() && !passes() && !list.isScrollInProgress }
    }
        .collectLatest {
            light = null
            if (it == null || scale() == 0f) return@collectLatest
            val (text, fill) = skin.colors.run { text to fill.at(appearance.tone) }
            // The page that shows through a fill has the text's color of the other tone.
            val page = Shade(text.dark, text.light).at(appearance.tone)
            val brush = skin.light(text.at(appearance.tone), fill.compositeOver(page))
            val time = skin.motion.light.inWholeNanoseconds
            while (true) {
                withInfiniteAnimationFrameNanos { now ->
                    light = brush to (now % time).toFloat() / time
                }
            }
        }

    /** The phone's setting for how fast things move, which is 0 with reduced motion. */
    private suspend fun scale() = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
}

/**
 * The place in the element [key] of a picture, or of words beside one. Until it is [seen], a cover
 * lies over it. Only the drawing reads that, so it costs no composition.
 */
internal class Cover(val arrival: Arrival, val key: Any, kept: ImageBitmap?) {
    var image by mutableStateOf(kept)
    val seen = Animatable(if (kept == null) 0f else 1f)

    var ready by mutableStateOf(false)
        private set

    /** Null while it is only built ahead. */
    var place: LayoutCoordinates? = null

    /** What it covers in its place. */
    var shapes = emptyList<RoundRect>()

    /** The skin's movement may pass its goal. */
    val left
        get() = 1 - seen.value.coerceAtMost(1f)

    /**
     * What belongs here is there. It fades in at its turn, or is shown at once on a moving page.
     */
    suspend fun arrives() {
        ready = true
        if (arrival.turn(key)) seen.animateTo(1f, arrival.skin.motion.move()) else seen.snapTo(1f)
        arrival.covers -= this
    }
}

/** What the page of [list] holds while it is shown. A group that you come back to has opened. */
@Composable
internal fun arrival(
    list: LazyGridState,
    skin: Skin,
    appearance: Appearance,
    passes: () -> Boolean,
    content: List<PageGroup>,
): Arrival {
    val now by rememberUpdatedState(skin)
    val shown = rememberSaveable(list) { mutableSetOf<String>() }
    val arrival = remember(list) { Arrival(list, { now }, passes, shown) }
    val opens = remember(arrival, content.map { it.id }) { arrival.show(content) }
    LaunchedEffect(arrival, opens) { arrival.follow() }
    LaunchedEffect(arrival, skin, appearance) { arrival.shine(appearance) }
    return arrival
}

/** A bar with round ends for each line of words. */
internal fun TextLayoutResult.bars() =
    List(lineCount) {
        val gap = (getLineBottom(it) - getLineTop(it)) * GAP
        RoundRect(
            getLineLeft(it),
            getLineTop(it) + gap / 2,
            getLineRight(it),
            getLineBottom(it) - gap / 2,
            CornerRadius(gap),
        )
    }

/** Lies over [cover] in [color], and goes as what is below it is let in. */
@Composable
internal fun Modifier.covered(cover: Cover, color: Color): Modifier {
    DisposableEffect(cover) {
        if (cover.seen.value < 1f) cover.arrival.covers += cover
        onDispose { cover.arrival.covers -= cover }
    }
    return onPlaced { cover.place = it }
        .drawWithContent {
            if (cover.seen.value > 0f) drawContent()
            if (cover.left > 0f) draw(cover, SolidColor(color))
        }
}

private fun DrawScope.draw(cover: Cover, brush: Brush, at: Offset = Offset.Zero) {
    for (shape in cover.shapes) shape.run {
        val size = Size(width, height)
        drawRoundRect(brush, at + Offset(left, top), size, topLeftCornerRadius, cover.left)
    }
}

/** Draws the light over every cover in a layer of its own, so no element is drawn again for it. */
internal fun Modifier.lit(arrival: Arrival): Modifier =
    graphicsLayer(clip = true)
        .onPlaced { arrival.page = it }
        .drawWithContent {
            drawContent()
            val (brush, at) = arrival.light ?: return@drawWithContent
            val wave = arrival.skin.motion.wave * size.width
            val way = wave * if (layoutDirection == LayoutDirection.Ltr) at else -at
            // The canvas moves and not the brush, whose shader would be made anew.
            inset(0f, 0f, size.width - wave, 0f) {
                translate(way) {
                    for (cover in arrival.covers) {
                        val place = cover.place ?: continue
                        draw(cover, brush, arrival.page.localPositionOf(place, Offset(-way, 0f)))
                    }
                }
            }
        }
