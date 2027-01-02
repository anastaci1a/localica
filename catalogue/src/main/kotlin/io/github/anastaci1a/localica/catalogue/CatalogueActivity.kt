package io.github.anastaci1a.localica.catalogue

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.core.content.edit
import io.github.anastaci1a.localica.ui.renderer.Renderer
import io.github.anastaci1a.localica.ui.skin.Skin

class CatalogueActivity : ComponentActivity() {
    // Else Compose asks for a frame rate in every frame, which costs time in each. Its view reads
    // this once, when it is made.
    init {
        @OptIn(ExperimentalComposeUiApi::class)
        ComposeUiFlags.isAdaptiveRefreshRateEnabled = false
    }

    private val kept by lazy { getSharedPreferences("speed", MODE_PRIVATE) }
    private val options by lazy { getSharedPreferences("options", MODE_PRIVATE) }

    private fun appearance() = Appearance.entries[kept.getInt("appearance", 0)]

    // The theme, the system bars and the renderer all read light or dark from here.
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        applyOverrideConfiguration(Configuration().apply { uiMode = appearance().night })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as CatalogueApplication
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
                mutableStateOf(
                    State(
                        look = Look.entries[kept.getInt("look", 0)],
                        appearance = appearance(),
                        phone = kept.getBoolean("phone", false),
                        pace = Pace.entries[kept.getInt("pace", Pace.Same.ordinal)],
                        values = State().values + ("slow" to kept.getFloat("slow", 0f)),
                        kept = options.all.mapValues { it.value as Float },
                    )
                )
            }
            SideEffect {
                app.slow = state.values["slow"] == 1f
                own = state.pace.factor.takeUnless { state.phone }
                val changed = state.appearance != appearance()
                kept.edit {
                    putInt("look", state.look.ordinal)
                    putInt("appearance", state.appearance.ordinal)
                    putBoolean("phone", state.phone)
                    putInt("pace", state.pace.ordinal)
                    putFloat("slow", state.values.getValue("slow"))
                }
                options.edit { for ((id, value) in state.kept) putFloat(id, value) }
                if (changed) recreate()
            }
            // The renderer builds all anew for another skin, so this is the same until a choice.
            val offer = remember(state.look, state.kept) { state.look.offer(state.kept) }
            val skin =
                remember(offer) {
                    object : Skin by offer.skin {
                        override val icons = offer.skin.icons + ours + outside
                    }
                }
            Renderer(catalogue(state, offer.options), skin, app.pictures, "Back") {
                state = next(state, it)
            }
        }
    }
}
