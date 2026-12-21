package io.github.anastaci1a.localica.playlist

import io.github.anastaci1a.localica.library.*
import java.util.UUID

data class ManualPlaylist(val id: String = UUID.randomUUID().toString(), val name: String,
    val createdAt: Long = System.currentTimeMillis(), val entries: List<SongRow> = emptyList(), val modifiedAt: Long = createdAt,
    val coverUri: String? = null, val order: SavedOrder = SavedOrder(entries.map { it.id }))
data class PlaylistState(val playlists: List<ManualPlaylist> = emptyList(), val loading: Boolean = true,
    val problem: String? = null)
object PlaylistEdits {
    fun nameAvailable(playlists: List<ManualPlaylist>, name: String, exceptId: String? = null): Boolean =
        name.isNotBlank() && playlists.none { it.id != exceptId && it.name.trim().equals(name.trim(), ignoreCase = true) }

    fun addToDestinations(playlists: List<ManualPlaylist>, ids: Set<String>, name: String, tracks: List<Track>): List<ManualPlaylist> {
        require(ids.isNotEmpty() || name.isNotBlank()) { "Choose a playlist or enter a new name." }
        require(ids.all { id -> playlists.any { it.id == id } }) { "A selected playlist is no longer available." }
        require(name.isBlank() || nameAvailable(playlists, name)) { "A playlist with this name already exists." }
        val edited = playlists.map { if (it.id in ids) append(it, tracks).copy(modifiedAt = System.currentTimeMillis()) else it }
        return if (name.isBlank()) edited else edited + append(ManualPlaylist(name = name.trim()), tracks)
    }
    fun append(playlist: ManualPlaylist, tracks: List<Track>): ManualPlaylist {
        val added = tracks.map { SongRow(UUID.randomUUID().toString(), it) }
        return playlist.copy(entries = playlist.entries + added,
            order = playlist.order.copy(manual = playlist.order.manual + added.map { it.id }))
    }
    fun remove(playlist: ManualPlaylist, ids: Set<String>): ManualPlaylist {
        val entries = playlist.entries.filterNot { it.id in ids }
        return playlist.copy(entries = entries, order = playlist.order.reconcile(entries.map { it.id }))
    }
    val order = OrderEdits("playlist", ManualPlaylist::entries, ManualPlaylist::order, SongRow::id, SongRow::track) { playlist, entries, saved ->
        playlist.copy(entries = entries, order = saved) }
    /** A rescan updates available metadata without losing unavailable references or occurrence IDs. */
    fun rows(playlist: ManualPlaylist, snapshot: LibrarySnapshot, query: LibraryQuery,
        tracks: Map<String, Track> = snapshot.tracksById): List<SongRow> {
        return LibraryQueries.rows(playlist.entries.map { it.copy(track = tracks[it.track.id] ?: it.track.copy(playCount = snapshot.trackPlays[it.track.id] ?: 0), sourcePlaylistId = playlist.id) }, query)
    }
}
/** The order edits of any list that pairs occurrence entries with a saved order; queues and playlists each hold one. */
class OrderEdits<L, E>(private val noun: String, private val entries: (L) -> List<E>, private val order: (L) -> SavedOrder, private val id: (E) -> String,
    private val track: (E) -> Track, private val copy: (L, List<E>, SavedOrder) -> L) {
    fun move(list: L, entryId: String, offset: Int): L {
        val from = entries(list).indexOfFirst { id(it) == entryId }
        return if (from < 0) list else reordered(list, OccurrenceMoves.byOffset(entries(list), from, offset))
    }
    private fun reordered(list: L, next: List<E>) = if (next == entries(list)) list else copy(list, next, SavedOrder(next.map(id)))
    /** A drag names the order it [saw]; a list that has changed since refuses the move. */
    fun moveBefore(list: L, ids: Set<String>, beforeId: String?, saw: List<String>? = null): L {
        require(saw == null || entries(list).map(id) == saw) { "The $noun changed. Try dragging again." }
        return reordered(list, OccurrenceMoves.before(entries(list), ids, beforeId, id))
    }
    /** Reverse the current physical order, not the retained automatic-sort baseline. */
    fun reverse(list: L) = reordered(list, entries(list).reversed())
    /** The entry [firstId] names, if any, stays first; every other entry is shuffled. */
    fun randomize(list: L, firstId: String? = null, random: kotlin.random.Random = kotlin.random.Random.Default): L {
        val first = entries(list).firstOrNull { id(it) == firstId }
        val rest = entries(list).filterNot { id(it) == firstId }.shuffled(random)
        val next = if (first == null) rest else listOf(first) + rest
        return copy(list, next, SavedOrder(next.map(id)))
    }
    fun sort(list: L, method: TrackSort, ascending: Boolean, snapshot: LibrarySnapshot? = null): L {
        val byId = entries(list).associateBy(id)
        val rows = entries(list).map { SongRow(id(it), track(it)) }
        val ids = snapshot?.let { LiveOrder(it).target(order(list), rows, method, ascending) } ?: order(list).apply(rows, method, ascending)
        return copy(list, ids.map(byId::getValue), order(list).copy(sort = method, ascending = ascending))
    }
    fun revertOrder(list: L, checkpoint: OrderCheckpoint): L {
        val current = entries(list).associateBy(id)
        val restored = checkpoint.reconcile(entries(list).map(id))
        return copy(list, restored.physical.map(current::getValue), restored.saved)
    }
    /** What an order command reports once [after] is published in place of [before]. */
    fun commit(before: L, after: L, currentEntryId: String? = null) = OrderCommit(entries(after), order(after),
        OrderCommit.hasChanged(order(before), order(after), entries(before), entries(after), id), currentEntryId)
}
