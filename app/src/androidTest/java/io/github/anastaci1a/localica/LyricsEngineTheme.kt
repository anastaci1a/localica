package io.github.anastaci1a.localica

import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.platform.app.InstrumentationRegistry
import io.github.anastaci1a.localica.library.ArtworkCache
import io.github.anastaci1a.localica.library.ContainerTags
import io.github.anastaci1a.localica.library.Track
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.id3.ID3v24Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** Lyrics composed without the app root still need its engine context: lyric emphasis is an engine profile (#600).
 *  [reducedMotion] matches the flag the test passes to the lyrics, so the engine's access agrees with it. */
@Composable
internal fun LyricsEngineTheme(reducedMotion: Boolean, content: @Composable () -> Unit) {
    val root = remember(reducedMotion) { LocalicaUiRootState(InterfaceSettings(reducedMotion = reducedMotion)) }
    LocalicaUiRoot(root) { LocalicaTheme(content = content) }
}

/** Writes a readable MP3 to [target] whose embedded lyrics are an original synced 40-line document, two seconds per line. */
internal fun syncedLyricsTrack(target: File, title: String, line: (Int) -> String): Track {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    copyTestAsset(instrumentation.context.assets, "tone.mp3", target)
    ContainerTags.configure()
    val document = (0 until 40).joinToString("\n") { index ->
        val seconds = index * 2
        "[%02d:%02d.00]%s".format(seconds / 60, seconds % 60, line(index))
    }
    AudioFileIO.read(target).apply { tag = ID3v24Tag().apply { setField(FieldKey.LYRICS, document) }; commit() }
    val track = Track(android.net.Uri.fromFile(target).toString(), title, fileName = target.name, relativePath = target.name)
    // Parse through the application's repository (the one rememberLyrics uses) so the opening composition's
    // produceState is a cache hit and the lyric lines exist from the first frames of the ease.
    val repository = (instrumentation.targetContext.applicationContext as LocalicaApplication).lyrics
    val parsed = runBlocking { repository.load(track, ArtworkCache.revision.value) }
    val lines = parsed.sources.first().document
    assertTrue("The fixture is synced: $parsed", lines.synced)
    assertEquals(40, lines.lines.size)
    return track
}

/** A flat grey cover with its own palette. */
internal fun grayPlayerVisual(): PlayerVisual {
    val bitmap = Bitmap.createBitmap(150, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.GRAY) }
    return PlayerVisual(bitmap.asImageBitmap(), runBlocking { playerPalette(bitmap) }, contentKey = "gray")
}

internal fun ComposeTestRule.lyricLinesComposed() =
    onAllNodesWithTag("lyric-lines", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

/** The lyrics document arrives through produceState on the IO dispatcher (a cache hit): advance frames until the
 *  lyric-lines container is composed, polling real time between frames, and return the frames spent. */
internal fun ComposeTestRule.awaitLyricLines(): Int {
    var frames = 0
    while (!lyricLinesComposed()) {
        assertTrue("the lyric-lines container was not composed within $frames frames of opening", frames < 4)
        mainClock.advanceTimeByFrame(); waitForIdle(); frames++
        val deadline = System.currentTimeMillis() + 1_000
        while (!lyricLinesComposed() && System.currentTimeMillis() < deadline) { Thread.sleep(10); waitForIdle() }
    }
    return frames
}

/** Eight frames a row. Each cell fits the largest frame (the panel grows while it opens) plus a 4 px gutter, so no frame covers another. */
internal fun writeContactSheet(strip: List<Bitmap>, file: File) {
    val cellWidth = strip.maxOf { it.width } + 4
    val cellHeight = strip.maxOf { it.height } + 4
    val sheet = Bitmap.createBitmap(cellWidth * 8, cellHeight * ((strip.size + 7) / 8), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(sheet)
    strip.forEachIndexed { index, image -> canvas.drawBitmap(image, (index % 8 * cellWidth).toFloat(), (index / 8 * cellHeight).toFloat(), null) }
    file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** The folder a run collects its files from, or the app's external files when the run names none. */
internal fun testOutputRoot(): File =
    InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.takeIf { it.isNotBlank() }?.let(::File)
        ?: requireNotNull(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null))

internal fun testOutputFolder(name: String) = File(testOutputRoot(), name).also { check(it.isDirectory || it.mkdirs()) }

/** Puts a store back to exactly these saved values; true when the write is committed. */
internal fun SharedPreferences.restore(values: Map<String, *>): Boolean {
    val editor = edit().clear()
    values.forEach { (key, value) -> when (value) {
        is String -> editor.putString(key, value)
        is Boolean -> editor.putBoolean(key, value)
        is Int -> editor.putInt(key, value)
        is Long -> editor.putLong(key, value)
        is Float -> editor.putFloat(key, value)
        is Set<*> -> editor.putStringSet(key, value.map { it as String }.toSet())
        else -> error("Unsupported preference type for $key")
    } }
    return editor.commit()
}
