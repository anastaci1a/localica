package io.github.anastaci1a.localica.skin.glass

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class FormingTest {
    @Test
    fun `a face starts as the page and ends as that of glass that stands`() {
        val dark = 1f
        val light = 0f
        for ((formed, tone, expected) in
            listOf(
                Triple(0f, light, floatArrayOf(1f, 0f, 0f)),
                Triple(0f, dark, floatArrayOf(1f, 0f, 0f)),
                Triple(0.5f, light, floatArrayOf(0.788f, 0.2955f, 0.09259f)),
                Triple(0.5f, dark, floatArrayOf(0.788f, 0.0394f, 0.1182f)),
                Triple(1f, light, floatArrayOf(0.582f, 0.679f, 0.27354f)),
                Triple(1f, dark, floatArrayOf(0.582f, 0.1164f, 0.3492f)),
            )) assertArrayEquals("$formed $tone", expected, face(formed, tone), 1e-5f)
    }
}
