package io.github.anastaci1a.localica.skin.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.skin.Tabs
import io.github.anastaci1a.localica.ui.skin.TextStyles

/** This style in Inter, in the cut for its size. See docs/skin_glass.md. */
@OptIn(ExperimentalTextApi::class)
private fun TextStyle.inter(): TextStyle {
    val cut = FontVariation.opticalSizing(fontSize)
    val fonts =
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map {
            Font(
                R.font.inter,
                it,
                variationSettings = FontVariation.Settings(it, FontStyle.Normal, cut),
            )
        }
    return copy(fontFamily = FontFamily(fonts))
}

/** The plain skin in Inter, with a floating tab bar of glass. See docs/skin_glass.md. */
object GlassSkin : Skin by PlainSkin {
    override val text =
        with(PlainSkin.text) {
            TextStyles(
                largeTitle.inter(),
                title.inter(),
                heading.inter(),
                body.inter(),
                label.inter(),
                caption.inter(),
            )
        }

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
        val plain = super.recipe(kind, context)
        if (context.container != GroupKind.TabBar) return plain
        val material =
            when {
                kind == Kind.Bar -> Glass
                context.selected -> Chosen
                else -> null
            }
        return plain.copy(material = material, shape = CircleShape)
    }
}
