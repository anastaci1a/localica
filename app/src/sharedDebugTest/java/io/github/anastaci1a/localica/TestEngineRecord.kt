package io.github.anastaci1a.localica

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import io.github.anastaci1a.localica.navigation.InterfaceSettings
import io.github.anastaci1a.localica.ui.engine.*
import io.github.anastaci1a.localica.ui.spec.*

/** The U11.00 root record (EngineContext + measured geometry) for fixtures that compose Engine owners outside LocalicaScreen. */
@Composable fun EngineRecord(reduced: Boolean = false, speed: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val spec = remember(density, reduced) { uiSpec(InterfaceSettings(reducedMotion = reduced), ExpansionGeometryDomain(1000f, 3000f, 1f / 60), density) }
    CompositionLocalProvider(LocalEngineContext provides EngineContext(1f / 60, 1000f, spec.spec.access, speed = speed), LocalUiSpec provides spec, content = content)
}
