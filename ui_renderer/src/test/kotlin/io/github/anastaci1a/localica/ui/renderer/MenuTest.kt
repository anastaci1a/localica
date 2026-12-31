package io.github.anastaci1a.localica.ui.renderer

import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Chosen
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenuTest {
    private val more = item("more", item("rename"), item("move"))
    private val owner = item("owner", item("copy"), more)
    private val open = MenuOpen(owner, Id("rows"), 0)
    private val inMore = open.copy(submenu = more.id)

    private fun item(id: String, vararg menu: Action) = Action(Id(id), id, menu = menu.asList())

    @Test
    fun theAppHearsOnlyAChosenItem() {
        val rename = Tapped(Id("rename"))
        assertEquals(inMore to null, open.after(Tapped(more.id)))
        assertEquals(null to rename, inMore.after(rename))
        assertEquals(open to null, inMore.after(Tapped(Id("more.back"))))
        assertEquals(open to null, inMore.after(Dismissed(more.id)))
        assertEquals(null to null, inMore.after(Dismissed(owner.id)))
    }

    @Test
    fun theAppHearsThePlaceOfAnotherOption() {
        val choice = open.copy(owner = Choice(Id("choice"), "Choice", listOf("A", "B"), chosen = 1))
        val (first, second) = choice.screen().content.single().elements
        assertEquals(null to Chosen(choice.owner.id, 0), choice.after(Tapped(first.id)))
        assertEquals(null to null, choice.after(Tapped(second.id)))
    }

    @Test
    fun aSubmenuStartsWithItsItemAndBackGoesThere() {
        val rows = inMore.screen().content.single().elements
        assertEquals(listOf(Action(Id("more.back"), "more"), item("rename"), item("move")), rows)
        assertEquals(open, inMore.up())
        assertNull(open.up())
    }

    @Test
    fun aSubmenuLooksLikeNothingItLiesOver() {
        val places = PlainSkin.materials.run { listOf(Kind.Page to content, Kind.Sheet to opened) }
        for ((on, under) in places) {
            val (menu, submenu) = listOf(open, inMore).map { it.opened(on, PlainSkin).surface }
            assertEquals(3, setOf(under, menu, submenu).size)
        }
    }

    @Test
    fun aMenuIsKeptOnlyWhileNothingCoversItsOwner() {
        fun MenuOpen.on(vararg rows: Element): MenuOpen? {
            val list = ElementList(group, rows.asList())
            val tabs = Screen(Id("tabs"), "Tabs", floats = listOf(list))
            return under(listOf(tabs, Screen(Id("page"), "Page")), emptyMap())
        }
        val changed = owner.copy(menu = listOf(item("copy")))
        assertEquals(inMore, inMore.on(owner))
        assertEquals(open.copy(owner = changed), inMore.on(changed))
        assertEquals(open.copy(place = 2), open.on(item("one"), item("two"), owner))
        // The owner is on the page, and a dialog is described over it.
        assertNull(open.under(listOf(Screen(Id("dialog"), "Dialog")), emptyMap()))
        for (other in listOf(item("one", item("copy")), item("owner"), Text(owner.id, "Owner"))) {
            assertNull(open.on(other))
        }
    }

    @Test
    fun aMenuRestsInTheRoomWhereverItsOwnerIs() {
        fun rests(owner: Int, size: Int = 30) =
            listOf(Edge(owner + 10f, false), Edge(owner + 0f, true)).fit(size, 100).start(size, 100)
        for (owner in 0..60) assertEquals(owner + 10f, rests(owner))
        for (owner in 61..90) assertEquals(owner - 30f, rests(owner))
        // Beside neither side of the owner, it is as near to the first as it can be.
        assertEquals(
            listOf(0f, 70f, 40f, 0f),
            listOf(rests(-50), rests(150), rests(50, 60), rests(50, 130)),
        )
    }

    @Test
    fun aMenuOfAnotherSizeKeepsTheEdgeItHangsFrom() {
        for (at in -20..120) for (size in 0..120) for (ends in listOf(false, true)) {
            val edge = Edge(at.toFloat(), ends).held(size, 100)
            assertNull(
                listOf(0, minOf(size, 100), edge.beyond(100)).find { edge.held(it, 100) != edge }
            )
        }
    }
}
