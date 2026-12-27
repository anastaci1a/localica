package io.github.anastaci1a.localica.skin.android

import io.github.anastaci1a.localica.ui.skin.Context
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.spec.GroupKind
import io.github.anastaci1a.localica.ui.spec.Role
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainSkinTest {
    private val materials = PlainSkin.materials
    private val surfaces = listOf(materials.content, materials.floating, materials.onFloating)
    private val either = listOf(true, false)
    private val contexts =
        GroupKind.entries.flatMap { container ->
            surfaces.flatMap { surface ->
                Role.entries.flatMap { role ->
                    either.flatMap { enabled ->
                        either.map { Context(container, surface, role, enabled, selected = it) }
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
                assertNotEquals(name, recipe.fill, title)
                if (!context.enabled) {
                    assertTrue(
                        name,
                        off.containsAll(listOf(recipe.fill, title, recipe.parts?.quiet?.color)),
                    )
                }
                if (context.surface != materials.content) {
                    assertNotEquals(name, materials.floating, recipe.material)
                }
            }
        }
    }
}
