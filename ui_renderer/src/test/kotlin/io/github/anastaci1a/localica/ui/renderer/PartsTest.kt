package io.github.anastaci1a.localica.ui.renderer

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import io.github.anastaci1a.localica.skin.glass.GlassSkin
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Holds the compiled code of the renderer and of the glass to the tables in docs/parts.md. */
class PartsTest {
    private val rows =
        File("../docs/parts.md")
            .readLines()
            .filter { "| `" in it }
            .map { it.split("|").map(String::trim) }

    private val own =
        ClassFileImporter()
            .importUrls(
                listOf(Stage::class, GlassSkin::class).map {
                    it.java.protectionDomain!!.codeSource.location
                }
            )

    private fun part(of: JavaClass): String? {
        // Code copied in from Compose names its own file, but the class around it names ours.
        val outer = generateSequence(of) { it.enclosingClass.orElse(null) }.last()
        // A tool of Android or Compose goes by its own name.
        val name = if (outer in own) outer.source.get().fileName.get() else outer.simpleName
        return rows.singleOrNull { "`$name`" in it[2] }?.get(1)
    }

    @Test
    fun aPartUsesExactlyThePartsOfItsRowAndAllStandAboveIt() {
        val used = own.flatMap { from ->
            val part = checkNotNull(part(from)) { from }
            from.directDependenciesFromSelf
                .mapNotNull { part(it.targetClass) }
                .filter { it != part }
                .map { "$part uses $it" }
        }
        val allowed = rows.flatMapIndexed { at, row ->
            val above = rows.take(at).map { it[1] }
            (row[4].split(", ") - "nothing").map { "${row[1]} uses ${it.takeIf(above::contains)}" }
        }
        fun lines(of: List<String>) = of.toSortedSet().joinToString("\n")
        assertEquals(lines(allowed), lines(used))
    }
}
