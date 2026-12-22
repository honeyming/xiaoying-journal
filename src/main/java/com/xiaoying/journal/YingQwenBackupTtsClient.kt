package com.xiaoying.journal

import android.util.Base64
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class YingQwenBackupTtsClient(
    private val apiKey: String,
    private val model: String = DEFAULT_MODEL,
    private val voice: String = DEFAULT_VOICE,
    private val endpoint: String = DEFAULT_ENDPOINT,
    private val http: OkHttpClient = sharedClient(),
) {
    data class Audio(
        val bytes: ByteArray,
        val contentType: String,
    )

    @Volatile
    private var activeCall: okhttp3.Call? = null

    fun synthesize(
        text: String,
        onResult: (Result<Audio>) -> Unit,
    ): Boolean {
        val clean = text.trim().take(MAX_CHARS)
        if (apiKey.isBlank() || clean.isBlank()) {
            onResult(Result.failure(IOException("Qwen TTS is not configured.")))
            return false
        }
        val payload = payload(
            text = clean,
            model = model,
            voice = voice,
        )
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(
                payload.toRequestBody(
                    "application/json; charset=utf-8".toMediaType(),
                ),
            )
            .build()
        val call = http.newCall(request)
        activeCall = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        "Qwen TTS HTTP ${response.code}.",
                    )
                }
                val body = JSONObject(response.body?.string().orEmpty())
                val audio = body.optJSONObject("output")
                    ?.optJSONObject("audio")
                    ?: throw IOException("Qwen TTS returned no audio.")
                val url = audio.optString("url").trim()
                val result = if (url.isNotBlank()) {
                    downloadAudio(url)
                } else {
                    val data = audio.optString("data").trim()
                    if (data.isBlank()) {
                        throw IOException("Qwen TTS returned no audio data.")
                    }
                    Audio(
                        bytes = Base64.decode(data, Base64.DEFAULT),
                        contentType = audio.optString(
                            "content_type",
                            "audio/wav",
                        ),
                    )
                }
                if (result.bytes.isEmpty()) {
                    throw IOException("Qwen TTS audio is empty.")
                }
                onResult(Result.success(result))
                return true
            }
        } catch (error: Throwable) {
            onResult(Result.failure(error))
            return false
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    fun cancel() {
        activeCall?.cancel()
        activeCall = null
    }

    private fun downloadAudio(url: String): Audio {
        val request = Request.Builder().url(url).get().build()
        val call = http.newCall(request)
        activeCall = call
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        "Qwen TTS audio download HTTP ${response.code}.",
                    )
                }
                return Audio(
                    bytes = response.body?.bytes() ?: ByteArray(0),
                    contentType = response.header("Content-Type")
                        ?.substringBefore(';')
                        ?.trim()
                        .orEmpty()
                        .ifBlank { "audio/wav" },
                )
            }
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    companion object {
        const val DEFAULT_MODEL = "qwen3-tts-flash"
        const val DEFAULT_VOICE = "Cherry"
        const val DEFAULT_ENDPOINT =
            "https://dashscope.aliyuncs.com/api/v1/services/" +
                "aigc/multimodal-generation/generation"
        private const val MAX_CHARS = 600

        fun payload(
            text: String,
            model: String = DEFAULT_MODEL,
            voice: String = DEFAULT_VOICE,
        ): String {
            val clean = text.trim().take(MAX_CHARS)
            val containsChinese = Regex("[\\u3400-\\u9fff]")
                .containsMatchIn(clean)
            return JSONObject()
                .put("model", model)
                .put(
                    "input",
                    JSONObject()
                        .put("text", clean)
                        .put("voice", voice)
                        .put(
                            "language_type",
                            if (containsChinese) "Chinese" else "Auto",
                        ),
                )
                .toString()
        }

        private fun sharedClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(75, TimeUnit.SECONDS)
                .callTimeout(90, TimeUnit.SECONDS)
                .build()
    }
}
