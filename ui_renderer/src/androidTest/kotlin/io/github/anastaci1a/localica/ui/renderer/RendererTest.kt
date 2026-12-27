package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.ui.spec.Element
import io.github.anastaci1a.localica.ui.spec.Group
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Text
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RendererTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aLongListIsAskedOnlyForPlacesNearby() {
        val asked = mutableSetOf<Int>()
        val elements =
            object : AbstractList<Element>() {
                override val size = 50_000

                override fun get(index: Int): Element {
                    asked += index
                    return Text(Id("$index"), "$index")
                }
            }
        val list = Group(Id("list"), GroupKind.List, elements)
        compose.setContent {
            Renderer(Screen(Id("long"), "Long", content = listOf(list)), PlainSkin) {}
        }
        val places = listOf(0, elements.size / 2, elements.lastIndex)
        for (place in places) {
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(place)
        }
        assertTrue("$asked", asked.containsAll(places))
        val far = asked.filter { place -> places.none { abs(it - place) <= 500 } }
        assertEquals(emptyList<Int>(), far)
    }
}
