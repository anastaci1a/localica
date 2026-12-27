package io.github.anastaci1a.localica.skin.android

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Indication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ShapeDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.Appearance
import io.github.anastaci1a.localica.ui.skin.Colors
import io.github.anastaci1a.localica.ui.skin.Material
import io.github.anastaci1a.localica.ui.skin.Materials
import io.github.anastaci1a.localica.ui.skin.Motion
import io.github.anastaci1a.localica.ui.skin.Shade
import io.github.anastaci1a.localica.ui.skin.Shapes
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Spacing
import io.github.anastaci1a.localica.ui.skin.TextStyles
import io.github.anastaci1a.localica.ui.skin.Way
import kotlin.time.Duration.Companion.milliseconds

// Every color, text style and number below is a public default of Material 3 1.4.0, or taken from
// the name beside it. None is invented (P8.3). See docs/skin_android.md.

private val light = lightColorScheme()
private val dark = darkColorScheme()
private val type = Typography()

private fun shade(of: (ColorScheme) -> Color) = Shade(of(light), of(dark))

private val onSurface = shade { it.onSurface }

/**
 * A surface in one flat color, or in none, perhaps with an [outline]. It answers a finger with
 * Material's ripple.
 */
private class Flat(private val own: Shade?, private val outline: Shade? = null) : Material {
    override fun Modifier.rest(shape: Shape, fill: Shade?, appearance: Appearance): Modifier {
        val shade = fill ?: own ?: return clip(shape)
        val flat = clip(shape).background(shade.at(appearance.tone))
        val line = OutlinedTextFieldDefaults.UnfocusedBorderThickness
        return if (outline == null) flat else flat.border(line, outline.at(appearance.tone), shape)
    }

    // Material's ripple without a color is black in both tones, so the tone's text color is named.
    override fun touch(appearance: Appearance): Indication =
        ripple(color = onSurface.at(appearance.tone))
}

/**
 * What floats. A bar and a button are flat. A thing that opens can lie on another of the same
 * color, so it has an outline.
 */
private class Floating(own: Shade) : Material by Flat(own) {
    private val outlined = Flat(own, outline = shade { it.outline })

    override fun Modifier.appear(
        shape: Shape,
        appearance: Appearance,
        motion: Motion,
        way: Way,
    ): Modifier = with(outlined) { this@appear.appear(shape, appearance, motion, way) }
}

/** The plain skin: flat surfaces and Material's own values. It gives six basics and no recipe. */
object PlainSkin : Skin {
    override val materials =
        Materials(
            content = Flat(shade { it.surface }),
            floating = Floating(shade { it.surfaceContainer }),
            onFloating = Flat(null),
            // ScrimTokens.ContainerColor, ContainerOpacity
            veil = Flat(shade { it.scrim.copy(alpha = 0.32f) }),
        )

    override val shapes =
        Shapes(
            control = RoundedCornerShape(24.dp), // half of touch
            bar = RectangleShape,
            menu = ShapeDefaults.ExtraSmall, // MenuTokens.ContainerShape
            // SheetBottomTokens.DockedContainerShape, which is ShapeTokens.CornerExtraLargeTop
            sheet =
                ShapeDefaults.ExtraLarge.copy(
                    bottomStart = ZeroCornerSize,
                    bottomEnd = ZeroCornerSize,
                ),
            dialog = ShapeDefaults.ExtraLarge, // DialogTokens.ContainerShape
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
            fill = shade { it.surfaceContainerHighest },
            destructive = shade { it.error },
            // FilledButtonTokens.DisabledLabelTextOpacity
            disabled = shade { it.onSurface.copy(alpha = 0.38f) },
        )

    override val spacing =
        Spacing(
            edge = 16.dp, // ListTokens.ListItemLeadingSpace
            gap = ButtonDefaults.IconSpacing,
            touch = 48.dp, // the default of LocalMinimumInteractiveComponentSize
            icon = 24.dp, // ListTokens.ListItemLeadingIconSize
            switch = DpSize(52.dp, 32.dp), // SwitchTokens.TrackWidth, TrackHeight
            thumb = 24.dp, // SwitchTokens.SelectedHandleWidth
            track = 16.dp, // SliderTokens.ActiveTrackHeight
            line = 4.dp, // LinearProgressIndicatorTokens.Height
            scroll = DpSize(4.dp, 48.dp), // DragHandleTokens.Width, Height
            scrollHeld = DpSize(12.dp, 52.dp), // DragHandleTokens.PressedWidth, PressedHeight
            menu = 280.dp, // DropdownMenuItemDefaultMaxWidth in Menu.kt
            sheet = 640.dp, // BottomSheetDefaults.SheetMaxWidth
            dialog = 560.dp, // DialogMaxWidth in AlertDialog.kt
        )

    override val motion =
        object : Motion {
            override val stay = 1500.milliseconds // BasicTooltipDefaults.TooltipDuration

            // StandardMotionTokens.SpringDefaultSpatialDamping, SpringDefaultSpatialStiffness
            override fun <T> move(): FiniteAnimationSpec<T> =
                spring(dampingRatio = 0.9f, stiffness = 700f)
        }
}
