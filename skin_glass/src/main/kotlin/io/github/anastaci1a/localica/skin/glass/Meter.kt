package io.github.anastaci1a.localica.skin.glass

import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// The time from one measure to the next while the window draws, and until it rests, in ms.
private const val OFTEN = 100L
private const val RESTS = 350L

// How long a picture may take, in ms.
private const val LATE = 1000L

// The pixels for one strip.
private const val WIDE = 64
private const val HIGH = 16

private const val RED = 0.2126f
private const val GREEN = 0.7152f
private const val BLUE = 0.0722f

/** The brightness of a color as it is encoded. */
internal fun luma(red: Float, green: Float, blue: Float) = RED * red + GREEN * green + BLUE * blue

/**
 * Has the page of [view] [measured] now and then while the window draws, and once it rests. A
 * measure waits for Android's drawing thread, so while there are frames it comes as one begins,
 * which would wait for that thread too.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class Frames(private val view: View, private val measured: (rests: Boolean) -> Unit) :
    ViewTreeObserver.OnPreDrawListener {
    private val rests = Runnable { measured(true) }
    private var last = 0L
    private val moves = Runnable {
        // What a touch has changed by now would be missing in the frame of the window.
        if (view.rootView.isDirty) last = 0L else measured(false)
    }

    override fun onPreDraw(): Boolean {
        view.removeCallbacks(rests)
        view.postDelayed(rests, RESTS)
        val now = SystemClock.uptimeMillis()
        if (now - last >= OFTEN) {
            last = now
            // A time that is over puts it before what Compose does in that frame.
            view.postOnAnimationDelayed(moves, -OFTEN)
        }
        return true
    }
}

/** Finds how bright strips of a page are, from a tiny picture of them. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object Meter {
    private val pictures =
        ImageReader.newInstance(
            WIDE,
            2 * HIGH,
            PixelFormat.RGBA_8888,
            2,
            HardwareBuffer.USAGE_CPU_READ_OFTEN or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT,
        )
    private val root = RenderNode("strips").apply { setPosition(0, 0, WIDE, 2 * HIGH) }
    private val renderer = HardwareRenderer().apply { setContentRoot(root) }

    // One page may ask while another is still measured.
    private val busy = Mutex()

    /** The mean of each of the [strips] of [page] that is there, or null without a picture. */
    suspend fun brightness(page: GraphicsLayer, vararg strips: Rect?): List<Float?> {
        if (strips.all { it == null }) return strips.map { null }
        // The page is recorded and drawn there, and the listener needs a looper.
        return withContext(Dispatchers.Main.immediate) {
            busy.withLock {
                val canvas = Canvas(root.beginRecording())
                CanvasDrawScope().draw(
                    Density(1f),
                    LayoutDirection.Ltr,
                    canvas,
                    page.size.toSize(),
                ) {
                    strips.forEachIndexed { at, strip ->
                        if (strip != null)
                            withTransform({
                                translate(top = at * HIGH.toFloat())
                                clipRect(right = WIDE.toFloat(), bottom = HIGH.toFloat())
                                scale(WIDE / strip.width, HIGH / strip.height, Offset.Zero)
                                translate(top = -strip.top)
                            }) {
                                drawLayer(page)
                            }
                    }
                }
                root.endRecording()
                // Android takes the surface away with its memory in the background, and then
                // drawing ends the app. A surface that is new is also always drawn to.
                renderer.setSurface(pictures.surface)
                // Android may drop a picture, and then none after it would be asked for.
                withContext(NonCancellable) {
                    withTimeoutOrNull(LATE) {
                        suspendCancellableCoroutine<Unit> { drawn ->
                            pictures.setOnImageAvailableListener(
                                {
                                    it.setOnImageAvailableListener(null, null)
                                    drawn.resume(Unit)
                                },
                                null,
                            )
                            renderer.createRenderRequest().syncAndDraw()
                        }
                    }
                }
                withContext(Dispatchers.Default) {
                    pictures.acquireLatestImage()?.use { picture ->
                        val (pixels) = picture.planes
                        strips.mapIndexed { at, strip -> strip?.let { mean(pixels, at * HIGH) } }
                    } ?: strips.map { null }
                }
            }
        }
    }

    /** The mean of one strip, which begins in the row [first] of the [pixels]. */
    private fun mean(pixels: Image.Plane, first: Int): Float {
        fun channel(at: Int) = pixels.buffer[at].toUByte().toFloat()
        var sum = 0f
        for (y in first until first + HIGH) for (x in 0 until WIDE) {
            val at = y * pixels.rowStride + x * pixels.pixelStride
            sum += luma(channel(at), channel(at + 1), channel(at + 2))
        }
        return sum / (WIDE * HIGH) / UByte.MAX_VALUE.toFloat()
    }
}
