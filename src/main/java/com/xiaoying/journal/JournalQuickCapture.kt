package com.xiaoying.journal

object JournalQuickCapture {
    const val TEXT_ACTION = "com.xiaoying.journal.QUICK_TEXT"
    const val VOICE_ACTION = "com.xiaoying.journal.QUICK_VOICE"
    const val PHOTO_ACTION = "com.xiaoying.journal.QUICK_PHOTO"
    const val MOOD_ACTION = "com.xiaoying.journal.QUICK_MOOD"

    fun commandForAction(action: String?): String? = when (action) {
        TEXT_ACTION -> "text"
        VOICE_ACTION -> "voice"
        PHOTO_ACTION -> "photo"
        MOOD_ACTION -> "mood"
        else -> null
    }
}
