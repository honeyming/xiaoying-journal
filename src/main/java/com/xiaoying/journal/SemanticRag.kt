package com.xiaoying.journal

import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Base64
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject

interface SemanticTextEncoder {
    val id: String

    fun encodeQuery(text: String): FloatArray?

    fun encodeDocument(text: String): FloatArray?
}

interface JournalSemanticRetriever {
    fun retrieve(
        payload: JSONObject,
        query: String,
    ): Map<String, Double>
}

data class SemanticDocument(
    val id: String,
    val text: String,
)

class SemanticVectorIndex(
    private val file: File,
    private val modelId: String,
) {
    private val lock = Any()
    private var memory: Map<String, StoredVector>? = null

    fun ensure(
        documents: List<SemanticDocument>,
        encoder: SemanticTextEncoder,
    ): Map<String, FloatArray> = synchronized(lock) {
        require(encoder.id == modelId) {
            "Semantic index model does not match the encoder."
        }
        val stored = memory ?: read().also { memory = it }
        val activeIds = documents.map { it.id }.toSet()
        val next = stored
            .entries
            .filter { it.key in activeIds }
            .associateTo(linkedMapOf()) { it.key to it.value }
        documents.forEach { document ->
            val text = document.text.trim()
            if (text.isBlank()) {
                next.remove(document.id)
                return@forEach
            }
            val digest = stableHash(text)
            val current = next[document.id]
            if (current?.digest == digest && current.vector.isNotEmpty()) {
                return@forEach
            }
            val vector = runCatching {
                encoder.encodeDocument(text)?.let(SemanticMath::normalize)
            }.getOrNull()
            if (vector == null || vector.isEmpty()) {
                next.remove(document.id)
            } else {
                next[document.id] = StoredVector(digest, vector)
            }
        }
        if (next != stored) {
            write(next)
            memory = next
        }
        next.mapValues { it.value.vector }
    }

    fun scores(
        query: FloatArray,
        documents: List<SemanticDocument>,
        encoder: SemanticTextEncoder,
    ): Map<String, Double> {
        val vectors = ensure(documents, encoder)
        val normalizedQuery = SemanticMath.normalize(query)
        if (normalizedQuery.isEmpty()) return emptyMap()
        return documents.mapNotNull { document ->
            val vector = vectors[document.id] ?: return@mapNotNull null
            document.id to SemanticMath.cosine(
                normalizedQuery,
                vector,
            )
        }.toMap()
    }

    fun clear() {
        synchronized(lock) {
            file.delete()
            memory = emptyMap()
        }
    }

    private fun read(): Map<String, StoredVector> {
        if (!file.isFile) return emptyMap()
        return runCatching {
            val root = JSONObject(file.readText())
            if (root.optString("modelId") != modelId) return emptyMap()
            val entries = root.optJSONObject("entries") ?: return emptyMap()
            buildMap {
                val keys = entries.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val item = entries.optJSONObject(id) ?: continue
                    val digest = item.optString("digest")
                    val vector = decodeVector(item.optString("vector"))
                    if (digest.isNotBlank() && vector.isNotEmpty()) {
                        put(id, StoredVector(digest, vector))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun write(entries: Map<String, StoredVector>) {
        file.parentFile?.mkdirs()
        val payload = JSONObject()
            .put("modelId", modelId)
            .put(
                "entries",
                JSONObject().apply {
                    entries.forEach { (id, stored) ->
                        put(
                            id,
                            JSONObject()
                                .put("digest", stored.digest)
                                .put("vector", encodeVector(stored.vector)),
                        )
                    }
                },
            )
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(payload.toString())
        if (!temporary.renameTo(file)) {
            file.writeText(payload.toString())
            temporary.delete()
        }
    }

    private fun encodeVector(vector: FloatArray): String {
        val bytes = ByteBuffer.allocate(vector.size * Float.SIZE_BYTES)
        vector.forEach(bytes::putFloat)
        return Base64.getEncoder().encodeToString(bytes.array())
    }

    private fun decodeVector(value: String): FloatArray = runCatching {
        val bytes = Base64.getDecoder().decode(value)
        if (bytes.size % Float.SIZE_BYTES != 0) return FloatArray(0)
        val buffer = ByteBuffer.wrap(bytes)
        FloatArray(bytes.size / Float.SIZE_BYTES) {
            buffer.float
        }
    }.getOrDefault(FloatArray(0))

    private data class StoredVector(
        val digest: String,
        val vector: FloatArray,
    ) {
        override fun equals(other: Any?): Boolean =
            other is StoredVector &&
                digest == other.digest &&
                vector.contentEquals(other.vector)

        override fun hashCode(): Int =
            31 * digest.hashCode() + vector.contentHashCode()
    }
}

object BgeEmbeddingText {
    const val QUERY_INSTRUCTION =
        "为这个句子生成表示以用于检索相关文章："

    fun query(value: String): String =
        QUERY_INSTRUCTION + value.trim()

    fun document(value: String): String = value.trim()
}

object SemanticMath {
    fun meanPool(
        hidden: Array<FloatArray>,
        attentionMask: LongArray,
    ): FloatArray {
        if (hidden.isEmpty()) return FloatArray(0)
        val size = hidden.first().size
        val result = FloatArray(size)
        var count = 0
        hidden.forEachIndexed { index, row ->
            if (attentionMask.getOrNull(index) != 1L) {
                return@forEachIndexed
            }
            if (row.size != size) {
                throw IllegalArgumentException(
                    "Semantic hidden states have inconsistent sizes.",
                )
            }
            row.forEachIndexed { position, value ->
                result[position] += value
            }
            count += 1
        }
        if (count == 0) return FloatArray(0)
        return FloatArray(size) { result[it] / count }
    }

    fun normalize(vector: FloatArray): FloatArray {
        var square = 0.0
        vector.forEach { value ->
            square += value.toDouble() * value.toDouble()
        }
        if (square <= 0.0) return FloatArray(0)
        val norm = sqrt(square).toFloat()
        return FloatArray(vector.size) { vector[it] / norm }
    }

    fun cosine(left: FloatArray, right: FloatArray): Double {
        if (left.isEmpty() || left.size != right.size) return 0.0
        var dot = 0.0
        for (index in left.indices) {
            dot += left[index].toDouble() * right[index].toDouble()
        }
        return dot.coerceIn(-1.0, 1.0)
    }
}

data class TokenizedText(
    val inputIds: LongArray,
    val attentionMask: LongArray,
    val tokenTypeIds: LongArray,
)

class BertWordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val lowerCase: Boolean = false,
    private val cleanText: Boolean = true,
    private val tokenizeChineseChars: Boolean = true,
) {
    private val clsId = requireToken("[CLS]")
    private val sepId = requireToken("[SEP]")
    private val unkId = requireToken("[UNK]")

    fun encode(text: String, maxLength: Int = 256): TokenizedText {
        require(maxLength >= 2) { "maxLength must include CLS and SEP." }
        val tokens = basicTokens(text)
            .flatMap(::wordPieces)
            .take(maxLength - 2)
        val ids = LongArray(tokens.size + 2)
        ids[0] = clsId.toLong()
        tokens.forEachIndexed { index, id ->
            ids[index + 1] = id.toLong()
        }
        ids[ids.lastIndex] = sepId.toLong()
        return TokenizedText(
            inputIds = ids,
            attentionMask = LongArray(ids.size) { 1L },
            tokenTypeIds = LongArray(ids.size),
        )
    }

    private fun basicTokens(text: String): List<String> {
        val value = when {
            !cleanText -> text
            lowerCase -> clean(text).lowercase()
            else -> clean(text)
        }
        val result = mutableListOf<String>()
        val current = StringBuilder()
        fun flush() {
            if (current.isNotEmpty()) {
                result += current.toString()
                current.clear()
            }
        }
        var index = 0
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            val chunk = String(Character.toChars(codePoint))
            when {
                Character.isWhitespace(codePoint) -> flush()
                Character.isISOControl(codePoint) -> flush()
                tokenizeChineseChars && isChinese(codePoint) -> {
                    flush()
                    result += chunk
                }
                isPunctuation(codePoint) -> {
                    flush()
                    result += chunk
                }
                else -> current.appendCodePoint(codePoint)
            }
            index += Character.charCount(codePoint)
        }
        flush()
        return result
    }

    private fun wordPieces(token: String): List<Int> {
        if (token.length > MAX_INPUT_CHARS_PER_WORD) {
            return listOf(unkId)
        }
        val pieces = mutableListOf<Int>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var found: Int? = null
            while (start < end) {
                val fragment = token.substring(start, end)
                val candidate = if (start > 0) "##$fragment" else fragment
                vocab[candidate]?.let {
                    found = it
                    return@let
                }
                if (found != null) break
                end -= 1
            }
            if (found == null) return listOf(unkId)
            pieces += found
            start = end
        }
        return pieces
    }

    private fun clean(value: String): String = buildString {
        var index = 0
        var previousSpace = false
        while (index < value.length) {
            val codePoint = value.codePointAt(index)
            when {
                Character.isWhitespace(codePoint) -> {
                    if (!previousSpace) append(' ')
                    previousSpace = true
                }
                codePoint == 0 || codePoint == 0xFFFD ||
                    Character.isISOControl(codePoint) -> Unit
                else -> {
                    appendCodePoint(codePoint)
                    previousSpace = false
                }
            }
            index += Character.charCount(codePoint)
        }
    }.trim()

    private fun isChinese(codePoint: Int): Boolean =
        codePoint in 0x4E00..0x9FFF ||
            codePoint in 0x3400..0x4DBF ||
            codePoint in 0x20000..0x2A6DF ||
            codePoint in 0x2A700..0x2B73F ||
            codePoint in 0x2B740..0x2B81F ||
            codePoint in 0x2B920..0x2CEAF ||
            codePoint in 0xF900..0xFAFF ||
            codePoint in 0x2F800..0x2FA1F

    private fun isPunctuation(codePoint: Int): Boolean {
        val type = Character.getType(codePoint)
        return type == Character.CONNECTOR_PUNCTUATION.toInt() ||
            type == Character.DASH_PUNCTUATION.toInt() ||
            type == Character.START_PUNCTUATION.toInt() ||
            type == Character.END_PUNCTUATION.toInt() ||
            type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.OTHER_PUNCTUATION.toInt() ||
            codePoint in 33..47 ||
            codePoint in 58..64 ||
            codePoint in 91..96 ||
            codePoint in 123..126
    }

    private fun requireToken(token: String): Int =
        vocab[token]
            ?: throw IllegalArgumentException("Missing token: $token")

    companion object {
        private const val MAX_INPUT_CHARS_PER_WORD = 100

        fun fromTokenizerJson(file: File): BertWordPieceTokenizer {
            val root = JSONObject(file.readText())
            val model = root.getJSONObject("model")
            require(model.optString("type") == "WordPiece") {
                "Unsupported tokenizer model."
            }
            val source = model.getJSONObject("vocab")
            val vocab = buildMap {
                val keys = source.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, source.getInt(key))
                }
            }
            val normalizer = root.optJSONObject("normalizer")
            return BertWordPieceTokenizer(
                vocab = vocab,
                lowerCase = normalizer?.optBoolean("lowercase", false) == true,
                cleanText = normalizer?.optBoolean("clean_text", true) == true,
                tokenizeChineseChars = normalizer
                    ?.optBoolean("handle_chinese_chars", true) != false,
            )
        }
    }
}

fun stableHash(value: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
