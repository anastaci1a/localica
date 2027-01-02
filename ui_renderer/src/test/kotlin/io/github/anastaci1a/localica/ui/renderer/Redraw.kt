package io.github.anastaci1a.localica.ui.renderer

import android.view.View
import androidx.compose.ui.test.TestContext
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/**
 * `captureToImage` waits for a frame before it takes its picture. Robolectric has no frames, and
 * draws the window for each picture.
 */
@Implements(
    className = "androidx.compose.ui.test.android.WindowCapture_androidKt",
    isInAndroidSdk = false,
)
internal object Redraw {
    @JvmStatic
    @Implementation
    @Suppress("UnusedParameter")
    fun forceRedraw(window: View, context: TestContext) = Unit
}
