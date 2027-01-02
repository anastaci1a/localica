package io.github.anastaci1a.localica.skin.android

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ShapeDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Colors
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Materials
import io.github.anastaci1a.localica.ui.skin.Menu
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Shapes
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Spacing
import io.github.anastaci1a.localica.ui.skin.TextStyles
import io.github.anastaci1a.localica.ui.skin.defaultRecipe
import io.github.anastaci1a.localica.ui.spec.Icon
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

// Every color, text style and number below is a public default of Material 3 1.4.0, or taken from
// the name beside it. None is invented (P8.3). See docs/skin_android.md.

private val light = lightColorScheme()
private val dark = darkColorScheme()
private val type = Typography()

private fun shade(of: (ColorScheme) -> Color) = Shade(of(light), of(dark))

private val onSurface = shade { it.onSurface }

// The light, with its time in motion: chosen by eye by the maker of the app.
private const val STRENGTH = 0.1f
private const val WAVE = 1.2f

// So many lines lie within half a step of a color from the sine, without a texture from GL ES 3 on.
private const val LINES = 16

private val cascade = 300.milliseconds // MotionTokens.DurationMedium2

/** A surface in one flat color. It answers a finger with Material's ripple. */
private class Flat(private val own: Shade) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
        clip(shape).background((fill ?: own).at(appearance.tone))

    // Material's ripple without a color is black in both tones, so the tone's text color is named.
    override fun touch(appearance: Appearance): Indication =
        ripple(color = onSurface.at(appearance.tone))
}

// SwitchTokens and SliderTokens: DisabledTrackOpacity, and Disabled...HandleOpacity
private const val FAINT = 0.12f
private const val WEAK = 0.38f

private val flat = Flat(onSurface)
private val faint = shade { it.onSurface.copy(alpha = FAINT) }
private val faintOff = shade { it.surfaceContainerHighest.copy(alpha = FAINT) }
private val weakThumb = shade { it.onSurface.copy(alpha = WEAK).compositeOver(it.surface) }
// It lies on the faint track, and both come to what Material has there alone.
private val weakFilled = shade { it.onSurface.copy(alpha = (WEAK - FAINT) / (1 - FAINT)) }

/** The track of a switch that is off and not available. */
private object Outlined : Material by flat {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
        with(flat) {
            // SwitchTokens.TrackOutlineWidth
            border(2.dp, faint.at(appearance.tone), shape).rest(shape, fill, appearance)
        }
}

// Material Icons, Apache License 2.0, each around its center: KeyboardArrowRight, UnfoldMore,
// Check, Close.
private const val ARROW = "M-3.41,4.59L1.17,0 -3.41,-4.59 -2,-6l6,6 -6,6z"
private const val ARROWS =
    "M0,-6.17L3.17,-3l1.41,-1.41L0,-9l-4.59,4.59L-3.17,-3z" +
        "M0,6.17L-3.17,3l-1.41,1.41L0,9l4.59,-4.59L3.17,3z"
private const val CHECK = "M-3,4.17L-7.17,0l-1.42,1.41L-3,7 9,-5l-1.41,-1.41z"
private const val CLOSE =
    "M7,-5.59L5.59,-7 0,-1.41 -5.59,-7 -7,-5.59 -1.41,0 -7,5.59 -5.59,7 0,1.41 5.59,7 7,5.59 1.41,0z"
private const val MARK_SIZE = 24

// Drawn for this app, each around its center.
private const val DELETE = "M-3,-9h6v2h-6zM-8,-6h16v2h-16zM-6,-2h12v11h-12z"
private const val FAVORITE =
    "M0,-9L2.4,-2.2 9.5,-2.1 3.8,2.2 5.9,9.1 0,5 -5.9,9.1 -3.8,2.2 -9.5,-2.1 -2.4,-2.2z"
private const val SORT = "M-9,-6h18v2h-18zM-9,-1h12v2h-12zM-9,4h6v2h-6z"

/**
 * The mark that [path] draws around the middle of a square of 24, which looks the other way in the
 * direction [turned].
 */
fun mark(path: String, turned: LayoutDirection? = null): Shape = GenericShape { size, now ->
    val unit = size.width / MARK_SIZE
    addPath(addPathNodes(path).toPath())
    transform(Matrix().apply { scale(if (now == turned) -unit else unit, unit) })
    translate(size.center)
}

/**
 * The plain skin: flat surfaces and Material's own values. It gives the basics, the places and the
 * recipes of a switch and a slider that are not available.
 */
object PlainSkin : Skin {
    val page = shade { it.surface }

    override val materials =
        Materials(
            content = Flat(page),
            floating = Flat(shade { it.surfaceContainer }),
            opened = Flat(shade { it.surfaceContainerHigh }), // DialogTokens.ContainerColor
            nested = Flat(shade { it.surfaceContainerHighest }),
            // ScrimTokens.ContainerColor, ContainerOpacity
            veil = Flat(shade { it.scrim.copy(alpha = 0.32f) }),
        )

    override val text =
        TextStyles(
            largeTitle = type.headlineMedium,
            title = type.titleLarge,
            heading = type.titleSmall,
            body = type.bodyLarge,
            label = type.labelLarge,
            caption = type.bodyMedium,
        )

