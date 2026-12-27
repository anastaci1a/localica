package io.github.anastaci1a.localica.ui.spec

/**
 * Everything in [screen] that the types cannot rule out, one sentence each. Empty means the screen
 * is well formed. An app runs it in a test over each of its screens. See docs/ui_spec.md for the
 * rules.
 */
fun problems(screen: Screen): List<String> = buildList {
    fun rule(holds: Boolean, problem: String) {
        if (!holds) add(problem)
    }
    val screens = generateSequence(screen, Screen::inside).toList()
    val groups = screens.flatMap { it.header + it.content + it.navigation }
    val elements = groups.flatMap { it.elements }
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
    for (each in screens) {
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
}
