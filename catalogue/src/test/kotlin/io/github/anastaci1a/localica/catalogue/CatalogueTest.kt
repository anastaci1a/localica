package io.github.anastaci1a.localica.catalogue

import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Changed
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.problems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueTest {
    private val first = State()

    private fun shown(state: State) = catalogue(state, state.look.offer(state.kept).options)

    private fun screens(state: State): List<Screen> =
        generateSequence(shown(state)) { it.navigation?.inside ?: it.opens?.shows }.toList()

    private fun elements(state: State): List<Element> =
        screens(state)
            .flatMap { it.header + it.content + it.floats + listOfNotNull(it.navigation) }
            .flatMap { it.elements }
            .map { if (it is Following) it.live.of(it.live.rest) else it }
            .plus(
                screens(state)
                    .flatMap { listOf(it.opens?.confirm, it.notice?.action) }
                    .filterNotNull()
            )

    /** With those of every menu, however deep. */
    private fun actions(state: State): Sequence<Action> =
        generateSequence(elements(state).filterIsInstance<Action>()) { all ->
                all.flatMap { it.menu }.ifEmpty { null }
            }
            .flatten()

    private fun find(state: State, id: String) = actions(state).find { it.id == Id(id) }

    private fun State.after(tap: String): State {
        assertTrue(tap, checkNotNull(find(this, tap)).enabled)
        return next(this, Tapped(Id(tap)))
    }

    private fun State.dismissed() = next(this, Dismissed(screens(this).last().id))

    private fun State.timeUp() = next(this, Dismissed(checkNotNull(shown(this).notice).id))

    private val view = first.after("eye")
    private val changed = next(view, Changed(Id("columns"), 1f))
    private val deleted = first.after("delete.1").after("gone.1")
    private val chain = first.after("item.2").after("next.2.3").after("next.3.5")
    private val options = State(Tab.Settings, Look.Glass).after("options")
    private val every =
        listOf(
            State(Tab.Settings),
            view,
            changed.dismissed(),
            State(Tab.Settings).after("player"),
            first.after("more.1"),
            first.after("delete.1"),
            deleted,
            options,
            chain,
            chain.after("player"),
        )

    @Test
    fun noScreenHasAProblem() {
        for (state in every) assertEquals(emptyList<String>(), problems(shown(state)))
    }

    /** In a set from outside, an icon that neither the skin nor the app has is misspelled. */
    @Test
    fun everySkinHasADrawingOfEveryIconThatIsNamed() {
        val named =
            every.flatMap { state -> actions(state).mapNotNull { it.image as? Icon } }.toSet()
        for (look in Look.entries) {
            val known = look.offer(emptyMap()).skin.icons.keys + ours.keys
            assertEquals(emptySet<Icon>(), named - known)
            assertEquals(emptySet<Icon>(), outside.keys - known)
        }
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
                is Choice ->
                    for (place in element.options.indices) check(
                        Chosen(element.id, place),
                        element.copy(chosen = place),
                    )
                else -> Unit
            }
        }
    }

    /** One of each kind of action by its id, with a menu and without: no more tells them apart. */
    @Test
    fun anActionSaysFurtherExactlyIfItsTapOpensAPage() {
        for (state in every) for (action in
            elements(state).filterIsInstance<Action>().distinctBy {
                it.id.value.substringBefore('.') to (it.further to it.menu.isEmpty())
            }) {
            val pages =
                screens(next(state, Tapped(action.id))).mapNotNull { (it.opens as? Further)?.shows }
            val opens = action.menu.isEmpty() && pages.any { it.title == action.label }
            assertEquals("$action", opens, action.further)
        }
    }

    @Test
    fun aSkinWithoutOptionsSaysSoAndAnyOtherHasAPageThatKeepsWhatIsChosen() {
        val none = checkNotNull(find(State(Tab.Settings), "options"))
        assertEquals(false to "This skin has none", none.enabled to none.subtitle)
        assertEquals("Skin settings", screens(options).last().title)
        val chosen = next(options, Chosen(Id("glass.look"), 1))
        assertEquals(options.copy(kept = mapOf("glass.look" to 1f)), chosen)
        assertEquals(chosen.copy(options = false), chosen.dismissed())
    }

    @Test
    fun applyIsOnWithAChangeAndTakesTheDraftOver() {
        assertEquals(false, find(view, "apply")?.enabled)
        val values = first.values + ("columns" to 1f)
        assertEquals(first.copy(values = values), changed.after("apply"))
    }

    @Test
    fun cancelAsksOnlyWithChangesAndKeepsWhatIsInForce() {
        assertEquals(first, view.dismissed())
        val asks = changed.dismissed()
        assertEquals("Are you sure?", screens(asks).last().title)
        assertEquals(changed, asks.dismissed())
        assertEquals(first, asks.after("close"))
    }

    @Test
    fun aRowLeadsToThePageAfterItsOwnAndBackClosesEachOnce() {
        fun pages(state: State) = screens(state).map { it.title }.drop(2)
        assertEquals(listOf("Item 3", "Item 4", "Item 6"), pages(chain))
        val tapped = Tapped(Id("next.2.4"))
        assertEquals(listOf("Item 3", "Item 5"), pages(next(next(chain, tapped), tapped)))
        val back = Dismissed(Id("page.5"))
        assertEquals(listOf("Item 3", "Item 4"), pages(next(next(chain, back), back)))
        assertEquals(first, chain.dismissed().dismissed().dismissed())
    }

    @Test
    fun undoBringsTheItemBack() {
        assertNull(find(deleted, "item.1"))
        assertEquals(first, deleted.after("undo"))
        val both = deleted.after("delete.0").after("gone.0")
        assertEquals("item.2", elements(both).first { it.id.value.startsWith("item.") }.id.value)
        assertEquals(deleted.copy(note = null), both.after("undo"))
    }

    @Test
    fun aNoticeEndsWithItsTimeAndLeavesWhatIsOpen() {
        val open = deleted.after("menu.0.Star").after("eye")
        // The time of the one it replaced may still end.
        assertEquals(open, next(open, Dismissed(Id("notice.Item 2 is deleted"))))
        assertEquals(open.copy(note = null), open.timeUp())
    }
}
