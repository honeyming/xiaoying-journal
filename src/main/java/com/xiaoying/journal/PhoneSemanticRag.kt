package com.xiaoying.journal

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

class PhoneBgeEncoder(
    private val modelFile: File,
    tokenizerFile: File,
) : SemanticTextEncoder, AutoCloseable {
    override val id: String = PhoneSemanticRag.MODEL_ID
    private val tokenizer = BertWordPieceTokenizer.fromTokenizerJson(
        tokenizerFile,
    )
    private val environment = OrtEnvironment.getEnvironment()
    private val session = environment.createSession(
        modelFile.absolutePath,
        OrtSession.SessionOptions(),
    )
    private val lock = Any()

    override fun encodeQuery(text: String): FloatArray? =
        encode(BgeEmbeddingText.query(text))

    override fun encodeDocument(text: String): FloatArray? =
        encode(BgeEmbeddingText.document(text))

    private fun encode(text: String): FloatArray? {
        if (text.isBlank()) return FloatArray(0)
        val tokens = tokenizer.encode(text, MAX_TOKENS)
        var inputTensor: OnnxTensor? = null
        var maskTensor: OnnxTensor? = null
        var typeTensor: OnnxTensor? = null
        var output: OrtSession.Result? = null
        return try {
            synchronized(lock) {
                inputTensor = OnnxTensor.createTensor(
                    environment,
                    arrayOf(tokens.inputIds),
                )
                maskTensor = OnnxTensor.createTensor(
                    environment,
                    arrayOf(tokens.attentionMask),
                )
                typeTensor = OnnxTensor.createTensor(
                    environment,
                    arrayOf(tokens.tokenTypeIds),
                )
                output = session.run(
                    mapOf(
                        "input_ids" to inputTensor,
                        "attention_mask" to maskTensor,
                        "token_type_ids" to typeTensor,
                    ),
                )
                val embedding = output
                    ?.get("sentence_embedding")
                    ?.orElse(null) as? OnnxTensor
                    ?: return FloatArray(0)
                val buffer = embedding.floatBuffer
                val vector = FloatArray(buffer.remaining())
                buffer.get(vector)
                SemanticMath.normalize(vector)
            }
        } catch (_: Throwable) {
            FloatArray(0)
        } finally {
            output?.close()
            typeTensor?.close()
            maskTensor?.close()
            inputTensor?.close()
        }
    }

    override fun close() {
        synchronized(lock) {
            session.close()
        }
    }

    companion object {
        private const val MAX_TOKENS = 256
    }
}

object PhoneSemanticRag : JournalSemanticRetriever {
    const val MODEL_ID = "bge-small-zh-v1.5-int8-512"

    private data class SemanticState(
        val mode: String,
        val message: String,
        val indexed: Int = 0,
        val total: Int = 0,
    )

