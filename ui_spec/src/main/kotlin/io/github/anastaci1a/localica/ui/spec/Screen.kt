package io.github.anastaci1a.localica.ui.spec

/** Names one thing. The same id is the same thing wherever it is shown (P4.1). */
@JvmInline value class Id(val value: String)

/** A picture the app supplies, named by its drawable resource number. See docs/ui_spec.md. */
@JvmInline value class Icon(val resource: Int)

/**
 * One screen: its name and what each of its areas holds. A screen with a tab bar in its navigation
 * shows the chosen tab's screen [inside], and holds nothing else. Its own title is then not shown.
 * See docs/ui_spec.md.
 */
class Screen(
    val id: Id,
    val title: String,
    val header: List<Group> = emptyList(),
    val content: List<Group> = emptyList(),
    val navigation: List<Group> = emptyList(),
    val inside: Screen? = null,
)

/**
 * Elements that belong together. The kind decides how they look (P1.3). [elements] is asked for its
 * size and for one element at a time, by place, so it may be any list, however long. A list with
 * [columns] shows them as tiles, so many side by side, and as rows while that is 1. See
 * docs/ui_spec.md.
 */
class Group(
    val id: Id,
    val kind: GroupKind,
    val elements: List<Element>,
    val title: String? = null,
    val columns: Live<Int>? = null,
)

/** What a group is. See docs/ui_spec.md. */
enum class GroupKind {
    List,
    Toolbar,
    TabBar,
}
