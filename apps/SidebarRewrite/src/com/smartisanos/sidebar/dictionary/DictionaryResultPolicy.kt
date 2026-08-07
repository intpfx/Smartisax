package com.smartisanos.sidebar.dictionary

internal data class DictionarySelection(
    val valid: Boolean,
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val displayId: Int,
)

internal data class DictionaryPopupRequest(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val displayId: Int,
)

internal object DictionaryResultPolicy {
    fun popupFor(selection: DictionarySelection): DictionaryPopupRequest? {
        val text = selection.text.trim()
        if (!selection.valid || text.isEmpty()) return null
        if (selection.right <= selection.left || selection.bottom <= selection.top) return null
        return DictionaryPopupRequest(
            text = text,
            left = selection.left,
            top = selection.top,
            right = selection.right,
            bottom = selection.bottom,
            displayId = selection.displayId,
        )
    }
}
