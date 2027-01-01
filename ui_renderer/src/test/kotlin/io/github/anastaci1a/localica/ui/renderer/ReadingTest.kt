package io.github.anastaci1a.localica.ui.renderer

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import io.github.anastaci1a.localica.skin.android.PlainSkin
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.Action
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.Further
import io.github.anastaci1a.localica.ui.spec.Id
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Sheet
import io.github.anastaci1a.localica.ui.spec.Toolbar
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows.shadowOf

private const val BEFORE = "android.view.accessibility.extra.EXTRA_DATA_TEST_TRAVERSALBEFORE_VAL"

/** Compose reads a list that is as large as the window before what lies over it. */
class ReadingTest : Shown() {
    @Before
    fun aScreenReaderIsOn() {
        // Compose asks before it is shown whether there is one.
        compose.runOnUiThread {
            shadowOf(compose.activity.getSystemService(AccessibilityManager::class.java)).run {
                setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))
                setEnabled(true)
            }
        }
    }

    private fun order(names: List<String>): List<String> {
        val root = compose.onRoot().fetchSemanticsNode()
        val reader = (root.root as ViewRootForTest).view.accessibilityNodeProvider
        val ids = names.associateBy {
            compose
                .onAllNodes(hasText(it) or hasContentDescription(it))
                .fetchSemanticsNodes()
                .first()
                .id
        }
        fun next(id: Int): Int? {
            val info = AccessibilityNodeInfo()
            reader.addExtraDataToAccessibilityNodeInfo(id, info, BEFORE, Bundle())
            return info.extras.getInt(BEFORE, -1).takeIf { it != -1 }
        }
        return ids.keys
            .map { generateSequence(it, ::next).toList() }
            .maxBy { it.size }
            .mapNotNull(ids::get)
    }

    @Test
    fun theHeaderIsReadBeforeThePage() {
        var skin by mutableStateOf<Skin>(GlassSkin)
        val rows = ElementList(Id("List"), List(100) { Action(Id("$it"), "Row $it") }, "List")
        val buttons =
            listOf("One", "Two").map { Toolbar(Id("in $it"), listOf(Action(Id(it), it)), it) }
        show({ skin }) {
            val further = Screen(Id("Further"), "Further", buttons, listOf(rows))
            Screen(Id("page"), "Page", content = listOf(rows), opens = Further(further))
        }
        val names = listOf("Back", "Further", "One", "Two", "Row 20", "Row 21")
        // The glass skin has a second title, which is read with the page it lies in.
        scrollTo(20)
        for (own in listOf(GlassSkin, PlainSkin)) {
            skin = own
            compose.waitForIdle()
            assertEquals(names, order(names.reversed()))
        }
    }

    @Test
    fun theBarOfASheetIsReadBeforeWhatItShows() {
        val rows = ElementList(Id("List"), List(2) { Action(Id("$it"), "Row $it") })
        val shows = Screen(Id("Sheet"), "Title", content = listOf(rows))
        val sheet = Sheet(shows, "Cancel", Action(Id("Apply"), "Apply"))
        show({ GlassSkin }) { Screen(Id("page"), "Page", opens = sheet) }
        val names = listOf("Cancel", "Title", "Apply", "Row 0", "Row 1")
        assertEquals(names, order(names.reversed()))
    }
}
