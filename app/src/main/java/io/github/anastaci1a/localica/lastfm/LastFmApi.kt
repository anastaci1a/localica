package io.github.anastaci1a.localica.lastfm

import kotlinx.coroutines.*
import io.github.anastaci1a.localica.network.NetworkConsent
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class LastFmFailure(message: String, val retryable: Boolean = false) : Exception(message)
data class LastFmPage(val number: Int, val totalPages: Int, val tracks: List<LastFmTrack>)
data class LastFmRecentTrack(val artist: String, val title: String, val timestampSeconds: Long, val album: String? = null, val mbid: String? = null)
data class LastFmRecentPage(val number: Int, val totalPages: Int, val tracks: List<LastFmRecentTrack>)
fun interface LastFmApi {
    suspend fun page(username: String, number: Int): LastFmPage
    suspend fun recent(username: String, number: Int, from: Long, through: Long): LastFmRecentPage = throw LastFmFailure("Use a full rescan in this build.")
    /** The name and account count as Last.fm answers them, or null when it has no usable count for this song. */
    suspend fun info(username: String, track: LastFmTrack): LastFmTrack? = throw LastFmFailure("Use a full rescan in this build.")
}

/** Three fixed read-only HTTPS methods. Transport URLs, keys and raw API messages never reach diagnostics/UI. */
class HttpLastFmApi(private val key: String, private val consent: NetworkConsent,
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }) : LastFmApi {
    override suspend fun page(username: String, number: Int) = LastFmResponses.parse(request(linkedMapOf(
        "method" to "user.getTopTracks", "period" to "overall", "limit" to "200", "page" to number.toString(), "user" to username)))
    override suspend fun recent(username: String, number: Int, from: Long, through: Long) = LastFmResponses.recent(request(linkedMapOf(
        "method" to "user.getRecentTracks", "limit" to "200", "page" to number.toString(), "user" to username,
        "from" to from.toString(), "to" to through.toString())))
    override suspend fun info(username: String, track: LastFmTrack) = LastFmResponses.info(request(linkedMapOf(
        "method" to "track.getInfo", "artist" to track.artist, "track" to track.title, "username" to username, "autocorrect" to "0")), track)
    private suspend fun request(params: Map<String, String>): String = withContext(Dispatchers.IO) {
        if (!consent.allowed.value) throw LastFmFailure("Online features are off. Enable them before syncing.")
        check(key.isNotBlank())
        val query = (params + mapOf("format" to "json", "api_key" to key)).entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8") }
        val connection = connectionFactory(URL("https://ws.audioscrobbler.com/2.0/?$query"))
        try {
            connection.requestMethod = "GET"; connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000; connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/json")
            if (!consent.allowed.value) throw LastFmFailure("Online features are off. Enable them before syncing.")
            val status = connection.responseCode
            val failure = LastFmFailure(if (status == 429) "Last.fm rate limit reached. Try again later." else "Last.fm could not be reached.", status == 429 || status >= 500)
            val unknownSong = status == 404 && params["method"] == "track.getInfo"
            if (status != 200 && !unknownSong) throw failure
            val body = ((if (unknownSong) connection.errorStream else connection.inputStream) ?: throw failure).bufferedReader().use { reader ->
                val result = StringBuilder(); val buffer = CharArray(8192)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = reader.read(buffer); if (read < 0) break
                    if (result.length + read > 4_000_000) throw LastFmFailure("Last.fm returned an oversized response.")
                    result.append(buffer, 0, read)
                }
                result.toString()
            }
            if (unknownSong && !LastFmResponses.unknownSong(body)) throw failure
            body
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: LastFmFailure) { throw failure }
        catch (_: Exception) { throw LastFmFailure("Last.fm is unavailable. Your previous archive is kept.", true) }
        finally { connection.disconnect() }
    }
}

