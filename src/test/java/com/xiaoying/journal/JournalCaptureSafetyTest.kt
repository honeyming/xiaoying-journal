package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalCaptureSafetyTest {
    @Test
    fun loginUrlIsRejected() {
        val rejection = JournalCaptureSafety.inspect(
            "https://example.com/login?next=/story",
            "<html><body>Sign in</body></html>",
        )!!

        assertEquals(JournalCaptureRejectionKind.LOGIN, rejection.kind)
    }

    @Test
    fun passwordFormIsRejected() {
        val rejection = JournalCaptureSafety.inspect(
            "https://example.com/story",
            "<form id=\"login\"><input type=\"password\"></form>",
        )!!

        assertEquals(JournalCaptureRejectionKind.LOGIN, rejection.kind)
    }

    @Test
    fun verificationPageIsRejected() {
        val rejection = JournalCaptureSafety.inspect(
            "https://mp.weixin.qq.com/s/example",
            "<html><body>环境异常，请完成验证后继续访问。</body></html>",
        )!!

        assertEquals(JournalCaptureRejectionKind.CHALLENGE, rejection.kind)
    }

    @Test
    fun metaRefreshToAnotherArticleIsRejected() {
        val rejection = JournalCaptureSafety.inspect(
            "https://example.com/story",
            "<meta http-equiv=\"refresh\" " +
                "content=\"0;url=https://example.com/other\">",
        )!!

        assertEquals(
            JournalCaptureRejectionKind.NAVIGATION,
            rejection.kind,
        )
    }

    @Test
    fun canonicalLinkToAnotherArticleIsRejected() {
        val rejection = JournalCaptureSafety.inspect(
            "https://example.com/story",
            "<link rel=\"canonical\" " +
                "href=\"https://example.com/other\">",
        )!!

        assertEquals(
            JournalCaptureRejectionKind.NAVIGATION,
            rejection.kind,
        )
    }

    @Test
    fun ordinaryArticlePassesTheGate() {
        assertNull(
            JournalCaptureSafety.inspect(
                "https://example.com/story",
                "<html><body><article><p>Ordinary article.</p>" +
                    "</article></body></html>",
            ),
        )
    }
}
