package io.github.anastaci1a.localica.ui.renderer

import android.graphics.Bitmap
import android.graphics.RenderNode
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.espresso.Espresso.pressBack
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Kind
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloorTest : Shown() {
    private var walks = 0

    /** Android has no public count of this, but tells a listener that it hides from apps. */
    private val node =
        RenderNode(null).apply {
            val type = Class.forName("android.graphics.RenderNode\$PositionUpdateListener")
            val hears =
                Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> walks++ }
            setPosition(0, 0, 10, 10)
            javaClass.getMethod("addPositionUpdateListener", type).invoke(this, hears)
        }

    private val counted = Modifier.drawWithContent {
        drawContent()
        drawIntoCanvas {
            // It tells only of another place than the last, so each walk finds two.
            it.nativeCanvas.drawRenderNode(node)
            it.nativeCanvas.translate(100f, 0f)
            it.nativeCanvas.drawRenderNode(node)
        }
    }

    @Test
    fun onlyWhatShowsAMenuThatClosesIsDrawnAnew() {
        val own = GlassSkin.changed { kind, _ ->
            if (kind == Kind.Menu) copy(material = Tagged(material!!, counted)) else this
        }
        val bar = toolbar(List(3) { owner("Sign $it").copy(image = bin) })
        show({ own }) { tabs("One", pageOf(list(List(30) { owner("Row $it") }), bar = bar)) }
        /** How many layers Android draws the menus of these [rows] into while they close. */
        fun layers(vararg rows: String): Int {
            for (row in rows) {
                named(row).performSemanticsAction(SemanticsActions.OnClick)
                frames(9)
                pressBack()
                nextFrame(2)
            }
            compose.runOnIdle {
                val all = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888)
                walks = 0
                PixelCopy.request(compose.activity.window, all, {}, Handler(Looper.getMainLooper()))
            }
            startClock()
            return walks / 2
        }
        // The page, and the copy on top.
        assertEquals(2, layers("Row 7"))
        // The blurred edge of the page shows the other, and all the glass over it shows that.
        val edge = layers("Row 0")
        assertTrue(edge > 2)
        assertEquals(2 * edge, layers("Row 7", "Row 0"))
    }
}
