package io.github.anastaci1a.localica.skin.android

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Colors
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Materials
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Place
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Shapes
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Spacing
import io.github.anastaci1a.localica.ui.skin.TextStyles
import kotlin.math.sqrt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// Every color, text style and number below is a public default of Material 3 1.4.0, or taken from
// the name beside it. None is invented (P8.3). See docs/skin_android.md.

private val light = lightColorScheme()
private val dark = darkColorScheme()
private val type = Typography()

private fun shade(of: (ColorScheme) -> Color) = Shade(of(light), of(dark))

private val onSurface = shade { it.onSurface }

// The sheen is that of Placeholder.kt in Wear Compose Material 3 1.5.6. Times in milliseconds.
private const val CROSSING = 800L // MotionTokens.DurationExtraLong2
private const val LOOP = 2000L // twice MotionTokens.DurationExtraLong4
private const val FRONT = 0.1f
private const val BRIGHTEST = 0.65f
private const val BACK = 0.9f
private val sheen = CubicBezierEasing(a = 0.3f, b = 0f, c = 0.7f, d = 1f)

private val cascade = 300.milliseconds // MotionTokens.DurationMedium2

/** A surface in one flat color. It answers a finger with Material's ripple. */
private class Flat(private val own: Shade) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance) =
        clip(shape).background((fill ?: own).at(appearance.tone))

    // Material's ripple without a color is black in both tones, so the tone's text color is named.
    override fun touch(appearance: Appearance): Indication =
        ripple(color = onSurface.at(appearance.tone))
}

// KeyboardArrowRight of Material Icons, Apache License 2.0, around its center.
private const val ARROW = "M-3.41,4.59L1.17,0 -3.41,-4.59 -2,-6l6,6 -6,6z"
private const val ARROW_SIZE = 24

/** An arrow that points right in the [direction] given, and left in the other. */
private fun arrow(direction: LayoutDirection) = GenericShape { size, now ->
    val unit = size.width / ARROW_SIZE
    addPath(addPathNodes(ARROW).toPath())
    transform(Matrix().apply { scale(if (now == direction) unit else -unit, unit) })
    translate(size.center)
}

/**
 * The plain skin: flat surfaces and Material's own values. It gives the basics and the places, and
 * no recipe.
 */
object PlainSkin : Skin {
    val page = shade { it.surface }

    override val materials =
        Materials(
            content = Flat(page),
            floating = Flat(shade { it.surfaceContainer }),
            opened = Flat(shade { it.surfaceContainerHigh }), // DialogTokens.ContainerColor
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
            disabled = shade { it.onSurface.copy(alpha = 0.38f) },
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
            menu = 280.dp, // DropdownMenuItemDefaultMaxWidth in Menu.kt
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
            sheet = holder,
            dialog = holder,
            submenu = arrow(LayoutDirection.Ltr),
            back = arrow(LayoutDirection.Rtl),
        )

    override val motion =
        object : Motion {
            override val stay = 1500.milliseconds // BasicTooltipDefaults.TooltipDuration
            override val noticeStays = 4000.milliseconds // SnackbarDuration.Short, SnackbarHost.kt
            override val wait = CROSSING.milliseconds // so the sheen crosses once

            // From the top at the start side along the diagonals, which share the time.
            override fun turn(line: Int, column: Int, lines: Int, columns: Int) =
                cascade * (line + column) / (lines + columns - 1)

            // StandardMotionTokens.SpringDefaultSpatialDamping, SpringDefaultSpatialStiffness
            override fun <T> move(): FiniteAnimationSpec<T> =
                spring(dampingRatio = 0.9f, stiffness = 700f)
        }

    /** A light band that crosses the page from corner to corner. */
    override fun filter(appearance: Appearance, page: Size, time: Duration): (Offset) -> Color {
        val way = (time.inWholeMilliseconds % LOOP / CROSSING.toFloat()).coerceAtMost(1f)
        val side = page.maxDimension
        val middle = 2 * side * sheen.transform(way) - side / 2
        val half = side * sqrt(2f)
        val color = onSurface.at(appearance.tone)
        return { at ->
            val across = (((at.x + at.y) / 2 - middle) / half + 1) / 2
            val light =
                minOf(
                    (across - FRONT) / (BRIGHTEST - FRONT),
                    (BACK - across) / (BACK - BRIGHTEST),
                )
            color.copy(alpha = minOf(way, 1 - way) * light.coerceAtLeast(0f))
        }
    }

    override val menu = Place.Beside
    override val sheet = Place.Fixed(BiasAlignment(0f, 0f))
    override val dialog = Place.Fixed(BiasAlignment(0f, 1f))
    override val notice = dialog
}
