package io.github.anastaci1a.localica.catalogue

import android.app.ActivityManager
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import io.github.anastaci1a.localica.ui.renderer.Pictures
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The items take so many files in turn. */
internal const val FILES = 300

private const val SIDE = 1000

/** What a slow picture takes at least, in milliseconds. */
private const val QUICKEST = 500L

// STANDARD_MEMORY_MULTIPLIER in Coil 3: the share of an app's memory that its pictures get.
private const val SHARE = 0.2

private const val MEGABYTE = 1024 * 1024

// BitmapFactoryDecoder.DEFAULT_MAX_PARALLELISM in Coil 3.
private const val DECODERS = 4

private val decoders = Dispatchers.IO.limitedParallelism(DECODERS)

/** Holds the pictures, so that an activity that is made anew finds them. */
class CatalogueApplication : Application() {
    /** Whether each picture takes its time, half of the files longer than the plain skin waits. */
    var slow = false

    val pictures by lazy {
        val memory = getSystemService(ActivityManager::class.java).memoryClass
        Pictures((memory * SHARE * MEGABYTE).toInt()) { picture, edge ->
            val number = picture.name.toInt() % FILES
            if (slow) delay(QUICKEST + 2 * number)
            load(number, edge)
        }
    }

    private suspend fun load(number: Int, edge: Int): ImageBitmap? =
        withContext(decoders) {
            val file = File(cacheDir, "mosaic$number.jpg")
            if (!file.exists()) make(number, file)
            val options = BitmapFactory.Options()
            // The decoder halves. This is the smallest picture that still has the edge.
            options.inSampleSize = Integer.highestOneBit(SIDE / edge)
            BitmapFactory.decodeFile(file.path, options)?.run {
                // On the GPU before a frame wants it.
                prepareToDraw()
                asImageBitmap()
            }
        }
}

private const val CELL = 125

private const val CIRCLE = 360f

/** Far around the circle, and [FILES] steps end where they began. */
private const val STEP = 138

/** The color that the cells of a picture vary around. */
internal fun mainColor(number: Int) =
    Color.hsv(number * STEP % CIRCLE, saturation = 0.6f, value = 0.7f).toArgb()

/** Fits around each channel of a main color, so that none runs over into the next. */
private const val SPREAD = 0x3F3F3F

private const val MIDDLE = 0x202020

private const val GRAIN = 0x0F0F0F

private const val QUALITY = 90

/** A mosaic with grain in every pixel, so it is as hard to decode as a cover. */
private fun make(number: Int, file: File) {
    val random = Random(number)
    val row = SIDE / CELL
    val cells = IntArray(row * row) { mainColor(number) + (random.nextInt() and SPREAD) - MIDDLE }
    val pixels =
        IntArray(SIDE * SIDE) {
            cells[it / SIDE / CELL * row + it % SIDE / CELL] xor (random.nextInt() and GRAIN)
        }
    // Named last, so nobody reads a file that is half written.
    val part = File.createTempFile("picture", null, file.parentFile)
    part.outputStream().use {
        Bitmap.createBitmap(pixels, SIDE, SIDE, Bitmap.Config.ARGB_8888)
            .compress(Bitmap.CompressFormat.JPEG, QUALITY, it)
    }
    part.renameTo(file)
}
