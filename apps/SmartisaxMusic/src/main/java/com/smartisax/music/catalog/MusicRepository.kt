package com.smartisax.music.catalog

import android.content.Context
import com.smartisax.music.cache.CachedMusicTrack
import com.smartisax.music.cache.MusicAssetDownloader
import com.smartisax.music.cache.OfflineMusicCache
import com.smartisax.music.network.SmartisaxNetwork
import com.smartisax.music.playback.OnlinePlaybackSelection
import com.smartisax.music.playback.OnlineSelectionResolver
import com.smartisax.music.playback.ResolvedOnlineSelection
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** App-wide data owner; neither a WebView nor an Activity owns audio or cached files. */
class MusicRepository(
    private val catalog: MusicCatalog,
    private val cacheStore: OfflineMusicCache,
    private val downloader: MusicAssetDownloader,
) {
    private val onlineResolver = OnlineSelectionResolver(catalog)

    suspend fun search(query: String): List<CatalogTrack> = withContext(Dispatchers.IO) {
        val normalized = query.trim().take(160)
        val local = cachedTracks().filter { track ->
            normalized.isBlank() || (listOf(track.name, track.album) + track.artists)
                .any { it.contains(normalized, ignoreCase = true) }
        }
        if (normalized.isBlank()) return@withContext local
        val online = try {
            catalog.search(normalized)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (local.isEmpty()) throw error
            emptyList()
        }
        (local + online).distinctBy { it.id }.take(24)
    }

    suspend fun resolve(track: CatalogTrack): ResolvedOnlineSelection = withContext(Dispatchers.IO) {
        cacheStore.find(track.id)?.let { cached ->
            return@withContext ResolvedOnlineSelection(cached.selection(), cached.lyrics)
        }
        onlineResolver.resolve(track)
    }

    suspend fun cache(track: CatalogTrack, onProgress: (Double) -> Unit = {}) {
        if (contains(track.id)) { onProgress(1.0); return }
        // Metadata failures are optional for streaming, but cannot publish an incomplete cache.
        val lyrics = if (track.lyricId.isBlank()) CatalogLyrics("", "") else catalog.getLyrics(track.lyricId)
        val audio = catalog.resolveAudioUrl(track.id)
        val artwork = track.pictureId.takeIf { it.isNotBlank() }?.let { catalog.resolveArtworkUrl(it) }
        cacheStore.save(track, lyrics) { audioFile, artworkFile ->
            downloader.download(audio, audioFile, false, OfflineMusicCache.TRACK_LIMIT) { onProgress(it * 0.90) }
            if (artwork != null) {
                downloader.download(artwork, artworkFile, true, OfflineMusicCache.ARTWORK_LIMIT) { onProgress(0.90 + it * 0.09) }
            }
        }
        onProgress(1.0)
    }

    suspend fun remove(id: String) = cacheStore.remove(id)
    fun contains(id: String): Boolean = cacheStore.contains(id)
    fun cachedTracks(): List<CatalogTrack> = cacheStore.tracks()
    fun artworkFile(id: String): File? = cacheStore.find(id)?.artwork
    fun audioFile(id: String): File? = cacheStore.find(id)?.audio

    private fun CachedMusicTrack.selection(): OnlinePlaybackSelection = OnlinePlaybackSelection(
        track.id, track.name, track.artists, track.album, track.pictureId, track.lyricId,
        artwork?.toURI()?.toString(),
    )

    companion object {
        @Volatile private var instance: MusicRepository? = null
        fun get(context: Context): MusicRepository = instance ?: synchronized(this) {
            instance ?: MusicRepository(
                GdMusicCatalog(SmartisaxNetwork.catalogClient),
                OfflineMusicCache(File(context.applicationContext.filesDir.canonicalFile, "music-cache-v1")),
                MusicAssetDownloader(SmartisaxNetwork.streamingClient),
            ).also { instance = it }
        }
    }
}
