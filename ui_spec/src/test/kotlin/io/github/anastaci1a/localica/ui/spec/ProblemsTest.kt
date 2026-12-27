package io.github.anastaci1a.localica.ui.spec

import org.junit.Assert.assertEquals
import org.junit.Test

class ProblemsTest {
    private val toolbar = group(GroupKind.Toolbar, Action(Id("action"), "Action"))
    private val list = group(GroupKind.List, Text(Id("text"), "Text"))
    private val tabs = group(GroupKind.TabBar, pick("on", true), pick("off", false))
    private val inner =
        Screen(Id("inner"), "Inner", header = listOf(toolbar), content = listOf(list))

    private fun pick(id: String, selected: Boolean) = Pick(Id(id), id, selected)

    private fun group(kind: GroupKind, vararg elements: Element) =
        Group(Id(kind.name), kind, elements.asList())

    private fun outer(
        header: Group? = null,
        content: Group? = null,
        navigation: List<Group> = emptyList(),
        inside: Screen? = null,
    ) =
        Screen(
            Id("outer"),
            "Outer",
            listOfNotNull(header),
            listOfNotNull(content),
            navigation,
            inside,
        )

    private fun count(expected: Int, screen: Screen) =
        assertEquals(problems(screen).toString(), expected, problems(screen).size)

    @Test fun wellFormed() = count(0, outer(navigation = listOf(tabs), inside = inner))

    @Test
    fun idUsedTwice() {
        count(1, outer(navigation = listOf(tabs), inside = Screen(Id("on"), "Inner")))
        count(1, outer(content = group(GroupKind.List, Text(Id("List"), "Text"))))
    }

    @Test fun blankLabel() = count(1, outer(content = group(GroupKind.List, Text(Id("text"), " "))))

    @Test
    fun toolbarWithoutAction() =
        count(1, outer(content = group(GroupKind.Toolbar, Text(Id("text"), "Text"))))

    @Test
    fun tabBarWithoutOneSelectedPick() {
        val text = Text(Id("words"), "Words")
        for (elements in
            listOf(
                arrayOf(pick("on", true), text),
                arrayOf(pick("off", false)),
                arrayOf(pick("on", true), pick("too", true)),
            )) {
            count(1, outer(navigation = listOf(group(GroupKind.TabBar, *elements)), inside = inner))
        }
    }

    @Test fun pickInList() = count(1, outer(content = group(GroupKind.List, pick("on", true))))

    @Test fun listInHeader() = count(1, outer(header = list))

    @Test
    fun tabBarOutOfPlace() {
        val second = Group(Id("second"), GroupKind.TabBar, listOf(pick("more", true)))
        count(1, outer(content = tabs))
        count(1, outer(navigation = listOf(list)))
        count(1, outer(navigation = listOf(tabs, second), inside = inner))
    }

    @Test
    fun columnsInMoreThanASingleList() {
        fun tiled(id: String) =
            Group(
                Id(id),
                GroupKind.List,
                emptyList(),
                columns = Live(Slider(Id("s"), "S", 0f)) { 2 },
            )
        count(0, outer(content = tiled("one")))
        count(1, Screen(Id("both"), "Both", content = listOf(tiled("one"), tiled("two"))))
    }

    @Test
    fun tabBarOrScreenInsideAlone() {
        count(1, outer(navigation = listOf(tabs)))
        count(1, outer(inside = inner))
    }

    @Test
    fun contentBesideScreenInside() {
        val inside = Screen(Id("inner"), "Inner")
        count(1, outer(header = toolbar, navigation = listOf(tabs), inside = inside))
        count(1, outer(content = list, navigation = listOf(tabs), inside = inside))
    }

    @Test
    fun whatOpens() {
        fun over(shows: Screen, kind: PresentationKind = PresentationKind.Dialog) =
            Screen(Id("outer"), "Outer", opens = Presentation(kind, shows))
        val dialog = Screen(Id("dialog"), "Dialog", content = listOf(toolbar))
        for ((first, second, faults) in
            listOf(
                Triple(PresentationKind.Sheet, PresentationKind.Dialog, 0),
                Triple(PresentationKind.Sheet, PresentationKind.Sheet, 1),
                Triple(PresentationKind.Dialog, PresentationKind.Dialog, 1),
            )) {
            val opens = Presentation(second, dialog)
            count(faults, over(Screen(Id("first"), "First", opens = opens), first))
        }
        count(1, over(Screen(Id("dialog"), "Dialog", listOf(toolbar))))
        count(1, over(Screen(Id("dialog"), "Dialog", navigation = listOf(tabs), inside = inner)))
        count(1, over(Screen(Id("outer"), "Outer")))
        count(
            1,
            Screen(
                Id("outer"),
                "Outer",
                navigation = listOf(tabs),
                inside = inner,
                opens = over(Screen(Id("dialog"), "Dialog")).opens,
            ),
        )
    }

    @Test
    fun menus() {
        fun item(id: String, vararg menu: Action) = Action(Id(id), id, menu = menu.asList())
        fun rows(vararg menu: Action) = group(GroupKind.List, item("owner", *menu))
        fun over(kind: PresentationKind, content: Group) =
            Screen(
                Id("outer"),
                "Outer",
                opens = Presentation(kind, Screen(Id("over"), "Over", content = listOf(content))),
            )
        val deep = rows(item("item"), item("more", item("deep")))
        count(0, over(PresentationKind.Sheet, deep))
        count(1, over(PresentationKind.Dialog, deep))
        count(1, outer(content = rows(item("more", item("deep", item("deeper"))))))
        count(2, outer(content = rows(item("owner", item("owner"), item(" ")))))
    }

    @Test
    fun faultsInside() {
        val list = group(GroupKind.List, pick(" ", true))
        val inside = Screen(Id("inner"), "Inner", header = listOf(list))
        count(3, outer(navigation = listOf(tabs), inside = inside))
    }
}
