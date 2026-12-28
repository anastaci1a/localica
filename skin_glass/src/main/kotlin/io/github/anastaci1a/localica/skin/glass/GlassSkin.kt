package io.github.anastaci1a.localica.skin.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tabs
import io.github.anastaci1a.localica.ui.skin.TextStyles
import io.github.anastaci1a.localica.ui.skin.defaultRecipe

/** Inter, in the cut for its [size], in the middle of its [line]. See docs/skin_glass.md. */
@OptIn(ExperimentalTextApi::class)
private fun inter(
    size: TextUnit,
    line: TextUnit,
    weight: FontWeight,
    spacing: TextUnit,
): TextStyle {
    val cut = FontVariation.opticalSizing(size)
    val fonts =
        setOf(weight, FontWeight.Bold).map {
            Font(
                R.font.inter,
                it,
                variationSettings = FontVariation.Settings(it, FontStyle.Normal, cut),
            )
        }
    return TextStyle(
        fontSize = size,
        fontWeight = weight,
        fontFamily = FontFamily(fonts),
        letterSpacing = spacing,
        lineHeight = line,
        lineHeightStyle =
            LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

/** The plain skin in Inter. */
private object Plain : Skin by PlainSkin {
    override val text =
        TextStyles(
            largeTitle = inter(34.sp, 41.sp, FontWeight.Bold, 0.0019.em),
            title = inter(17.sp, 22.sp, FontWeight.SemiBold, -0.0109.em),
            heading = inter(17.sp, 22.sp, FontWeight.SemiBold, -0.0109.em),
            body = inter(17.sp, 22.sp, FontWeight.Normal, -0.0207.em),
            label = inter(17.sp, 22.sp, FontWeight.Medium, -0.0158.em),
            caption = inter(15.sp, 20.sp, FontWeight.Normal, -0.0156.em),
        )
}

// In iOS a menu only lights up around the finger. A notice stays as it is.
private val glows = Glass(::lights)
private val still = Glass(answer = null)

/** The plain skin in Inter, with glass for what floats or opens. See docs/skin_glass.md. */
object GlassSkin : Skin by Plain {
    override val materials = PlainSkin.materials.copy(floating = Floating, opened = Glass(::swells))

    override val spacing =
        PlainSkin.spacing.copy(
            tabs =
                Tabs(
                    edge = 20.dp,
                    gap = (-8).dp,
                    inset = 4.dp,
                    least = DpSize(94.dp, 54.dp),
                    hugged = 3,
                    margin = 21.dp,
                )
        )

    override fun recipe(kind: Kind, context: Context): Recipe {
        // The header is no glass, and neither is a button that scrolls with the page.
        val plain = context.container == GroupKind.Toolbar && context.surface != materials.floating
        val recipe = defaultRecipe(if (plain) Plain else this, kind, context)
        val tabs = context.container == GroupKind.TabBar
        val material =
            when {
                tabs && context.selected -> Chosen
                kind == Kind.Menu && recipe.material == materials.opened -> glows
                kind == Kind.Notice -> still
                else -> recipe.material
            }
        return recipe.copy(material, if (tabs) CircleShape else recipe.shape)
    }
}
