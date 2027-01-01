package io.github.anastaci1a.localica.skin.glass

import android.os.Looper
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.getVelocityFromNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class TouchTest {
    @Test
    fun `glass follows a finger faster outside itself, and keeps its area`() {
        val size = Size(100f, 50f)
        val answer = swells(size).copy(lift = 0f)
        fun pulled(travel: Float, inside: Float) =
            answer.edges(size, Offset(-travel, 0f), Offset(-inside, 0f), 1f)
        // A quarter of 40 in 2000 while inside, and all of it beyond.
        assertEquals(-0.005f * 100, pulled(40f, 40f).center.x, 0.001f)
        assertEquals(-0.025f * 100, pulled(80f, 40f).center.x, 0.001f)
        assertEquals(0.025f * 100, pulled(80f, 40f).width, 0.001f)
        assertEquals(-0.025f * 50, pulled(80f, 40f).height, 0.001f)
    }

    /** The place and speed on this spring a frame of 1/120 s later. */
    private fun <T, V : AnimationVector> SpringSpec<T>.next(
        type: TwoWayConverter<T, V>,
        now: Pair<T, T>,
        goal: T,
    ): Pair<T, T> =
        TargetBasedAnimation(this, type, now.first, goal, now.second).run {
            getValueFromNanos(FRAME) to getVelocityFromNanos(FRAME)
        }

    /** The scales of a menu, and how far its pivot is, after a drag of 24 frames and a rest. */
    private fun dragged(by: Offset, frames: Int): List<Float> {
        val size = Size(250f, 300f)
        val answer = hangs(size)
        val menu = Hung(size.toRect(), Rect.Zero, middle = 437f)
        var fall = 0f to 0f
        var box = Rect.Zero to Rect.Zero
        var goal = Rect.Zero
        var travel = Offset.Zero
        for (frame in 1..frames) {
            fall = evens.next(Float.VectorConverter, fall, travel.y)
            box = answer.held.next(Rect.VectorConverter, box, goal)
            travel = by * minOf(frame / 24f, 1f)
            val inside = Offset(minOf(travel.x, size.width / 2), travel.y)
            val next = answer.edges(menu, travel, inside, 1f, fall.second)
            box = box.first to answer.pushed(box.second, goal, next, answer.held)
            goal = next
        }
        return box.first.run {
            listOf(1 + width / size.width, 1 + height / size.height, left, top)
        }
    }

    @Test
    fun `a menu stretches under a finger as in iOS`() {
        // Rows 10, 15 and 30 down, and 15 to the right. At another frame rate iOS itself is up to
        // 0.003 and 0.3 from them.
        val rows =
            listOf(
                dragged(Offset(0f, 100f), 20) to listOf(0.9898f, 1.0063f, 0f, 1.46f),
                dragged(Offset(0f, 100f), 30) to listOf(0.9861f, 1.0085f, 0f, 2.08f),
                dragged(Offset(0f, 100f), 60) to listOf(0.9984f, 1.0019f, 0f, 0.59f),
                dragged(Offset(185f, 0f), 30) to listOf(1.0149f, 0.9851f, 3.78f, 0f),
            )
        for ((ours, read) in rows) {
            for (scale in 0..1) assertEquals(read[scale], ours[scale], 0.001f)
            for (shift in 2..3) assertEquals(read[shift], ours[shift], 0.05f)
        }
    }

    /**
     * The light over all, that at the finger and the growth of a button in the frames of a second,
     * as shares of full. The finger lifts before the frame [lift]. This relies on when Compose
     * starts an animation, and on the refresh rate that Android names.
     */
    private fun lit(rate: Int, lift: Int): List<List<Float>> {
        val main = shadowOf(Looper.getMainLooper())
        val clock = BroadcastFrameClock()
        val scope = CoroutineScope(Dispatchers.Main + clock)
        val composer = Recomposer(scope.coroutineContext)
        scope.launch { composer.runRecomposeAndApplyChanges() }
        val press = Ref<Press>()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity)
        view.setParentCompositionContext(composer)
        view.setContent {
            val finger = Finger(press, ::swells, { 1f }, null, { 0f }, { true })
            Box(Modifier.wrapContentSize().size(44.dp).then(finger))
        }
        activity.setContentView(view)
        shadowOf(view.display).setRefreshRate(rate.toFloat())
        main.idle()
        fun touch(action: Int, x: Float) {
            view.dispatchTouchEvent(MotionEvent.obtain(0, 0, action, x, view.height / 2f, 0))
            main.idle()
        }
        val middle = view.width / 2f
        touch(MotionEvent.ACTION_DOWN, middle)
        // A finger never rests quite still, and is heard of more than once in a frame.
        touch(MotionEvent.ACTION_MOVE, middle + 1)
        val glass = press.value!!
        val light = glass.lights.single()
        val grown = 16 * view.resources.displayMetrics.density
        val frames =
            List(rate) {
                if (it == lift) touch(MotionEvent.ACTION_UP, middle + 1)
                clock.sendFrame(it * 1_000_000_000L / rate)
                main.idle()
                listOf(glass.broad.value, light.strength.value, glass.box.value.width / grown)
            }
        scope.cancel()
        return frames
    }

    @Test
    fun `a short touch lights glass and makes it grow as far as in iOS`() {
        // The reading of issue 185: the highest light and growth after a touch of so many frames.
        val rows =
            listOf(
                Triple(60 to 0, 0f..0f, 0f..0f),
                Triple(60 to 1, 0.95f..0.97f, 0.4f..0.47f),
                Triple(60 to 2, 0.95f..0.97f, 0.61f..0.65f),
                Triple(60 to 3, 0.95f..0.97f, 0.75f..0.78f),
                Triple(60 to 6, 0.99f..0.99f, 0.99f..1f),
                Triple(120 to 0, 0f..0f, 0f..0f),
                Triple(120 to 1, 0.75f..0.81f, 0.22f..0.26f),
                Triple(120 to 2, 0.92f..0.94f, 0.36f..0.39f),
                Triple(120 to 3, 0.94f..0.97f, 0.39f..0.51f),
                // Between its rows for 4 or 5 and for 7 or 8.
                Triple(120 to 6, 0.96f..0.97f, 0.68f..0.79f),
            )
        for ((touch, light, growth) in rows) {
            val (rate, lift) = touch
            val ours = lit(rate, lift)
            val held = lit(rate, lift = rate)
            for ((part, read) in listOf(light, light, growth).withIndex()) {
                val most = ours.maxOf { it[part] }
                // Compose ends a spring when 0.01 is left.
                assertEquals("$touch", most.coerceIn(read), most, 0.011f)
                fun List<List<Float>>.step() = zipWithNext { a, b -> abs(b[part] - a[part]) }.max()
                assertTrue("$touch jumps", ours.step() <= held.step() + 0.001f)
            }
        }
    }
}

private const val FRAME = 1_000_000_000L / 120
