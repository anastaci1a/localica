package io.github.anastaci1a.localica

import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import io.github.anastaci1a.localica.localicaComposeRule as createComposeRule
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import io.github.anastaci1a.localica.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** One animation frame, or insets at rest, through Compose's own listener, as the platform or the pre-API 30 animator delivers it. */
internal fun View.deliverIme(bottom: Int, atRest: Boolean = false) {
    val insets = WindowInsetsCompat.Builder(ViewCompat.getRootWindowInsets(this)!!).setInsets(WindowInsetsCompat.Type.ime(),
        androidx.core.graphics.Insets.of(0, 0, 0, bottom)).setVisible(WindowInsetsCompat.Type.ime(), bottom > 0).build()
    if (Build.VERSION.SDK_INT >= 30 && atRest) dispatchApplyWindowInsets(insets.toWindowInsets()!!)
    else if (Build.VERSION.SDK_INT >= 30) dispatchWindowInsetsAnimationProgress(insets.toWindowInsets()!!, emptyList())
    else {
        val listener = getTag(androidx.core.R.id.tag_window_insets_animation_callback)
        val callback = listener.javaClass.getDeclaredField("mCallback").apply { isAccessible = true }.get(listener)
        if (atRest) (callback as androidx.core.view.OnApplyWindowInsetsListener).onApplyWindowInsets(this, insets)
        else (callback as WindowInsetsAnimationCompat.Callback).onProgress(insets, mutableListOf())
    }
}

class ImeClosingObservationTest {
    @get:Rule val compose = createComposeRule()

    private class Insets(bottom: Int = 0) : WindowInsets {
        var bottom by mutableIntStateOf(bottom)
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
        override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
        override fun getTop(density: Density) = 0
        override fun getBottom(density: Density) = bottom
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test fun heightLeftBehindAfterTheHideIsNotClosing() {
        lateinit var view: View
        lateinit var insets: List<WindowInsets>
        lateinit var closing: State<Boolean>
        val density = Density(1f)
        compose.setContent {
            view = LocalView.current
            insets = listOf(WindowInsets.ime, WindowInsets.imeAnimationSource, WindowInsets.imeAnimationTarget)
            closing = rememberImeClosing(WindowInsets.imeAnimationSource, WindowInsets.imeAnimationTarget, density)
        }
        compose.runOnIdle {
            // The order recorded in #1136: the hide has ended, then a longer inset animation reports the old height.
            view.deliverIme(867)
            assertEquals(listOf(867, 0, 0), insets.map { it.getBottom(density) })
            assertFalse(closing.value)
        }
    }

    /** #1137: a returning window can read its keyboard at rest, then gone, before the keyboard has moved. */
    @Test fun keyboardThatVanishesUnmovedAfterAReturnKeepsTheFieldFocused() {
        lateinit var view: View
        val window = object : WindowInfo { override var isWindowFocused by mutableStateOf(true) }
        val field = FocusRequester()
        val events = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides window, LocalTextEditingObservation provides { events += it }) {
                TextEditingFocusHost {
                    view = LocalView.current
                    Box(Modifier.fillMaxSize().focusRequester(field).clearTextFocusOnBack().focusTarget())
                }
            }
        }
        compose.runOnIdle { field.requestFocus() }
        fun ends(height: Int, covered: Boolean = false): Boolean {
            compose.runOnIdle { events.clear(); window.isWindowFocused = !covered; view.deliverIme(height, atRest = true) }
            compose.waitForIdle()
            val reading = "focused=true window=${!covered} visible=${height > 0} current=$height source=$height target=$height"
            assertTrue("No decision on $reading: $events", events.any { "imeDecision" in it && it.endsWith(reading) })
            return events.any { "endEditing" in it }
        }
        for (coveredHeight in listOf(400, 0)) for ((height, covered) in listOf(400 to false, coveredHeight to true, 400 to false, 0 to false))
            assertFalse("A keyboard that vanished unmoved was not hidden by the user", ends(height, covered))
        assertFalse(ends(400))
        assertTrue("Hiding the keyboard this field got back ends editing", ends(0))
    }

    @Test fun repeatedDistancesDoNotRepublishUnchangedClosingState() {
        val source = Insets()
        val target = Insets()
        val publications = mutableListOf<Boolean>()
        var observed = false
        compose.setContent {
            val closing = rememberImeClosing(source, target, Density(1f)).value
            SideEffect { observed = closing; publications += closing }
        }
        compose.waitForIdle()
        fun step(s: Int, t: Int, changes: Boolean) {
            val before = publications.size
            val old = observed
            compose.runOnIdle { source.bottom = s; target.bottom = t }
            compose.waitForIdle()
            compose.runOnIdle {
                val expected = t == 0 && s > 0
                assertEquals(expected, observed)
                assertEquals(changes, old != expected)
                if (changes) {
                    assertTrue(publications.size > before)
                    assertTrue(publications.drop(before).all { it == expected })
                } else assertEquals(before, publications.size)
            }
        }
        // Opening and open states stay false despite changing raw distances.
        step(0, 300, false)
        step(120, 300, false)
        step(300, 300, false)
        // Closing stays true until the source has cleared.
        step(300, 0, true)
        step(1, 0, false)
        step(0, 0, true)
        step(-1, 0, false)
        step(1, 0, true)
        step(1, 1, true)
    }

    @Test fun replacingInsetOwnersOrDensityRebindsTheObservation() {
        val oldSource = Insets(100)
        val target = Insets()
        val newSource = Insets()
        var source by mutableStateOf<WindowInsets>(oldSource)
        var density by mutableStateOf(Density(1f))
        var observed = false
        var publications = 0
        val densityInsets = object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
            override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
            override fun getTop(density: Density) = 0
            override fun getBottom(density: Density) = if (density.density > 1f) 100 else 0
        }
        compose.setContent {
            val closing = rememberImeClosing(source, target, density).value
            SideEffect { observed = closing; publications++ }
        }
        compose.runOnIdle { assertTrue(observed); source = newSource }
        compose.runOnIdle { assertFalse(observed) }
        val count = compose.runOnIdle { publications }
        compose.runOnIdle { oldSource.bottom = 0 }
        compose.runOnIdle { assertEquals(count, publications); assertFalse(observed); newSource.bottom = 1 }
        compose.runOnIdle { assertTrue(observed); source = densityInsets }
        compose.runOnIdle { assertFalse(observed); density = Density(2f) }
        compose.runOnIdle { assertTrue(observed); density = Density(1f) }
        compose.runOnIdle { assertFalse(observed) }
    }
}
