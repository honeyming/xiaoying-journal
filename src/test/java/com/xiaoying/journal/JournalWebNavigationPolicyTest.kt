package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class JournalWebNavigationPolicyTest {
    @Test
    fun allowsOnlyTheBundledJournalPageInsideTheWebView() {
        assertEquals(
            JournalWebNavigationAction.ALLOW_IN_APP,
            JournalWebNavigationPolicy.decide(
                "file:///android_asset/journal.html?v=655",
            ),
        )
        assertEquals(
            JournalWebNavigationAction.ALLOW_IN_APP,
            JournalWebNavigationPolicy.decide("about:blank"),
        )
        assertEquals(
            JournalWebNavigationAction.BLOCK,
            JournalWebNavigationPolicy.decide(
                "file:///data/data/com.xiaoying.journal/shared_prefs/journal-settings.xml",
            ),
        )
        assertEquals(
            JournalWebNavigationAction.BLOCK,
            JournalWebNavigationPolicy.decide(
                "file:///android_asset/../secret.html",
            ),
        )
    }

    @Test
    fun opensWebAndContactLinksOutsideTheBridge() {
        assertEquals(
            JournalWebNavigationAction.OPEN_EXTERNAL,
            JournalWebNavigationPolicy.decide("https://example.com/note"),
        )
        assertEquals(
            JournalWebNavigationAction.OPEN_EXTERNAL,
            JournalWebNavigationPolicy.decide("mailto:hello@example.com"),
        )
        assertEquals(
            JournalWebNavigationAction.OPEN_EXTERNAL,
            JournalWebNavigationPolicy.decide("tel:+8613800000000"),
        )
    }

    @Test
    fun blocksExecutableAndLocalContentNavigations() {
        listOf(
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "content://com.example.provider/private",
            "intent://example.com/#Intent;scheme=https;end",
            "https://user:pass@example.com/",
        ).forEach { url ->
            assertEquals(
                url,
                JournalWebNavigationAction.BLOCK,
                JournalWebNavigationPolicy.decide(url),
            )
        }
    }
}
