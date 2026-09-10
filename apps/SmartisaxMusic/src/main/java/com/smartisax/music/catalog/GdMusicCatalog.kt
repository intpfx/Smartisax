package com.smartisax.music.catalog

import android.util.JsonReader
import android.util.JsonToken
import com.smartisax.music.network.readCancellable
import kotlinx.coroutines.CancellationException
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.ResponseBody
import okio.Buffer
import java.io.IOException

internal const val MAX_GD_RESPONSE_BYTES = 512 * 1024

sealed class CatalogException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause) {
    class Network(
        cause: IOException,
    ) : CatalogException("GD catalog is unavailable", cause)

    class RejectedAsset(
        val assetUrl: String,
    ) : CatalogException("GD returned an untrusted media asset: $assetUrl")

    class InvalidResponse(
        message: String,
        cause: Throwable? = null,
    ) : CatalogException(message, cause)
}

data class CatalogTrack(
    val id: String,
    val name: String,
    val artists: List<String>,
    val album: String,
    val pictureId: String,
    val lyricId: String,
)

data class CatalogLyrics(
    val original: String,
    val translated: String,
)

interface MusicCatalog {
    suspend fun search(query: String): List<CatalogTrack>

    suspend fun getLyrics(lyricId: String): CatalogLyrics

    suspend fun resolveArtworkUrl(pictureId: String): HttpUrl

    suspend fun resolveAudioUrl(trackId: String): HttpUrl
}

