package io.github.anastaci1a.localica.ui.spec

import org.junit.Assert.assertEquals
import org.junit.Test

class ProblemsTest {
    private val toolbar = Toolbar(Id("toolbar"), listOf(Action(Id("action"), "Action")))
    private val list = list(Text(Id("text"), "Text"))
    private val inner =
        Screen(Id("inner"), "Inner", header = listOf(toolbar), content = listOf(list))

    private fun pick(id: String, selected: Boolean) = Pick(Id(id), id, selected)

    private fun list(vararg elements: Element) = ElementList(Id("list"), elements.asList())

    private fun tabs(
        inside: Screen = inner,
        picks: List<Pick> = listOf(pick("on", true), pick("off", false)),
    ) = TabBar(Id("tabs"), picks, inside)

    private fun outer(
        header: Toolbar? = null,
        content: PageGroup? = null,
        navigation: TabBar? = null,
    ) = Screen(Id("outer"), "Outer", listOfNotNull(header), listOfNotNull(content), navigation)

    private val sheet = { shows: Screen -> Sheet(shows, "Cancel") }
    private val dialog = { shows: Screen -> Dialog(shows, "Cancel") }

    private fun count(expected: Int, screen: Screen) =
        assertEquals(problems(screen).toString(), expected, problems(screen).size)

    @Test fun wellFormed() = count(0, outer(navigation = tabs()))

    @Test
    fun idUsedTwiceOrNotThatOfItsElement() {
        count(1, outer(navigation = tabs(Screen(Id("on"), "Inner"))))
        count(1, outer(content = list(Text(Id("list"), "Text"))))
        count(1, outer(content = ElementList(Id("list"), list.elements, idAt = { Id("other") })))
    }

    @Test fun blankLabel() = count(1, outer(content = list(Text(Id("text"), " "))))

    @Test fun blankTitle() = count(1, Screen(Id("outer"), " "))

    @Test
    fun tabBarWithoutOneSelectedPick() {
        for (picks in
            listOf(listOf(pick("off", false)), listOf(pick("on", true), pick("too", true)))) {
            count(1, outer(navigation = tabs(picks = picks)))
        }
    }

    @Test
    fun pickOnThePage() {
        val picks = listOf(pick("on", true))
        for (group in listOf(ElementList(Id("list"), picks), Section(Id("section"), picks))) {
            count(1, outer(content = group))
        }
    }

    @Test
    fun columnsInMoreThanASingleList() {
        fun tiled(id: String) =
            ElementList(
                Id(id),
                emptyList(),
                columns = Live(Slider(Id("s"), "S", 0f)) { 2 },
            )
        count(0, outer(content = tiled("one")))
        count(1, Screen(Id("both"), "Both", content = listOf(tiled("one"), tiled("two"))))
    }

    @Test
    fun contentBesideTabBar() {
        val inside = Screen(Id("inner"), "Inner")
        count(1, outer(header = toolbar, navigation = tabs(inside)))
        count(1, outer(content = list, navigation = tabs(inside)))
        count(0, Screen(Id("outer"), "Outer", navigation = tabs(inside), floats = listOf(list)))
    }

    @Test
    fun whatOpens() {
        fun over(shows: Screen, opens: (Screen) -> Presentation = dialog) =
            Screen(Id("outer"), "Outer", opens = opens(shows))
        val next = Screen(Id("next"), "Next", content = listOf(toolbar))
        for ((first, second, faults) in
            listOf(
                Triple(sheet, dialog(next), 0),
                Triple(sheet, sheet(next), 1),
                Triple(dialog, dialog(next), 1),
                Triple(::Further, Further(next), 0),
                Triple(::Further, sheet(next), 0),
                Triple(sheet, Further(next), 1),
                Triple(dialog, Further(next), 1),
            )) {
            count(faults, over(Screen(Id("first"), "First", opens = second), first))
        }
        count(1, over(Screen(Id("dialog"), "Dialog", listOf(toolbar))))
        count(1, over(Screen(Id("dialog"), "Dialog", navigation = tabs())))
        count(1, over(Screen(Id("dialog"), "Dialog", floats = listOf(toolbar))))
        count(1, over(Screen(Id("outer"), "Outer")))
        count(1, over(Screen(Id("further"), "Further", navigation = tabs()), ::Further))
        val main = list(Action(Id("main"), "Main", role = Role.Primary))
        count(1, over(Screen(Id("dialog"), "Dialog", content = listOf(main))))
        val opens = over(Screen(Id("dialog"), "Dialog")).opens
        count(1, Screen(Id("outer"), "Outer", navigation = tabs(), opens = opens))
    }

