package io.github.anastaci1a.localica.skin.android

import io.github.anastaci1a.localica.ui.skin.Context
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
    private val surfaces =
        listOf(materials.content, materials.floating, materials.opened, materials.onFloating)
    private val opens = listOf(Kind.Menu, Kind.Sheet, Kind.Dialog, Kind.Notice)
    private val either = listOf(true, false)
    private val contexts =
        GroupKind.entries.flatMap { container ->
            surfaces.flatMap { surface ->
                Role.entries.flatMap { role ->
                    either.flatMap { enabled ->
                        either.flatMap { selected ->
                            Sort.entries.flatMap { sort ->
                                either.map {
                                    Context(container, surface, role, enabled, selected, sort, it)
                                }
                            }
                        }
                    }
                }
            }
        }

    @Test
    fun everyKindInEveryContext() {
        val off = listOf(null, PlainSkin.colors.disabled, PlainSkin.colors.fill)
        for (kind in Kind.entries) {
            for (context in contexts) {
                val name = "$kind in $context"
                val recipe = PlainSkin.recipe(kind, context)
                val title = recipe.parts?.title?.color
                val bare = kind == Kind.SliderThumb && context.sort != Sort.Value
                assertEquals(name, bare, recipe == Recipe())
                if (!bare && kind !in opens + Kind.Bar) assertNotEquals(name, recipe.fill, title)
                if (!context.enabled) {
                    assertTrue(
                        name,
                        off.containsAll(listOf(recipe.fill, title, recipe.parts?.quiet?.color)),
                    )
                }
                val onPage = context.surface == materials.content
                if (!onPage && kind != Kind.Bar) {
                    assertNotEquals(name, materials.floating, recipe.material)
                }
                assertEquals(name, kind in opens && onPage, recipe.material == materials.opened)
                assertEquals(name, kind in opens && !onPage, recipe.material == materials.content)
            }
        }
    }
}
