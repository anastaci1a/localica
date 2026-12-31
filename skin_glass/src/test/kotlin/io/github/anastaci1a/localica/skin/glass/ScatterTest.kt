package io.github.anastaci1a.localica.skin.glass

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ScatterTest {
    /**
     * The light of a page that is loading is never still, and in the plain skin letters end in a
     * gradient, so their steps do not show. The colors of a melt are numbers.
     */
    @Test
    fun `every other gradient and program goes through the scatter`() {
        val past = Regex("""(?<!scattered\()\b(RuntimeShader|\w*Gradient\w*)\(""")
        val found =
            File("..")
                .listFiles()!!
                .flatMap { it.resolve("src/main").walk() }
                .filter { it.extension == "kt" }
                .flatMap { file ->
                    past.findAll(file.readText()).map { file.name to it.groupValues[1] }
                }
        assertEquals(
            setOf(
                "Melt.kt" to "RuntimeShader",
                "PlainSkin.kt" to "horizontalGradient",
                "Scatter.kt" to "RuntimeShader",
                "Skin.kt" to "verticalGradient",
            ),
            found.toSet(),
        )
    }
}
