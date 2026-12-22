package com.xiaoying.journal

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class YingDirectQwenVoiceClientTest {
    @Test
    fun buildsDashScopeRealtimeUrlOnThePhone() {
        assertEquals(
            "wss://dashscope.aliyuncs.com/api-ws/v1/realtime" +
                "?model=qwen-audio-3.1-realtime-flash",
            YingQwenRealtimeProtocol.realtimeUrl(
                "wss://dashscope.aliyuncs.com/api-ws/v1/realtime",
                "qwen-audio-3.1-realtime-flash",
            ),
        )
    }

    @Test
    fun sessionUpdateUsesSmartTurnAndPcmOnThePhone() {
        val value = JSONObject(
            YingQwenRealtimeProtocol.sessionUpdate(
                instructions = "你是 Ying",
                voice = "longanqian_v3.1",
                eventId = "evt-1",
            ),
        )

        assertEquals("session.update", value.getString("type"))
        assertEquals("evt-1", value.getString("event_id"))
        val session = value.getJSONObject("session")
        assertEquals("你是 Ying", session.getString("instructions"))
        assertEquals("longanqian_v3.1", session.getString("voice"))
        assertEquals("pcm", session.getString("input_audio_format"))
        assertEquals("pcm", session.getString("output_audio_format"))
        assertEquals(
            "smart_turn_v2",
            session.getJSONObject("turn_detection").getString("type"),
        )
        val tools = session.getJSONArray("tools")
        assertEquals(
            setOf("get_device_weather", "ying_journal_action"),
            (0 until tools.length())
                .map { tools.getJSONObject(it).getString("name") }
                .toSet(),
        )
        val journalTool = (0 until tools.length())
            .map { tools.getJSONObject(it) }
            .first { it.getString("name") == "ying_journal_action" }
        val operation = journalTool
            .getJSONObject("parameters")
            .getJSONObject("properties")
            .getJSONObject("operation")
        assertEquals(
            setOf("plan", "apply", "undo", "dismiss"),
            (0 until operation.getJSONArray("enum").length())
                .map { operation.getJSONArray("enum").getString(it) }
                .toSet(),
        )
        assertEquals("auto", session.opt("tool_choice"))
    }

    @Test
    fun directInstructionsStayYingSpecificAndGrounded() {
        val instructions =
            YingQwenRealtimeProtocol.instructions(
                surface = "post",
                context = "今天骑摩托去了潮白河。",
                maxContextChars = 4_000,
                now = ZonedDateTime.of(
                    2026,
                    12,
                    22,
                    19,
                    30,
                    0,
                    0,
                    ZoneId.of("Asia/Shanghai"),
                ),
            )

        assertTrue(instructions.contains("小樱随记里的 Ying"))
        assertTrue(instructions.contains("今天骑摩托去了潮白河。"))
        assertTrue(instructions.contains("只有用户确认后才执行"))
        assertTrue(instructions.contains("2026年12月22日 星期二 19:30"))
        assertTrue(instructions.contains("以这个手机时钟为准"))
        assertTrue(instructions.contains("承接最近对话的主题"))
        assertTrue(instructions.contains("天气数据只在用户明确询问天气"))
        assertFalse(instructions.contains("ThinkSmart"))
    }

    @Test
    fun liveTranscriptionIsFinalizedBeforeResponseThinking() {
        val decoder = YingQwenRealtimeEventDecoder(
            model = "qwen-audio-3.1-realtime-flash",
        )

        val partial = decoder.decode(
            """{"type":"conversation.item.input_audio_transcription.delta","text":"帮我润色这篇帖子"}""",
        )
        val started = decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )

        assertEquals(
            "帮我润色这篇帖子",
            (partial.single() as YingVoiceEvent.AsrPartial).text,
        )
        assertEquals(2, started.size)
        assertEquals(
            "帮我润色这篇帖子",
            (started[0] as YingVoiceEvent.AsrFinal).text,
        )
        assertEquals(YingVoiceEvent.Thinking, started[1])
    }

    @Test
    fun lateCompletedTranscriptAfterSyntheticFinalIsIgnored() {
        val decoder = YingQwenRealtimeEventDecoder()
        decoder.decode(
            """{"type":"conversation.item.input_audio_transcription.delta","text":"Hello Ying"}""",
        )
        decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )

        val late = decoder.decode(
            """{"type":"conversation.item.input_audio_transcription.completed","transcript":"Hello Ying, please answer"}""",
        )

        assertTrue(late.isEmpty())
    }

    @Test
    fun responseAudioBecomesSpeakingAnd24kPcmChunks() {
        val decoder = YingQwenRealtimeEventDecoder()
        decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )
        val encoded = java.util.Base64.getEncoder()
            .encodeToString(byteArrayOf(1, 0, 2, 0))
        val events = decoder.decode(
            JSONObject()
                .put("type", "response.audio.delta")
                .put("delta", encoded)
                .toString(),
        )

        assertEquals(YingVoiceEvent.Speaking, events[0])
        val audio = events[1] as YingVoiceEvent.AudioChunk
        assertEquals(24_000, audio.sampleRate)
        assertEquals(4, audio.pcm24k.size)
    }

    @Test
    fun quotaAndAuthErrorsAreNormalizedForThePhone() {
        val decoder = YingQwenRealtimeEventDecoder()
        val quota = decoder.decode(
            """{"type":"error","error":{"code":"AllocationQuota.FreeTierOnly","message":"quota"}}""",
        ).single() as YingVoiceEvent.Error
        val auth = decoder.decode(
            """{"type":"error","error":{"code":"invalid_api_key","message":"401 Unauthorized"}}""",
        ).single() as YingVoiceEvent.Error

        assertEquals("quota_exhausted", quota.code)
        assertFalse(quota.retryable)
        assertEquals("provider_auth_failed", auth.code)
        assertFalse(auth.retryable)
    }

    @Test
    fun toolCallResponseDoesNotFinishAsSpokenReply() {
        val decoder = YingQwenRealtimeEventDecoder()
        decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )
        val tool = decoder.decode(
            """{"type":"response.function_call_arguments.done","call_id":"c1","name":"get_device_weather","arguments":"{\"day_offset\":1}"}""",
        ).single() as YingVoiceEvent.ToolRequest
        val done = decoder.decode(
            """{"type":"response.done","response":{"status":"completed"}}""",
        )

        assertEquals("get_device_weather", tool.name)
        assertEquals(1, tool.arguments.getInt("day_offset"))
        assertTrue(done.isEmpty())
        assertFalse(decoder.responseActive)
    }

    @Test
    fun toolResultUsesRealtimeFunctionOutputEnvelope() {
        val result = JSONObject(
            YingQwenRealtimeProtocol.toolResult(
                callId = "call-1",
                output = """{"ok":true}""",
                eventId = "event-1",
            ),
        )

        assertEquals("conversation.item.create", result.getString("type"))
        val item = result.getJSONObject("item")
        assertEquals("function_call_output", item.getString("type"))
        assertEquals("call-1", item.getString("call_id"))
        assertEquals("""{"ok":true}""", item.getString("output"))
        assertEquals(
            "response.create",
            JSONObject(YingQwenRealtimeProtocol.responseCreate("event-2"))
                .getString("type"),
        )
    }

    @Test
    fun outputItemFunctionCallIsAcceptedWithoutDuplicatingArgumentsDone() {
        val decoder = YingQwenRealtimeEventDecoder()
        decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )
        val first = decoder.decode(
            """{"type":"response.output_item.done","item":{"type":"function_call","id":"item-1","call_id":"call-1","name":"ying_journal_action","arguments":"{\"transcript\":\"帮我排版\",\"operation\":\"plan\"}"}}""",
        ).single() as YingVoiceEvent.ToolRequest
        val duplicate = decoder.decode(
            """{"type":"response.function_call_arguments.done","call_id":"call-1","name":"ying_journal_action","arguments":"{\"transcript\":\"帮我排版\",\"operation\":\"plan\"}"}""",
        )
        val done = decoder.decode(
            """{"type":"response.done","response":{"status":"completed"}}""",
        )

        assertEquals("call-1", first.callId)
        assertEquals("plan", first.arguments.getString("operation"))
        assertTrue(duplicate.isEmpty())
        assertTrue(done.isEmpty())
    }

    @Test
    fun decoderResetDropsStaleResponseBeforeReconnect() {
        val decoder = YingQwenRealtimeEventDecoder()
        decoder.decode(
            """{"type":"response.created","response":{"id":"r1"}}""",
        )
        assertTrue(decoder.responseActive)

        decoder.resetForReconnect()

        assertFalse(decoder.responseActive)
        assertTrue(
            decoder.decode(
                """{"type":"response.done","response":{"status":"completed"}}""",
            ).isEmpty(),
        )
    }
}
