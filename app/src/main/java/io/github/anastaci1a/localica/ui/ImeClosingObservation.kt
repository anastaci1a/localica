package io.github.anastaci1a.localica.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.unit.Density

/** Closing is keyboard travel. Before API 30 the current height can stay behind after the hide has ended. */
@Composable
internal fun rememberImeClosing(source: WindowInsets, target: WindowInsets,
    density: Density): State<Boolean> = remember(source, target, density) {
    derivedStateOf(structuralEqualityPolicy()) {
        target.getBottom(density) == 0 && source.getBottom(density) > 0
    }
}
