package io.github.anastaci1a.localica.ui.renderer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import io.github.anastaci1a.localica.ui.skin.Skin
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * How far the header has collapsed, from 0 to 1, when the page starts with its item [first],
 * scrolled by [offset]. The large title is item 0 and [title] high, or 0 before the first layout.
 */
internal fun collapse(first: Int, offset: Int, title: Int): Float =
    if (first > 0) 1f else (offset.toFloat() / maxOf(title, 1)).coerceAtMost(1f)

/**
 * The one place that answers Back (P3.5): it [closes] the innermost open thing, else scrolls [list]
 * to the top while it is not there, else leaves Back to the system. See docs/ui_renderer.md.
 */
@Composable
internal fun Back(list: LazyGridState, skin: Skin, closes: (() -> Unit)?) {
    val scope = rememberCoroutineScope()
    BackHandler(closes != null || list.canScrollBackward) {
        if (closes != null) closes()
        else
            scope.launch {
                // From further than one page the rest is cut, so the cost does not grow with the
                // list.
                val distance = -list.scrollBy(-list.layoutInfo.viewportSize.height.toFloat())
                list.scrollToItem(0, distance.roundToInt())
                list.animateScrollBy(-distance, skin.motion.move())
            }
    }
}
