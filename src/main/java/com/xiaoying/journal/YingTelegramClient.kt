package com.xiaoying.journal

import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class YingTelegramCredentials(
    val botToken: String,
    val botUsername: String,
    val chatId: String,
    val chatType: String = "",
    val chatTitle: String = "",
    val ownerUserId: Long = 0L,
    val ownerUsername: String = "",
)

data class YingTelegramMessage(
    val updateId: Long,
    val chatId: String,
    val chatType: String,
    val chatTitle: String,
    val messageId: Long,
    val text: String,
    val sender: String,
    val senderUsername: String,
    val senderIsBot: Boolean,
    val replyToUsername: String,
    val replyToMessageId: Long,
    val attachments: List<YingTelegramAttachment> = emptyList(),
    val senderUserId: Long = 0L,
)

data class YingTelegramAttachment(
    val fileId: String,
    val uniqueId: String,
    val kind: String,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationSeconds: Int = 0,
)

data class YingTelegramPoll(
    val messages: List<YingTelegramMessage>,
    val joinedChats: List<YingTelegramChat>,
    val nextOffset: Long,
)

data class YingTelegramChat(
    val chatId: String,
    val chatType: String,
    val chatTitle: String,
    val memberStatus: String,
)

class YingTelegramCredentialStore(
    root: File,
    private val cipher: YingSecretCipher = YingIdentitySecretCipher,
) {
    private val directory = File(root, "telegram").apply { mkdirs() }
    private val file = File(directory, "credentials.json")
    private val lock = Any()

    fun save(
        botToken: String,
        botUsername: String,
        chatId: String,
    ): JSONObject {
        val token = botToken.trim()
        val username = cleanUsername(botUsername)
        val chat = cleanChatId(chatId)
        require(token.isNotBlank()) { "Telegram Bot Token is required." }
        require(token.length <= 512) { "Telegram Bot Token is too long." }
        write(
            YingTelegramCredentials(
                botToken = token,
                botUsername = username,
                chatId = chat,
                chatType = "",
                chatTitle = "",
                ownerUserId = 0L,
                ownerUsername = "",
            ),
        )
        return status()
    }

    fun updateChatId(chatId: String): JSONObject {
        return updateChat(chatId, "", "")
    }

    fun updateChat(
        chatId: String,
        chatType: String,
        chatTitle: String,
    ): JSONObject {
        val active = load() ?: throw IllegalStateException(
            "Telegram is not configured on this phone.",
        )
        write(
            active.copy(
                chatId = cleanChatId(chatId),
                chatType = chatType.trim().take(32),
                chatTitle = chatTitle.trim().take(240),
            ),
        )
        return status()
    }

    fun updateBotUsername(botUsername: String): JSONObject {
        val active = load() ?: throw IllegalStateException(
            "Telegram is not configured on this phone.",
        )
        val clean = cleanUsername(botUsername)
        if (clean.isNotBlank()) {
            write(active.copy(botUsername = clean))
        }
        return status()
    }

    fun bindOwner(
        userId: Long,
        username: String,
    ): JSONObject {
        if (userId <= 0L) return status()
        val active = load() ?: return status()
        if (active.ownerUserId == 0L) {
            write(
                active.copy(
                    ownerUserId = userId,
                    ownerUsername = cleanUsername(username),
                ),
            )
        }
        return status()
    }

    fun isOwner(userId: Long): Boolean {
        val active = load() ?: return false
        return active.ownerUserId == 0L || active.ownerUserId == userId
    }

    fun load(): YingTelegramCredentials? = synchronized(lock) {
        if (!file.isFile) return null
        runCatching {
            val stored = JSONObject(file.readText()).optString("payload")
            if (!stored.startsWith(ENCRYPTED_PREFIX)) return null
            val payload = JSONObject(
                cipher.decrypt(stored.removePrefix(ENCRYPTED_PREFIX)),
            )
            val token = payload.optString("botToken").trim()
            if (token.isBlank()) {
                null
            } else {
                YingTelegramCredentials(
                    botToken = token,
                    botUsername = cleanUsername(
                        payload.optString("botUsername"),
                    ),
                    chatId = cleanChatId(payload.optString("chatId")),
                    chatType = payload.optString("chatType").take(32),
                    chatTitle = payload.optString("chatTitle").take(240),
                    ownerUserId = payload.optLong("ownerUserId", 0L),
                    ownerUsername = cleanUsername(
                        payload.optString("ownerUsername"),
                    ),
                )
            }
        }.getOrNull()
    }

    fun status(): JSONObject {
        val active = load()
        return JSONObject()
            .put("configured", active != null)
            .put("botUsername", active?.botUsername.orEmpty())
            .put("chatLinked", active?.chatId?.isNotBlank() == true)
            .put("chatType", active?.chatType.orEmpty())
            .put("chatTitle", active?.chatTitle.orEmpty())
            .put("ownerBound", (active?.ownerUserId ?: 0L) > 0L)
            .put("ownerUsername", active?.ownerUsername.orEmpty())
    }

    fun clear() {
        synchronized(lock) {
            file.delete()
        }
    }

    private fun write(credentials: YingTelegramCredentials) {
        synchronized(lock) {
            val payload = JSONObject()
                .put("botToken", credentials.botToken)
                .put("botUsername", credentials.botUsername)
                .put("chatId", credentials.chatId)
                .put("chatType", credentials.chatType)
                .put("chatTitle", credentials.chatTitle)
                .put("ownerUserId", credentials.ownerUserId)
                .put("ownerUsername", credentials.ownerUsername)
            val encrypted = ENCRYPTED_PREFIX + cipher.encrypt(
                payload.toString(),
            )
            file.writeText(
                JSONObject()
                    .put("payload", encrypted)
                    .put("updatedAt", System.currentTimeMillis())
                    .toString(),
            )
        }
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "enc:"

        fun cleanUsername(value: String): String =
            value.trim().removePrefix("@").take(64)

        fun cleanChatId(value: String): String {
            val clean = value.trim()
            require(clean.isBlank() || clean.matches(Regex("-?\\d{1,32}"))) {
                "Telegram Chat ID is invalid."
            }
            return clean
        }
    }
}

