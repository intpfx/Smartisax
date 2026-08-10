package com.smartisanos.sidebar.toparea.music.core

import java.io.InputStream
import java.nio.charset.StandardCharsets

private const val FLAC_VORBIS_COMMENT_BLOCK = 4
private const val MAX_VORBIS_COMMENT_BLOCK_BYTES = 4 * 1024 * 1024
private const val MAX_VORBIS_COMMENT_COUNT = 4_096
private const val MAX_VORBIS_COMMENT_BYTES = 1024 * 1024

/** Returns the first embedded FLAC Vorbis comment containing valid LRC timestamps. */
fun extractFlacLrc(input: InputStream): String? {
    if (!input.readExact(4).contentEquals(byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte()))) {
        return null
    }

    var lastBlock = false
    while (!lastBlock) {
        val blockHeader = input.readExact(4)
        if (blockHeader.size != 4) return null
        lastBlock = blockHeader[0].toInt() and 0x80 != 0
        val blockType = blockHeader[0].toInt() and 0x7F
        val blockLength = ((blockHeader[1].toInt() and 0xFF) shl 16) or
            ((blockHeader[2].toInt() and 0xFF) shl 8) or
            (blockHeader[3].toInt() and 0xFF)

        if (blockType == FLAC_VORBIS_COMMENT_BLOCK && blockLength <= MAX_VORBIS_COMMENT_BLOCK_BYTES) {
            val block = input.readExact(blockLength)
            if (block.size != blockLength) return null
            parseVorbisComments(block).forEach { (key, value) ->
                if (key.isLrcCommentKey() && parseLrc(value).isNotEmpty()) return value
            }
        } else if (!input.skipExact(blockLength.toLong())) {
            return null
        }
    }
    return null
}

private fun parseVorbisComments(block: ByteArray): List<Pair<String, String>> {
    var offset = 0
    val vendorLength = block.readLittleEndianInt(offset) ?: return emptyList()
    offset += 4
    if (vendorLength < 0 || vendorLength > block.size - offset) return emptyList()
    offset += vendorLength

    val commentCount = block.readLittleEndianInt(offset) ?: return emptyList()
    offset += 4
    if (commentCount !in 0..MAX_VORBIS_COMMENT_COUNT) return emptyList()

    val comments = ArrayList<Pair<String, String>>(commentCount)
    repeat(commentCount) {
        val commentLength = block.readLittleEndianInt(offset) ?: return comments
        offset += 4
        if (commentLength !in 0..MAX_VORBIS_COMMENT_BYTES || commentLength > block.size - offset) {
            return comments
        }
        val comment = String(block, offset, commentLength, StandardCharsets.UTF_8)
        offset += commentLength
        val separator = comment.indexOf('=')
        if (separator > 0) {
            comments += comment.substring(0, separator).trim() to comment.substring(separator + 1)
        }
    }
    return comments
}

private fun ByteArray.readLittleEndianInt(offset: Int): Int? {
    if (offset < 0 || offset > size - 4) return null
    return (this[offset].toInt() and 0xFF) or
        ((this[offset + 1].toInt() and 0xFF) shl 8) or
        ((this[offset + 2].toInt() and 0xFF) shl 16) or
        ((this[offset + 3].toInt() and 0xFF) shl 24)
}

private fun InputStream.readExact(length: Int): ByteArray {
    if (length <= 0) return ByteArray(0)
    val result = ByteArray(length)
    var offset = 0
    while (offset < length) {
        val read = read(result, offset, length - offset)
        if (read < 0) return result.copyOf(offset)
        if (read == 0) continue
        offset += read
    }
    return result
}

private fun InputStream.skipExact(length: Long): Boolean {
    var remaining = length
    while (remaining > 0L) {
        val skipped = skip(remaining)
        if (skipped > 0L) {
            remaining -= skipped
        } else if (read() >= 0) {
            remaining -= 1L
        } else {
            return false
        }
    }
    return true
}

private fun String.isLrcCommentKey(): Boolean =
    equals("LYRICS", ignoreCase = true) ||
        equals("SYNCEDLYRICS", ignoreCase = true) ||
        equals("UNSYNCEDLYRICS", ignoreCase = true)
