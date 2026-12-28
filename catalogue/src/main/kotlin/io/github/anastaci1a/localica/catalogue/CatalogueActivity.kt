package io.github.anastaci1a.localica.catalogue

import android.os.Bundle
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
        setContent {
            var state by rememberSaveable { mutableStateOf(State()) }
            SideEffect { app.slow = state.slow }
            val skin = if (state.glass) GlassSkin else PlainSkin
            Renderer(catalogue(state), skin, app.pictures, "Back") { state = next(state, it) }
        }
    }
}
