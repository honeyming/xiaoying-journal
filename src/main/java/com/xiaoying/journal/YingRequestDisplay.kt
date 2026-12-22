package com.xiaoying.journal

object YingRequestDisplay {
    private const val FINISH_POST_PREFIX = "Finish post。作为 Ying"
    private const val FINISH_POST_SUFFIX = "\n\n$FINISH_POST_PREFIX"

    fun sanitize(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        if (clean.startsWith(FINISH_POST_PREFIX)) return "Auto layout"
        val suffix = clean.indexOf(FINISH_POST_SUFFIX)
        if (suffix > 0) {
            return clean.substring(0, suffix).trim().ifBlank {
                "Auto layout"
            }
        }
        return clean
    }
}