    @Test
    fun whatCancelsAndConfirms() {
        fun check(faults: Int, opens: Presentation) =
            count(faults, Screen(Id("outer"), "Outer", opens = opens))
        val shows = Screen(Id("shows"), "Shows")
        for ((role, inSheet, inDialog) in
            listOf(
                Triple(Role.Normal, 1, 1),
                Triple(Role.Primary, 0, 0),
                Triple(Role.Destructive, 1, 0),
            )) {
            val confirm = Action(Id("confirm"), "Confirm", role = role)
            check(inSheet, Sheet(shows, "Cancel", confirm))
            check(inDialog, Dialog(shows, "Cancel", confirm))
        }
        check(1, Sheet(shows, " "))
        val main = Action(Id("shows"), " ", menu = toolbar.elements, role = Role.Primary)
        check(3, Dialog(shows, "Cancel", main))
    }

    @Test
    fun menus() {
        fun item(id: String, vararg menu: Action) = Action(Id(id), id, menu = menu.asList())
        fun rows(vararg menu: Action) = list(item("owner", *menu))
        val deep = rows(item("item"), item("more", item("deep")))
        val over = Screen(Id("over"), "Over", content = listOf(deep))
        count(0, Screen(Id("outer"), "Outer", opens = sheet(over)))
        count(1, Screen(Id("outer"), "Outer", opens = dialog(over)))
        count(1, outer(content = rows(item("more", item("deep", item("deeper"))))))
        count(2, outer(content = rows(item("owner", item("owner"), item(" ")))))
    }

    @Test
    fun choices() {
        val choices =
            Screen(
                Id("over"),
                "Over",
                content = listOf(list(Choice(Id("choice"), "Choice", listOf("A", " "), 0))),
            )
        count(1, choices)
        count(2, Screen(Id("outer"), "Outer", opens = dialog(choices)))
    }

    @Test
    fun imagesInAMenu() {
        val icon = Icon("a")
        fun check(faults: Int, second: Image?) {
            val items = listOf(Action(Id("a"), "A", icon), Action(Id("b"), "B", second))
            val more = Action(Id("more"), "More", menu = items)
            count(faults, outer(content = list(more)))
            count(faults, outer(content = list(Action(Id("owner"), "Owner", menu = listOf(more)))))
        }
        check(0, icon)
        check(1, null)
        check(1, Picture("a"))
    }

    @Test
    fun notices() {
        fun with(id: String, title: String, action: Action = Action(Id("undo"), "Undo")) =
            Screen(Id("outer"), "Outer", notice = Notice(Id(id), title, action))
        count(0, with("notice", "Deleted"))
        count(2, with("outer", " "))
        count(1, with("notice", "Deleted", Action(Id("undo"), "Undo", menu = toolbar.elements)))
        val inside = Screen(Id("inner"), "Inner", notice = Notice(Id("notice"), "Deleted"))
        count(1, outer(navigation = tabs(inside)))
    }

    @Test
    fun faultsInside() {
        val inside = Screen(Id("inner"), "Inner", content = listOf(list(pick(" ", true))))
        count(2, outer(navigation = tabs(inside)))
    }
}