    override val colors =
        Colors(
            text = onSurface,
            quiet = shade { it.onSurfaceVariant },
            accent = shade { it.primary },
            onAccent = shade { it.onPrimary },
            fill = shade { it.outlineVariant },
            // PaletteTokens.Error30 in light: Error40 is too weak on the fill of a button.
            destructive = Shade(dark.errorContainer, dark.error),
            // FilledButtonTokens.DisabledLabelTextOpacity
            disabled = shade { it.onSurface.copy(alpha = WEAK) },
        )

    override val spacing =
        Spacing(
            edge = 16.dp, // ListTokens.ListItemLeadingSpace
            gap = ButtonDefaults.IconSpacing,
            touch = 48.dp, // the default of LocalMinimumInteractiveComponentSize
            icon = 24.dp, // ListTokens.ListItemLeadingIconSize
            picture = 56.dp, // ListTokens.ListItemLeadingImageWidth
            switch = DpSize(52.dp, 32.dp), // SwitchTokens.TrackWidth, TrackHeight
            thumb = DpSize(24.dp, 24.dp), // SwitchTokens.SelectedHandleWidth, SelectedHandleHeight
            track = 16.dp, // SliderTokens.ActiveTrackHeight
            line = 4.dp, // LinearProgressIndicatorTokens.Height
            scroll = DpSize(4.dp, 48.dp), // DragHandleTokens.Width, Height
            scrollHeld = DpSize(12.dp, 52.dp), // DragHandleTokens.PressedWidth, PressedHeight
            menu =
                Menu(
                    height = 48.dp, // MenuListItemContainerHeight in Menu.kt
                    gap = ButtonDefaults.IconSpacing,
                    arrow = 24.dp, // ListTokens.ListItemTrailingIconSize
                    width = 0.dp..280.dp, // DropdownMenuItemDefaultMaxWidth in Menu.kt
                    edge = 16.dp, // as the page
                    mirrored = true,
                ),
            sheet = 640.dp, // BottomSheetDefaults.SheetMaxWidth
            dialog = 560.dp, // DialogMaxWidth in AlertDialog.kt
            notice = 600.dp, // ContainerMaxWidth in Snackbar.kt
        )

    private val control = RoundedCornerShape(spacing.touch / 2)
    private val holder = RoundedCornerShape(spacing.touch / 2 + spacing.edge) // P2.9

    override val shapes =
        Shapes(
            control,
            bar = RectangleShape,
            menu = control,
            sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), // CornerExtraLargeTop
            dialog = holder,
            submenu = mark(ARROW, turned = LayoutDirection.Rtl),
            back = mark(ARROW, turned = LayoutDirection.Ltr),
            arrows = mark(ARROWS),
            check = mark(CHECK),
            cancels = mark(CLOSE),
            picture = ShapeDefaults.Small,
        )

    override val icons =
        mapOf(
            Icon("delete") to mark(DELETE),
            Icon("favorite") to mark(FAVORITE),
            Icon("sort") to mark(SORT),
        )

    override val motion =
        object : Motion {
            override val stay = 1500.milliseconds // BasicTooltipDefaults.TooltipDuration
            override val noticeStays = 4000.milliseconds // SnackbarDuration.Short, SnackbarHost.kt
            override val wait = 800.milliseconds // MotionTokens.DurationExtraLong2
            override val light = 600.milliseconds
            override val wave = WAVE

            // From the top at the start side along the diagonals, which share the time.
            override fun turn(line: Int, column: Int, lines: Int, columns: Int) =
                cascade * (line + column) / (lines + columns - 1)

            // StandardMotionTokens.SpringDefaultSpatialDamping, SpringDefaultSpatialStiffness
            override fun <T> move(): FiniteAnimationSpec<T> =
                spring(dampingRatio = 0.9f, stiffness = 700f)
        }

    // Its alpha is the same all along, so it changes a cover of any color by the same amount.
    override fun light(color: Color, gray: Color) =
        Brush.horizontalGradient(
            List(LINES + 1) {
                val share = (1 - sin(2 * PI.toFloat() * it / LINES)) / 2
                color.copy(alpha = share).compositeOver(gray).copy(alpha = STRENGTH)
            },
            tileMode = TileMode.Repeated,
        )

    override fun recipe(kind: Kind, context: Context): Recipe {
        val recipe = defaultRecipe(this, kind, context)
        val on = context.selected
        if (context.enabled || recipe.fill == null) return recipe
        return when (kind) {
            Kind.SwitchTrack ->
                if (on) recipe.copy(fill = faint) else recipe.copy(Outlined, fill = faintOff)
            Kind.SwitchThumb -> recipe.copy(fill = if (on) page else weakThumb)
            Kind.SliderTrack -> recipe.copy(fill = if (on) weakFilled else faint)
            Kind.SliderThumb -> recipe.copy(fill = weakThumb)
            else -> recipe
        }
    }

    override val menu = Place.Beside
    override val dialog = Place.Fixed(BiasAlignment(0f, 1f))
    override val notice = dialog
}
