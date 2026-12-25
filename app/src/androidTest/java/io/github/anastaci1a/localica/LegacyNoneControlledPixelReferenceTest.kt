package io.github.anastaci1a.localica

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.FrostedSurface
import org.junit.Rule
import org.junit.Test

/** The stored "None" as it reads, over the settled backdrop. */
class LegacyNoneControlledPixelReferenceTest {
    @get:Rule val compose = localicaComposeRule()

    @Test fun liveShadowLegacyPixels() = fixture(live = true)
    @Test fun retainedShadowLegacyPixels() = fixture(live = false)

    private fun fixture(live: Boolean) =
        captureControlledReference(compose, live, name = { branch, isDark -> "controlled-$branch-legacy-none-$isDark" }) { _, _ ->
            FrostedSurface(Modifier.size(220.dp, 130.dp)) {}
        }
}
