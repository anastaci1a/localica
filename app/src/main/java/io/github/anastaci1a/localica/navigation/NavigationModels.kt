package io.github.anastaci1a.localica.navigation

import java.util.UUID

enum class MainTab(val label: String) {
    Home("Home"), Library("Library"), Songs("Songs"), Albums("Albums"), Artists("Artists"),
    AlbumArtists("Album Artists"), Folders("Folders"), Playlists("Playlists"), Queues("Queues"), MostPlayed("Most played");
    companion object { val available get() = entries.filterNot { it == MostPlayed } }
}
enum class MediaKind(val label: String) {
    Song("Songs"), Album("Albums"), Artist("Artists"), AlbumArtist("Album Artists"), Folder("Folders"), Playlist("Playlists"), Queue("Queues")
}
data class MediaRef(val kind: MediaKind, val id: String)
data class BrowseRoute(
    val tab: MainTab,
    val collection: MediaRef? = null,
    val title: String? = null,
    val search: Boolean = false,
    val globalSearch: Boolean = false,
    val text: String = "",
    val filter: MediaKind? = null,
    val key: String = UUID.randomUUID().toString(),
    val queryCommitted: Boolean = false,
    val querySort: io.github.anastaci1a.localica.library.TrackSort? = null,
    val queryAscending: Boolean? = null,
)
data class NavigationState(
    val active: MainTab = MainTab.Home,
    val stacks: Map<MainTab, List<BrowseRoute>> = mapOf(MainTab.Home to listOf(BrowseRoute(MainTab.Home))),
    val history: List<MainTab> = emptyList(),
) {
    val route: BrowseRoute get() = stacks.getValue(active).last()
    fun switch(tab: MainTab): NavigationState = if (tab == active) this else copy(active = tab,
        stacks = if (tab in stacks) stacks else stacks + (tab to listOf(BrowseRoute(tab))), history = history + active)
    fun resetTab(tab: MainTab, clearLibraryFilter: Boolean = true): NavigationState {
        val root = stacks[tab]?.firstOrNull() ?: BrowseRoute(tab)
        return copy(stacks = stacks + (tab to listOf(if (tab == MainTab.Library && clearLibraryFilter) root.copy(filter = null) else root)))
    }
    fun open(route: BrowseRoute) = copy(stacks = stacks + (active to (stacks.getValue(active) + route)))
    fun update(route: BrowseRoute) = copy(stacks = stacks + (active to (stacks.getValue(active).dropLast(1) + route)))
    fun editSearch(next: BrowseRoute): NavigationState {
        val draft = next.copy(search = true, queryCommitted = false)
        return if (route.search && !route.queryCommitted) update(draft.copy(key = route.key))
            else open(draft.copy(key = UUID.randomUUID().toString()))
    }
    fun commitSearch(): NavigationState = if (route.search) update(route.copy(queryCommitted = true)) else this
    fun back(tabHistory: Boolean): NavigationState? {
        val stack = stacks.getValue(active)
        if (stack.size > 1) return copy(stacks = stacks + (active to stack.dropLast(1)))
        return if (tabHistory && history.isNotEmpty()) copy(active = history.last(), history = history.dropLast(1)) else null
    }
    fun reconcile(tabs: List<MainTab>): NavigationState {
        require(tabs.isNotEmpty())
        val selected = active.takeIf { it in tabs } ?: tabs.first()
        val kept = stacks.filterKeys { it in tabs }.toMutableMap()
        tabs.forEach { kept.putIfAbsent(it, listOf(BrowseRoute(it))) }
        return copy(active = selected, stacks = kept, history = history.filter { it in tabs })
    }
    companion object {
        fun fresh(tabs: List<MainTab>): NavigationState {
            val first = if (MainTab.Home in tabs) MainTab.Home else tabs.first()
            return NavigationState(first, tabs.associateWith { listOf(BrowseRoute(it)) })
        }
    }
}
/** How a long Return to top / return-to-current crosses a distant stretch. Reduced motion overrides it. */
enum class LongScrollStyle(val label: String) { FlyThrough("Fly-through"), JumpGlide("Jump, then glide"), Fade("Fade") }

