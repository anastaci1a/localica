package io.github.anastaci1a.localica.ui.renderer

import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.toSize
import io.github.anastaci1a.localica.ui.spec.Picture

/**
 * The pictures of an app: how it reads one, and those kept in memory, up to [bytes]. The app holds
 * one of these for as long as it runs. [load] is called on the main thread, works on another and
 * does not throw. It gives a picture with at least as many pixels each way as its edge says, if the
 * file has them, or null if there is none. See docs/loading.md.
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

    internal fun kept(picture: Picture): ImageBitmap? = kept[picture]

    internal suspend fun loaded(picture: Picture, edge: Int): ImageBitmap? =
        load(picture, edge)?.also { kept.put(picture, it) }
}

/**
 * The square place of [picture] in [shape], and in it the middle of the picture. The cover over
 * [cover], in [fill] or the color of the preview, goes when the picture is let in, unless it was
 * kept. A larger place shows the picture it has until the larger one is there.
 */
@Composable
internal fun PictureView(
    picture: Picture,
    cover: Cover,
    pictures: Pictures,
    fill: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    var edge by remember { mutableIntStateOf(0) }
    // A place that leaves takes its question with it.
    LaunchedEffect(cover) {
        snapshotFlow { if (cover.arrival.passes()) 0 else edge }
            .collect {
                if (it > (cover.image?.run { minOf(width, height) } ?: 0)) {
                    val image = pictures.loaded(picture, it)
                    if (image == null) cover.arrival.covers -= cover
                    else {
                        cover.image = image
                        cover.arrives()
                    }
                }
            }
    }
    val density = LocalDensity.current
    Spacer(
        modifier
            .onSizeChanged {
                edge = it.width
                val outline = shape.createOutline(it.toSize(), LayoutDirection.Ltr, density)
                cover.shapes =
                    listOf((outline as? Outline.Rounded)?.roundRect ?: RoundRect(outline.bounds))
            }
            .clip(shape)
            .covered(cover, picture.preview?.let(::Color) ?: fill)
            .drawBehind {
                cover.image?.let {
                    val side = minOf(it.width, it.height)
                    drawImage(
                        it,
                        IntOffset((it.width - side) / 2, (it.height - side) / 2),
                        IntSize(side, side),
                        dstSize = size.toIntSize(),
                    )
                }
            }
    )
}
