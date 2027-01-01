package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.anastaci1a.localica.ui.skin.Fade
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Toolbar
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The tab whose [page] is the first of a [chain]. All that rests at the bottom of it is [low] high.
 * On its way it is drawn into [layers]: into the first all of it, into the second its pages alone.
 */
internal class Tab(
    val page: Passing,
    val chain: Chain,
    val low: MutableState<Dp>,
    val layers: List<GraphicsLayer>,
)

/**
 * The tabs in view, from back to front, and which of them is in [front]. What belongs to every tab
 * lies on the stage [around] them.
 */
internal class Tabs(val all: List<Tab>, val front: Tab, val around: Stage)

/**
 * The tabs of which something was seen in [last], and the [chosen] one. That comes in front of
 * them, or if it was among them, those that came over it leave.
 */
internal fun change(last: List<Passing>, chosen: Screen): List<Passing> {
    val seen = last.drop(maxOf(0, last.indexOfLast { it.stands }))
    val below = seen.takeWhile { it.shows.id != chosen.id }.filter { it.goal == 1f }
    val over = seen.find { it.shows.id == chosen.id }?.over.orEmpty()
    return passing(seen, below.map { it.shows } + chosen).map {
        // One that came over it while it was leaving is not in front of it, or it would jump.
        if (it.shows.id == chosen.id) it.copy(over = over) else it
    }
}

/** How a tab travels: as far as it has to go, for its part of the time. */
internal fun Fade.moves(tab: Passing) =
    tween<Float>(
        (abs(tab.goal - tab.way.value) * lasts.inWholeMilliseconds).roundToInt(),
        easing = LinearEasing,
    )

/** The tabs of [app] on [stage], of which [chosen] is described. */
@Composable
internal fun tabs(app: Id, chosen: Screen, stage: Stage, back: String): Tabs {
    val fade = stage.skin.motion.tabs
    val states = rememberSaveableStateHolder()
    val last = remember { Ref<Tab>() }
    val now =
        key(app) {
            kept({ checkNotNull(fade).moves(it) }, leaves = {}) {
                change(if (fade == null) emptyList() else it, chosen)
            }
        }
    val front = now.last { it.goal == 1f }
    val all = now.map {
        key(it.shows.id) {
            val own = stage.own(last.value?.chain?.around?.bars)
            Tab(
                it,
                chain(it.shows, own, back, states, chosen = it === front),
                remember { mutableStateOf(last.value?.low?.value ?: 0.dp) },
                List(if (now.size == 1) 0 else 2) { rememberGraphicsLayer() },
            )
        }
    }
    val shown = all.single { it.page === front }
    SideEffect { last.value = shown }
    val around = shown.chain.around
    return Tabs(all, shown, if (all.size == 1) around else stage.over().copy(bars = around.bars))
}

/**
 * Draws [tabs] as their skin fades them, each as one finished picture, so no glass is drawn again
 * for it. What lies around them sees the same of their pages.
 */
private fun Modifier.mixes(tabs: Tabs): Modifier {
    val fade = tabs.around.skin.motion.tabs
    if (fade == null || tabs.all.size == 1) return this
    return drawWithContent {
        drawContent()
        for (tab in tabs.all) {
            tab.layers.last().record { drawLayer(tab.chain.around.appearance.behind) }
            for (layer in tab.layers) {
                layer.alpha = fade.alpha(tab.page.at())
                layer.scaleX = fade.scale(tab.page.at())
                layer.scaleY = layer.scaleX
            }
        }
        tabs.around.appearance.behind.record {
            for (tab in tabs.all) drawLayer(tab.layers.last())
        }
        for (tab in tabs.all) drawLayer(tab.layers.first())
    }
        .graphicsLayer()
}

/**
 * All of [tabs], each with what floats on it alone, and below that what floats on every tab and the
 * tab bar, which are those of [screens]. All of that keeps this [margin]. The chosen tab takes
 * every finger, wherever it is drawn (P6.3).
 */
@Composable
internal fun Tabbed(
    tabs: Tabs,
    screens: List<Screen>,
    room: PaddingValues,
    margin: Dp,
    closes: (() -> Unit)?,
) {
    val spacing = tabs.around.skin.spacing
    val apart = if (!spacing.tabs.floats) margin else if (screens.isEmpty()) 0.dp else spacing.gap
    val between = if (screens.any { it.floats.isNotEmpty() }) spacing.floats.apart else apart
    val (bar, low) = List(2) { remember { mutableStateOf(0.dp) } }
    val below = remember { Room(bottom = low::value) }
    Resting(low, Modifier) {
        Box(Modifier.mixes(tabs), propagateMinConstraints = true) {
            for (tab in tabs.all) key(tab.chain.id) {
                val own =
                    remember(room) {
                        Room(room, bottom = { maxOf(tab.low.value, room.calculateBottomPadding()) })
                    }
                val picture = tab.layers.firstOrNull()
                val drawn =
                    if (picture == null) Modifier
                    else
                        Modifier.drawWithContent {
                                picture.record { this@drawWithContent.drawContent() }
                            }
                            .graphicsLayer()
                val front = tab == tabs.front
                val read = if (front) Modifier.zIndex(1f) else Modifier.clearAndSetSemantics {}
                Resting(tab.low, Modifier.dead(!front).then(read).then(drawn)) {
                    Pages(tab.chain, own, bar.takeIf { screens.isNotEmpty() }, closes)
                    Floats(listOf(tab.chain.front.page.shows), tab.chain.around, margin, between) {
                        Spacer(Modifier.padding(below))
                    }
                }
            }
        }
        key(screens.firstOrNull()?.id) {
            Floats(screens, tabs.around, margin, apart) {
                Strips(screens, tabs.around, margin, bar)
            }
        }
    }
}

/** The tab bar of [screens], with this [margin]. It tells its height to [tabs]. */
@Composable
private fun Strips(screens: List<Screen>, stage: Stage, margin: Dp, tabs: MutableState<Dp>) {
    val density = LocalDensity.current
    val measured = Modifier.onSizeChanged { tabs.value = with(density) { it.height.toDp() } }
    Box(measured.fillMaxWidth(), propagateMinConstraints = true) {
        val own = stage.at(stage.bars.tabs, margin)
        Bar(WindowInsetsSides.Bottom, GroupKind.TabBar, own, Modifier) { floor ->
            // Without the text size of the phone.
            CompositionLocalProvider(LocalDensity provides Density(density.density)) {
                Column {
                    for (screen in screens) {
                        val attached = screen.floats.any { it !is Toolbar }
                        screen.navigation?.let { Strip(it, floor, attached) }
                    }
                }
            }
        }
    }
}
