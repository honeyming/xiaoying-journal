package com.xiaoying.journal

import java.util.Locale
import kotlin.math.ceil

object JournalLongImageExport {
    const val PAGE_CSS_HEIGHT = 2_048

    fun pageCount(totalHeightPx: Int, pageHeightPx: Int): Int {
        if (totalHeightPx <= 0 || pageHeightPx <= 0) return 0
        return ceil(totalHeightPx.toDouble() / pageHeightPx).toInt()
    }

    fun pageName(fileStem: String, index: Int, count: Int): String {
        val stem = fileStem
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "xiaoying-note" }
        return if (count <= 1) {
            "$stem.png"
        } else {
            String.format(Locale.US, "%s-%02d.png", stem, index + 1)
        }
    }
}
