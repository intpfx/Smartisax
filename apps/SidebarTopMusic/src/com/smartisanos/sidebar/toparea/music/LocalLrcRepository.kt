package com.smartisanos.sidebar.toparea.music

import android.content.Context
import android.provider.MediaStore
import android.os.Environment
import android.os.Handler
import com.smartisanos.sidebar.toparea.music.core.AudioFileCandidate
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.TimedLyricLine
import com.smartisanos.sidebar.toparea.music.core.extractFlacLrc
import com.smartisanos.sidebar.toparea.music.core.parseLrc
import com.smartisanos.sidebar.toparea.music.core.selectBestAudioPath
import com.smartisanos.sidebar.toparea.music.core.trackId
import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

internal class LocalLrcRepository(
    context: Context,
    private val mainHandler: Handler,
) : SidebarLyricsRepository {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SidebarMusicLrc").apply { isDaemon = true }
    }
    private val generation = AtomicInteger()

    override fun load(
        snapshot: MusicSessionSnapshot,
        callback: SidebarLyricsCallback,
    ) {
        val requestGeneration = generation.incrementAndGet()
        val requestedTrackId = trackId(snapshot)
        executor.execute {
            val lyrics = loadLyrics(snapshot)
            mainHandler.post {
                if (requestGeneration == generation.get()) {
                    callback.onLyricsLoaded(requestedTrackId, lyrics)
                }
            }
        }
    }

    private fun loadLyrics(snapshot: MusicSessionSnapshot): List<TimedLyricLine> {
        candidateFiles(snapshot).forEach { file ->
            readLrcFile(file)?.let { lyrics -> return lyrics }
        }

        val audioFile = resolveAudioFile(snapshot) ?: return emptyList()
        adjacentLrcFiles(audioFile, snapshot).forEach { file ->
            readLrcFile(file)?.let { lyrics -> return lyrics }
        }
        if (!audioFile.extension.equals("flac", ignoreCase = true)) return emptyList()
        val embeddedLrc = runCatching {
            val input = FileInputStream(audioFile).buffered()
            try {
                extractFlacLrc(input)
            } finally {
                input.close()
            }
        }.getOrNull() ?: return emptyList()
        return parseLrc(embeddedLrc)
    }

    private fun readLrcFile(file: File): List<TimedLyricLine>? {
        if (!file.isFile) return null
        return readText(file)
            ?.let { text -> parseLrc(text) }
            ?.takeIf { lyrics -> lyrics.isNotEmpty() }
    }

    @Suppress("DEPRECATION")
    private fun resolveAudioFile(snapshot: MusicSessionSnapshot): File? {
        if (snapshot.title.isBlank()) return null
        val projection = arrayOf(
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
        )
        val candidates = runCatching {
            val cursor = appContext.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.TITLE} = ?",
                arrayOf(snapshot.title),
                null,
            ) ?: return@runCatching emptyList()
            try {
                val pathIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val found = ArrayList<AudioFileCandidate>()
                while (cursor.moveToNext()) {
                    val path = cursor.getString(pathIndex)?.trim().orEmpty()
                    if (path.isNotEmpty()) {
                        found += AudioFileCandidate(
                            path = path,
                            title = cursor.getString(titleIndex).orEmpty(),
                            artist = cursor.getString(artistIndex).orEmpty(),
                            album = cursor.getString(albumIndex).orEmpty(),
                        )
                    }
                }
                found
            } finally {
                cursor.close()
            }
        }.getOrDefault(emptyList())
        return selectBestAudioPath(snapshot, candidates)?.let(::File)?.takeIf { file -> file.isFile }
    }

    private fun adjacentLrcFiles(audioFile: File, snapshot: MusicSessionSnapshot): List<File> {
        val parent = audioFile.parentFile ?: return emptyList()
        val artist = safeFilePart(snapshot.artist)
        val title = safeFilePart(snapshot.title)
        return listOf(
            File(parent, "${audioFile.nameWithoutExtension}.lrc"),
            File(parent, "$title.lrc"),
            File(parent, "$artist-$title.lrc"),
            File(parent, "$artist - $title.lrc"),
        ).distinctBy { file -> file.absolutePath }
    }

    override fun cancel() {
        generation.incrementAndGet()
    }

    override fun close() {
        cancel()
        executor.shutdownNow()
    }

    @Suppress("DEPRECATION")
    private fun candidateFiles(snapshot: MusicSessionSnapshot): List<File> {
        val artist = safeFilePart(snapshot.artist)
        val title = safeFilePart(snapshot.title)
        if (title.isEmpty()) return emptyList()
        val fileName = "${artist}\$\$${title}.lrc"
        return listOf(
            File(Environment.getExternalStorageDirectory(), "smartisan/music/lyric/$fileName"),
            File("/storage/emulated/0/smartisan/music/lyric", fileName),
            File("/sdcard/smartisan/music/lyric", fileName),
        ).distinctBy { file -> file.absolutePath }
    }

    private fun safeFilePart(value: String): String = value
        .replace('/', '_')
        .replace('\\', '_')
        .replace("..", "_")
        .trim()

    private fun readText(file: File): String? = runCatching {
        val bytes = file.readBytes()
        when {
            bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte() -> String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            else -> String(bytes, StandardCharsets.UTF_8)
        }
    }.getOrNull()
}
