package com.smartisanos.sidebar.revone.sticky

import android.app.Activity
import android.os.Bundle
import com.smartisanos.sidebar.content.ContentKind
import com.smartisanos.sidebar.content.SidebarContentView

open class SidebarContentActivity(
    private val kind: ContentKind,
) : Activity() {
    private lateinit var contentView: SidebarContentView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        contentView = SidebarContentView(this, ::finish)
        setContentView(contentView)
        contentView.show(kind)
    }

    override fun onDestroy() {
        contentView.stop()
        super.onDestroy()
    }
}

class RecentFileStickyActivity : SidebarContentActivity(ContentKind.RECENT_FILE)

class RecentPhotoStickyActivity : SidebarContentActivity(ContentKind.RECENT_PHOTO)

class ClipboardStickyActivity : SidebarContentActivity(ContentKind.CLIPBOARD)

class QuickSnippetStickActivity : SidebarContentActivity(ContentKind.QUICK_SNIPPET)
