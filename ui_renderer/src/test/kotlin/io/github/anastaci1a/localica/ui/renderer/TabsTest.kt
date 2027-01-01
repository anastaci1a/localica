package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import io.github.anastaci1a.localica.ui.skin.Fade
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class TabsTest {
    private fun List<Passing>.places() = associate { it.shows.id.value to it.at() }

    /** Goes through every four changes among three tabs, each at any moment of the one before. */
    @Test
    fun noTabInViewJumpsAndInTheEndOnlyTheChosenOneIsThere() {
        fun run(last: List<Passing>, left: Int) {
            val ways = last.map { it.way.value }
            for (share in listOf(0f, 0.3f, 1f)) for (tab in listOf("One", "Two", "Three")) {
                runBlocking {
                    last.zip(ways) { page, was -> page.way.snapTo(was + (page.goal - was) * share) }
                }
                val before = last.places()
                val now = change(last, Screen(Id(tab), tab))
                val after = now.places()
                assertEquals(now.size, after.size)
                assertEquals(tab, now.last { it.goal == 1f }.shows.id.value)
                for ((name, at) in before) if (at > 0f && at < 2f) assertEquals(at, after[name])
                for (name in after.keys - before.keys) assertEquals(0f, after[name])
                if (left > 1) run(now, left - 1)
                runBlocking { for (it in now) it.way.snapTo(it.goal) }
                val rest = change(now, Screen(Id(tab), tab))
                assertEquals(listOf(tab to 1f), rest.places().toList())
            }
        }
        run(change(emptyList(), Screen(Id("One"), "One")), 4)
    }

    private val one = change(emptyList(), Screen(Id("One"), "One"))
    private val clock = BroadcastFrameClock()

    /** Lets the last tab travel, and says how far in it is at these [times], in ms. */
    private suspend fun CoroutineScope.ways(of: List<Passing>, vararg times: Int): List<Float> {
        val tab = of.last()
        val moves = Fade(400.milliseconds, alpha = { 1f }, scale = { 1f }).moves(tab)
        launch(start = CoroutineStart.UNDISPATCHED) { tab.way.animateTo(tab.goal, moves) }
        yield()
        return times.map {
            clock.sendFrame(it * 1_000_000L)
            yield()
            tab.way.value
        }
    }

    @Test
    fun aTabTurnsRoundWhereItIsAndGoesBackAtTheSamePace() =
        runBlocking(clock) {
            val comes = change(one, Screen(Id("Two"), "Two"))
            assertEquals(listOf(0f, 0.25f, 0.5f), ways(comes, 0, 100, 200))
            val back = change(comes, Screen(Id("One"), "One"))
            assertEquals(comes.places(), back.places())
            assertEquals(listOf(0.5f, 0.25f, 0f), ways(back, 200, 300, 400))
        }

    /** Compose ends a travel in its first frame if the phone shows no animations. */
    @Test
    fun withoutAnimationsATabIsThereInTheFirstFrame() {
        val still =
            object : MotionDurationScale {
                override val scaleFactor = 0f
            }
        val comes = change(one, Screen(Id("Two"), "Two"))
        runBlocking(clock + still) { assertEquals(listOf(1f), ways(comes, 0)) }
    }
}