    private data class AssetSpec(
        val assetPath: String,
        val fileName: String,
        val sha256: String,
    )

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "xiaoying-semantic-rag").apply {
            isDaemon = true
        }
    }
    private val listeners = CopyOnWriteArrayList<(JSONObject) -> Unit>()
    private var started = false
    @Volatile private var encoder: PhoneBgeEncoder? = null
    @Volatile private var vectors: SemanticVectorIndex? = null
    @Volatile private var state = SemanticState(
        mode = "fallback",
        message = "Lexical fallback",
    )

    fun start(
        context: Context,
        timeline: () -> JSONObject,
    ) {
        synchronized(this) {
            if (started) return
            started = true
            val appContext = context.applicationContext
            publish(
                SemanticState(
                    mode = "starting",
                    message = "Semantic search is starting",
                ),
            )
            executor.execute {
                var createdEncoder: PhoneBgeEncoder? = null
                runCatching {
                    val modelDir = installModel(appContext)
                    val localEncoder = PhoneBgeEncoder(
                        File(modelDir, MODEL_FILE),
                        File(modelDir, TOKENIZER_FILE),
                    )
                    createdEncoder = localEncoder
                    val documents = semanticDocuments(
                        JournalAiAccessPolicy.safePayload(timeline()),
                    )
                    publish(
                        SemanticState(
                            mode = "indexing",
                            message = "Indexing this phone",
                            total = documents.size,
                        ),
                    )
                    val localIndex = SemanticVectorIndex(
                        File(
                            File(
                                appContext.filesDir,
                                "ying-runtime/semantic",
                            ),
                            "journal-vectors.json",
                        ),
                        MODEL_ID,
                    )
                    val indexed = localIndex.ensure(
                        documents,
                        localEncoder,
                    )
                    check(documents.isEmpty() || indexed.isNotEmpty()) {
                        "Semantic model produced no embeddings."
                    }
                    encoder = localEncoder
                    vectors = localIndex
                    publish(
                        SemanticState(
                            mode = "ready",
                            message = "Semantic ready",
                            indexed = indexed.size,
                            total = documents.size,
                        ),
                    )
                }.onFailure { error ->
                    createdEncoder?.close()
                    encoder = null
                    vectors = null
                    publish(
                        SemanticState(
                            mode = "fallback",
                            message = "Lexical fallback",
                        ),
                    )
                    android.util.Log.w(
                        "XiaoyingSemantic",
                        "Semantic model unavailable: ${error.message}",
                    )
                }
            }
        }
    }

    fun subscribe(listener: (JSONObject) -> Unit) {
        listeners += listener
        listener(status())
    }

    fun unsubscribe(listener: (JSONObject) -> Unit) {
        listeners -= listener
    }

    fun textEncoder(): SemanticTextEncoder? = encoder

    fun status(): JSONObject {
        val current = state
        return JSONObject()
            .put("mode", current.mode)
            .put("message", current.message)
            .put("indexed", current.indexed)
            .put("total", current.total)
            .put("model", MODEL_ID)
    }

    fun refresh(timeline: JSONObject) {
        executor.execute {
            val localEncoder = encoder ?: return@execute
            val localIndex = vectors ?: return@execute
            val documents = semanticDocuments(
                JournalAiAccessPolicy.safePayload(timeline),
            )
            runCatching {
                val indexed = localIndex.ensure(documents, localEncoder)
                publish(
                    SemanticState(
                        mode = "ready",
                        message = "Semantic ready",
                        indexed = indexed.size,
                        total = documents.size,
                    ),
                )
            }
        }
    }

    override fun retrieve(
        payload: JSONObject,
        query: String,
    ): Map<String, Double> {
        val localEncoder = encoder ?: return emptyMap()
        val localIndex = vectors ?: return emptyMap()
        val queryVector = localEncoder.encodeQuery(query)
            ?: return emptyMap()
        if (queryVector.isEmpty()) return emptyMap()
        return localIndex.scores(
            queryVector,
            semanticDocuments(payload),
            localEncoder,
        )
    }

    private fun publish(next: SemanticState) {
        state = next
        val payload = status()
        listeners.forEach { listener ->
            runCatching { listener(payload) }
        }
    }

    private fun installModel(context: Context): File {
        val directory = File(
            context.filesDir,
            "ying-runtime/semantic/$MODEL_ID",
        ).apply { mkdirs() }
        ASSETS.forEach { spec ->
            val target = File(directory, spec.fileName)
            if (
                target.isFile &&
                target.length() == expectedSize(spec) &&
                sha256(target) == spec.sha256
            ) {
                return@forEach
            }
            val temporary = File(directory, "${spec.fileName}.tmp")
            context.assets.open(spec.assetPath).use { input ->
                FileOutputStream(temporary).use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
            check(sha256(temporary) == spec.sha256) {
                "Semantic model asset failed verification."
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
        }
        return directory
    }

    private fun expectedSize(spec: AssetSpec): Long = when (spec.fileName) {
        MODEL_FILE -> 168_002L
        MODEL_DATA_FILE -> 23_774_208L
        TOKENIZER_FILE -> 362_603L
        else -> -1L
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private val ASSETS = listOf(
        AssetSpec(
            "semantic/bge-small-zh-v1.5/model_quantized.onnx",
            MODEL_FILE,
            "99a6e522710c00220c89f8c52e0cc5aa09d4cbb1c34c0e932eab3a9dfdc65df3",
        ),
        AssetSpec(
            "semantic/bge-small-zh-v1.5/model_quantized.onnx_data",
            MODEL_DATA_FILE,
            "952623481ca8beea884e3d3c9ecaf8a3c7bf1d0c21de29e970cd31af9d37a90b",
        ),
        AssetSpec(
            "semantic/bge-small-zh-v1.5/tokenizer.json",
            TOKENIZER_FILE,
            "3d09c84ebd10306706a79a8276b3ab736a40d8ec03251c7639f4e52c3a1a4f8e",
        ),
    )

    private const val MODEL_FILE = "model_quantized.onnx"
    private const val MODEL_DATA_FILE = "model_quantized.onnx_data"
    private const val TOKENIZER_FILE = "tokenizer.json"
}

fun semanticDocuments(payload: JSONObject): List<SemanticDocument> {
    val items = payload.optJSONArray("items") ?: return emptyList()
    return buildList {
        for (index in 0 until items.length()) {
            val entry = items.optJSONObject(index) ?: continue
            if (JournalAiAccessPolicy.isExcluded(entry)) continue
            val id = entry.optString("id").trim()
            if (id.isBlank()) continue
            add(SemanticDocument(id, semanticEntryText(entry)))
        }
    }
}

private fun semanticEntryText(entry: JSONObject): String {
    val parts = mutableListOf<String>()
    listOf(
        "body",
        "transcript",
        "title",
        "place_name",
        "place_address",
        "place_city",
        "place_region",
        "place_country",
    ).forEach { field ->
        entry.optString(field)
            .takeIf(String::isNotBlank)
            ?.let(parts::add)
    }
    entry.optJSONArray("tags")?.let { tags ->
        for (index in 0 until tags.length()) {
            tags.optString(index)
                .takeIf(String::isNotBlank)
                ?.let(parts::add)
        }
    }
    entry.optJSONArray("attachments")?.let { attachments ->
        for (index in 0 until attachments.length()) {
            attachments.optJSONObject(index)?.let { attachment ->
                listOf(
                    "file_name",
                    "extracted_text",
                    "transcript",
                    "summary",
                ).forEach { field ->
                    attachment.optString(field)
                        .takeIf(String::isNotBlank)
                        ?.let(parts::add)
                }
            }
        }
    }
    return parts.joinToString("\n")
}
