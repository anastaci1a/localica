package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Image
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar

private fun Modifier.head(skin: Skin) = padding(skin.spacing.edge).semantics { heading() }

/** Compose keeps seven elements of each type to use them again. So many types keep a window. */
private const val TYPES = 3

/**
 * The title and the groups of [screen] on [surface], as rows or as tiles, scrolled as [list] says:
 * the page, and each thing that opens. It leaves [room] around them, and [top] stands in for the
 * title. While it [passes], no line in view stays.
 */
@Composable
internal fun Page(
    screen: Screen,
    list: LazyGridState,
    stage: Stage,
    room: PaddingValues,
    modifier: Modifier = Modifier,
    passes: () -> Boolean = { false },
    surface: Material = stage.skin.materials.content,
    top: (@Composable () -> Unit)? = null,
) {
    val skin = stage.skin
    val title = Lettering(skin.text.title, skin.colors.text)
    val heading = Lettering(skin.text.heading, skin.colors.quiet)
    // Derived, so a finger on a slider lays the page out only when it changes the number.
    val columns by
        remember(screen) {
            derivedStateOf {
                screen.content
                    .firstNotNullOfOrNull { (it as? ElementList)?.columns }
                    ?.now(stage.live) ?: 1
            }
        }
    fun <T> move() = skin.motion.move<T>()
    val arrival = arrival(list, skin, stage.appearance, passes)
    val own = remember(stage, arrival) { stage.copy(arrival = arrival) }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier.filtered(arrival),
        list,
        contentPadding = room,
    ) {
        fun line(key: Any, content: @Composable (Modifier) -> Unit) =
            item(key, { GridItemSpan(maxLineSpan) }) {
                content(Modifier.animateItem(move(), move(), move()))
            }
        // Not the id alone, which in a submenu is also that of its first row.
        line(screen.id.value to null) {
            if (top != null) top() else Words(screen.title, title, stage.appearance, it.head(skin))
        }
        for (group in screen.content) {
            group.title?.let { words ->
                line(group.id.value) {
                    Words(words, heading, stage.appearance, it.head(skin))
                }
            }
            if (group is Toolbar) {
                line(group.id.value to GroupKind.Toolbar) {
                    Box(it.padding(horizontal = skin.spacing.edge)) { Strip(group, surface, own) }
                }
            } else {
                val tile = columns > 1 && (group as? ElementList)?.columns != null
                // Compose asks for the keys a few hundred places around what is in view:
                // RendererTest.
                items(
                    group.elements.size,
                    { group.elements[it].id.value },
                    { GridItemSpan(if (tile) 1 else maxLineSpan) },
                    { it % TYPES },
                ) {
                    val place = Context(GroupKind.List, surface, tile = tile)
                    val moves = Modifier.animateItem(move(), move(), move())
                    if (own.opens == null && (group.elements[it] as Action).menu.isNotEmpty())
                        Submenu(group, it, place, own, moves)
                    else ElementView(group, it, place, own, moves)
                }
            }
        }
    }
}

/**
 * A toolbar or a tab bar on [surface]. What does not fit continues on the next line, and tabs share
 * the width.
 */
@Composable
internal fun Strip(group: Group, surface: Material, stage: Stage) {
    val gap = Arrangement.spacedBy(stage.skin.spacing.gap)
    FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
        val (kind, share) =
            if (group is TabBar) GroupKind.TabBar to Modifier.weight(1f)
            else GroupKind.Toolbar to Modifier
        for (at in group.elements.indices) {
            key(group.elements[at].id) {
                Box(share, propagateMinConstraints = true) {
                    ElementView(group, at, Context(kind, surface), stage)
                }
            }
        }
    }
}

/**
 * The row of a menu that leads into a submenu, or back if [group] is that submenu. Its mark lies in
 * the edge, at the end or at the start, so it moves nothing. A screen reader says the same.
 */
@Composable
private fun Submenu(group: Group, at: Int, place: Context, stage: Stage, modifier: Modifier) {
    val action = group.elements[at] as Action
    val back = action.id == group.id
    val leads = {
        stage.onEvent(Tapped(action.id))
        true
    }
    val mark =
        stage.skin.recipe(
            Kind.SubmenuMark,
            place.copy(role = action.role, enabled = action.enabled, selected = back),
        )
    Box(modifier, if (back) Alignment.CenterStart else Alignment.CenterEnd) {
        val says = Modifier.semantics {
            if (back) collapse(action = leads) else expand(action = leads)
        }
        ElementView(group, at, place, stage, says)
        Box(Modifier.surface(mark, stage.appearance).size(stage.skin.spacing.edge))
    }
}

/**
 * The element [at] a place of [group] as its recipe in [place] says: its surface, what it answers,
 * its parts and its control.
 */
