package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingVoiceActionGateTest {
    @Test
    fun ordinaryGreetingStaysInVoiceConversation() {
        assertEquals(
            YingVoiceRoute.Conversation,
            YingVoiceActionGate.route("你好，今天有点累"),
        )
        assertEquals(
            YingVoiceRoute.Conversation,
            YingVoiceActionGate.route("How do I edit a post?"),
        )
    }

    @Test
    fun explicitChineseJournalCommandsHandOff() {
        val polish = YingVoiceActionGate.route(
            "帮我把这篇润色得更有画面感",
        )
        val remove = YingVoiceActionGate.route("把这段删掉")
        val template = YingVoiceActionGate.route("给这篇套用模板")

        assertTrue(polish is YingVoiceRoute.JournalAction)
        assertTrue(remove is YingVoiceRoute.JournalAction)
        assertTrue(template is YingVoiceRoute.JournalAction)
        assertEquals(
            "把这段删掉",
            (remove as YingVoiceRoute.JournalAction).transcript,
        )
    }

    @Test
    fun explicitEnglishJournalCommandsHandOff() {
        assertTrue(
            YingVoiceActionGate.route(
                "Please polish this post and make it warmer.",
            ) is YingVoiceRoute.JournalAction,
        )
        assertTrue(
            YingVoiceActionGate.route(
                "Can you apply a template to this post?",
            ) is YingVoiceRoute.JournalAction,
        )
    }

    @Test
    fun negatedMentionsDoNotTriggerJournalTools() {
        assertEquals(
            YingVoiceRoute.Conversation,
            YingVoiceActionGate.route("先不要修改帖子，只想聊聊"),
        )
        assertEquals(
            YingVoiceRoute.Conversation,
            YingVoiceActionGate.route(
                "Don't edit this post, just chat with me.",
            ),
        )
    }
}
