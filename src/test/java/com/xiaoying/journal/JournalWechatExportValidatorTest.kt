package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalWechatExportValidatorTest {
    @Test
    fun acceptsPasteSafeInlineFragment() {
        val fragment = """
            <section style="padding:16px;background:#FAFAFA">
              <p style="color:#383838">
                <span leaf="">今天沿河骑行。</span>
              </p>
            </section>
        """.trimIndent()

        val audit = JournalWechatExportValidator.validate(fragment)

        assertTrue(audit.ready)
        assertEquals(1, audit.leafCount)
        assertEquals(2, audit.inlineStyledCount)
        assertEquals(1.0, audit.textRetention, 0.0001)
    }

    @Test
    fun reportsForbiddenMarkupClassIdsAndUnwrappedText() {
        val fragment = """
            <div class="wrap" id="root">
              <p style="color:#383838"><span leaf="">保留文字</span></p>
              <p style="color:#383838">未包裹文字</p>
              <style>p{color:red}</style>
            </div>
        """.trimIndent()

        val audit = JournalWechatExportValidator.validate(fragment)
        val codes = audit.errors.map { it.code }.toSet()

        assertFalse(audit.ready)
        assertTrue("wechat-div" in codes)
        assertTrue("wechat-class" in codes)
        assertTrue("wechat-id" in codes)
        assertTrue("wechat-style" in codes)
        assertTrue("wechat-unwrapped-text" in codes)
    }

    @Test
    fun gradientAndEmbeddedDataImageAreWarningsNotBlockers() {
        val fragment = """
            <section style="background:linear-gradient(#FAFAFA,#F4ECD7)">
              <p style="color:#383838"><span leaf="">正文</span></p>
              <img style="border-radius:12px"
                   src="data:image/jpeg;base64,AA==">
            </section>
        """.trimIndent()

        val audit = JournalWechatExportValidator.validate(fragment)
        val warnings = audit.warnings.map { it.code }.toSet()

        assertTrue(audit.ready)
        assertTrue("wechat-gradient" in warnings)
        assertTrue("wechat-image-reupload" in warnings)
    }

    @Test
    fun reportsLowTextRetentionAsAnError() {
        val source = "<p>第一段</p><p>第二段</p>"
        val output =
            "<section style=\"padding:12px\">" +
                "<p style=\"color:#383838\"><span leaf=\"\">第一段</span></p>" +
                "</section>"

        val audit = JournalWechatExportValidator.validate(output, source)
        val codes = audit.errors.map { it.code }.toSet()

        assertFalse(audit.ready)
        assertTrue(audit.textRetention < 0.9)
        assertTrue("wechat-text-loss" in codes)
    }

    @Test
    fun preparesPasteSafeFragmentWithoutLosingTextOrImages() {
        val full = """
            <!doctype html>
            <html><head><style>.post{color:red}</style></head>
            <body>
              <article class="post" style="background:#FAFAFA;color:#525252">
                <div class="xy-wrap"
                     style="position:absolute;float:left;white-space:pre;background:linear-gradient(#FAFAFA,#F4ECD7)">
                  <p style="color:#383838">你好 <strong>河岸</strong></p>
                  <img class="photo" style="border-radius:12px"
                       src="data:image/jpeg;base64,AA==">
                </div>
              </article>
            </body></html>
        """.trimIndent()

        val prepared = JournalWechatExportValidator.prepare(full)

        assertTrue(prepared.audit.ready)
        assertFalse(prepared.html.contains("<html"))
        assertFalse(prepared.html.contains("<style"))
        assertFalse(prepared.html.contains("class="))
        assertFalse(prepared.html.contains("position:absolute"))
        assertFalse(prepared.html.contains("float:left"))
        assertFalse(prepared.html.contains("white-space:pre;"))
        assertTrue(prepared.html.contains("<section"))
        assertTrue(prepared.html.contains("<span leaf=\"\""))
        assertTrue(prepared.html.contains("你好"))
        assertTrue(prepared.html.contains("河岸"))
        assertTrue(prepared.html.contains("data:image/jpeg;base64"))
    }

    @Test
    fun preparesAWriteEditorFragmentForNativeClipboardCopy() {
        val fragment = """
            <div class="journal-document"
                 style="background:#FAFAFA;color:#525252;position:sticky">
              <p style="color:#383838">你好 <strong>世界</strong></p>
            </div>
        """.trimIndent()

        val prepared = JournalWechatExportValidator.prepareFragment(fragment)

        assertTrue(prepared.audit.ready)
        assertTrue(prepared.html.trimStart().startsWith("<section"))
        assertTrue(prepared.html.contains("<span leaf=\"\">你好 </span>"))
        assertTrue(prepared.html.contains("<span leaf=\"\">世界</span>"))
        assertFalse(prepared.html.contains("journal-document"))
        assertFalse(prepared.html.contains("position:sticky"))
    }
}
