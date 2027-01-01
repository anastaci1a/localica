package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import io.github.anastaci1a.localica.ui.skin.Slides
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class RoamTest {
    private val heard = mutableListOf<String>()
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    /** Every order of five of these [events]. */
    private fun <T> orders(events: List<T>) =
        (1..5).fold(listOf(emptyList<T>())) { all, _ ->
            all.flatMap { order -> events.map { order + it } }
        }

    /** Says what [name] is told. */
    private inner class Touches(val name: String) : MutableInteractionSource {
        lateinit var begun: Interaction

        override val interactions = emptyFlow<Interaction>()

        override suspend fun emit(interaction: Interaction) = Unit

        override fun tryEmit(interaction: Interaction): Boolean {
            val (says, press) =
                when (interaction) {
                    is PressInteraction.Release -> "lets go" to interaction.press
                    is PressInteraction.Cancel -> "goes out" to interaction.press
                    else -> "lights" to interaction.also { begun = it }
                }
            // Only the last press of a thing can still end.
            assertEquals(begun, press)
            return heard.add("$name $says")
        }
    }

    /** A finger is on one goal at most, whatever came before. Only a shared look, B's, stays. */
    @Test
    fun aFingerLightsWhatItIsOnAndItsLiftDoesThatAlone() {
        val names = listOf("A", "B")
        val events = names + listOf(null, "lose A", "lose B", "lift")
        for (order in orders(events)) {
            val goals = Goals(Slides(stays = 1.hours), scope) {}
            val all = names.associateWith { name ->
                Goal(Touches(name), name == "B").apply { does = { heard += "$name is done" } }
            }
            order.fold(null as String?) { last, event ->
                val lost = all[event?.substringAfter("lose ", "")]
                val on =
                    if (lost == null) event.takeIf(names::contains)
                    else last.takeIf { all[it] != lost }
                val ends =
                    if (event == "lift") listOfNotNull("lets go".takeIf { last == "A" }, "is done")
                    else listOf("goes out")
                val expected =
                    listOfNotNull(on?.let { "$it lights" }) +
                        ends.mapNotNull { end -> last?.let { "$it $end" } }
                heard.clear()
                when {
                    event == "lift" -> goals.lift()
                    lost == null -> goals.reach(all[event], 0)
                    else -> goals.lose(lost)
                }
                assertEquals("$order at $event", expected.takeIf { on != last }.orEmpty(), heard)
                on
            }
        }
    }

    /** The finger begins on the first of an order, and is on the next one every 20 ms. */
    @Test
    fun aNewOneTicksWhereTheFingerDidNotStartAndNotTooSoon() {
        for (first in listOf(true, false)) for (order in orders(listOf(null, Goal(), Goal()))) {
            val ticks = mutableListOf<Int>()
            var at = 0
            val goals = Goals(Slides(first = first), scope) { ticks += at }
            goals.begin(order[0])
            while (++at < 5) goals.reach(order[at], 1000 + at * 20L)
            val new = (1..4).filter { order[it] !in listOf(null, order[it - 1]) }
            val due =
                new.drop(if (first || order[0] != null) 0 else 1).fold(listOf<Int>()) { all, one ->
                    if (one - 1 in all) all else all + one
                }
            assertEquals("$order", due, ticks)
        }
    }
}
