package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.problems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueTest {
    private val used = State(sync = true, phone = false, volume = 0.2f, taps = 3)

    private val opens = State(Tab.Opens)
    private val every =
        Tab.entries.map { used.copy(tab = it) } +
            listOf(opens.copy(asks = true), opens.copy(deleted = true)) +
            Note.entries.map { opens.copy(note = it) } +
            listOf(false, true).map { opens.copy(sheet = true, asks = it) }

    private fun screens(state: State): List<Screen> =
        generateSequence(catalogue(state)) { it.navigation?.inside ?: it.opens?.shows }.toList()

    private fun elements(state: State): List<Element> =
        screens(state)
            .flatMap { it.header + it.content + it.floats + listOfNotNull(it.navigation) }
            .flatMap { it.elements }
            .map { if (it is Following) it.live.of(it.live.rest) else it }
            .plus(listOfNotNull(catalogue(state).notice?.action))

    @Test
    fun noScreenHasAProblem() {
        for (state in every) assertEquals(emptyList<String>(), problems(catalogue(state)))
    }

    @Test
    fun theDescriptionFollowsEachEvent() {
        for ((state, element) in every.flatMap { state -> elements(state).map { state to it } }) {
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

    private fun State.after(tap: String): State {
        val actions = elements(this).filterIsInstance<Action>()
        assertTrue(tap, (actions + actions.flatMap { it.menu }).any { it.id == Id(tap) })
        return next(this, Tapped(Id(tap)))
    }

    @Test
    fun whatOpensClosesAgain() {
        fun State.dismissed() = next(this, Dismissed(screens(this).last().id))
        val sheet = opens.after("open.sheet")
        assertEquals(opens, sheet.after("sheet.done"))
        assertEquals(opens, sheet.dismissed())
        val question = sheet.after("sheet.ask")
        assertEquals(sheet, question.after("close.keep"))
        assertEquals(sheet, question.dismissed())
        assertEquals(opens, question.after("close.confirm"))
        assertEquals(opens, next(question, Dismissed(Id("sheet"))))
        val asked = opens.after("open.delete")
        assertEquals(opens, asked.after("delete.cancel"))
        assertEquals(opens, asked.dismissed())
        val deleted = asked.after("delete.confirm")
        assertEquals(opens.copy(deleted = true, note = Note.Deleted), deleted)
        assertEquals(opens, deleted.after("open.restore"))
        assertEquals("menu.sheet.star", sheet.after("menu.sheet.star").chosen)
    }

    @Test
    fun aNoticeEndsWithItsTimeOrItsUndoAndLeavesWhatIsOpen() {
        fun State.timeUp() = next(this, Dismissed(checkNotNull(catalogue(this).notice).id))
        val deleted = opens.after("open.delete").after("delete.confirm")
        assertEquals(opens, deleted.after("notice.undo"))
        assertEquals(deleted.copy(note = null), deleted.timeUp())
        val open = deleted.after("open.notices").after("open.sheet").after("sheet.ask")
        // The time of the one it replaced may still end.
        val late = next(open, Dismissed(Id("notice.deleted")))
        assertEquals(open.copy(note = null), late.timeUp().timeUp())
        assertEquals(late.timeUp(), next(late, Tapped(Id("notice.first"))))
    }
}
