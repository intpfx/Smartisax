package com.smartisanos.sidebar.toparea.music.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlacLyricsTest {
    @Test
    fun extractsTimestampedLyricsFromVorbisComment() {
        val lrc = "[00:18.69]赤道的边境 万里无云 天很清\n[00:22.92]爱你的事情 说了千遍 有回音"
        val flac = flacWithComments(
            "ARTIST=周杰伦&杨瑞代",
            "LYRICS=$lrc",
            "TITLE=爱的飞行日记",
        )

        assertEquals(lrc, extractFlacLrc(ByteArrayInputStream(flac)))
    }

    @Test
    fun rejectsPlainUnsynchronizedLyricsAndMalformedInput() {
        val plainLyrics = flacWithComments("LYRICS=只有纯文本，没有时间轴")

        assertNull(extractFlacLrc(ByteArrayInputStream(plainLyrics)))
        assertNull(extractFlacLrc(ByteArrayInputStream("not-flac".toByteArray())))
    }

    private fun flacWithComments(vararg comments: String): ByteArray {
        val commentBody = ByteArrayOutputStream().apply {
            writeLittleEndianInt(4)
            write("test".toByteArray())
            writeLittleEndianInt(comments.size)
            comments.forEach { comment ->
                val bytes = comment.toByteArray(Charsets.UTF_8)
                writeLittleEndianInt(bytes.size)
                write(bytes)
            }
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            write("fLaC".toByteArray())
            write(0x80 or 4)
            write((commentBody.size ushr 16) and 0xFF)
            write((commentBody.size ushr 8) and 0xFF)
            write(commentBody.size and 0xFF)
            write(commentBody)
            write(byteArrayOf(1, 2, 3, 4))
        }.toByteArray()
    }

    private fun ByteArrayOutputStream.writeLittleEndianInt(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }
}
