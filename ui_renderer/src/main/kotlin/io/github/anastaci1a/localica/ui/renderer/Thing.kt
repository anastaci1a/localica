package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.spec.Toolbar

/**
 * Lays the final actions of a thing that opened over its whole width: two in a row if the words of
 * each fit its half, else one on the other with the last on top. See docs/opening.md.
 */
private class Finals(val gap: Dp) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val gap = gap.roundToPx()
        val whole = constraints.maxWidth
        val half = (whole - gap) / 2
        val row =
            measurables.size == 2 &&
                measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val pills = measurables.map { it.measure(Constraints.fixedWidth(if (row) half else whole)) }
        val tall = if (row) pills.maxOf { it.height } else pills.sumOf { it.height + gap } - gap
        return layout(whole, tall) {
            var top = 0
            if (row) pills.forEachIndexed { at, pill -> pill.placeRelative(at * (half + gap), 0) }
            else
                for (pill in pills.asReversed()) {
                    pill.place(0, top)
                    top += pill.height + gap
                }
        }
    }
}

/**
 * What lies in a sheet, a dialog and a notice, [thing]: its title if it shows one, what scrolls,
 * and its final actions.
 */
// Kotlin 2.1 takes no reference to a composable function.
internal val Thing: @Composable (Opened, Stage, Modifier) -> Unit = { thing, stage, modifier ->
    val screen = thing.shows
    val title = thing.title
    val skin = stage.skin
    val edge = skin.spacing.edge
    val last = (screen.content.lastOrNull() as? Toolbar)?.takeIf { it.elements.any() }
    Column(modifier) {
        if (title != null)
            Words(
                screen.title,
                title,
                stage.appearance,
                Modifier.fillMaxWidth()
                    .paddingFromBaseline(top = stage.room + title.style.capital())
                    .then(
                        title.room
                            ?: Modifier.padding(stage.room, 0.dp, stage.room, skin.spacing.gap)
                    )
                    .semantics { heading() },
            )
        Page(
            screen,
            key(screen.id.value) { rememberLazyGridState() },
            stage,
            PaddingValues(),
            Modifier.weight(1f, fill = false),
            surface = thing.surface,
            content = screen.content - listOfNotNull(last),
            first = title == null,
            last = last == null,
        )
        if (last != null) {
            val scroll = rememberScrollState()
            Layout(
                {
                    for (at in last.elements.indices) {
                        key(last.elements[at].id) {
                            ElementView(last, at, Context(GroupKind.Toolbar, thing.surface), stage)
                        }
                    }
                },
                // A button at the bottom corner is as far from below as from the side (P2.9).
                Modifier.verticalScroll(scroll, enabled = stage.scrolls(scroll)).padding(edge),
                Finals(skin.spacing.gap),
            )
        }
    }
}
