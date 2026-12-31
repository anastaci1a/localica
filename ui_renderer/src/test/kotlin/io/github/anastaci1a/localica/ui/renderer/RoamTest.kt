package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import io.github.anastaci1a.localica.ui.skin.Slides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class RoamTest {
    private val heard = mutableListOf<String>()

    /** Says what [name] is told, with the number of the press it is about. */
    private inner class Touches(val name: String) : MutableInteractionSource {
        val presses = mutableListOf<Interaction>()

        override val interactions = emptyFlow<Interaction>()

        override suspend fun emit(interaction: Interaction) = Unit

        override fun tryEmit(interaction: Interaction): Boolean {
            val (says, press) =
                when (interaction) {
                    is PressInteraction.Release -> "lets go" to interaction.press
                    is PressInteraction.Cancel -> "goes out" to interaction.press
                    else -> "lights" to interaction.also(presses::add)
                }
            // Only the last press of a thing can still end.
            assertEquals(presses.last(), press)
            return heard.add("$name $says")
        }
    }

    /** Every order of five events. A finger is on one goal at most, whatever came before. */
    @Test
    fun aFingerLightsWhatItIsOnAndItsLiftDoesThatAlone() {
        val names = listOf("A", "B")
        val events = listOf<String?>(null, "A", "B", "lose A", "lose B", "lift")
        val orders =
            (1..5).fold(listOf(emptyList<String?>())) { all, _ ->
                all.flatMap { order -> events.map { order + it } }
            }
        for (order in orders) {
            val goals = Goals(Slides(), CoroutineScope(Dispatchers.Unconfined))
            val all = names.associateWith { name ->
                Goal(Touches(name)).apply { does = { heard += "$name is done" } }
            }
            fun after(last: String?, event: String?): String? {
                val lost = event?.substringAfter("lose ", "")
                val on =
                    if (lost.isNullOrEmpty()) event.takeIf { it in names }
                    else last.takeIf { it != lost }
                val ends = if (event == "lift") listOf("lets go", "is done") else listOf("goes out")
                val expected =
                    listOfNotNull(on?.let { "$it lights" }) +
                        ends.mapNotNull { end -> last?.let { "$it $end" } }
                heard.clear()
                when {
                    event == "lift" -> goals.lift()
                    lost.isNullOrEmpty() -> goals.over(all[event])
                    else -> goals.lose(all.getValue(lost))
                }
                assertEquals("$order at $event", expected.takeIf { on != last }.orEmpty(), heard)
                return on
            }
            order.fold(null, ::after)
        }
    }
}