class YingTelegramStateStore(file: File) {
    private val file = file
    private val lock = Any()

    fun enabled(): Boolean = read().optBoolean("enabled", false)

    fun setEnabled(value: Boolean): JSONObject =
        update { it.put("enabled", value) }

    fun offset(): Long = read().optLong("offset", 0L)
        .coerceAtLeast(0L)

    fun setOffset(value: Long): JSONObject =
        update { it.put("offset", value.coerceAtLeast(0L)) }

    fun setError(value: String): JSONObject =
        update {
            it.put(
                "lastError",
                value.replace(Regex("\\s+"), " ").take(500),
            )
        }

    fun setCandidateChat(
        chatId: String,
        chatType: String,
        chatTitle: String,
    ): JSONObject = update {
        it.put(
            "candidateChatId",
            YingTelegramCredentialStore.cleanChatId(chatId),
        )
            .put("candidateChatType", chatType.trim().take(32))
            .put("candidateChatTitle", chatTitle.trim().take(240))
    }

    fun candidateChat(): JSONObject? {
        val current = read()
        val chatId = current.optString("candidateChatId").trim()
        if (chatId.isBlank()) return null
        return JSONObject()
            .put("chatId", chatId)
            .put(
                "chatType",
                current.optString("candidateChatType"),
            )
            .put(
                "chatTitle",
                current.optString("candidateChatTitle"),
            )
    }

    fun status(): JSONObject = read()

    private fun read(): JSONObject = synchronized(lock) {
        if (!file.isFile) return JSONObject()
        runCatching {
            JSONObject(file.readText())
        }.getOrDefault(JSONObject())
    }

