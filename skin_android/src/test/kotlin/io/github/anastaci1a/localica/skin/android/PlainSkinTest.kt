package io.github.anastaci1a.localica.skin.android

import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Flow
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.spec.Role
import io.github.anastaci1a.localica.ui.spec.Sort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainSkinTest {
    private val materials = PlainSkin.materials
    private val surfaces = listOf(materials.content, materials.floating, materials.opened)
    private val opens = listOf(Kind.Menu, Kind.Sheet, Kind.Dialog, Kind.Notice)
    private val floats = listOf(Kind.Bar, Kind.Float)
    private val either = listOf(true, false)
    private val contexts =
        GroupKind.entries.flatMap { container ->
            surfaces.flatMap { surface ->
                Role.entries.flatMap { role ->
                    either.flatMap { enabled ->
                        either.flatMap { selected ->
                            Sort.entries.flatMap { sort ->
                                either.flatMap { tile ->
                                    either.flatMap { icon ->
                                        either.map {
                                            Context(
                                                container,
                                                surface,
                                                role,
                                                enabled,
                                                selected,
                                                sort,
                                                tile,
                                                icon,
                                                it,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    @Test
    fun aPageAppearsAlongItsDiagonals() {
        val places = (0..2).flatMap { line -> (0..3).map { line to it } }
        val turns = places.groupBy { (line, column) -> PlainSkin.motion.turn(line, column, 3, 4) }
        val order = turns.toSortedMap().values.take(3)
        val item = { (line, column): Pair<Int, Int> -> 4 * line + column + 1 }
        assertEquals(listOf(listOf(1), listOf(2, 5), listOf(3, 6, 9)), order.map { it.map(item) })
    }

    @Test
    fun everyKindInEveryContext() {
        val off = listOf(null, PlainSkin.colors.disabled, PlainSkin.colors.fill)
        for (kind in Kind.entries) {
            for (context in contexts) {
                val name = "$kind in $context"
                val recipe = PlainSkin.recipe(kind, context)
                val title = recipe.parts?.title?.color
                val bare =
                    kind == Kind.Line || kind == Kind.SliderThumb && context.sort != Sort.Value
                assertEquals(name, bare, recipe == Recipe())
                if (!bare && kind !in opens + floats + Kind.Page + Kind.Picture) {
                    assertNotEquals(name, recipe.fill, title)
                }
                if (!context.enabled) {
                    assertTrue(
                        name,
                        off.containsAll(listOf(recipe.fill, title, recipe.parts?.quiet?.color)),
                    )
                }
                val onPage = context.surface == materials.content
                if (!onPage && kind !in floats) {
                    assertNotEquals(name, materials.floating, recipe.material)
                }
                val first = kind in opens && !context.selected
                assertEquals(name, first && onPage, recipe.material == materials.opened)
                val asThePage = kind == Kind.Page || first && !onPage
                assertEquals(name, asThePage, recipe.material == materials.content)
            }
        }
    }

    @Test
    fun theWordsOfAButtonStandInAPill() {
        for (context in contexts.filter { it.container == GroupKind.Toolbar }) {
            val recipe = PlainSkin.recipe(Kind.Action, context)
            val alone = context.icon && recipe.parts?.flow == Flow.Icon
            assertTrue("$context", alone || context.floats || recipe.fill != null)
        }
    }
}
