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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.toSize
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Skin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * When a page lets in what belongs on it. While it [waits] it holds back what is there, and then
 * lets it in place by place. It [opens] until it has done that once. See docs/loading.md.
 */
internal class Arrival(
    private val list: LazyGridState,
    private val look: () -> Skin,
    val passes: () -> Boolean,
    opens: Boolean,
) {
    val skin
        get() = look()

    /** Whether words wait too. No state, or its end would compose every element anew. */
    var opens = opens
        private set

    private var waits by mutableStateOf(opens)

    /** What still has a cover, unless its picture is missing. */
    val covers = mutableStateListOf<Cover>()

    lateinit var page: LayoutCoordinates

    /** The skin's filter in this frame. */
    var filter by mutableStateOf<((Offset) -> Color)?>(null)
        private set

    /** Where the page was when it began to wait. */
    private lateinit var from: Pair<Int, Int>

    private val at
        get() = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset

    /** Waits whenever the page opens or lands, until all in view is there or the page moves. */
    suspend fun follow() =
        snapshotFlow(passes).collectLatest {
            if (it) waits = true
            else if (waits) {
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
            opens = false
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

    /** Runs the one clock of the filter, while something waits and the page rests. */
    suspend fun shine(appearance: Appearance) = snapshotFlow {
        // With the place, or a page that comes after its thumb would not count as moving.
        at.takeIf { covers.isNotEmpty() && !passes() && !list.isScrollInProgress }
    }
        .collectLatest {
            filter = null
            if (it == null || scale() == 0f) return@collectLatest
            val start = withFrameNanos { now -> now }
            while (true) {
                withInfiniteAnimationFrameNanos { now ->
                    filter = skin.filter(appearance, page.size.toSize(), (now - start).nanoseconds)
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

    lateinit var place: LayoutCoordinates

    /** As it was drawn last, or null before. */
    var outline: Outline? = null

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

/** What the page of [list] holds while it is shown. One that you come back to has opened. */
@Composable
internal fun arrival(
    list: LazyGridState,
    skin: Skin,
    appearance: Appearance,
    passes: () -> Boolean,
): Arrival {
    val now by rememberUpdatedState(skin)
    fun made(opens: Boolean) = Arrival(list, { now }, passes, opens)
    val arrival = rememberSaveable(list, saver = Saver({ it.opens }, ::made)) { made(true) }
    LaunchedEffect(arrival) { arrival.follow() }
    LaunchedEffect(arrival, appearance) { arrival.shine(appearance) }
    return arrival
}

/** Lies over [cover] in [shape] and [color], and goes as what is below it is let in. */
@Composable
internal fun Modifier.covered(cover: Cover, shape: Shape, color: Color): Modifier {
    DisposableEffect(cover) {
        if (cover.seen.value < 1f) cover.arrival.covers += cover
        onDispose { cover.arrival.covers -= cover }
    }
    return onPlaced { cover.place = it }
        .drawWithContent {
            if (cover.seen.value > 0f) drawContent()
            if (cover.left > 0f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                cover.outline = outline
                drawOutline(outline, color, cover.left)
            }
        }
}

/** Draws the filter over every cover in a layer of its own, so no element is drawn again for it. */
internal fun Modifier.filtered(arrival: Arrival): Modifier =
    graphicsLayer(clip = true)
        .onPlaced { arrival.page = it }
        .drawWithContent {
            drawContent()
            val filter = arrival.filter ?: return@drawWithContent
            for (cover in arrival.covers) {
                val outline = cover.outline ?: continue
                val at = arrival.page.localPositionOf(cover.place, Offset.Zero)
                translate(at.x, at.y) {
                    drawOutline(outline, filter(at + outline.bounds.center), cover.left)
                }
            }
        }
