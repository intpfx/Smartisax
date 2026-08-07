package com.smartisanos.sidebar.storage.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncRouteTest {
    @Test
    fun resolvesOriginalCollectionAndItemPaths() {
        assertEquals(
            SyncRoute(SyncTable.APPS, null),
            SyncRoute.resolve(listOf("apps")),
        )
        assertEquals(
            SyncRoute(SyncTable.APPS, 17L),
            SyncRoute.resolve(listOf("apps", "17")),
        )
        assertEquals(
            SyncRoute(SyncTable.RESOLVE_INFO, null),
            SyncRoute.resolve(listOf("resolveinfo")),
        )
    }

    @Test
    fun rejectsUnknownMalformedAndDeepPaths() {
        assertNull(SyncRoute.resolve(emptyList()))
        assertNull(SyncRoute.resolve(listOf("unknown")))
        assertNull(SyncRoute.resolve(listOf("apps", "not-a-number")))
        assertNull(SyncRoute.resolve(listOf("apps", "1", "extra")))
    }
}
