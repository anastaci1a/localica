package io.github.anastaci1a.localica.ui.renderer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.translate
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.anastaci1a.localica.ui.skin.GroupKind
import io.github.anastaci1a.localica.ui.skin.Kind
import io.github.anastaci1a.localica.ui.skin.Lettering
import io.github.anastaci1a.localica.ui.skin.Recipe
import io.github.anastaci1a.localica.ui.skin.Skin
import io.github.anastaci1a.localica.ui.spec.ElementList
import io.github.anastaci1a.localica.ui.spec.PageGroup
import io.github.anastaci1a.localica.ui.spec.Screen
import io.github.anastaci1a.localica.ui.spec.Section
import io.github.anastaci1a.localica.ui.spec.Toolbar

/** Compose keeps seven elements of each type to use them again. So many types keep a window. */
private const val TYPES = 3

/** What goes past its end also when it fits. */
private val PULLED = setOf(Kind.Page, Kind.Sheet)

/**
 * The first row of a [block], or its last. It is so much taller that the other corners are gone,
 * and stays a round rectangle, because Android cuts to one without a path.
 */
private data class End(private val block: Shape, private val first: Boolean) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val more = size.width
        val whole =
            block.createOutline(size.copy(height = size.height + more), layoutDirection, density)
        if (first || whole !is Outline.Rounded) return whole
        return Outline.Rounded(whole.roundRect.translate(Offset(0f, -more)))
    }
}

/** This recipe of a whole block for the row [at] a place up to the [last]. */
private fun Recipe.piece(at: Int, last: Int) =
    when {
        shape == RectangleShape || last == 0 -> this
        at == 0 || at == last -> copy(shape = End(shape, first = at == 0))
        else -> copy(shape = RectangleShape)
    }

/**
 * Whether all is seen at once, in a sheet also at its lower stop: one that has grown keeps the
 * finger it was led by (aSheetGrowsIfItsContentFitsOnlyTheHigherStopAndNotIfItFitsTheLower).
 */
@Composable
private fun LazyGridState.fits(sliding: Sliding?): Boolean {
    val most = sliding?.most ?: Float.POSITIVE_INFINITY
    return remember(this, most) {
            derivedStateOf { layoutInfo.totalItemsCount > 0 && !exceeds(most) }
        }
        .value
}

/** Gives so many items of a page their numbers, and says the first. */
private fun numbers(): (Int) -> Int {
    var above = 0
    return { count -> above.also { above += count } }
}

/** What an item of a page is moved by, given its number there. */
private typealias Moves = @Composable LazyGridItemScope.(at: Int) -> Modifier

/**
 * How an item of a page comes and goes in this [skin], and goes past the end with the page. It
 * travels where [content] or [columns] are new and give it another number. Else what lies above it
 * says where it is in every frame, and Compose would let it lag behind that:
 * whatLiesBelowARowGoesAlongWithItsHeightAndTravelsOnlyToAnotherPlace.
 */
@Composable
private fun Past<*>.movesIn(skin: Skin, content: List<PageGroup>, columns: Int): Moves {
    val order = content to columns
    var stood by remember { mutableStateOf(order) }
    SideEffect { stood = order }
    val new = stood != order
    return { at ->
        // One that was out of view has no last number, and comes in with the others.
        val last = remember(columns) { Ref<Int>() }
        val travels = new && last.value != at
        SideEffect { last.value = at }
        skin.motion
            .run { Modifier.animateItem(move(), change.takeIf { travels }, move()) }
            .shifted()
    }
}

/**
 * The groups in the content of [screen], as rows or as tiles, scrolled as [past] says: the page,
 * and what scrolls in a sheet, a dialog and a notice. It leaves [room] around them, and [top], if
 * any, comes first. While it [passes], no line in view stays. Its rows may be the [first] or the
 * [last] of a thing.
 */
@Composable
internal fun Page(
    screen: Screen,
    past: Past<LazyGridState>,
    stage: Stage,
    room: PaddingValues,
    modifier: Modifier,
    passes: () -> Boolean = { false },
    first: Boolean = false,
    last: Boolean = false,
    top: (@Composable () -> Unit)? = null,
) {
    val skin = stage.skin
    val list = past.state
    val content = screen.content
    // Derived, so a finger on a slider lays the page out only when it changes the number.
    val columns by
        remember(screen) {
            derivedStateOf {
                content.firstNotNullOfOrNull { (it as? ElementList)?.columns }?.now(stage.live) ?: 1
            }
        }
    val arrival = arrival(list, skin, stage.appearance, passes, content)
    val scrolls =
        remember(list, stage.scrolls) {
            // Before its first layout a list does not know yet.
            derivedStateOf { stage.scrolls(list) || list.layoutInfo.totalItemsCount == 0 }
        }
    val pulls = past.moves && stage.on in PULLED
    val fits = pulls && list.fits(stage.sliding)
    val own =
        remember(stage, arrival, scrolls, pulls) {
            stage.copy(arrival = arrival, scrolls = { pulls || scrolls.value }, goals = null)
        }
    val moves = past.movesIn(skin, content, columns)
    val effect = past.effect()
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        modifier
            // Compose tells the effect of a list that fits nothing:
            // aPageThatFitsMovesAtBothEndsAndAMenuAndADialogThatFitDoNot.
            .scrollable(
                rememberScrollableState { 0f },
                Orientation.Vertical,
                effect,
                enabled = fits,
                reverseDirection = true,
            )
            // Android's stretch draws the covers and their light as one.
            .overscroll(effect)
            .lit(arrival),
        list,
        contentPadding = room,
        // Cells overlap, so the words of a tile are as far inside its cell as those of a row.
        horizontalArrangement = Arrangement.spacedBy(stage.tiles.width - stage.room * 2),
        // Or Compose lets what lies in it wait for a scroll that cannot come.
        userScrollEnabled = scrolls.value && !fits,
        overscrollEffect = effect?.withoutVisualEffect(),
    ) {
        val next = numbers()
        // Not the id alone, which in a notice is also that of its words.
        // An empty line with no room above it would count as scrolled away, and a pull as a scroll.
        if (top != null) line(screen.id.value to null, next(1), moves) { top() }
        for (group in content) {
            Rows(group, own, next, moves).run {
                title()
                if (group is Toolbar) strip(group)
                else
                    elements(
                        tile = columns > 1 && (group as? ElementList)?.columns != null,
                        follows = group != content.first(),
                        first = first && group == content.first(),
                        last = last && group == content.last(),
                    )
                description()
            }
        }
    }
}

