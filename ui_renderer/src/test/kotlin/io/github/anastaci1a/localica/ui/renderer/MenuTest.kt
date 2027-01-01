package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MenuTest {
    private val more = item("more", item("rename"), item("move"))
    private val owner = item("owner", item("copy"), more)
    private val open = MenuOpen(owner, Id("rows"), 0)
    private val inMore = open.copy(submenu = more.id)

    private fun item(id: String, vararg menu: Action) = Action(Id(id), id, menu = menu.asList())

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
    fun aMenuRestsBesideItsRowWhereIosPutsIt() {
        // In a window of 402 by 874 iOS keeps 62 free above and 34 below, and 20 more.
        val room = Rect(16f, 82f, 386f, 820f)
        /** Where a menu of 250 by 200 starts, and how high one may be. */
        fun rests(
            left: Float,
            top: Float,
            width: Float,
            height: Float = 52f,
            button: Boolean = false,
            mirrored: Boolean = false,
        ): List<Number> {
            val row = Rect(Offset(left, top), Size(width, height))
            val beside = Beside(row, room, button)
            val x = beside.across(402, near = 1f, mirrored)
            val y = beside.down(gap = 16f, least = 62f)
            val high = y.held(0, 738).beyond(738)
            val down = y.start(minOf(high, 200), 738)
            return listOf(room.left + x.start(250, 370), room.top + down, high)
        }
        // A whole row, to which iOS puts it 2 nearer: at the middle, just below it, and low.
        assertEquals(listOf(16f, 493f, 327), rests(0f, 425f, 402f))
        assertEquals(listOf(16f, 210f, 328), rests(0f, 426f, 402f))
        assertEquals(listOf(16f, 384f, 502), rests(0f, 600f, 402f))
        // One set in at both sides, in the middle within 1, and at either side.
        for (left in 15..17) assertEquals(60f + left, rests(left.toFloat(), 600f, 370f)[0])
        assertEquals(listOf(16f, 268f, 552), rests(16f, 200f, 120f))
        assertEquals(listOf(136f, 268f, 552), rests(266f, 200f, 120f))
        // A whole row from right to left, and a button, at whose own edge it lies.
        assertEquals(136f, rests(0f, 600f, 402f, mirrored = true)[0])
        assertEquals(40f, rests(40f, 200f, 50f, button = true)[0])
        assertEquals(90f, rests(290f, 200f, 50f, button = true)[0])
        // Half past either end of the window.
        assertEquals(listOf(16f, 620f, 738), rests(0f, 848f, 402f))
        assertEquals(listOf(16f, 82f, 738), rests(0f, -26f, 402f))
        // So high a row leaves room for no item, on either side.
        assertEquals(listOf(16f, 758f, 62), rests(0f, 80f, 402f, 700f))
        assertEquals(listOf(16f, 82f, 62), rests(0f, 122f, 402f, 700f))
    }

    @Test
    fun aMenuOfAnotherSizeKeepsTheEdgeItHangsFrom() {
        for (at in -20..120) for (size in 0..120) for (part in listOf(0f, 0.5f, 1f)) {
            val edge = Edge(at.toFloat(), part).held(size, 100)
            val most = edge.beyond(100)
            assertNull(listOf(0, minOf(size, 100), most).find { edge.held(it, 100) != edge })
            assertFalse(most < 99 && edge.held(most + 2, 100) == edge)
        }
    }
}
