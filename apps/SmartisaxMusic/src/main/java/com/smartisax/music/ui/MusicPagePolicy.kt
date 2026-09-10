package com.smartisax.music.ui

object MusicPagePolicy {
    const val ORIGIN = "https://appassets.androidplatform.net"
    const val ENTRY = "$ORIGIN/assets/music/index.html"
    fun isEntry(url: String?): Boolean = url == ENTRY
    fun isAssetPath(path: String): Boolean = path.startsWith("/assets/music/") &&
        path.removePrefix("/assets/music/").split('/').all {
            it.isNotEmpty() && it != "." && it != ".." && it.matches(Regex("[A-Za-z0-9_.-]+"))
        }
}
