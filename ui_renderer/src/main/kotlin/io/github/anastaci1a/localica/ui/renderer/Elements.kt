package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Buttons
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Following
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.Icon
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Image
import io.github.anastaci1a.localica.ui.spec.Live
import io.github.anastaci1a.localica.ui.spec.Pick
import io.github.anastaci1a.localica.ui.spec.Picture
import io.github.anastaci1a.localica.ui.spec.Slider
import io.github.anastaci1a.localica.ui.spec.Switch
import io.github.anastaci1a.localica.ui.spec.Switched
import io.github.anastaci1a.localica.ui.spec.TabBar
import io.github.anastaci1a.localica.ui.spec.Tapped
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar

/** The places of buttons, cut into surfaces: each that is [alone], and each run between them. */
internal fun pieces(alone: List<Boolean>): List<IntRange> {
    val starts = alone.indices.filter { it == 0 || alone[it] || alone[it - 1] }
    return starts.zip(starts.drop(1) + alone.size) { from, next -> from until next }
}

/**
 * The buttons of [group] on [floor], set out as [buttons] says. On the page, one whose recipe has a
 * material lies on that alone, and the others next to each other share a surface. The group goes to
 * the next line as a whole, and breaks only if it is wider than its room.
 */
@Composable
internal fun Pieces(group: Toolbar, floor: Material, buttons: Buttons, stage: Stage) {
    val skin = stage.skin
    val floats = floor == skin.materials.content
    val recipe =
        if (floats) skin.recipe(Kind.Float, Context(GroupKind.Toolbar, floor)) else Recipe()
    val place = Context(GroupKind.Toolbar, recipe.material ?: floor, floats = floats)
    val alone =
        group.elements.map {
            val own = place.copy(role = it.role, icon = it.image is Icon)
            skin.recipe(Kind.Action, own).material != null
        }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(buttons.apart),
        verticalArrangement = Arrangement.spacedBy(buttons.apart),
    ) {
        for (piece in pieces(alone)) {
            val first = group.elements[piece.first]
            key(first.id) {
                val side =
                    if (piece.first < piece.last) buttons.side
                    else if (first.image is Icon) buttons.alone else skin.spacing.edge
                val own =
                    remember(stage, side) { stage.copy(button = DpSize(side, buttons.height)) }
                // A lower button takes a finger as far as this room, as Compose has it.
                val room = Modifier.heightIn(skin.spacing.touch).wrapContentHeight()
                val surface =
                    if (alone[piece.first]) room else room.surface(recipe, stage.appearance)
                FlowRow(
                    // The page gets no touch through it (P6.5).
                    surface.pointerInput(Unit) {},
                    Arrangement.spacedBy(buttons.gap),
                    Arrangement.spacedBy(skin.spacing.gap),
                ) {
                    for (at in piece) key(group.elements[at].id) {
                        ElementView(group, at, place, own)
                    }
                }
            }
        }
    }
}

/**
 * The element [at] a place of [group] as its recipe in [place] says: its surface, what it answers,
 * its parts and its control. In a line [before] and [after] stand at its ends. The [first] and the
 * [last] of a thing that opened keep the stage's room above and below their letters.
 */
@Composable
internal fun ElementView(
    group: Group,
    at: Int,
    place: Context,
    stage: Stage,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    before: @Composable () -> Unit = {},
    after: @Composable () -> Unit = {},
) {
    val skin = stage.skin
    val appearance = stage.appearance
    val element = group.elements[at].now(stage.live)
    val (kind, context) =
        when (element) {
            is Action ->
                Kind.Action to
                    place.copy(
                        role = element.role,
                        enabled = element.enabled,
                        icon = element.image is Icon,
                    )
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
    // Only a notice has texts and a first row, its words, which look the same if they answer.
    val parts = stage.texts?.takeIf { first || element is Text } ?: recipe.parts ?: return
    val touch = (recipe.material ?: place.surface).touch(appearance)
    val tap = remember { mutableStateOf<PressInteraction.Press?>(null) }
    val box =
        modifier
            .surface(recipe, appearance)
            .onPlaced(stage.placed(element.id))
            .answers(element, touch, tap, stage.onEvent) {
                stage.opens?.invoke(it, group.id, at) ?: stage.onEvent(Tapped(it.id))
            }
            .room(element, place.container, stage, parts.title, first = first, last = last)
    if (parts.flow == Flow.Stack) {
        Column(box, Arrangement.Center) {
            Parts(element, parts, Modifier, stage)
            Control(element, context, stage, tap)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(skin.spacing.gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            // The words of a tab stay on one line, over its edges if they are long.
            val rest =
                if (context.container == GroupKind.TabBar)
                    Modifier.wrapContentWidth(unbounded = true)
                else Modifier.weight(1f, fill = context.container == GroupKind.List)
            before()
            Parts(element, parts, rest, stage)
            Control(element, context, stage, tap)
            after()
        }
    }
}

/**
 * What a finger and a screen reader can do with [element], a drag aside. A tap on an action with a
 * menu [opens] it and reports nothing, and a quick one on a switch is kept in [tap].
 */
private fun Modifier.answers(
    element: Element,
    touch: Indication,
    tap: MutableState<PressInteraction.Press?>,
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
                .keeping(tap)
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
    // As wide as its row, so that a skin can center it.
    val width = if (layout == stage.texts) Modifier.fillMaxWidth() else Modifier
    @Composable
    fun part(words: String, lettering: Lettering) =
        Words(words, lettering, appearance, width.barred(element.id, image, stage))
    when (image) {
        is Icon -> {
            val named = Modifier.semantics { if (alone) contentDescription = element.label }
            Drawn(image, layout.title.color, stage, named)
        }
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

/** [words] as a title, with the room to their sides and below, which is less in what opens. */
@Composable
internal fun Title(words: String, lettering: Lettering, stage: Stage, modifier: Modifier) {
    val below = stage.skin.spacing.run { if (stage.texts == null) edge else gap }
    val room = lettering.room ?: Modifier.padding(stage.room, 0.dp, stage.room, below)
    Words(words, lettering, stage.appearance, modifier.then(room).semantics { heading() })
}

/** An [icon] in the [color] of its tone, which is read only while it is drawn. */
@Composable
private fun Drawn(icon: Icon, color: Shade, stage: Stage, modifier: Modifier) {
    val painter = stage.painter(icon)
    Spacer(
        modifier.requiredSize(stage.skin.spacing.icon).drawBehind {
            val tint = ColorFilter.tint(color.at(stage.appearance.tone))
            with(painter) { draw(size, colorFilter = tint) }
        }
    )
}

/** [words] in the color of their tone, which is read only while they are drawn. */
@Composable
internal fun Words(
    words: String,
    lettering: Lettering,
    appearance: Appearance,
    modifier: Modifier = Modifier,
) {
    BasicText(
        words,
        modifier,
        lettering.style,
        color = { lettering.color.at(appearance.tone) },
    )
}
