package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.Indication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Layout
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Choice
import io.github.anastaci1a.localica.ui.spec.Element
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
import kotlin.math.ceil

/**
 * The element [at] a place of [group] as its recipe in [place] says: its surface, what it answers,
 * its parts and its control. In a line [before] and [after] stand at its ends, and all are [gap]
 * apart. The [first] and the [last] of a thing that opened keep the stage's room above and below
 * their letters.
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
    gap: Dp = stage.skin.spacing.gap,
    before: @Composable () -> Unit = {},
    after: @Composable () -> Unit = {},
) {
    val skin = stage.skin
    val element = group.elements[at].now(stage.live)
    val (kind, context) = element.asked(place, stage.live) ?: return
    val recipe = skin.recipe(kind, context)
    // Only a notice has texts and a first row, its words, which look the same if they answer.
    val parts = stage.texts?.takeIf { first || element is Text } ?: recipe.parts ?: return
    val lined = place.container == GroupKind.Section && at < group.elements.lastIndex
    val room = Modifier.room(element, place, stage, parts.title, first = first, last = last)
    // The gaps between tiles are not their own, so no finger there is for them.
    val (around, inside) = if (place.tile) room to Modifier else Modifier to room
    val box =
        modifier
            .run { if (lined) lined(place, (element as? Action)?.image, stage) else this }
            .placed(element, place.container, stage)
            .then(around)
            .bears(element, recipe, place, stage)
            .answers(element, recipe.material, place.container, stage) {
                stage.opens(it, group.id, at)
            }
            .then(inside)
    val more = if (place.container == GroupKind.Section) skin.spacing.run { row - gap } else 0.dp
    val words = Modifier.padding(vertical = more)
    if (parts.flow == Flow.Stack) {
        Column(box, Arrangement.Center) {
            Parts(group, element, parts, context, stage, words)
            End(element, parts.quiet, context, stage)
        }
    } else {
        Row(
            box,
            Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            // The words of a tab stay on one line, over its edges if they are long.
            val rest =
                if (context.container == GroupKind.TabBar)
                    Modifier.wrapContentWidth(unbounded = true)
                else words.weight(1f, fill = context.container != GroupKind.Toolbar)
            before()
            Parts(group, element, parts, context, stage, rest)
            End(element, parts.quiet, context, stage)
            after()
        }
    }
}

/** What the skin is asked with for this element in [place], or null if it follows a control. */
internal fun Element.asked(place: Context, live: Map<Id, Float>): Pair<Kind, Context>? {
    val element = this
    return when (element) {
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
                    selected = Live(element) { it }.now(live),
                )
        is Pick -> Kind.Pick to place.copy(selected = element.selected)
        is Choice -> Kind.Choice to place.copy(enabled = element.enabled)
        is Slider -> Kind.Slider to place.copy(enabled = element.enabled, sort = element.sort)
        is Text -> Kind.Text to place
        is Following -> null
    }
}

/**
 * A line of one pixel below a row in [place], from where its words begin beside its [image] to the
 * room at the end.
 */
private fun Modifier.lined(place: Context, image: Image?, stage: Stage): Modifier {
    val color = stage.skin.recipe(Kind.Line, place).fill ?: return this
    return drawBehind {
        val spacing = stage.skin.spacing
        val before =
            when (image) {
                is Icon -> spacing.icon + spacing.gap
                is Picture -> stage.picture + spacing.gap
                null -> 0.dp
            }
        val start = (stage.room + before).toPx()
        val end = stage.room.toPx()
        val left = if (layoutDirection == LayoutDirection.Ltr) start else end
        drawRect(
            color.at(stage.appearance.tone),
            Offset(left, size.height - 1),
            Size(size.width - start - end, 1f),
        )
    }
}

/**
 * What a finger and a screen reader can do with [element], its control aside. It looks as its
 * [material] says, or what it lies on. A tap on an action with a menu, or on a choice, [opens] it
 * and reports nothing. An action or a pick is one of the goals of the [stage], if it has any.
 */
@Composable
private fun Modifier.answers(
    element: Element,
    material: Material?,
    container: GroupKind,
    stage: Stage,
    opens: (Element) -> Unit,
): Modifier {
    val touch = (material ?: stage.surface).touch(stage.appearance)
    val taps = { stage.onEvent(Tapped(element.id)) }
    return when (element) {
        is Action -> {
            val does = if (element.menu.isEmpty()) taps else ({ opens(element) })
            goal(stage, material, element.enabled, does) { source, look ->
                clickable(source, look, element.enabled, role = Role.Button, onClick = does)
            }
        }
        is Switch ->
            toggleable(element.selected, null, touch, element.enabled, Role.Switch) {
                    stage.onEvent(Switched(element.id, it))
                }
                // Only the switch itself takes a finger. The row is for a screen reader and a
                // keyboard.
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
        is Pick -> {
            val role = if (container == GroupKind.TabBar) Role.Tab else Role.RadioButton
            goal(stage, material, enabled = true, taps) { source, look ->
                selectable(element.selected, source, look, role = role, onClick = taps)
            }
        }
        is Choice ->
            clickable(null, touch, element.enabled, role = Role.DropdownList) { opens(element) }
        is Slider ->
            progressSemantics(element.value, steps = maxOf(element.steps - 1, 0)).semantics {
                if (!element.enabled) disabled()
                setProgress { element.setTo(it)?.let(stage.onEvent) != null }
            }
        else -> this
    }
}