class GdMusicCatalog(
    private val callFactory: Call.Factory,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL,
) : MusicCatalog {
    override suspend fun search(query: String): List<CatalogTrack> = request(
        parameters = mapOf(
            "types" to "search",
            "source" to "netease",
            "name" to query.trim(),
            "count" to "8",
            "pages" to "1",
        ),
        parse = ::parseSearchResults,
    )

    override suspend fun getLyrics(lyricId: String): CatalogLyrics = request(
        parameters = mapOf(
            "types" to "lyric",
            "source" to "netease",
            "id" to lyricId.trim(),
        ),
        parse = ::parseLyrics,
    )

    override suspend fun resolveArtworkUrl(pictureId: String): HttpUrl = request(
        parameters = mapOf(
            "types" to "pic",
            "source" to "netease",
            "id" to pictureId.trim(),
            "size" to "500",
        ),
        parse = ::parseAssetUrl,
    )

    override suspend fun resolveAudioUrl(trackId: String): HttpUrl = request(
        parameters = mapOf(
            "types" to "url",
            "source" to "netease",
            "id" to trackId.trim(),
            "br" to "128",
        ),
        parse = ::parseAssetUrl,
    )

    private suspend fun <T> request(
        parameters: Map<String, String>,
        parse: (JsonReader) -> T,
    ): T {
        val url = baseUrl.newBuilder().apply {
            parameters.forEach(::addQueryParameter)
        }.build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()

        return try {
            callFactory.newCall(request).readCancellable { response ->
                if (!response.isSuccessful) {
                    throw CatalogException.InvalidResponse("GD catalog returned HTTP ${response.code}")
                }
                try {
                    response.body.openBoundedJsonReader().use(parse)
                } catch (error: CatalogException) {
                    throw error
                } catch (error: IOException) {
                    throw error
                } catch (error: Exception) {
                    throw CatalogException.InvalidResponse("GD catalog returned invalid JSON", error)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: CatalogException) {
            throw error
        } catch (error: IOException) {
            throw CatalogException.Network(error)
        }
    }

    private fun parseSearchResults(reader: JsonReader): List<CatalogTrack> {
        check(reader.peek() == JsonToken.BEGIN_ARRAY) { "Expected a search result array" }
        val tracks = mutableListOf<CatalogTrack>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            parseTrack(reader)?.let { track ->
                if (tracks.size < MAX_SEARCH_RESULTS) tracks += track
            }
        }
        reader.endArray()
        return tracks
    }

    private fun parseTrack(reader: JsonReader): CatalogTrack? {
        var id = ""
        var name = ""
        var artists = emptyList<String>()
        var album = ""
        var pictureId = ""
        var lyricId = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "id" -> id = reader.readBoundedText(MAX_TRACK_ID_LENGTH)
                "name" -> name = reader.readBoundedText(MAX_TRACK_NAME_LENGTH)
                "artist" -> artists = reader.readArtists()
                "album" -> album = reader.readBoundedText(MAX_ALBUM_LENGTH)
                "pic_id" -> pictureId = reader.readBoundedText(MAX_ASSET_ID_LENGTH)
                "lyric_id" -> lyricId = reader.readBoundedText(MAX_ASSET_ID_LENGTH)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (!TRACK_ID_PATTERN.matches(id) || name.isEmpty()) {
            return null
        }
        return CatalogTrack(id, name, artists, album, pictureId, lyricId)
    }

    private fun parseLyrics(reader: JsonReader): CatalogLyrics {
        check(reader.peek() == JsonToken.BEGIN_OBJECT) { "Expected a lyric object" }
        var original = ""
        var translated = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "lyric" -> original = reader.readBoundedText(MAX_LYRIC_LENGTH)
                "tlyric" -> translated = reader.readBoundedText(MAX_LYRIC_LENGTH)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return CatalogLyrics(original, translated)
    }

    private fun parseAssetUrl(reader: JsonReader): HttpUrl {
        check(reader.peek() == JsonToken.BEGIN_OBJECT) { "Expected an asset object" }
        var rawUrl = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "url" -> rawUrl = reader.readBoundedText(MAX_ASSET_URL_LENGTH)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        val url = rawUrl.toHttpUrlOrNull()
        val trustedHost = url?.host == NETEASE_ASSET_HOST ||
            url?.host?.endsWith(".$NETEASE_ASSET_HOST") == true
        if (url == null || url.scheme != "https" || !trustedHost) {
            throw CatalogException.RejectedAsset(rawUrl)
        }
        return url
    }

    private fun JsonReader.readArtists(): List<String> {
        if (peek() != JsonToken.BEGIN_ARRAY) {
            skipValue()
            return emptyList()
        }
        val artists = mutableListOf<String>()
        beginArray()
        while (hasNext()) {
            val artist = readBoundedText(MAX_ARTIST_LENGTH)
            if (artist.isNotEmpty() && artists.size < MAX_ARTIST_COUNT) artists += artist
        }
        endArray()
        return artists
    }

    private fun JsonReader.readBoundedText(maximumLength: Int): String {
        if (peek() != JsonToken.STRING) {
            skipValue()
            return ""
        }
        return nextString().trim().take(maximumLength)
    }

    private fun ResponseBody.openBoundedJsonReader(): JsonReader {
        val declaredLength = contentLength()
        if (declaredLength > MAX_GD_RESPONSE_BYTES) {
            throw CatalogException.InvalidResponse("GD catalog response exceeds size limit")
        }

        val boundedBuffer = Buffer()
        val responseSource = source()
        var remaining = MAX_GD_RESPONSE_BYTES.toLong() + 1L
        while (remaining > 0L) {
            val read = responseSource.read(boundedBuffer, minOf(8_192L, remaining))
            if (read == -1L) break
            remaining -= read
        }
        if (boundedBuffer.size > MAX_GD_RESPONSE_BYTES) {
            throw CatalogException.InvalidResponse("GD catalog response exceeds size limit")
        }
        val charset = contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        return JsonReader(boundedBuffer.inputStream().reader(charset))
    }

    private companion object {
        val DEFAULT_BASE_URL = "https://music-api.gdstudio.xyz/api.php".toHttpUrl()
        const val NETEASE_ASSET_HOST = "music.126.net"
        const val MAX_TRACK_ID_LENGTH = 40
        const val MAX_SEARCH_RESULTS = 8
        val TRACK_ID_PATTERN = Regex("[A-Za-z0-9_-]{1,$MAX_TRACK_ID_LENGTH}")
        const val MAX_TRACK_NAME_LENGTH = 160
        const val MAX_ARTIST_LENGTH = 120
        const val MAX_ARTIST_COUNT = 8
        const val MAX_ALBUM_LENGTH = 160
        const val MAX_ASSET_ID_LENGTH = 80
        const val MAX_ASSET_URL_LENGTH = 4_096
        const val MAX_LYRIC_LENGTH = 100_000
    }
}
