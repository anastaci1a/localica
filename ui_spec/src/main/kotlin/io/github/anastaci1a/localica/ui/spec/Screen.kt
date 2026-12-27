package io.github.anastaci1a.localica.ui.spec

/** Names one thing. The same id is the same thing wherever it is shown (P4.1). */
@JvmInline value class Id(val value: String)

/** A picture the app supplies, named by its drawable resource number. See docs/ui_spec.md. */
@JvmInline value class Icon(val resource: Int)

/**
 * One screen: its name and what each of its areas holds. A screen with a tab bar as its
 * [navigation] shows the screen inside that, and holds nothing else. Its own title is then not
 * shown. What it [opens] lies over it for as long as it is described (P3.1). See docs/ui_spec.md.
 */
class Screen(
    val id: Id,
    val title: String,
    val header: List<Toolbar> = emptyList(),
    val content: List<Group> = emptyList(),
    val navigation: TabBar? = null,
    val opens: Presentation? = null,
)

/**
 * A screen that lies open over the screen that names it. A tap beside it and Back report
 * [Dismissed] with the id of [shows], and the app decides. See docs/ui_spec.md.
 */
sealed class Presentation(val shows: Screen)

/**
 * A large one. It grows from the element called [source] and shrinks back into it; without one it
 * appears where it rests (P7.1).
 */
class Sheet(shows: Screen, val source: Id? = null) : Presentation(shows)

/** A small one. It continues nothing, so it has no source and appears where it rests (P4.4). */
class Dialog(shows: Screen) : Presentation(shows)

/**
 * Elements that belong together. The case decides how they look (P1.3) and what they can be. See
 * docs/ui_spec.md.
 */
sealed interface Group {
    val id: Id
    val elements: List<Element>
    val title: String?
}

/**
 * A list. [elements] is asked for its size and for one element at a time, by place, so it may be
 * any list, however long. With [columns] they are tiles, so many side by side, and rows while that
 * is 1. See docs/ui_spec.md.
 */
class ElementList(
    override val id: Id,
    override val elements: List<Element>,
    override val title: String? = null,
    val columns: Live<Int>? = null,
) : Group

/** A toolbar, which holds only actions. See docs/ui_spec.md. */
class Toolbar(
    override val id: Id,
    override val elements: List<Action>,
    override val title: String? = null,
) : Group

/** A tab bar, with the screen of the chosen tab [inside]. See docs/ui_spec.md. */
class TabBar(override val id: Id, override val elements: List<Pick>, val inside: Screen) : Group {
    override val title = null
}
