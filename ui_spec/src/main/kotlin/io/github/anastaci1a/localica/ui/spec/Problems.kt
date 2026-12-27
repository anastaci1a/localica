package io.github.anastaci1a.localica.ui.spec

/**
 * Everything in [screen] that the types cannot rule out, one sentence each. Empty means the screen
 * is well formed. An app runs it in a test over each of its screens. See docs/ui_spec.md for the
 * rules.
 */
fun problems(screen: Screen): List<String> = buildList {
    val pages = generateSequence(screen, Screen::inside).toList()
    val opened = generateSequence(pages.last().opens) { it.shows.opens }.toList()
    val screens = pages + opened.map { it.shows }
    val groups = screens.flatMap { it.header + it.content + it.navigation }
    val items = groups.flatMap { it.elements }.filterIsInstance<Action>().flatMap { it.menu }
    val last = items.flatMap { it.menu }
    val elements = groups.flatMap { it.elements } + items + last
    val ids = screens.map { it.id } + groups.map { it.id } + elements.map { it.id }

    for ((id, count) in ids.groupingBy { it }.eachCount()) {
        rule(count == 1, "The id ${id.value} is used $count times.")
    }
    for (element in elements) {
        rule(element.label.isNotBlank(), "The label of ${element.id.value} is blank.")
    }
    for (group in groups) {
        val name = group.id.value
        val picks = group.elements.filterIsInstance<Pick>()
        when (group.kind) {
            GroupKind.List -> rule(picks.isEmpty(), "The list $name holds a pick.")
            GroupKind.Toolbar ->
                rule(
                    group.elements.all { it is Action },
                    "The toolbar $name holds more than actions.",
                )
            GroupKind.TabBar ->
                rule(
                    picks.size == group.elements.size && picks.count { it.selected } == 1,
                    "The tab bar $name does not hold only picks with exactly one selected.",
                )
        }
    }
    for (each in pages.dropLast(1)) {
        val name = each.id.value
        rule(each.opens == null, "The screen $name opens something beside the screen inside it.")
    }
    for (item in last) {
        rule(item.menu.isEmpty(), "The item ${item.id.value} of a submenu has a menu.")
    }
    for (each in opened) opened(each)
    for (each in screens) areas(each)
}

private fun MutableList<String>.rule(holds: Boolean, problem: String) {
    if (!holds) add(problem)
}

/** The rules for a screen that lies open over another. */
private fun MutableList<String>.opened(each: Presentation) {
    val shows = each.shows
    val name = shows.id.value
    val next = shows.opens?.kind
    val sheet = each.kind == PresentationKind.Sheet
    rule(
        shows.header.isEmpty() && shows.navigation.isEmpty() && shows.inside == null,
        "The opened screen $name holds more than content.",
    )
    rule(
        next == null || (sheet && next == PresentationKind.Dialog),
        "The opened screen $name opens something, which only a sheet may, and only a dialog.",
    )
    rule(
        sheet || shows.content.flatMap { it.elements }.none { it is Action && it.menu.any() },
        "An action in the dialog $name has a menu.",
    )
}

/** The rules for what each area of a screen holds. */
private fun MutableList<String>.areas(each: Screen) {
    val name = each.id.value
    val tabBars = each.navigation.count { it.kind == GroupKind.TabBar }
    rule(
        each.header.all { it.kind == GroupKind.Toolbar },
        "The header of $name holds more than toolbars.",
    )
    rule(
        each.content.none { it.kind == GroupKind.TabBar },
        "The content of $name holds a tab bar.",
    )
    rule(
        each.navigation.size == tabBars && tabBars <= 1,
        "The navigation of $name holds more than a single tab bar.",
    )
    rule(
        each.content.count { it.columns != null } <= 1,
        "The screen $name has columns in more than a single list.",
    )
    rule(
        (tabBars > 0) == (each.inside != null),
        "The screen $name has a tab bar or a screen inside, but not both.",
    )
    rule(
        each.inside == null || (each.header + each.content).isEmpty(),
        "The screen $name has a header or content beside the screen inside it.",
    )
}