@Composable
private fun ElementView(
    group: Group,
    at: Int,
    place: Context,
    stage: Stage,
    modifier: Modifier = Modifier,
) {
    val skin = stage.skin
    val appearance = stage.appearance
    val element = group.elements[at].now(stage.live)
    val (kind, context) =
        when (element) {
            is Action -> Kind.Action to place.copy(role = element.role, enabled = element.enabled)
            is Switch ->
                Kind.Switch to
                    place.copy(
                        enabled = element.enabled,
                        selected = Live(element) { it }.now(stage.live),
                    )
            is Pick -> Kind.Pick to place.copy(selected = element.selected)
            is Slider -> Kind.Slider to place.copy(enabled = element.enabled, sort = element.sort)
            is Text -> Kind.Text to place
            is Following -> return
        }
    val recipe = skin.recipe(kind, context)
    val parts = recipe.parts ?: return
    val touch = (recipe.material ?: place.surface).touch(appearance)
    val box =
        modifier
            .surface(recipe, appearance)
            .onPlaced { stage.places[element.id] = it }
            .answers(element, touch, stage.onEvent) {
                stage.opens?.invoke(it, group.id, at) ?: stage.onEvent(Tapped(it.id))
            }
            .heightIn(skin.spacing.touch)
            .padding(skin.spacing.edge, skin.spacing.gap)
    DisposableEffect(element.id) { onDispose { stage.places -= element.id } }
    if (parts.flow == Flow.Stack) {
        Column(box, Arrangement.Center) {
            Parts(element, parts, Modifier, stage)
            Control(element, context, stage)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            val rest = Modifier.weight(1f, fill = context.container == GroupKind.List)
            Parts(element, parts, rest, stage)
            Control(element, context, stage)
        }
    }
}

/**
 * What a finger and a screen reader can do with [element], a drag aside. A tap on an action with a
 * menu [opens] it and reports nothing.
 */
private fun Modifier.answers(
    element: Element,
    touch: Indication,
    onEvent: (Event) -> Unit,
    opens: (Action) -> Unit,
): Modifier =
    when (element) {
        is Action ->
            clickable(null, touch, element.enabled, role = Role.Button) {
                if (element.menu.isEmpty()) onEvent(Tapped(element.id)) else opens(element)
            }
        is Switch ->
            toggleable(element.selected, null, touch, element.enabled, Role.Switch) {
                onEvent(Switched(element.id, it))
            }
        is Pick ->
            selectable(element.selected, null, touch, role = Role.Tab) {
                onEvent(Tapped(element.id))
            }
        is Slider ->
            progressSemantics(element.value, steps = maxOf(element.steps - 1, 0)).semantics {
                if (!element.enabled) disabled()
                setProgress { element.setTo(it)?.let(onEvent) != null }
            }
        else -> this
    }

/**
 * What [element] shows inside its surface: its image and its words. [modifier] is for the words.
 */
@Composable
private fun Parts(element: Element, layout: Layout, modifier: Modifier, stage: Stage) {
    val skin = stage.skin
    val appearance = stage.appearance
    val action = element as? Action
    val image = action?.image
    val alone = image is Icon && layout.flow == Flow.Icon
    val subtitle = action?.subtitle ?: (element as? Switch)?.subtitle
    @Composable
    fun part(words: String, lettering: Lettering) =
        Words(words, lettering, appearance, Modifier.barred(element.id, image, stage))
    when (image) {
        is Icon ->
            Image(
                stage.icons.getOrPut(image) { painterResource(image.resource) },
                contentDescription = if (alone) element.label else null,
                Modifier.requiredSize(skin.spacing.icon),
                colorFilter = ColorFilter.tint(layout.title.color.at(appearance.tone)),
            )
        is Picture ->
            PictureView(
                image,
                remember(image, stage.pictures, stage.arrival) {
                    Cover(stage.arrival, element.id.value, stage.pictures.kept(image))
                },
                stage.pictures,
                image.preview?.let(::Color) ?: skin.colors.fill.at(appearance.tone),
                if (layout.flow == Flow.Stack) Modifier.fillMaxWidth().aspectRatio(1f)
                else Modifier.requiredSize(skin.spacing.picture),
            )
        null -> Unit
    }
    if (alone) return
    Column(modifier) {
        part(element.label, layout.title)
        subtitle?.let { part(it, layout.quiet) }
    }
    action?.detail?.let { part(it, layout.quiet) }
}

/**
 * Lays a bar over words of the element [id] until the page lets them in. Only a page that opens
 * hides words, and only beside an [image] that it has to wait for.
 */
@Composable
private fun Modifier.barred(id: Id, image: Image?, stage: Stage): Modifier {
    val cover =
        remember(stage.arrival) {
            val waits =
                stage.arrival.opens && image is Picture && stage.pictures.kept(image) == null
            if (waits) Cover(stage.arrival, id.value, null) else null
        } ?: return this
    LaunchedEffect(cover) { cover.arrives() }
    return covered(
        cover,
        stage.skin.shapes.control,
        stage.skin.colors.fill.at(stage.appearance.tone),
    )
}

/** [words] in the color of the phone's tone. */
@Composable
private fun Words(
    words: String,
    lettering: Lettering,
    appearance: Appearance,
    modifier: Modifier = Modifier,
) {
    BasicText(words, modifier, lettering.style.copy(color = lettering.color.at(appearance.tone)))
}
