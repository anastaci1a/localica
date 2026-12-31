package io.github.anastaci1a.localica.skin.android

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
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
    private val opens = listOf(Kind.Menu, Kind.Sheet, Kind.Dialog, Kind.Notice)
    private val floats = listOf(Kind.Bar, Kind.Float)
    private val parts =
        listOf(Kind.SwitchTrack, Kind.SwitchThumb, Kind.SliderTrack, Kind.SliderThumb)
    private val either = listOf(true, false)
    private val contexts =
        GroupKind.entries.flatMap { container ->
            (opens + floats + Kind.Page).flatMap { on ->
                Role.entries.flatMap { role ->
                    either.flatMap { enabled ->
                        either.flatMap { selected ->
                            Sort.entries.flatMap { sort ->
                                either.flatMap { tile ->
                                    either.map { icon ->
                                        Context(
                                            container,
                                            on,
                                            role,
                                            enabled,
                                            selected,
                                            sort,
                                            tile,
                                            icon,
                                        )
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
                    val fill = recipe.fill.takeIf { kind !in parts }
                    assertTrue(
                        name,
                        off.containsAll(listOf(fill, title, recipe.parts?.quiet?.color)),
                    )
                }
                val onPage = context.on == Kind.Page
                if (!onPage && kind !in floats) {
                    assertNotEquals(name, materials.floating, recipe.material)
                }
                val first = kind in opens && context.on != Kind.Menu
                assertEquals(name, first && onPage, recipe.material == materials.opened)
                val asThePage = kind == Kind.Page || first && !onPage
                assertEquals(name, asThePage, recipe.material == materials.content)
            }
        }
    }

    /** onSurface, or surfaceContainerHighest, at .12 or .38, as Material's own controls have it. */
    @Test
    fun aControlThatIsNotAvailableHasTheColorsOfMaterial() {
        fun fill(kind: Kind, on: Boolean) =
            PlainSkin.recipe(
                    kind,
                    Context(GroupKind.List, Kind.Page, enabled = false, selected = on),
                )
                .fill!!
        val shades = either.flatMap { on -> parts.map { fill(it, on) } }
        assertEquals(
            listOf(
                "1f1d1b20 1fe6e0e9",
                "fffef7ff ff141218",
                "4b1d1b20 4be6e0e9",
                "ffa8a3aa ff646068",
                "1fe6e0e9 1f36343b",
                "ffa8a3aa ff646068",
                "1f1d1b20 1fe6e0e9",
                "ffa8a3aa ff646068",
            ),
            shades.map { "%08x %08x".format(it.light.toArgb(), it.dark.toArgb()) },
        )
        val (filled, rest) = either.map { fill(Kind.SliderTrack, it).light }
        assertEquals(0.38f, filled.compositeOver(rest).alpha, 0.003f)
    }

    @Test
    fun theWordsOfAButtonStandInAPill() {
        for (context in contexts.filter { it.container == GroupKind.Toolbar }) {
            val recipe = PlainSkin.recipe(Kind.Action, context)
            val alone = context.icon && recipe.parts?.flow == Flow.Icon
            assertTrue("$context", alone || context.on == Kind.Float || recipe.fill != null)
        }
    }
}
