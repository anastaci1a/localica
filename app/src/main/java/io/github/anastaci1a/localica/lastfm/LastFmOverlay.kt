package io.github.anastaci1a.localica.lastfm

/** The archive is immutable. Only qualified local plays committed after its baseline are temporary additions. */
data class LastFmOverlay(val counts: Map<String, Long>, val additions: Long, val sourceSnapshot: LastFmSnapshot? = null)

internal fun LastFmMatches.withLocalOverlay(snapshot: LastFmSnapshot?, local: Map<String, Long>): LastFmOverlay {
    val baseline = snapshot?.localBaseline ?: return LastFmOverlay(counts, 0, snapshot)
    io.github.anastaci1a.localica.diagnostics.WorkCounters.lastFmOverlays.incrementAndGet()
    fun added(id: String) = ((local[id] ?: 0L).coerceAtLeast(0) - (baseline[id] ?: 0L).coerceAtLeast(0)).coerceAtLeast(0)
    return LastFmOverlay(counts.mapValues { (id, count) -> addPlays(count, added(id)) },
        local.keys.fold(0L) { total, id -> addPlays(total, added(id)) }, snapshot)
}

internal fun addPlays(a: Long, b: Long): Long = if (a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