data class InterfaceSettings(
    val tabs: List<MainTab> = listOf(MainTab.Home, MainTab.Library),
    val tabHistory: Boolean = true,
    val confirmExit: Boolean = false,
    val expandOnPlay: Boolean = true,
    val albumArtistFirst: Boolean = true,
    val reducedMotion: Boolean = false,
    val artworkTap: ArtworkAction = ArtworkAction.Lyrics,
    val artworkHold: ArtworkAction = ArtworkAction.Menu,
    /** #860: animation speed in tenths, 5..15 (0.5× to 1.5×); 10 is normal. Read it as [speedTenths] or [animationSpeed], the multiplier s: both repair a value outside 5..15 to the nearest step. */
    val animationSpeedTenths: Int = 10,
    /** #862: apply the platform animator duration scale (and its 0 as Reduce motion). */
    val respectSystemAnimationScale: Boolean = true,
    val artworkLayout: ArtworkLayout = ArtworkLayout.FullBackground,
    val artworkTransition: ArtworkTransition = ArtworkTransition.BlurThrough,
    val artworkSwipe: Boolean = true,
    val renderer: GlassRendererMode = GlassRendererMode.Normal,
    val grayTone: Float = .4f,
    val lyricDelayMs: Int = 0,
    val longScroll: LongScrollStyle = LongScrollStyle.FlyThrough,
) {
    val speedTenths: Int get() = animationSpeedTenths.coerceIn(MinimumAnimationSpeedTenths, MaximumAnimationSpeedTenths)
    val animationSpeed: Float get() = speedTenths / 10f
}
const val MinimumAnimationSpeedTenths = (io.github.anastaci1a.localica.ui.spec.MinimumAnimationSpeed * 10).toInt()
const val MaximumAnimationSpeedTenths = (io.github.anastaci1a.localica.ui.spec.MaximumAnimationSpeed * 10).toInt()
/** The old "Faster animations" (a 2/3 time scale) is exactly 1.5×. */
const val FasterAnimationSpeedTenths = 15

fun Float.normalizedGrayTone() = if (isFinite()) coerceIn(0f, 1f) else .4f

enum class GlassRendererMode(val label: String) {
    Normal("Normal"), FlatNone("None");

    companion object {
        fun fromStored(value: String?): GlassRendererMode = when (value) {
            "FlatNone" -> FlatNone
            else -> Normal
        }
    }
}

const val GlassBlurDefault = .2f
data class GlassAppearance(
    val blur: Float = GlassBlurDefault,
    val whiteTint: Float = .06f,
    val shadowStrength: Float = .12f,
    val shadowSpread: Float = .6f,
    val contrast: Float = .25f,
    val tabBlur: Float = .3f,
    val tabWhiteTint: Float = .16f,
    val shapeDamping: Float = 8f,
    val depth: Float = 1.35f,
    val contrastWeight: Float = 2f,
    val controlExpansion: Float = 1.75f,
)

enum class ArtworkAction(val label: String) {
    Lyrics("Toggle lyrics"), Menu("Show artwork menu"), View("View artwork"), Change("Change artwork"), None("Do nothing")
}

enum class ArtworkLayout(val label: String) { FullBackground("Full-background artwork"), Floating("Floating artwork with matte background") }

enum class ArtworkTransition(val label: String) { BlurThrough("Blur through"), Carousel("Carousel") }

/** Adaptive-contrast brightness weighting (#633): 1 is even. Weights above 1/trim limit
 * the effective trim (see effectiveGlassTrim), so every weight keeps brightness ordered. */
const val GlassContrastWeightMin = 1f
const val GlassContrastWeightMax = 8f