/**
 * What [answers] a tap [does] this, and is one of the goals of a finger on the [stage], if there
 * are any, in the look they share if it has no [material] of its own. Where that yields only the
 * look of a touch is left, which goes out in its time.
 */
@Composable
private fun Modifier.goal(
    stage: Stage,
    material: Material?,
    enabled: Boolean,
    does: () -> Unit,
    answers: Modifier.(MutableInteractionSource?, Indication?) -> Modifier,
): Modifier {
    val touch = (material ?: stage.surface).touch(stage.appearance)
    val goals = stage.goals
    if (goals == null && stage.on != Kind.Menu) return answers(null, touch)
    val goal = remember { Goal(shared = material == null) }
    val looks = indication(goal.touches, touch)
    val takes = if (stage.yields) looks else looks.answers(goal.touches, null)
    return if (goals == null) takes
    else with(goals) { takes.goal(goal, enabled, stage.yields, does) }
}

/**
 * What [element] of [group] shows inside its surface in this [context]: its image and its words.
 * [modifier] is for the words.
 */
@Composable
private fun Parts(
    group: Group,
    element: Element,
    layout: Layout,
    context: Context,
    stage: Stage,
    modifier: Modifier = Modifier,
) {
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
        Part(words, lettering, group.id, element, stage, modifier = width)
    when (image) {
        is Icon -> {
            val named = Modifier.semantics { if (alone) contentDescription = element.label }
            Drawn(image, layout.title.color, stage, named)
        }
        is Picture -> {
            val (_, shape, line) = skin.recipe(Kind.Picture, context)
            val size =
                if (layout.flow == Flow.Stack) Modifier.fillMaxWidth().aspectRatio(1f)
                else Modifier.requiredSize(stage.picture)
            PictureView(
                image,
                remember(image, stage.pictures, stage.arrival) {
                    Cover(stage.arrival, element.id.value, stage.pictures.kept(image))
                },
                stage.pictures,
                skin.colors.fill.at(appearance.tone),
                shape,
                if (line == null) size
                else size.border(Dp.Hairline, line.at(appearance.tone), shape),
            )
        }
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
 * [words] of [element], under bars until the page lets them in. Only a [group] that opens hides
 * words, and only beside a picture that it has to wait for.
 */
@Composable
private fun Part(
    words: String,
    lettering: Lettering,
    group: Id,
    element: Element,
    stage: Stage,
    modifier: Modifier = Modifier,
) {
    val arrival = stage.arrival
    val cover =
        remember(arrival, group) {
            val picture = (element as? Action)?.image as? Picture
            if (
                group.value in arrival.opens &&
                    picture != null &&
                    stage.pictures.kept(picture) == null
            )
                Cover(arrival, element.id.value, null)
            else null
        } ?: return Words(words, lettering, stage.appearance, modifier)
    LaunchedEffect(cover) { cover.arrives() }
    val fill = stage.skin.colors.fill.at(stage.appearance.tone)
    Words(words, lettering, stage.appearance, modifier.covered(cover, fill), cover)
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
    cover: Cover? = null,
) {
    BasicText(
        words,
        modifier,
        lettering.style,
        // Compose lays words out in a cheaper way if nobody asks for their lines.
        cover?.let { { text: TextLayoutResult -> it.shapes = text.bars() } },
        color = {
            val color = lettering.color.at(appearance.tone)
            // The words are higher than their bars, so they have to fade in too.
            color.copy(alpha = color.alpha * (1 - (cover?.left ?: 0f)))
        },
    )
}

/**
 * [words] whose [look] changes with how [far] they are, from 0 to 1, which can turn round anywhere
 * and is read only while they are measured and drawn. If the look is the same at both ends, they
 * are laid out once. They keep the size they have at 0, as only a layer scales letters evenly, and
 * the lines they have at 1, where they are wider. A screen reader gets what BasicText gives it.
 */
@Composable
internal fun Changing(
    words: String,
    look: (Float) -> TextStyle,
    far: () -> Float,
    color: () -> Color,
    modifier: Modifier,
    lines: Int = Int.MAX_VALUE,
    cut: TextOverflow = TextOverflow.Clip,
) {
    // It keeps what it laid out last.
    val measurer = rememberTextMeasurer()
    var room by remember { mutableStateOf(Constraints()) }
    val (size, line) = look(0f).run { fontSize to lineHeight }
    fun at(far: Float) =
        look(far).copy(fontSize = size, lineHeight = line, textMotion = TextMotion.Animated)
    val last = at(1f)
    val stays = last == at(0f)
    fun laid(room: Constraints): TextLayoutResult {
        val whole = measurer.measure(words, last, cut, maxLines = lines, constraints = room)
        if (stays) return whole
        val broken =
            (0 until whole.lineCount).joinToString("\n") {
                words.substring(whole.getLineStart(it), whole.getLineEnd(it, visibleEnd = true))
            }
        return measurer.measure(broken, at(far()), cut, softWrap = false, constraints = room)
    }
    Layout(
        modifier
            .semantics {
                text = AnnotatedString(words)
                getTextLayoutResult { it.add(laid(room)) }
            }
            .drawBehind { drawText(laid(room), color()) },
        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints,
            ): MeasureResult {
                val size = laid(constraints).size
                return layout(size.width, size.height) { room = constraints }
            }

            // As narrow as the longest word, as BasicText: a row breaks by it.
            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int,
            ) = ceil(measurer.measure(words, last).multiParagraph.minIntrinsicWidth).toInt()
        },
    )
}
