package io.github.anastaci1a.localica.ui.engine

import androidx.compose.foundation.gestures.ScrollScope

/** A measured occupancy destination is applied only within its owner's Foundation mutation. */
internal fun ScrollScope.consumeInsetDestination(destination: Float, admitted: Float, consumed: Float): Float =
    scrollBy(minOf(destination, admitted) - consumed)