object LastFmResponses {
    private fun JSONObject.optionalText(key: String): String? = if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)
    private fun artist(track: JSONObject): String = when (val value = track.get("artist")) {
        is JSONObject -> value.optionalText("name") ?: value.optionalText("#text").orEmpty()
        is String -> value
        else -> error("Invalid artist")
    }
    private fun album(track: JSONObject): String? = when (val value = track.opt("album")) {
        is JSONObject -> value.optionalText("#text") ?: value.optionalText("name") ?: value.optionalText("title")
        is String -> value.takeIf(String::isNotBlank)
        else -> null
    }
    private fun rows(root: JSONObject): List<JSONObject> {
        val raw = when (val value = root.opt("track")) {
            null, JSONObject.NULL -> JSONArray()
            is JSONArray -> value
            is JSONObject -> JSONArray().put(value)
            else -> error("Invalid track list")
        }
        return (0 until raw.length()).map(raw::getJSONObject)
    }
    fun unknownSong(body: String): Boolean = try { JSONObject(body).optInt("error") == 6 } catch (_: org.json.JSONException) { false }
    private fun checkError(json: JSONObject) {
        if (!json.has("error")) return
        val code = json.getInt("error")
        throw LastFmFailure(when {
            code in setOf(6, 7) -> "The Last.fm username was not found or is private."
            code in setOf(10, 26) -> "The bundled Last.fm API key is unavailable."
            code == 29 -> "Last.fm rate limit reached. Try again later."
            else -> "Last.fm could not complete the request."
        }, code in setOf(8, 11, 16, 29))
    }
    private inline fun <T> response(body: String, read: (JSONObject) -> T): T {
        try { return read(JSONObject(body)) }
        catch (failure: LastFmFailure) { throw failure }
        catch (_: Exception) { throw LastFmFailure("Last.fm returned an invalid response. Your previous archive is kept.") }
    }
    fun parse(body: String): LastFmPage = response(body) { json ->
        checkError(json)
        val root = json.getJSONObject("toptracks"); val attr = root.getJSONObject("@attr")
        val page = attr.get("page").toString().toInt(); val total = attr.get("totalPages").toString().toInt()
        require(page > 0 && total in 0..10_000)
        val tracks = rows(root).map { track ->
            val artist = artist(track); val title = track.getString("name"); val plays = track.get("playcount").toString().toLong()
            require(artist.isNotBlank() && title.isNotBlank() && plays >= 0)
            val seconds = track.optionalText("duration")?.toLongOrNull()?.takeIf { it > 0 && it <= Long.MAX_VALUE / 1000 }
            LastFmTrack(artist, title, plays, album(track), track.optionalText("mbid"), seconds?.times(1000))
        }
        require(total != 0 || tracks.isEmpty())
        LastFmPage(page, maxOf(1, total), tracks)
    }
    fun recent(body: String): LastFmRecentPage = response(body) { json ->
        checkError(json)
        val root = json.getJSONObject("recenttracks"); val attr = root.getJSONObject("@attr")
        val page = attr.get("page").toString().toInt(); val total = attr.get("totalPages").toString().toInt()
        require(page > 0 && total in 0..10_000)
        val tracks = rows(root).mapNotNull { track ->
            if (track.optJSONObject("@attr")?.optString("nowplaying") == "true") return@mapNotNull null
            val date = track.optJSONObject("date") ?: error("Missing scrobble date")
            val timestamp = date.get("uts").toString().toLong(); require(timestamp >= 0)
            val artist = artist(track); val title = track.getString("name"); require(artist.isNotBlank() && title.isNotBlank())
            LastFmRecentTrack(artist, title, timestamp, album(track), track.optionalText("mbid"))
        }
        require(total != 0 || tracks.isEmpty())
        LastFmRecentPage(page, maxOf(1, total), tracks)
    }
    fun info(body: String, expected: LastFmTrack): LastFmTrack? = if (unknownSong(body)) null else response(body) { json ->
        checkError(json)
        val track = json.getJSONObject("track")
        val name = track.getString("name"); val artist = artist(track); require(artist.isNotBlank() && name.isNotBlank())
        // Never fall back to the global playcount. Only userplaycount is an account count.
        val plays = track.optionalText("userplaycount")?.toLong() ?: return@response null; require(plays >= 0)
        val duration = track.optionalText("duration")?.toLongOrNull()?.takeIf { it > 0 }
        expected.copy(artist = artist, title = name, plays = plays, durationMs = duration ?: expected.durationMs)
    }
}