    private fun update(block: (JSONObject) -> Unit): JSONObject =
        synchronized(lock) {
            file.parentFile?.mkdirs()
            val current = if (file.isFile) {
                runCatching {
                    JSONObject(file.readText())
                }.getOrDefault(JSONObject())
            } else {
                JSONObject()
            }
            block(current)
            current.put("updatedAt", System.currentTimeMillis())
            file.writeText(current.toString())
            JSONObject(current.toString())
        }
}

fun interface YingTelegramTransport {
    fun call(method: String, body: JSONObject): JSONObject
}

class OkHttpYingTelegramTransport(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build(),
) : YingTelegramTransport {
    override fun call(method: String, body: JSONObject): JSONObject {
        require(method.matches(Regex("[A-Za-z]+"))) {
            "Telegram method is invalid."
        }
        val token = body.remove("token") as? String
            ?: throw IllegalArgumentException(
                "Telegram Bot Token is required.",
            )
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$token/$method")
            .post(body.toString().toRequestBody(JSON))
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (_: Exception) {
            throw IllegalStateException(
                "Telegram network request failed.",
            )
        }
        response.use {
            val text = response.body?.string().orEmpty()
            require(text.length <= MAX_RESPONSE_CHARS) {
                "Telegram response is too large."
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
                ?: throw IllegalStateException(
                    "Telegram returned invalid JSON.",
                )
            val description = json.optString("description")
                .orEmpty()
                .ifBlank { "Telegram request failed." }
            if (!response.isSuccessful || !json.optBoolean("ok")) {
                throw IllegalStateException(
                    "$description (HTTP ${response.code})",
                )
            }
            val result = json.opt("result")
            return if (result is JSONObject) {
                result
            } else if (result is JSONArray) {
                JSONObject().put("result", result)
            } else {
                JSONObject()
            }
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val MAX_RESPONSE_CHARS = 2_000_000
    }
}

interface YingTelegramFileTransport {
    fun download(url: String, maxBytes: Long): ByteArray

    fun upload(
        url: String,
        fields: JSONObject,
        file: File,
        fileName: String,
        mimeType: String,
    ): JSONObject
}

class OkHttpYingTelegramFileTransport(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build(),
) : YingTelegramFileTransport {
    override fun download(url: String, maxBytes: Long): ByteArray {
        require(url.startsWith("https://api.telegram.org/file/")) {
            "Telegram file URL is invalid."
        }
        val request = Request.Builder().url(url).get().build()
        val response = try {
            http.newCall(request).execute()
        } catch (_: Exception) {
            throw IllegalStateException(
                "Telegram file download failed.",
            )
        }
        response.use {
            require(response.isSuccessful) {
                "Telegram file download failed with HTTP ${response.code}."
            }
            val declared = response.body?.contentLength() ?: -1L
            require(declared < 0L || declared <= maxBytes) {
                "Telegram file is larger than the 20 MB download limit."
            }
            val body = response.body
                ?: throw IllegalStateException(
                    "Telegram returned an empty file.",
                )
            val output = java.io.ByteArrayOutputStream()
            body.byteStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= maxBytes) {
                        "Telegram file is larger than the 20 MB download limit."
                    }
                    output.write(buffer, 0, read)
                }
            }
            return output.toByteArray()
        }
    }

    override fun upload(
        url: String,
        fields: JSONObject,
        file: File,
        fileName: String,
        mimeType: String,
    ): JSONObject {
        require(url.startsWith("https://api.telegram.org/bot")) {
            "Telegram Bot API URL is invalid."
        }
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
        val names = fields.keys()
        while (names.hasNext()) {
            val name = names.next()
            multipart.addFormDataPart(
                name,
                fields.optString(name),
            )
        }
        multipart.addFormDataPart(
            "document",
            fileName,
            file.asRequestBody(
                mimeType.toMediaTypeOrNull(),
            ),
        )
        val request = Request.Builder()
            .url(url)
            .post(multipart.build())
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (_: Exception) {
            throw IllegalStateException(
                "Telegram file upload failed.",
            )
        }
        response.use {
            val text = response.body?.string().orEmpty()
            require(text.length <= MAX_RESPONSE_CHARS) {
                "Telegram response is too large."
            }
            val json = runCatching { JSONObject(text) }.getOrNull()
                ?: throw IllegalStateException(
                    "Telegram returned invalid JSON.",
                )
            val description = json.optString("description")
                .ifBlank { "Telegram file upload failed." }
            if (!response.isSuccessful || !json.optBoolean("ok")) {
                throw IllegalStateException(
                    "$description (HTTP ${response.code})",
                )
            }
            return json.optJSONObject("result") ?: JSONObject()
        }
    }

    companion object {
        private const val MAX_RESPONSE_CHARS = 2_000_000
    }
}

