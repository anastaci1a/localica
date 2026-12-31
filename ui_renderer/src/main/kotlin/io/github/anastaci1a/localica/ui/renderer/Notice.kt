package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Notice
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Text
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shows [notice] in front of the page in [content], which ends above it, with the [margin] of what
 * floats. It rests on what lies at the bottom there. Its time [waits] while something covers it.
 */
@Composable
internal fun Noticed(
    notice: Notice?,
    stage: Stage,
    margin: Dp,
    waits: Boolean,
    content: @Composable (room: PaddingValues) -> Unit,
) {
    val skin = stage.skin
    var bar by remember { mutableStateOf(0.dp) }
    var tall by remember { mutableStateOf(0.dp) }
    // First read in the layout, for before that the bar has no height.
    val lift by remember { lazy { Animatable(bar, Dp.VectorConverter) } }
    LaunchedEffect(skin) {
        snapshotFlow { bar }.collect { launch { lift.animateTo(it, skin.motion.move()) } }
    }
    // The skin's spring may swing below 0, which no padding may.
    val floor = remember { Room(bottom = { maxOf(lift.value, 0.dp) }) }
    val raised = if (notice == null) 0.dp else bar + skin.spacing.edge + tall
    val above by animateDpAsState(raised, skin.motion.move())
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val room = remember(sides) { Room(sides, bottom = { maxOf(bar, above) }) }
    val density = LocalDensity.current
    val measured = Modifier.onSizeChanged { tall = with(density) { it.height.toDp() } }
    val slide = remember { Slide() }
    LaunchedEffect(slide.touched, notice == null) {
        if (slide.touched) return@LaunchedEffect
        slide.goOn(if (notice == null) slide.away else Offset.Zero, skin.motion.move())
        slide.by = Offset.Zero
        slide.away = Offset.Zero
    }
    val manner =
        Manner(blocks = false) { opened, held ->
            val spacing = skin.spacing
            Lies(
                opened.recipe.shape,
                Modifier.padding(floor)
                    .consumeWindowInsets(floor)
                    .at(skin.notice, spacing.notice, spacing.edge, margin),
                held.goal,
                pull = { slide.by },
                place = skin.notice,
                box =
                    if (held.dismiss == null) measured
                    else measured.slides(slide, spacing.touch) { held.dismiss(null) },
            )
        }
    val shown = notice?.run {
        val words = if (answers) Action(id, title) else Text(id, title)
        val button = action?.let { Toolbar(id, listOf(it)) }
        val content = listOfNotNull(ElementList(id, listOf(words)), button)
        Opened(Kind.Notice, Screen(id, title, content = content), skin, manner)
    }
    val over = stage.over(scrolls = { true })
    Layout({ content(room) }, Modifier.recorded(over.appearance.behind).fillMaxSize()) {
        (page, floats),
        constraints ->
        // The page reads the room while it is measured, so the bar comes first: RendererTest.
        val below = floats.measure(constraints.copy(minHeight = 0))
        bar = below.height.toDp()
        val whole = page.measure(constraints)
        layout(whole.width, whole.height) {
            whole.place(0, 0)
            below.place(0, whole.height - below.height)
        }
    }
    Opening(shown, over, covered = false, inside = Thing)
    // One that a finger was on has its whole time again.
    if (notice != null && !slide.touched) Timed(notice, stage, waits)
}

/**
 * Reports once that the time of [notice] is up, however often it is described meanwhile. That time
 * stands still while it [waits].
 */
@Composable
private fun Timed(notice: Notice, stage: Stage, waits: Boolean) {
    val still by rememberUpdatedState(waits)
    val hears by rememberUpdatedState(stage.onEvent)
    val phone = LocalAccessibilityManager.current
    LaunchedEffect(notice.id) {
        val stays = stage.skin.motion.noticeStays.inWholeMilliseconds
        // The phone's setting for more time to read and to act.
        var left =
            phone?.calculateRecommendedTimeoutMillis(
                stays,
                containsText = true,
                containsControls = notice.answers || notice.action != null,
            ) ?: stays
        while (true) {
            snapshotFlow { still }.first { !it }
            val from = withFrameMillis { it }
            withTimeoutOrNull(left) { snapshotFlow { still }.first { it } } ?: break
            left -= withFrameMillis { it } - from
        }
        hears(Dismissed(notice.id))
    }
}