/**
 * Compose brings a focused row into the whole window. This keeps it clear of the bars in [room].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun clear(room: PaddingValues): BringIntoViewSpec {
    val density = LocalDensity.current
    return remember(room, density) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
                with(density) {
                    val top = room.calculateTopPadding().toPx()
                    val free = containerSize - top - room.calculateBottomPadding().toPx()
                    super.calculateScrollDistance(offset - top, size, free)
                }
        }
    }
}

private fun LazyGridScope.line(
    key: Any,
    at: Int,
    moves: Moves,
    content: @Composable (Modifier) -> Unit,
) = item(key, { GridItemSpan(maxLineSpan) }) { content(moves(at)) }

/** What a page shows of a [group], whose items get the [next] numbers. */
private class Rows(
    private val group: PageGroup,
    private val stage: Stage,
    private val next: (Int) -> Int,
    private val moves: Moves,
) {
    private val skin = stage.skin
    private val spacing = skin.spacing
    private val container = if (group is Section) GroupKind.Section else GroupKind.List
    private val block = skin.recipe(Kind.Group, stage.asks(container))

    // A block keeps the room to its sides that rows without one give to their words.
    private val flat = block.material == null
    private val side = if (flat) 0.dp else stage.room

    fun LazyGridScope.title() =
        beside(
            group.id.value,
            group.title,
            block.parts?.title,
            spacing.edge,
            if (stage.on == Kind.Page) spacing.edge else spacing.gap,
            Modifier.semantics { heading() },
        )

    fun LazyGridScope.description() =
        beside(
            group.id.value to container,
            (group as? Section)?.description,
            block.parts?.quiet,
            spacing.gap,
            spacing.gap,
        )

    private fun LazyGridScope.beside(
        key: Any,
        words: String?,
        lettering: Lettering?,
        above: Dp,
        below: Dp,
        named: Modifier = Modifier,
    ) {
        if (words == null || lettering == null) return
        val room = lettering.room ?: Modifier.padding(top = above, bottom = below)
        line(key, next(1), moves) {
            val sides = it.padding(horizontal = side + stage.room)
            val own = sides.then(room).then(named).grows(stage, container)
            Words(words, lettering, stage.appearance, own)
        }
    }

    fun LazyGridScope.strip(toolbar: Toolbar) {
        val side = if (stage.on == Kind.Page) stage.room else spacing.edge
        line(toolbar.id.value to GroupKind.Toolbar, next(1), moves) {
            Box(it.padding(horizontal = side)) { Strip(toolbar, stage) }
        }
    }

    /** The elements, each as a [tile] or as a row. The group [follows] another. */
    fun LazyGridScope.elements(tile: Boolean, follows: Boolean, first: Boolean, last: Boolean) {
        val lastIndex = group.elements.lastIndex
        val from = next(group.elements.size)
        val place = stage.asks(container, tile)
        val lies = block.material?.let { stage.copy(surface = it, texts = null) } ?: stage
        // Compose asks for the keys a few hundred places around what is in view:
        // aLongListIsAskedOnlyForPlacesNearbyAndForIdsWithoutElements.
        items(
            group.elements.size,
            { group.idAt(it).value },
            { GridItemSpan(if (tile) 1 else maxLineSpan) },
            { it % TYPES },
        ) {
            ElementView(
                group,
                it,
                place,
                lies,
                moves(from + it).run {
                    if (group is Section) piece(group, it, follows)
                    else if (tile) padding(horizontal = stage.room - stage.tiles.width / 2)
                    else this
                },
                first && flat && it == 0,
                last && flat && it == lastIndex,
            )
        }
    }

    /**
     * What lies below the row [at] a place of a [section], and around it at an end without words.
     */
    @Composable
    private fun Modifier.piece(section: Section, at: Int, follows: Boolean): Modifier {
        val last = section.elements.lastIndex
        val above = if (at == 0 && section.title == null && follows) spacing.blocks else 0.dp
        val below = if (at == last && section.description == null) spacing.blocks else 0.dp
        val own = section.elements[at].now(stage.live).held
        val room = padding(side, above, side, below)
        return with(stage) { room.bears(own, block.piece(at, last)) }
    }
}
