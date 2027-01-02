package io.github.anastaci1a.localica.ui.renderer

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Source
import io.github.anastaci1a.localica.ui.skin.Tone
import io.github.anastaci1a.localica.ui.spec.Dialog
import io.github.anastaci1a.localica.ui.spec.Dismissed
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Event
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Sheet

/**
 * Shows [screen] in [skin], filling the window, and reports each finished touch through [onEvent].
 * What leads back from a submenu and from a further page is called [back]. It is the only
 * composable an app calls. All of these may change at any moment. See docs/ui_renderer.md.
 */
@Composable
fun Renderer(
    screen: Screen,
    skin: Skin,
    pictures: Pictures,
    back: String,
    onEvent: (Event) -> Unit,
) {
    // The open menu, which the description does not show (P3.1).
    var menu by remember { mutableStateOf<MenuOpen?>(null) }
    val stage = stage(skin, pictures, onEvent) { on, group, at -> menu = MenuOpen(on, group, at) }
    val outer = generateSequence(screen) { it.navigation?.inside }.toList()
    val pages = outer.last().pages
    val shown = pages.last()
    val around = outer.dropLast(1)
    val screens = around + shown
    val over = stage.over(scrolls = { true })
    // Or Android would draw the page anew for the glass and for the window: docs/opening.md.
    over.appearance.behind.compositingStrategy = CompositingStrategy.Offscreen
    val above = stage.over()
    val sheet =
        (shown.opens as? Sheet)?.let {
            Opened(Kind.Sheet, it.shows, skin, sheets, Kind.Page, it.cancel, it.confirm)
        }
    val on = sheet?.kind ?: Kind.Page
    val dialog =
        ((sheet?.shows ?: shown).opens as? Dialog)?.let {
            Opened(Kind.Dialog, it.shows, skin, dialogs, on, it.cancel, it.confirm)
        }
    val innermost = dialog ?: sheet
    val open = menu?.under(innermost?.let { listOf(it.shows) } ?: screens, stage.live)
    SideEffect { menu = open }
    val leaves = (pages.drop(1) + listOfNotNull(innermost?.shows)).lastOrNull()
    val closes =
        if (open != null) ({ menu = menu?.up() }) else leaves?.let { { onEvent(Dismissed(it.id)) } }
    val covered = listOfNotNull(open, innermost).any()
    // What something covers is not read.
    val read = if (covered) Modifier.clearAndSetSemantics {} else Modifier
    val hears: (Event) -> Unit = { event ->
        menu?.after(event)?.let { (next, heard) ->
            menu = next
            heard?.let(onEvent)
        }
    }
    val margin = skin.spacing.margin(screens)
    val tabs = tabs(screen.id, outer.last(), stage, back)
    val low = tabs.front.low
    val rests = remember(margin, low) { Room(PaddingValues(margin), bottom = low::value) }
    // It stands still, and so sees each move of a finger. Compose drops one that nothing sees, and
    // a sheet and a notice move with the finger:
    // aNoticeFollowsAFingerAndLeavesTheWayItWasSentFarOrFastEnough.
    Box(Modifier.pointerInput(Unit) {}) {
        Box(Modifier.recorded(above.appearance.behind)) {
            stage.Bears(open.takeIf { sheet != null }, back, Kind.Sheet, hears) {
                Box(Modifier.recorded(over.appearance.behind)) {
                    stage.Bears(open.takeIf { sheet == null }, back, Kind.Page, hears) {
                        Box(read) {
                            Noticed(screen.notice, stage, rests, waits = covered) { room ->
                                Tabbed(tabs, around, room, margin, closes)
                            }
                        }
                    }
                }
                Opening(sheet, over, covered = menu != null || dialog != null, inside = Thing)
            }
        }
        Opening(dialog, above, covered = menu != null, inside = Thing)
    }
}

/**
 * A thing of this [kind] by [content], under the menus from it: the [open] one with its submenu,
 * and those that still close. So what opens next lies over them.
 */
@Composable
private fun Stage.Bears(
    open: MenuOpen?,
    back: String,
    kind: Kind,
    hears: (Event) -> Unit,
    content: @Composable () -> Unit,
) {
    val (above, top) = List(2) { over() }
    Box(Modifier.recorded(top.appearance.behind)) {
        Box(Modifier.recorded(above.appearance.behind)) { content() }
        above.Menus(open?.copy(submenu = null), back, kind, open?.submenu != null, onEvent = hears)
    }
    top.Menus(
        open?.takeIf { it.submenu != null },
        back,
        kind,
        lies = open?.owner?.id,
        onEvent = hears,
    )
}

/** The stage of a page, with the margin that it has in this window. */
@Composable
private fun stage(
    skin: Skin,
    pictures: Pictures,
    onEvent: (Event) -> Unit,
    opens: (Element, Id, Int) -> Unit,
): Stage {
    val appearance = appearance(skin)
    val live = remember { mutableStateMapOf<Id, Float>() }
    val spots = remember { mutableMapOf<Any, Pair<Id, LayoutCoordinates>>() }
    val fades = remember { mutableStateMapOf<Id, State<Float>>() }
    val sources = remember { mutableStateMapOf<Id, Source>() }
    val bars = remember(skin, appearance) { skin.bars(appearance) }
    val window = LocalWindowInfo.current.containerDpSize.width
    val room = skin.spacing.page(window)
    val tiles = skin.spacing.tiles(window)
    return remember(bars, pictures, onEvent, room, tiles) {
        Stage(
            skin,
            appearance,
            bars,
            pictures,
            live,
            spots,
            fades,
            sources,
            onEvent,
            room = room,
            tiles = tiles,
            opens = opens,
        )
    }
}

/** What the phone and the [skin] are set to, with room to record the page. */
@Composable
private fun appearance(skin: Skin): Appearance {
    val phone = LocalContext.current.contentResolver
    return Appearance(
        if (isSystemInDarkTheme()) Tone.Dark else Tone.Light,
        // What the phone's switch against blur sets.
        solid = skin.solid || Settings.Global.getInt(phone, "disable_window_blurs", 0) == 1,
        rememberGraphicsLayer(),
    )
}
