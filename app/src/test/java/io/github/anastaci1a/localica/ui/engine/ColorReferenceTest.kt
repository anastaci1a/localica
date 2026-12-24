package io.github.anastaci1a.localica.ui.engine

import io.github.anastaci1a.localica.ui.spec.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Random

class ColorReferenceTest {
    @Test fun tenThousandRectAndColorInterruptionsPreservePersistentChannels() {
        EngineHarness().use { h ->
            val rect=MotionRect(h.clock,androidx.compose.ui.geometry.Rect.Zero,EdgeRanges(1000f,1000f,1000f,1000f))
            val ids=rect.channels.map { it.id }
            val random=Random(600107); val profile=motionProfileId(MotionProfile.Control)
            repeat(10000) {
                h.now+=1_000_000; val stamp=h.clock.stampNow; val before=rect.valueAt(stamp)
                val a=random.nextFloat()*500; val b=random.nextFloat()*500
                rect.retarget(androidx.compose.ui.geometry.Rect(a,b,a+100,b+100),profile)
                assertEquals(before,rect.valueAt(stamp)); assertEquals(ids,rect.channels.map { it.id })
                if(it%100==0) h.advance(.001)
            }
            rect.dispose()
        }
    }
    @Test fun ownerFactoryCallersStayInEngineAndComponents() {
        val root=File("src/main/java")
        assertTrue(root.isDirectory)
        // Stage 2 (U10.00) scopes owner factories to Engine and Components; the Stage 3 factories (D03) join the same witness.
        val names=Regex("\\b(rememberMotionFloat|rememberMotionRect|rememberExpandCollapse|rememberPersistentShape|rememberSurfaceNode|rememberPopupMotion|rememberPopupState)\\s*\\(")
        val callers=root.walkTopDown().filter { it.extension=="kt" && listOf("/ui/engine/","/ui/components/").none { p -> p in it.invariantSeparatorsPath } }.filter { names.containsMatchIn(it.readText()) }.toList()
        assertEquals(emptyList<File>(),callers)
    }
    @Test fun transparentAlphaNarrowRectAndMirroredPhysicalEdgesStayFinite() {
        EngineHarness().use { h ->
            val profile=motionProfileId(MotionProfile.Control)
            val rect=MotionRect(h.clock,androidx.compose.ui.geometry.Rect(1f,0f,1.00001f,10f),EdgeRanges(100f,100f,100f,100f))
            val mirrored=MotionRect(h.clock,androidx.compose.ui.geometry.Rect(98.99999f,0f,99f,10f),EdgeRanges(100f,100f,100f,100f))
            rect.retarget(androidx.compose.ui.geometry.Rect(20f,30f,20.00001f,40f),profile)
            mirrored.retarget(androidx.compose.ui.geometry.Rect(79.99999f,30f,80f,40f),profile)
            repeat(30) {
                val stamp=FrameStamp(h.now+it*10_000_000L,it.toLong()); val a=rect.valueAt(stamp); val b=mirrored.valueAt(stamp)
                assertEquals(100-a.right,b.left,1e-5f); assertEquals(100-a.left,b.right,1e-5f)
                assertTrue(listOf(a.left,a.right).all { it.isFinite() })
            }
            val extreme=MotionFloat(h.clock,Float.MAX_VALUE,Float.MAX_VALUE)
            assertThrows(IllegalArgumentException::class.java) { extreme.retarget(-Float.MAX_VALUE,profile) }; assertEquals(Float.MAX_VALUE,extreme.target,0f)
            rect.dispose(); mirrored.dispose(); extreme.dispose()
        }
    }

}
