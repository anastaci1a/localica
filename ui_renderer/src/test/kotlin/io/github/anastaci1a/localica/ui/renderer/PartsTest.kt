package io.github.anastaci1a.localica.ui.renderer

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/** Holds the compiled code to the table in docs/parts.md. */
class PartsTest {
    private val rows =
        File("../docs/parts.md")
            .readLines()
            .filter { ".kt`" in it }
            .map { it.split("|").map(String::trim) }

    private fun part(of: JavaClass): String {
        // Code copied in from Compose names its own file, but the class around it names ours.
        val outer = generateSequence(of) { it.enclosingClass.orElse(null) }.last()
        val file = outer.source.get().fileName.get()
        return rows.single { "`$file`" in it[2] }[1]
    }

    @Test
    fun aPartUsesExactlyThePartsOfItsRowAndAllStandAboveIt() {
        val own =
            ClassFileImporter().importUrl(Stage::class.java.protectionDomain!!.codeSource.location)
        val used = own.flatMap { from ->
            val part = part(from)
            from.directDependenciesFromSelf
                .filter { it.targetClass in own }
                .map { part(it.targetClass) }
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
