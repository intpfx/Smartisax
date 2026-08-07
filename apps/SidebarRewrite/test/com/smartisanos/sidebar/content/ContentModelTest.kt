package com.smartisanos.sidebar.content

import org.junit.Assert.assertEquals
import org.junit.Test

class ContentModelTest {
    @Test
    fun buildsNewestDistinctItemsForSelectedKind() {
        val rows = listOf(
            RawContentItem(
                sourceId = "old-clipboard",
                kind = ContentKind.CLIPBOARD,
                primaryText = " earlier ",
                timestamp = 10,
                text = " earlier ",
            ),
            RawContentItem(
                sourceId = "new-clipboard",
                kind = ContentKind.CLIPBOARD,
                primaryText = "hello",
                timestamp = 30,
                text = "hello",
            ),
            RawContentItem(
                sourceId = "duplicate-clipboard",
                kind = ContentKind.CLIPBOARD,
                primaryText = "hello",
                timestamp = 20,
                text = "hello",
            ),
            RawContentItem(
                sourceId = "photo",
                kind = ContentKind.RECENT_PHOTO,
                primaryText = "IMG_0001.jpg",
                timestamp = 100,
                contentUri = "content://photo/1",
                mimeType = "image/jpeg",
            ),
            RawContentItem(
                sourceId = "blank",
                kind = ContentKind.CLIPBOARD,
                primaryText = "   ",
                timestamp = 40,
                text = "   ",
            ),
        )

        assertEquals(
            listOf(
                ContentItem(
                    id = "new-clipboard",
                    kind = ContentKind.CLIPBOARD,
                    title = "hello",
                    subtitle = "",
                    timestamp = 30,
                    text = "hello",
                    contentUri = null,
                    mimeType = null,
                ),
                ContentItem(
                    id = "old-clipboard",
                    kind = ContentKind.CLIPBOARD,
                    title = "earlier",
                    subtitle = "",
                    timestamp = 10,
                    text = "earlier",
                    contentUri = null,
                    mimeType = null,
                ),
            ),
            ContentModel.build(ContentKind.CLIPBOARD, rows),
        )
    }

    @Test
    fun limitsOutputWithoutMutatingInputOrder() {
        val rows = (0 until 40).map { index ->
            RawContentItem(
                sourceId = index.toString(),
                kind = ContentKind.RECENT_FILE,
                primaryText = "file-$index",
                timestamp = index.toLong(),
                contentUri = "content://file/$index",
            )
        }

        val result = ContentModel.build(ContentKind.RECENT_FILE, rows)

        assertEquals(30, result.size)
        assertEquals("39", result.first().id)
        assertEquals("10", result.last().id)
        assertEquals("0", rows.first().sourceId)
    }
}
