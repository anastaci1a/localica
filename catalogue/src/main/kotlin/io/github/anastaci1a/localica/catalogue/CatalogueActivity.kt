package io.github.anastaci1a.localica.catalogue

import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.core.content.edit
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.renderer.Renderer

class CatalogueActivity : ComponentActivity() {
    // Else Compose asks for a frame rate in every frame, which costs time in each. Its view reads
    // this once, when it is made.
    init {
        @OptIn(ExperimentalComposeUiApi::class)
        ComposeUiFlags.isAdaptiveRefreshRateEnabled = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as CatalogueApplication
        val kept = getSharedPreferences("speed", MODE_PRIVATE)
        var own: Float? = null
        val speed =
            object : MotionDurationScale {
                // Compose follows the phone itself only if it is given no scale.
                override val scaleFactor
                    get() =
                        own
                            ?: Settings.Global.getFloat(
                                contentResolver,
                                Settings.Global.ANIMATOR_DURATION_SCALE,
                                1f,
                            )
            }
        // Not the decor view: Android may give it to the next activity, and it would keep this one.
        val content = findViewById<View>(android.R.id.content)
        setContent(content.createLifecycleAwareWindowRecomposer(speed, lifecycle)) {
            var state by rememberSaveable {
                val pace = Pace.entries.getOrElse(kept.getInt("pace", -1)) { Pace.Same }
                mutableStateOf(State(phone = kept.getBoolean("phone", State().phone), pace = pace))
            }
            SideEffect {
                app.slow = state.slow
                own = state.pace.factor.takeUnless { state.phone }
                kept.edit {
                    putBoolean("phone", state.phone)
                    putInt("pace", state.pace.ordinal)
                }
            }
            val skin = if (state.glass) GlassSkin else PlainSkin
            Renderer(catalogue(state), skin, app.pictures, "Back") { state = next(state, it) }
        }
    }
}