/** One pacer covers every page, info request, and retry in a manual sync. */
class LastFmSync(private val api: LastFmApi, private val pause: suspend (Long) -> Unit = { delay(it) }) {
    private inner class Pacer(private val mayRequest: () -> Boolean) {
        var requests = 0
        suspend fun <T> call(request: suspend () -> T): T {
            for (attempt in 0..2) {
                if (requests++ > 0) pause(if (attempt == 0) 500 else 2000L * attempt)
                currentCoroutineContext().ensureActive()
                if (!mayRequest()) throw LastFmFailure("Online features or Last.fm are off. Your archive is kept.")
                try { return request() }
                catch (failure: LastFmFailure) { if (!failure.retryable || attempt == 2) throw failure }
            }
            error("Unreachable retry")
        }
    }
    suspend fun fetch(username: String, progress: suspend (LastFmProgress) -> Unit = {}, mayRequest: () -> Boolean = { true }): List<LastFmTrack> {
        val pacer = Pacer(mayRequest)
        val collected = linkedMapOf<String, LastFmTrack>(); var page = 1; var total = 1
        while (page <= total) {
            val response = pacer.call { api.page(username, page) }
            if (response.number != page || response.totalPages < page || response.tracks.isEmpty() && page < response.totalPages)
                throw LastFmFailure("Last.fm returned incomplete pagination. Your previous archive is kept.")
            total = maxOf(total, response.totalPages)
            response.tracks.forEach { track ->
                val old = collected[track.key]
                if (old == null || old.plays < track.plays) collected[track.key] = track
            }
            if (collected.size > 1_000_000 || total > 10_000) throw LastFmFailure("This Last.fm library is too large to sync.")
            progress(status(page, total, collected.values)); page++
        }
        return collected.values.toList()
    }
    /** Asks only for songs played since the last sync. It never pages through the whole account. */
    suspend fun refresh(username: String, archive: LastFmSnapshot, start: Long,
        report: suspend (LastFmProgress) -> Unit = {}, mayRequest: () -> Boolean = { true }): List<LastFmTrack> {
        val pacer = Pacer(mayRequest)
        // A song playing when the last sync started is dated before that start, but Last.fm received it later.
        val from = (archive.positionSeconds - 3600).coerceAtLeast(0)
        val changed = linkedMapOf<Pair<String, String>, MutableMap<Long, LastFmRecentTrack>>()
        val artists = hashSetOf<String>(); val albums = hashSetOf<Pair<String, String>>()
        fun count(play: LastFmRecentTrack) {
            val artist = LastFmNames.name(play.artist, "").artist; artists += artist
            if (!play.album.isNullOrBlank()) albums += artist to LastFmNames.album(play.album)
        }
        var page = 1; var total = 1
        while (page <= total) {
            val response = pacer.call { api.recent(username, page, from, start) }
            if (response.number != page || response.totalPages < page || response.tracks.isEmpty() && page < response.totalPages) throw LastFmFailure("Last.fm returned incomplete recent history. Your previous archive is kept.")
            total = maxOf(total, response.totalPages)
            // A play that arrives between two requests moves the pages, so the same play can be listed twice.
            response.tracks.filter { it.timestampSeconds in from until start }.forEach { play ->
                changed.getOrPut(name(play.artist, play.title)) { count(play); linkedMapOf() }.putIfAbsent(play.timestampSeconds, play)
            }
            report(LastFmProgress(page, total, changed.size, artists.size, albums.size, 30 * page / total))
            page++
        }
        artists.clear(); albums.clear()
        val result = archive.tracks.associateByTo(linkedMapOf<String, LastFmTrack>()) { it.key }
        val keys = result.values.groupByTo(linkedMapOf<Pair<String, String>, MutableList<String>>(), { name(it.artist, it.title) }, { it.key })
        fun rows(song: Pair<String, String>): List<LastFmTrack> = keys[song].orEmpty().map { result.getValue(it) }
        changed.entries.forEachIndexed { index, (song, plays) ->
            val latest = plays.values.first(); val own = rows(song)
            val asked = chosen(own, latest) ?: LastFmTrack(latest.artist, latest.title, 0, latest.album, latest.mbid)
            val info = pacer.call { api.info(username, asked) }?.takeIf { own.isEmpty() || name(it.artist, it.title) == song }
            val counted = if (info == null) own else rows(name(info.artist, info.title))
            val row = chosen(counted, latest) ?: asked.copy(artist = info?.artist ?: asked.artist, title = info?.title ?: asked.title)
            val sum = counted.sumOf { it.plays }
            // A total below the sum of several rows does not cover them all, so the new plays are added instead.
            val updated = if (info != null && (counted.size < 2 || info.plays >= sum)) info.plays - (sum - row.plays)
                else row.plays + plays.keys.count { it >= archive.positionSeconds }
            if (updated > 0 || counted.isNotEmpty()) {
                if (result.put(row.key, row.copy(plays = updated, durationMs = info?.durationMs ?: row.durationMs)) == null)
                    keys.getOrPut(name(row.artist, row.title)) { mutableListOf() } += row.key
            }
            count(latest)
            report(LastFmProgress(index + 1, changed.size, index + 1, artists.size, albums.size, 30 + 70 * (index + 1) / changed.size))
        }
        if (changed.isEmpty()) report(LastFmProgress(1, 1))
        return result.values.toList()
    }
    private fun name(artist: String, title: String) = normalize(artist) to normalize(title)
    private fun chosen(rows: List<LastFmTrack>, play: LastFmRecentTrack): LastFmTrack? =
        rows.firstOrNull { !it.mbid.isNullOrBlank() && normalize(it.mbid) == normalize(play.mbid) }
            ?: rows.firstOrNull { !it.album.isNullOrBlank() && normalize(it.album) == normalize(play.album) } ?: rows.maxByOrNull { it.plays }
    private fun status(page: Int, total: Int, tracks: Collection<LastFmTrack>): LastFmProgress = LastFmProgress(page, total, tracks.size,
        tracks.map { LastFmNames.name(it.artist, "").artist }.distinct().size,
        tracks.filter { !it.album.isNullOrBlank() }.map { LastFmNames.name(it.artist, "").artist to LastFmNames.album(it.album) }.distinct().size)
}
