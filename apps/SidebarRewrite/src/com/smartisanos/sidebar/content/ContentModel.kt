package com.smartisanos.sidebar.content

enum class ContentKind {
    CLIPBOARD,
    RECENT_PHOTO,
    RECENT_FILE,
    QUICK_SNIPPET,
}

data class RawContentItem(
    val sourceId: String,
    val kind: ContentKind,
    val primaryText: String,
    val secondaryText: String = "",
    val timestamp: Long,
    val text: String? = null,
    val contentUri: String? = null,
    val mimeType: String? = null,
)

data class ContentItem(
    val id: String,
    val kind: ContentKind,
    val title: String,
    val subtitle: String,
    val timestamp: Long,
    val text: String?,
    val contentUri: String?,
    val mimeType: String?,
)

object ContentModel {
    fun build(
        selectedKind: ContentKind,
        rows: List<RawContentItem>,
    ): List<ContentItem> = rows
        .asSequence()
        .filter { it.kind == selectedKind }
        .map(::normalize)
        .filter(::hasPayload)
        .sortedByDescending(ContentItem::timestamp)
        .distinctBy(::identity)
        .take(MAX_ITEMS)
        .toList()

    private fun normalize(row: RawContentItem): ContentItem = ContentItem(
        id = row.sourceId,
        kind = row.kind,
        title = row.primaryText.trim(),
        subtitle = row.secondaryText.trim(),
        timestamp = row.timestamp,
        text = row.text?.trim(),
        contentUri = row.contentUri?.trim(),
        mimeType = row.mimeType?.trim(),
    )

    private fun hasPayload(item: ContentItem): Boolean =
        item.title.isNotEmpty() || !item.text.isNullOrEmpty() || !item.contentUri.isNullOrEmpty()

    private fun identity(item: ContentItem): Pair<ContentKind, String> = item.kind to when {
        !item.text.isNullOrEmpty() -> "text:${item.text}"
        !item.contentUri.isNullOrEmpty() -> "uri:${item.contentUri}"
        else -> "id:${item.id}"
    }

    private const val MAX_ITEMS = 30
}
