package io.github.anastaci1a.localica.ui.spec

/** Names one thing. The same id is the same thing wherever it is shown (P4.1). */
@JvmInline value class Id(val value: String)

/** What an action shows beside its words. */
sealed interface Image

/** An icon, named by what it means. The skin or the app draws it. See docs/ui_spec.md. */
@JvmInline value class Icon(val name: String) : Image

/**
 * A picture that the app reads when it is asked for, such as a cover. Only the app understands its
 * [name], and one that changes gets a new name. [preview] is a color for its place while it is
 * read, as ARGB: a part of what the picture is, as its pixels are. See docs/ui_spec.md.
 */
data class Picture(val name: String, val preview: Int? = null) : Image

/**
 * One screen: its name and what each of its areas holds. What [floats] stays in front of the
 * [content] while that scrolls. A screen with a tab bar as its [navigation] shows the screen inside
 * that, and holds only what floats on every tab. Its own title is then not shown. What it [opens]
 * lies over it, or takes its place, for as long as it is described (P3.1). The [notice] of the
 * outermost screen lies over everything. See docs/ui_spec.md.
 */
class Screen(
    val id: Id,
    val title: String,
    val header: List<Toolbar> = emptyList(),
    val content: List<PageGroup> = emptyList(),
    val navigation: TabBar? = null,
    val floats: List<PageGroup> = emptyList(),
    val opens: Presentation? = null,
    val notice: Notice? = null,
)

/**
 * A few words that something worked, and the one [action] that takes it back (P4.5, P7.4). If it
 * [answers], a tap on the words reports [Tapped] with its [id]. It is to go at [Dismissed]. One
 * with another id is another notice, with its own time. See docs/ui_spec.md.
 */
class Notice(
    val id: Id,
    val title: String,
    val action: Action? = null,
    val answers: Boolean = false,
)

/**
 * A screen that is open over the screen that names it. Whatever asks it to close reports
 * [Dismissed] with the id of [shows], and the app decides. What does so in the screen itself is
 * called [cancel], and [confirm] is the main action there. See docs/ui_spec.md.
 */
sealed class Presentation(
    val shows: Screen,
    val cancel: String? = null,
    val confirm: Action? = null,
)

/** A large one. */
class Sheet(shows: Screen, cancel: String, confirm: Action? = null) :
    Presentation(shows, cancel, confirm)

/** A small one. */
class Dialog(shows: Screen, cancel: String, confirm: Action? = null) :
    Presentation(shows, cancel, confirm)

/** A further page, in the place of the screen that names it. It may open the next. */
class Further(shows: Screen) : Presentation(shows)

/**
 * Elements that belong together. The case decides how they look (P1.3) and what they can be. See
 * docs/ui_spec.md.
 */
sealed interface Group {
    val id: Id
    val elements: List<Element>
    val title: String?

    /** The id of the element at a place. */
    val idAt: (Int) -> Id
        get() = { elements[it].id }
}

/** A group that a page can hold: any but a tab bar. */
sealed interface PageGroup : Group

/**
 * A list. [elements] is asked for its size and for one element at a time, by place, so it may be
 * any list, however long. One that builds its elements also gives [idAt], which builds none. With
 * [columns] they are tiles, so many side by side, and rows while that is 1. See docs/ui_spec.md.
 */
class ElementList(
    override val id: Id,
    override val elements: List<Element>,
    override val title: String? = null,
    val columns: Live<Int>? = null,
    override val idAt: (Int) -> Id = { elements[it].id },
) : PageGroup

/** Rows that belong together, as in settings, and a [description] of them. See docs/ui_spec.md. */
class Section(
    override val id: Id,
    override val elements: List<Element>,
    override val title: String? = null,
    val description: String? = null,
) : PageGroup

/** A toolbar, which holds only actions. See docs/ui_spec.md. */
class Toolbar(
    override val id: Id,
    override val elements: List<Action>,
    override val title: String? = null,
) : PageGroup

/** A tab bar, with the screen of the chosen tab [inside]. See docs/ui_spec.md. */
class TabBar(override val id: Id, override val elements: List<Pick>, val inside: Screen) : Group {
    override val title = null
}
