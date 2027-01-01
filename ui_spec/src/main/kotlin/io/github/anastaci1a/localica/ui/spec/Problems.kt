package io.github.anastaci1a.localica.ui.spec

/**
 * Everything in [screen] that the types cannot rule out, one sentence each. Empty means the screen
 * is well formed. An app runs it in a test over each of its screens. See docs/ui_spec.md for the
 * rules.
 */
fun problems(screen: Screen): List<String> = buildList {
    val pages = generateSequence(screen) { it.navigation?.inside }.toList()
    val opened = generateSequence(pages.last().opens) { it.shows.opens }.toList()
    val screens = pages + opened.map { it.shows }
    val groups = screens.flatMap {
        it.header + it.content + it.floats + listOfNotNull(it.navigation)
    }
    val items = groups.flatMap { it.elements }.filterIsInstance<Action>().flatMap { it.menu }
    val last =
        items.flatMap { it.menu } +
            listOfNotNull(screen.notice?.action) +
            opened.mapNotNull { it.confirm }
    val elements = groups.flatMap { it.elements } + items + last
    val titles =
        screens.map { it.id to it.title } + listOfNotNull(screen.notice?.run { id to title })
    val ids = titles.map { it.first } + groups.map { it.id } + elements.map { it.id }

    for ((id, count) in ids.groupingBy { it }.eachCount()) {
        rule(count == 1, "The id ${id.value} is used $count times.")
    }
    for ((id, title) in titles) rule(title.isNotBlank(), "The title of ${id.value} is blank.")
    for (element in elements) {
        val words = listOf(element.label) + (element as? Choice)?.options.orEmpty()
        rule(words.none { it.isBlank() }, "A label of ${element.id.value} is blank.")
    }
    for (group in groups.filterIsInstance<PageGroup>()) {
        rule(group.elements.none { it is Pick }, "The group ${group.id.value} holds a pick.")
        rule(
            group.elements.withIndex().all { (at, element) -> group.idAt(at) == element.id },
            "The group ${group.id.value} says another id than its element has.",
        )
    }
    for (bar in groups.filterIsInstance<TabBar>()) {
        val chosen = bar.elements.count { it.selected }
        rule(chosen == 1, "The tab bar ${bar.id.value} has $chosen selected picks.")
    }
    for (each in pages.dropLast(1)) {
        val name = each.id.value
        rule(each.opens == null, "The screen $name opens something beside the screen inside it.")
    }
    for (each in screens.drop(1)) {
        val name = each.id.value
        rule(each.notice == null, "The screen $name holds a notice, which only the outermost may.")
    }
    for (item in last) {
        rule(item.menu.isEmpty(), "The action ${item.id.value} has a menu, which is one too deep.")
    }
    for (action in elements.filterIsInstance<Action>()) {
        val menu = action.menu
        rule(
            menu.all { it.image is Icon } || menu.all { it.image == null },
            "The menu of ${action.id.value} needs an icon for every item or for none.",
        )
    }
    for (each in opened) opened(each)
    for (each in screens) areas(each)
}

private fun MutableList<String>.rule(holds: Boolean, problem: String) {
    if (!holds) add(problem)
}

/** The rules for a screen that another opens. */
private fun MutableList<String>.opened(each: Presentation) {
    val shows = each.shows
    val name = shows.id.value
    if (each is Further) return rule(shows.navigation == null, "The page $name has a tab bar.")
    val next = shows.opens
    val sheet = each is Sheet
    val confirm = each.confirm?.role
    val elements = shows.content.flatMap { it.elements }
    rule(
        (shows.header + shows.floats).isEmpty() && shows.navigation == null,
        "The opened screen $name holds more than content.",
    )
    rule(
        next == null || (sheet && next is Dialog),
        "The opened screen $name opens something, which only a sheet may, and only a dialog.",
    )
    rule(
        sheet || elements.none { it is Choice || it is Action && it.menu.any() },
        "An element in the dialog $name has a menu.",
    )
    rule(!each.cancel.isNullOrBlank(), "What cancels the opened screen $name has no name.")
    rule(
        confirm != Role.Normal && !(sheet && confirm == Role.Destructive),
        "What confirms the opened screen $name is not primary, or destroys from a sheet.",
    )
    rule(
        elements.none { it is Action && it.role == Role.Primary },
        "The opened screen $name holds a primary action, which only confirms it.",
    )
}

/** The rules for what each area of a screen holds. */
private fun MutableList<String>.areas(each: Screen) {
    val name = each.id.value
    rule(
        each.content.count { it is ElementList && it.columns != null } <= 1,
        "The screen $name has columns in more than a single list.",
    )
    rule(
        each.navigation == null || (each.header + each.content).isEmpty(),
        "The screen $name has a header or content beside the screen inside it.",
    )
}
