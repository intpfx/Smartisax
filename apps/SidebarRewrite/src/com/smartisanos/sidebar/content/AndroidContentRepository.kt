package com.smartisanos.sidebar.content

import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.File

internal class AndroidContentRepository(context: Context) {
    private val appContext = context.applicationContext

    fun load(kind: ContentKind): List<ContentItem> = ContentModel.build(
        selectedKind = kind,
        rows = when (kind) {
            ContentKind.CLIPBOARD -> loadClipboard()
            ContentKind.RECENT_PHOTO -> loadMedia(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, kind)
            ContentKind.RECENT_FILE -> loadRecentFiles()
            ContentKind.QUICK_SNIPPET -> loadQuickSnippets()
        },
    )

    private fun loadClipboard(): List<RawContentItem> {
        val clipboard = appContext.getSystemService(ClipboardManager::class.java)
        val history = runCatching {
            val facade = Class.forName("smartisanos.api.ClipboardManagerSmt")
                .getMethod("getInstance")
                .invoke(null)
            @Suppress("UNCHECKED_CAST")
            facade.javaClass
                .getMethod("getCopyHistory", ClipboardManager::class.java)
                .invoke(facade, clipboard) as? List<Any>
        }.getOrNull().orEmpty()

        val rows = history.mapNotNull { item ->
            val content = item.readField("mContent") as? String ?: return@mapNotNull null
            val timestamp = (item.readField("mTimeStamp") as? Number)?.toLong() ?: 0L
            RawContentItem(
                sourceId = "$timestamp:${content.hashCode()}",
                kind = ContentKind.CLIPBOARD,
                primaryText = content,
                timestamp = timestamp,
                text = content,
            )
        }
        if (rows.isNotEmpty()) return rows

        val primary = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(appContext)
            ?.toString()
            ?: return emptyList()
        return listOf(
            RawContentItem(
                sourceId = "primary:${primary.hashCode()}",
                kind = ContentKind.CLIPBOARD,
                primaryText = primary,
                timestamp = System.currentTimeMillis(),
                text = primary,
            ),
        )
    }

    private fun loadRecentFiles(): List<RawContentItem> = buildList {
        addAll(loadMedia(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, ContentKind.RECENT_FILE))
        addAll(loadMedia(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, ContentKind.RECENT_FILE))
        addAll(loadReceiveDirectories())
    }

    private fun loadMedia(uri: Uri, kind: ContentKind): List<RawContentItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.TITLE,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
        )
        return appContext.contentResolver.query(
            uri,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val titleColumn = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
            val dataColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            val mimeColumn = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            val dateColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val sizeColumn = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            buildList {
                while (cursor.moveToNext() && size < QUERY_LIMIT) {
                    if (sizeColumn >= 0 && cursor.getLong(sizeColumn) <= 0L) continue
                    val id = cursor.getLong(idColumn)
                    val path = dataColumn.takeIf { it >= 0 }?.let(cursor::getString).orEmpty()
                    val name = nameColumn.takeIf { it >= 0 }?.let(cursor::getString)
                        ?: titleColumn.takeIf { it >= 0 }?.let(cursor::getString)
                        ?: File(path).name
                    val mime = mimeColumn.takeIf { it >= 0 }?.let(cursor::getString)
                    if (kind == ContentKind.RECENT_PHOTO && path.endsWith(".dng", ignoreCase = true)) {
                        continue
                    }
                    add(
                        RawContentItem(
                            sourceId = "$uri/$id",
                            kind = kind,
                            primaryText = name,
                            secondaryText = path,
                            timestamp = dateColumn.takeIf { it >= 0 }
                                ?.let(cursor::getLong)
                                ?.times(1_000L)
                                ?: 0L,
                            contentUri = ContentUris.withAppendedId(uri, id).toString(),
                            mimeType = mime,
                        ),
                    )
                }
            }
        }.orEmpty()
    }

    private fun loadReceiveDirectories(): List<RawContentItem> {
        @Suppress("DEPRECATION")
        val external = Environment.getExternalStorageDirectory()
        return RECEIVE_DIRECTORIES
            .asSequence()
            .map { File(external, it) }
            .filter(File::isDirectory)
            .flatMap { directory -> directory.walkTopDown().maxDepth(6).filter(File::isFile) }
            .take(DIRECT_FILE_LIMIT)
            .map { file ->
                RawContentItem(
                    sourceId = file.absolutePath,
                    kind = ContentKind.RECENT_FILE,
                    primaryText = file.name,
                    secondaryText = file.parent.orEmpty(),
                    timestamp = file.lastModified(),
                    contentUri = Uri.fromFile(file).toString(),
                    mimeType = android.webkit.MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(file.extension.lowercase()),
                )
            }
            .toList()
    }

    private fun loadQuickSnippets(): List<RawContentItem> = appContext.contentResolver.query(
        QUICK_SNIPPET_URI,
        arrayOf("_id", "text", "uri", "time_stamp", "weight"),
        null,
        null,
        "weight DESC",
    )?.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0).toString()
                val text = cursor.getString(1).orEmpty()
                val uri = cursor.getString(2)
                add(
                    RawContentItem(
                        sourceId = id,
                        kind = ContentKind.QUICK_SNIPPET,
                        primaryText = text.ifBlank { uri.orEmpty() },
                        timestamp = cursor.getLong(3),
                        text = text.ifBlank { null },
                        contentUri = uri,
                    ),
                )
            }
        }
    }.orEmpty()

    private fun Any.readField(name: String): Any? = runCatching {
        javaClass.getField(name).get(this)
    }.recoverCatching {
        javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)
    }.getOrNull()

    private companion object {
        val QUICK_SNIPPET_URI: Uri = Uri.parse("content://com.smartisanos.sidebar.idea_pills_sync")
        const val QUERY_LIMIT = 60
        const val DIRECT_FILE_LIMIT = 120
        val RECEIVE_DIRECTORIES = listOf(
            "tencent/QQfile_recv",
            "tencent/MicroMsg/Download",
            "DingTalk",
            "Download",
            "BaiduNetdisk",
            "Android/data/com.tencent.mm/MicroMsg/Download",
            "Android/data/com.tencent.mobileqq/Tencent/QQfile_recv",
        )
    }
}
