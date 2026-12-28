package io.github.anastaci1a.localica.ui.renderer

import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.spec.Picture

/**
 * The pictures of an app: how it reads one, and those kept in memory, up to [bytes]. The app holds
 * one of these for as long as it runs. [load] is called on the main thread, works on another and
 * does not throw. It gives a picture with at least as many pixels each way as its edge says, if the
 * file has them, or null if there is none. See docs/ui_renderer.md.
 */
class Pictures(
    bytes: Int,
    private val load: suspend (picture: Picture, edge: Int) -> ImageBitmap?,
) {
    private val kept =
        object : LruCache<Picture, ImageBitmap>(bytes) {
            override fun sizeOf(key: Picture, value: ImageBitmap) =
                value.asAndroidBitmap().allocationByteCount
        }

    /** Whether the page goes on so fast that no line in view stays. No place asks then. */
    internal val passes = mutableStateOf(false)

    internal fun kept(picture: Picture): ImageBitmap? = kept[picture]

    internal suspend fun loaded(picture: Picture, edge: Int): ImageBitmap? =
        load(picture, edge)?.also { kept.put(picture, it) }
}

/** What the place of one picture shows. Only the drawing reads it, so it costs no composition. */
private class Place(kept: ImageBitmap?) {
    var image by mutableStateOf(kept)
    val fade = Animatable(if (kept == null) 0f else 1f)
}

/**
 * The square place of [picture]: [fill], and over it the middle of the picture, which fades in
 * unless it was kept. A larger place shows the picture it has until the larger one is there.
 */
@Composable
internal fun PictureView(
    picture: Picture,
    pictures: Pictures,
    fill: Color,
    motion: Motion,
    modifier: Modifier,
) {
    val place = remember(picture, pictures) { Place(pictures.kept(picture)) }
    var edge by remember { mutableIntStateOf(0) }
    // A place that leaves takes its question with it.
    LaunchedEffect(place) {
        snapshotFlow { if (pictures.passes.value) 0 else edge }
            .collect {
                if (it > (place.image?.run { minOf(width, height) } ?: 0)) {
                    place.image = pictures.loaded(picture, it) ?: return@collect
                    place.fade.animateTo(1f, motion.move())
                }
            }
    }
    Spacer(
        modifier
            .onSizeChanged { edge = it.width }
            .drawBehind {
                // The skin's movement may pass its goal.
                val alpha = place.fade.value.coerceAtMost(1f)
                if (alpha < 1f) drawRect(fill)
                place.image?.let {
                    val side = minOf(it.width, it.height)
                    drawImage(
                        it,
                        IntOffset((it.width - side) / 2, (it.height - side) / 2),
                        IntSize(side, side),
                        dstSize = size.toIntSize(),
                        alpha = alpha,
                    )
                }
            }
    )
}