class YingTelegramClient(
    private val credentials: YingTelegramCredentialStore,
    private val files: YingTelegramFileTransport =
        OkHttpYingTelegramFileTransport(),
    private val transport: YingTelegramTransport =
        OkHttpYingTelegramTransport(),
) {
    fun status(): JSONObject = credentials.status()

    fun testConnection(): JSONObject {
        val active = requireCredentials()
        val me = call(
            "getMe",
            active,
            JSONObject(),
        )
        val username = me.optString("username")
        if (username.isNotBlank()) {
            credentials.updateBotUsername(username)
        }
        return status()
            .put("connected", true)
            .put("botName", me.optString("first_name"))
    }

    fun discoverChat(): JSONObject {
        val active = requireCredentials()
        val response = call(
            "getUpdates",
            active,
            JSONObject()
                .put("offset", 0)
                .put("limit", 100)
                .put("timeout", 0)
                .put(
                    "allowed_updates",
                    ALLOWED_UPDATES,
                ),
        )
        val updates = response.optJSONArray("result") ?: JSONArray()
        var latest: JSONObject? = null
        var latestMessage: JSONObject? = null
        for (index in updates.length() - 1 downTo 0) {
            val update = updates.optJSONObject(index) ?: continue
            val message = update.optJSONObject("message")
            val chat = message?.optJSONObject("chat")
                ?: update.optJSONObject("my_chat_member")
                    ?.optJSONObject("chat")
                ?: continue
            val chatId = chat.optLong("id", Long.MIN_VALUE)
            if (chatId == Long.MIN_VALUE) continue
            latest = chat
            latestMessage = message
            break
        }
        val chat = latest ?: throw IllegalStateException(
            "Send /start to @${active.botUsername.ifBlank {
                "your bot"
            }} on Telegram, then try again.",
        )
        val chatId = chat.getLong("id").toString()
        credentials.updateChat(
            chatId,
            chat.optString("type"),
            chat.optString("title"),
        )
        return status()
            .put("chatId", chatId)
            .put(
                "chatName",
                latestMessage?.optJSONObject("from")
                    ?.optString("first_name")
                    .orEmpty(),
            )
    }

    fun poll(
        offset: Long,
        limit: Int = 20,
        timeoutSeconds: Int = 25,
    ): YingTelegramPoll {
        val active = requireCredentials()
        require(active.chatId.isNotBlank()) {
            "Link a Telegram chat before starting Ying."
        }
        val response = call(
            "getUpdates",
            active,
            JSONObject()
                .put("offset", offset.coerceAtLeast(0L))
                .put("limit", limit.coerceIn(1, 100))
                .put("timeout", timeoutSeconds.coerceIn(0, 50))
                .put(
                    "allowed_updates",
                    ALLOWED_UPDATES,
                ),
        )
        val source = response.optJSONArray("result") ?: JSONArray()
        val messages = mutableListOf<YingTelegramMessage>()
        val joinedChats = mutableListOf<YingTelegramChat>()
        var nextOffset = offset.coerceAtLeast(0L)
        for (index in 0 until source.length()) {
            val update = source.optJSONObject(index) ?: continue
            val updateId = update.optLong("update_id", Long.MIN_VALUE)
            if (updateId == Long.MIN_VALUE) continue
            nextOffset = maxOf(nextOffset, updateId + 1)
            update.optJSONObject("my_chat_member")?.let { member ->
                val chat = member.optJSONObject("chat") ?: return@let
                val chatId = chat.optLong("id", Long.MIN_VALUE)
                if (chatId == Long.MIN_VALUE) return@let
                joinedChats += YingTelegramChat(
                    chatId = chatId.toString(),
                    chatType = chat.optString("type"),
                    chatTitle = chat.optString("title"),
                    memberStatus = member.optJSONObject("new_chat_member")
                        ?.optString("status")
                        .orEmpty(),
                )
            }
            val message = update.optJSONObject("message") ?: continue
            val chat = message.optJSONObject("chat") ?: continue
            val chatId = chat.optLong("id", Long.MIN_VALUE)
            if (chatId == Long.MIN_VALUE) continue
            val messageId = message.optLong(
                "message_id",
                Long.MIN_VALUE,
            )
            val attachments = parseAttachments(message, messageId)
            val text = message.optString("text")
                .ifBlank { message.optString("caption") }
                .trim()
            if (text.isBlank() && attachments.isEmpty()) continue
            val from = message.optJSONObject("from") ?: JSONObject()
            val reply = message.optJSONObject("reply_to_message")
            messages += YingTelegramMessage(
                updateId = updateId,
                chatId = chatId.toString(),
                chatType = chat.optString("type"),
                chatTitle = chat.optString("title"),
                messageId = messageId,
                text = text,
                sender = from.optString("first_name"),
                senderUsername = from.optString("username"),
                senderIsBot = from.optBoolean("is_bot", false),
                replyToUsername = reply?.optJSONObject("from")
                    ?.optString("username")
                    .orEmpty(),
                replyToMessageId = reply?.optLong(
                    "message_id",
                    Long.MIN_VALUE,
                ) ?: Long.MIN_VALUE,
                attachments = attachments,
                senderUserId = from.optLong("id", 0L),
            )
        }
        return YingTelegramPoll(messages, joinedChats, nextOffset)
    }

    fun sendMessage(
        text: String,
        chatId: String? = null,
    ): Long? {
        val active = requireCredentials()
        val targetChatId = resolveChatId(active, chatId)
        require(targetChatId.isNotBlank()) {
            "Link a Telegram chat before sending messages."
        }
        val clean = text.trim()
        if (clean.isBlank()) return null
        var firstMessageId: Long? = null
        clean.chunked(MAX_MESSAGE_CHARS).forEach { chunk ->
            val sent = call(
                "sendMessage",
                active,
                JSONObject()
                    .put("chat_id", targetChatId)
                    .put("text", chunk)
                    .put("disable_web_page_preview", true),
            )
            if (firstMessageId == null) {
                firstMessageId = sent.optLong(
                    "message_id",
                    Long.MIN_VALUE,
                ).takeIf { it != Long.MIN_VALUE }
            }
        }
        return firstMessageId
    }

    fun sendTyping(chatId: String? = null) {
        val active = credentials.load() ?: return
        val targetChatId = resolveChatId(active, chatId)
        if (targetChatId.isBlank()) return
        runCatching {
            call(
                "sendChatAction",
                active,
                JSONObject()
                    .put("chat_id", targetChatId)
                    .put("action", "typing"),
            )
        }
    }

    fun editMessageText(
        messageId: Long,
        text: String,
        chatId: String? = null,
    ) {
        if (messageId <= 0L || text.isBlank()) return
        val active = credentials.load() ?: return
        val targetChatId = resolveChatId(active, chatId)
        if (targetChatId.isBlank()) return
        runCatching {
            call(
                "editMessageText",
                active,
                JSONObject()
                    .put("chat_id", targetChatId)
                    .put("message_id", messageId)
                    .put("text", text.trim().take(MAX_MESSAGE_CHARS))
                    .put("disable_web_page_preview", true),
            )
        }
    }

    fun deleteMessage(
        messageId: Long,
        chatId: String? = null,
    ) {
        if (messageId <= 0L) return
        val active = credentials.load() ?: return
        val targetChatId = resolveChatId(active, chatId)
        if (targetChatId.isBlank()) return
        runCatching {
            call(
                "deleteMessage",
                active,
                JSONObject()
                    .put("chat_id", targetChatId)
                    .put("message_id", messageId),
            )
        }
    }

    fun downloadAttachment(
        attachment: YingTelegramAttachment,
        directory: File,
    ): JSONObject {
        val active = requireCredentials()
        require(attachment.fileId.isNotBlank()) {
            "Telegram attachment file id is missing."
        }
        val info = call(
            "getFile",
            active,
            JSONObject().put("file_id", attachment.fileId),
        )
        val filePath = info.optString("file_path").trim()
        require(filePath.isNotBlank()) {
            "Telegram did not return a download path."
        }
        val bytes = files.download(
            "https://api.telegram.org/file/bot${active.botToken}/$filePath",
            MAX_DOWNLOAD_BYTES,
        )
        require(bytes.isNotEmpty()) {
            "Telegram returned an empty file."
        }
        require(bytes.size.toLong() <= MAX_DOWNLOAD_BYTES) {
            "Telegram file is larger than the 20 MB download limit."
        }
        directory.mkdirs()
        val remoteName = filePath.substringAfterLast('/')
        val remoteExtension = remoteName.substringAfterLast('.', "")
        val cleanName = cleanFileName(
            attachment.fileName,
            "telegram-${attachment.kind.ifBlank { "file" }}",
        )
        val fileName = if (
            cleanName.substringAfterLast('.', "").isBlank() &&
            remoteExtension.isNotBlank()
        ) {
            "$cleanName.$remoteExtension"
        } else {
            cleanName
        }
        val target = File(
            directory,
            "${UUID.randomUUID()}-$fileName",
        )
        val temporary = File(
            directory,
            target.name + ".download",
        )
        FileOutputStream(temporary).use { it.write(bytes) }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        return JSONObject()
            .put("name", fileName)
            .put("mimeType", attachment.mimeType)
            .put("path", target.absolutePath)
            .put("size", target.length())
            .put("kind", attachment.kind)
    }

    fun sendDocument(
        file: File,
        caption: String = "",
        chatId: String? = null,
    ): Long? {
        val active = requireCredentials()
        val targetChatId = resolveChatId(active, chatId)
        require(targetChatId.isNotBlank()) {
            "Link a Telegram chat before sending files."
        }
        require(file.isFile && file.length() > 0L) {
            "The outbound file is missing or empty."
        }
        require(file.length() <= MAX_UPLOAD_BYTES) {
            "Telegram files are limited to 50 MB."
        }
        val fields = JSONObject()
            .put("chat_id", targetChatId)
        caption.trim().take(MAX_CAPTION_CHARS)
            .takeIf(String::isNotBlank)
            ?.let { fields.put("caption", it) }
        val sent = files.upload(
            "https://api.telegram.org/bot${active.botToken}/sendDocument",
            fields,
            file,
            cleanFileName(file.name, "ying-result"),
            resolveMimeType(file),
        )
        return sent.optLong(
            "message_id",
            Long.MIN_VALUE,
        ).takeIf { it != Long.MIN_VALUE }
    }

    private fun parseAttachments(
        message: JSONObject,
        messageId: Long,
    ): List<YingTelegramAttachment> {
        val result = mutableListOf<YingTelegramAttachment>()
        message.optJSONArray("photo")?.let { photos ->
            var selected: JSONObject? = null
            var selectedScore = -1L
            for (index in 0 until photos.length()) {
                val photo = photos.optJSONObject(index) ?: continue
                val score = photo.optLong("file_size", 0L)
                    .takeIf { it > 0L }
                    ?: (
                        photo.optInt("width").toLong() *
                            photo.optInt("height").toLong()
                        )
                if (score > selectedScore) {
                    selected = photo
                    selectedScore = score
                }
            }
            selected?.let { photo ->
                result += attachment(
                    source = photo,
                    kind = "image",
                    fileName = "photo-$messageId.jpg",
                    mimeType = "image/jpeg",
                )
            }
        }
        message.optJSONObject("document")?.let { document ->
            result += attachment(
                source = document,
                kind = "document",
                fileName = document.optString("file_name")
                    .ifBlank { "document-$messageId" },
                mimeType = document.optString("mime_type")
                    .ifBlank { "application/octet-stream" },
            )
        }
        message.optJSONObject("voice")?.let { voice ->
            result += attachment(
                source = voice,
                kind = "voice",
                fileName = "voice-$messageId.ogg",
                mimeType = voice.optString("mime_type")
                    .ifBlank { "audio/ogg" },
            )
        }
        message.optJSONObject("audio")?.let { audio ->
            result += attachment(
                source = audio,
                kind = "audio",
                fileName = audio.optString("file_name")
                    .ifBlank { "audio-$messageId.mp3" },
                mimeType = audio.optString("mime_type")
                    .ifBlank { "audio/mpeg" },
            )
        }
        message.optJSONObject("video")?.let { video ->
            result += attachment(
                source = video,
                kind = "video",
                fileName = video.optString("file_name")
                    .ifBlank { "video-$messageId.mp4" },
                mimeType = video.optString("mime_type")
                    .ifBlank { "video/mp4" },
            )
        }
        message.optJSONObject("animation")?.let { animation ->
            result += attachment(
                source = animation,
                kind = "animation",
                fileName = animation.optString("file_name")
                    .ifBlank { "animation-$messageId.mp4" },
                mimeType = animation.optString("mime_type")
                    .ifBlank { "video/mp4" },
            )
        }
        return result
            .filter { it.fileId.isNotBlank() }
            .distinctBy { it.fileId }
            .take(MAX_ATTACHMENTS)
    }

    private fun attachment(
        source: JSONObject,
        kind: String,
        fileName: String,
        mimeType: String,
    ): YingTelegramAttachment = YingTelegramAttachment(
        fileId = source.optString("file_id"),
        uniqueId = source.optString("file_unique_id"),
        kind = kind,
        fileName = cleanFileName(fileName, "telegram-$kind"),
        mimeType = mimeType,
        fileSize = source.optLong("file_size", 0L)
            .coerceAtLeast(0L),
        width = source.optInt("width", 0),
        height = source.optInt("height", 0),
        durationSeconds = source.optInt("duration", 0),
    )

    private fun cleanFileName(
        value: String,
        fallback: String,
    ): String = value.trim()
        .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
        .replace(Regex("""\s+"""), " ")
        .trim('.', ' ')
        .take(160)
        .ifBlank { fallback }

    private fun resolveMimeType(file: File): String = when (
        file.extension.lowercase()
    ) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "zip" -> "application/zip"
        "md" -> "text/markdown"
        "txt" -> "text/plain"
        "mp3" -> "audio/mpeg"
        "ogg", "oga" -> "audio/ogg"
        "mp4" -> "video/mp4"
        else -> "application/octet-stream"
    }

    private fun requireCredentials(): YingTelegramCredentials =
        credentials.load() ?: throw IllegalStateException(
            "Telegram is not configured on this phone.",
        )

    private fun resolveChatId(
        active: YingTelegramCredentials,
        requested: String?,
    ): String = requested
        ?.trim()
        ?.takeIf(String::isNotBlank)
        ?.let(YingTelegramCredentialStore::cleanChatId)
        ?: active.chatId

    private fun call(
        method: String,
        active: YingTelegramCredentials,
        body: JSONObject,
    ): JSONObject = transport.call(
        method,
        JSONObject(body.toString())
            .put("token", active.botToken),
    )

    companion object {
        private const val MAX_MESSAGE_CHARS = 3_900
        private const val MAX_CAPTION_CHARS = 1_000
        private const val MAX_ATTACHMENTS = 8
        private const val MAX_DOWNLOAD_BYTES =
            20L * 1024L * 1024L
        private const val MAX_UPLOAD_BYTES =
            50L * 1024L * 1024L
        private val ALLOWED_UPDATES = JSONArray()
            .put("message")
            .put("my_chat_member")
    }
}
