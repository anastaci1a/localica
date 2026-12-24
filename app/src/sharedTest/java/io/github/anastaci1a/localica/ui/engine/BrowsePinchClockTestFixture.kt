package io.github.anastaci1a.localica.ui.engine

import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Tests explicitly bind the real Engine clock to their existing controlled frame source. */
internal fun CoroutineScope.bindPinchClock(owner: BrowsePinchProgressOwner): Job {
    val base = FrameBase()
    val clock = UiClock(object : FrameSource {
        override suspend fun awaitFrame() = awaitFrame { it }
        override suspend fun <R> awaitFrame(onFrame: (Long) -> R): R = withFrameNanos {
            base.frame(it)
            onFrame(it)
        }
    }, base::now, {})
    owner.bind(clock, Dispatchers.Unconfined)
    return launch(start = CoroutineStart.UNDISPATCHED) { clock.run() }
}

internal fun channelClock(frames: Channel<Long>, checkOwner: () -> Unit = {}) = UiClock(object : FrameSource {
    override suspend fun awaitFrame() = frames.receive()
    override suspend fun <R> awaitFrame(onFrame: (Long) -> R): R = onFrame(frames.receive())
}, { Long.MIN_VALUE / 4 }, checkOwner)
