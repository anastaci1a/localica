package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.problems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueTest {
    private val used = State(sync = true, volume = 0.2f, taps = 3)

    private fun elements(state: State): List<Element> =
        generateSequence(catalogue(state)) { it.inside }
            .flatMap { it.header + it.content + it.navigation }
            .flatMap { it.elements }
            .map { if (it is Following) it.live.of(it.live.rest) else it }
            .toList()

    @Test
    fun noScreenHasAProblem() {
        for (tab in Tab.entries) assertEquals(emptyList<String>(), problems(catalogue(State(tab))))
    }

    @Test
    fun theDescriptionFollowsEachEvent() {
        val states = Tab.entries.map { used.copy(tab = it) }
        for ((state, element) in states.flatMap { state -> elements(state).map { state to it } }) {
            fun check(event: Event, described: Element) =
                assertTrue("$event", described in elements(next(state, event)))
            when (element) {
                is Pick -> check(Tapped(element.id), element.copy(selected = true))
                is Switch -> {
                    val selected = !element.selected
                    check(Switched(element.id, selected), element.copy(selected = selected))
                }
                is Slider ->
                    if (element.enabled) check(Changed(element.id, 1f), element.copy(value = 1f))
                else -> Unit
            }
        }
    }

    @Test
    fun onlyResetAndTheCounterAnswerATap() {
        val answers =
            elements(used)
                .filterIsInstance<Action>()
                .associate { it.id.value to next(used, Tapped(it.id)) }
                .filterValues { it != used }
        assertEquals(mapOf("reset" to State(), "row.count" to used.copy(taps = 4)), answers)
    }
}
