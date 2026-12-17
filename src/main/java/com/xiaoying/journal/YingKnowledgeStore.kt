package com.xiaoying.journal

import java.io.File
import java.security.MessageDigest
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class YingKnowledgeSource(
    val id: String,
    val collectionId: String,
    val title: String,
    val path: String,
    val mimeType: String,
    val digest: String,
    val text: String,
    val importedAt: Long,
)

data class YingKnowledgeCollection(
    val id: String,
    val name: String,
    val instructions: String,
    val createdAt: Long,
)

class YingKnowledgeStore(
    root: File,
    private val encoderProvider: () -> SemanticTextEncoder? = { null },
) {
    private val directory = File(root, "knowledge").apply { mkdirs() }
    private val indexFile = File(directory, "index.json")
    private val chunksFile = File(directory, "chunks.json")
    private val collectionsFile = File(directory, "collections.json")
    private val semanticIndex = SemanticVectorIndex(
        File(directory, "semantic-vectors.json"),
        PhoneSemanticRag.MODEL_ID,
    )
    private val lock = Any()

    init {
        if (!collectionsFile.isFile) {
            writeCollections(
                listOf(
                    YingKnowledgeCollection(
                        id = DEFAULT_COLLECTION_ID,
                        name = "Inbox",
                        instructions = "",
                        createdAt = System.currentTimeMillis(),
                    ),
                ),
            )
        }
    }

    fun ingest(
        title: String,
        path: String,
        mimeType: String,
        text: String,
        collectionId: String = DEFAULT_COLLECTION_ID,
    ): JSONObject {
        val cleanText = text.trim()
        require(cleanText.isNotBlank()) { "Source contains no searchable text." }
        require(cleanText.length <= MAX_SOURCE_CHARS) {
            "Source text is too large."
        }
        synchronized(lock) {
            val collection = cleanCollectionId(collectionId)
            require(readCollections().any { it.id == collection }) {
                "Knowledge collection is unavailable."
            }
            val sources = readSources()
            require(sources.size < MAX_SOURCES) {
                "Knowledge library source limit reached."
            }
            val digest = sha256(cleanText)
            val existing = sources.firstOrNull {
                it.digest == digest &&
                    it.path == path &&
                    it.collectionId == collection
            }
            if (existing != null) {
                return JSONObject()
                    .put("source", describe(existing))
                    .put("reused", true)
                    .put("chunks", chunkCount(existing.id))
            }
            val source = YingKnowledgeSource(
                id = "src-${UUID.randomUUID()}",
                collectionId = collection,
                title = title.trim().ifBlank { path.substringAfterLast('/') },
                path = path,
                mimeType = mimeType,
                digest = digest,
                text = cleanText,
                importedAt = System.currentTimeMillis(),
            )
            writeSources(sources + source)
            writeChunks(mergeChunks(readChunks(), chunks(source)))
            return JSONObject()
                .put("source", describe(source))
                .put("reused", false)
                .put("chunks", chunkCount(source.id))
        }
    }

    fun list(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readSources()
                .sortedByDescending { it.importedAt }
                .forEach { source ->
                    put(
                        describe(source)
                            .put("chunks", chunkCount(source.id)),
                    )
                }
        }
    }

    fun list(collectionId: String): JSONArray = synchronized(lock) {
        val collection = cleanCollectionId(collectionId)
        JSONArray().apply {
            readSources()
                .filter { it.collectionId == collection }
                .sortedByDescending { it.importedAt }
                .forEach { source ->
                    put(
                        describe(source)
                            .put("chunks", chunkCount(source.id)),
                    )
                }
        }
    }

    fun createCollection(
        name: String,
        instructions: String = "",
    ): JSONObject = synchronized(lock) {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotBlank()) {
            "Knowledge collection name is required."
        }
        val id = cleanCollectionId(cleanName)
        require(id.isNotBlank()) {
            "Knowledge collection name is invalid."
        }
        val collections = readCollections()
        val existing = collections.firstOrNull { it.id == id }
        if (existing != null) return describeCollection(existing)
        require(collections.size < MAX_COLLECTIONS) {
            "Knowledge collection limit reached."
        }
        val collection = YingKnowledgeCollection(
            id = id,
            name = cleanName,
            instructions = instructions.trim().take(MAX_INSTRUCTIONS_CHARS),
            createdAt = System.currentTimeMillis(),
        )
        writeCollections(collections + collection)
        describeCollection(collection)
    }

    fun listCollections(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readCollections()
                .sortedBy { if (it.id == DEFAULT_COLLECTION_ID) "" else it.name }
                .forEach { collection ->
                    put(
                        describeCollection(collection).put(
                            "sourceCount",
                            readSources().count {
                                it.collectionId == collection.id
                            },
                        ),
                    )
                }
        }
    }

    fun renameCollection(
        collectionId: String,
        name: String,
    ): JSONObject = synchronized(lock) {
        val id = cleanCollectionId(collectionId)
        require(id != DEFAULT_COLLECTION_ID) {
            "The Inbox collection cannot be renamed."
        }
        val cleanName = name.trim().take(80)
        require(cleanName.isNotBlank()) {
            "Knowledge collection name is required."
        }
        val collections = readCollections()
        val current = collections.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException(
                "Knowledge collection is unavailable.",
            )
        val next = current.copy(name = cleanName)
        writeCollections(collections.map {
            if (it.id == id) next else it
        })
        describeCollection(next)
    }

    fun updateCollectionInstructions(
        collectionId: String,
        instructions: String,
    ): JSONObject = synchronized(lock) {
        val id = cleanCollectionId(collectionId)
        val collections = readCollections()
        val current = collections.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException(
                "Knowledge collection is unavailable.",
            )
        val next = current.copy(
            instructions = instructions.trim()
                .take(MAX_INSTRUCTIONS_CHARS),
        )
        writeCollections(collections.map {
            if (it.id == id) next else it
        })
        describeCollection(next)
    }

    fun projectContext(collectionId: String): JSONObject =
        synchronized(lock) {
            val id = cleanCollectionId(collectionId)
            val collection = readCollections()
                .firstOrNull { it.id == id }
                ?: throw IllegalArgumentException(
                    "Knowledge collection is unavailable.",
                )
            describeCollection(collection).put(
                "sourceCount",
                readSources().count { it.collectionId == id },
            )
        }

    fun removeCollection(collectionId: String) {
        synchronized(lock) {
            val id = cleanCollectionId(collectionId)
            require(id != DEFAULT_COLLECTION_ID) {
                "The Inbox collection cannot be removed."
            }
            require(readSources().none { it.collectionId == id }) {
                "Remove or move the collection's sources first."
            }
            writeCollections(
                readCollections().filterNot { it.id == id },
            )
        }
    }

    fun search(
        query: String,
        limit: Int = 8,
        collectionId: String = "",
    ): JSONObject {
        val cleanQuery = query.trim()
        require(cleanQuery.isNotBlank()) { "Knowledge query is required." }
        val terms = terms(cleanQuery)
        synchronized(lock) {
            val sourceMap = readSources().associateBy { it.id }
            val availableChunks = readChunks()
                .mapNotNull { chunk ->
                    val source = sourceMap[chunk.sourceId]
                        ?: return@mapNotNull null
                    if (
                        collectionId.isNotBlank() &&
                        source.collectionId != cleanCollectionId(collectionId)
                    ) {
                        return@mapNotNull null
                    }
                    source to chunk
                }
            val semanticEncoder = encoderProvider()
            val semanticScores = semanticEncoder
                ?.encodeQuery(cleanQuery)
                ?.takeIf { it.isNotEmpty() }
                ?.let { queryVector ->
                    semanticIndex.scores(
                        queryVector,
                        availableChunks.map { (source, chunk) ->
                            SemanticDocument(
                                chunk.id,
                                source.title + "\n" + chunk.text,
                            )
                        },
                        semanticEncoder,
                    )
                }
                .orEmpty()
            val rankedCandidates: List<RankedChunk> = availableChunks
                .mapNotNull { (source, chunk) ->
                    val lower = chunk.text.lowercase()
                    var score = 0
                    terms.forEach { term ->
                        if (term.isBlank()) return@forEach
                        var cursor = lower.indexOf(term)
                        while (cursor >= 0) {
                            score += maxOf(1, term.length)
                            cursor = lower.indexOf(term, cursor + term.length)
                        }
                    }
                    val vector = vectorSimilarity(
                        cleanQuery,
                        source.title + "\n" + chunk.text,
                    )
                    val semanticScore = semanticScores[chunk.id] ?: 0.0
                    val hybrid = if (semanticScores.isNotEmpty()) {
                        val lexical = (score / 12.0).coerceIn(0.0, 1.0)
                        semanticScore * 0.72 + lexical * 0.28
                    } else {
                        score.toDouble() + vector * 18.0
                    }
                    if (
                        semanticScores.isNotEmpty() &&
                        score <= 0 &&
                        semanticScore < MIN_SEMANTIC_SCORE
                    ) {
                        return@mapNotNull null
                    }
                    if (
                        semanticScores.isEmpty() &&
                        score <= 0 &&
                        vector < MIN_VECTOR_SCORE
                    ) {
                        return@mapNotNull null
                    }
                    RankedChunk(
                        source,
                        chunk,
                        hybrid,
                        score,
                        vector,
                        semanticScore,
                    )
                }
                .sortedWith(
                    Comparator { left, right ->
                        val score = right.score.compareTo(left.score)
                        if (score != 0) {
                            score
                        } else {
                            left.chunk.ordinal.compareTo(right.chunk.ordinal)
                        }
                    },
                )
            val boundedLimit = limit.coerceIn(1, 20)
            val ranked = rankedCandidates.take(boundedLimit)
            val citations = JSONArray()
            ranked.forEachIndexed { index, item ->
                citations.put(
                    JSONObject()
                        .put("id", "K${index + 1}")
                        .put("sourceId", item.source.id)
                        .put("title", item.source.title)
                        .put("path", item.source.path)
                        .put("collectionId", item.source.collectionId)
                        .put("chunkId", item.chunk.id)
                        .put("excerpt", excerpt(item.chunk.text, cleanQuery))
                        .put("score", item.score)
                        .put("lexicalScore", item.lexicalScore)
                        .put(
                            "vectorScore",
                            (item.vectorScore * 1000).toInt() / 1000.0,
                        )
                        .put(
                            "semanticScore",
                            (item.semanticScore * 1000).toInt() / 1000.0,
                        )
                        .put(
                            "via",
                            when {
                                item.lexicalScore > 0.0 &&
                                    item.semanticScore > 0.0 ->
                                    "keyword+semantic"
                                item.semanticScore > 0.0 -> "semantic"
                                item.lexicalScore > 0.0 -> "keyword"
                                else -> "vector"
                            },
                        ),
                )
            }
            return JSONObject()
                .put("query", cleanQuery)
                .put(
                    "retrieval_mode",
                    if (semanticScores.isNotEmpty()) {
                        "semantic"
                    } else {
                        "lexical"
                    },
                )
                .put("citations", citations)
                .put(
                    "semanticAvailable",
                    semanticScores.isNotEmpty(),
                )
                .put(
                    "totalIsLowerBound",
                    ranked.size >= boundedLimit,
                )
        }
    }

    fun read(sourceId: String, maxChars: Int = 30_000): JSONObject {
        val source = synchronized(lock) {
            readSources().firstOrNull { it.id == sourceId }
        } ?: throw IllegalArgumentException("Knowledge source is not installed.")
        return describe(source).put(
            "text",
            source.text.take(maxChars.coerceIn(1_000, MAX_SOURCE_CHARS)),
        )
    }

    fun remove(sourceId: String) {
        synchronized(lock) {
            writeSources(readSources().filterNot { it.id == sourceId })
            writeChunks(readChunks().filterNot { it.sourceId == sourceId })
        }
    }

    fun collectionsSnapshot(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readCollections().forEach { put(describeCollection(it)) }
        }
    }

    fun restoreCollections(snapshot: JSONArray) {
        synchronized(lock) {
            val collections = buildList {
                for (index in 0 until snapshot.length()) {
                    val item = snapshot.optJSONObject(index) ?: continue
                    val id = cleanCollectionId(item.optString("id"))
                    val name = item.optString("name").trim().take(80)
                    if (id.isBlank() || name.isBlank()) continue
                    add(
                        YingKnowledgeCollection(
                            id = id,
                            name = name,
                            instructions = item.optString("instructions")
                                .trim()
                                .take(MAX_INSTRUCTIONS_CHARS),
                            createdAt = item.optLong("createdAt"),
                        ),
                    )
                }
            }
            require(collections.any { it.id == DEFAULT_COLLECTION_ID }) {
                "Knowledge collection snapshot is missing Inbox."
            }
            writeCollections(collections)
        }
    }

    fun sourceIds(): List<String> = synchronized(lock) {
        readSources().map { it.id }.sorted()
    }

    fun sourceSnapshot(sourceId: String): JSONObject? = synchronized(lock) {
        readSources().firstOrNull { it.id == sourceId }?.let { source ->
            describe(source).put("text", source.text)
        }
    }

    fun restoreSource(snapshot: JSONObject) {
        synchronized(lock) {
            val id = snapshot.optString("id").trim()
            val collectionId = cleanCollectionId(
                snapshot.optString("collectionId"),
            )
            val text = snapshot.optString("text")
            require(id.isNotBlank()) { "Knowledge source id is required." }
            require(text.isNotBlank()) { "Knowledge source text is required." }
            require(text.length <= MAX_SOURCE_CHARS) {
                "Knowledge source text is too large."
            }
            require(readCollections().any { it.id == collectionId }) {
                "Knowledge collection is unavailable."
            }
            val source = YingKnowledgeSource(
                id = id,
                collectionId = collectionId,
                title = snapshot.optString("title")
                    .trim()
                    .ifBlank { snapshot.optString("path").substringAfterLast('/') },
                path = snapshot.optString("path"),
                mimeType = snapshot.optString("mimeType"),
                digest = snapshot.optString("digest"),
                text = text,
                importedAt = snapshot.optLong("importedAt"),
            )
            writeSources(
                readSources().filterNot { it.id == id } + source,
            )
            writeChunks(
                readChunks().filterNot { it.sourceId == id } +
                    chunks(source),
            )
        }
    }

    fun mergeFrom(sourceDirectory: File) {
        if (!sourceDirectory.isDirectory) return
        synchronized(lock) {
            val currentCollections = readCollections()
            val incomingCollections = readCollections(
                File(sourceDirectory, "collections.json"),
            )
            val collectionIds = currentCollections.map { it.id }.toSet()
            val addedCollections = incomingCollections
                .filter { it.id.isNotBlank() && it.id !in collectionIds }
                .take(MAX_COLLECTIONS - currentCollections.size)
            if (addedCollections.isNotEmpty()) {
                writeCollections(currentCollections + addedCollections)
            }
            val availableCollections = (
                currentCollections + addedCollections
                ).map { it.id }.toSet()
            val currentSources = readSources()
            val identities = currentSources.map {
                Triple(it.id, it.digest, it.path)
            }.toSet()
            val addedSources = readSources(
                File(sourceDirectory, "index.json"),
            )
                .filter {
                    Triple(it.id, it.digest, it.path) !in identities
                }
                .map {
                    if (it.collectionId in availableCollections) {
                        it
                    } else {
                        it.copy(collectionId = DEFAULT_COLLECTION_ID)
                    }
                }
                .take(MAX_SOURCES - currentSources.size)
            if (addedSources.isEmpty()) return
            writeSources(currentSources + addedSources)
            writeChunks(
                mergeChunks(
                    readChunks(),
                    addedSources.flatMap(::chunks),
                ),
            )
        }
    }

    private fun chunks(source: YingKnowledgeSource): List<KnowledgeChunk> {
        val result = mutableListOf<KnowledgeChunk>()
        var start = 0
        var ordinal = 0
        while (start < source.text.length) {
            val end = (start + CHUNK_CHARS).coerceAtMost(source.text.length)
            val text = source.text.substring(start, end).trim()
            if (text.isNotBlank()) {
                result += KnowledgeChunk(
                    id = "${source.id}-c${ordinal + 1}",
                    sourceId = source.id,
                    ordinal = ordinal,
                    text = text,
                )
                ordinal += 1
            }
            if (end >= source.text.length) break
            start = (end - CHUNK_OVERLAP).coerceAtLeast(start + 1)
        }
        return result
    }

    private fun terms(query: String): List<String> {
        val lower = query.lowercase()
        val words = lower.split(Regex("[\\s,，。;；:：!?！？/]+"))
            .filter { it.length >= 2 }
            .toMutableSet()
        val cjk = lower.filter { it.code in 0x3400..0x9FFF }
        if (cjk.length >= 2) {
            for (index in 0 until cjk.length - 1) {
                words += cjk.substring(index, index + 2)
            }
        }
        return words.toList().sortedByDescending(String::length).take(24)
    }

    private fun excerpt(text: String, query: String): String {
        val lower = text.lowercase()
        val first = query.lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .map { lower.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull() ?: 0
        val start = (first - 180).coerceAtLeast(0)
        val end = (start + 620).coerceAtMost(text.length)
        return text.substring(start, end).trim()
    }

    private fun describe(source: YingKnowledgeSource): JSONObject =
        JSONObject()
            .put("id", source.id)
            .put("collectionId", source.collectionId)
            .put("title", source.title)
            .put("path", source.path)
            .put("mimeType", source.mimeType)
            .put("digest", source.digest)
            .put("importedAt", source.importedAt)
            .put("characters", source.text.length)

    private fun chunkCount(sourceId: String): Int =
        readChunks().count { it.sourceId == sourceId }

    private fun readSources(): List<YingKnowledgeSource> = readSources(indexFile)

    private fun readSources(source: File): List<YingKnowledgeSource> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        YingKnowledgeSource(
                            id = item.optString("id"),
                            collectionId = item.optString(
                                "collectionId",
                                DEFAULT_COLLECTION_ID,
                            ).ifBlank { DEFAULT_COLLECTION_ID },
                            title = item.optString("title"),
                            path = item.optString("path"),
                            mimeType = item.optString("mimeType"),
                            digest = item.optString("digest"),
                            text = item.optString("text"),
                            importedAt = item.optLong("importedAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeSources(sources: List<YingKnowledgeSource>) {
        val array = JSONArray()
        sources.forEach { source ->
            array.put(
                describe(source).put("text", source.text),
            )
        }
        atomicWrite(indexFile, array.toString())
    }

    private fun readChunks(): List<KnowledgeChunk> = readChunks(chunksFile)

    private fun readChunks(source: File): List<KnowledgeChunk> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        KnowledgeChunk(
                            id = item.optString("id"),
                            sourceId = item.optString("sourceId"),
                            ordinal = item.optInt("ordinal"),
                            text = item.optString("text"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeChunks(chunks: List<KnowledgeChunk>) {
        val array = JSONArray()
        chunks.forEach { chunk ->
            array.put(
                JSONObject()
                    .put("id", chunk.id)
                    .put("sourceId", chunk.sourceId)
                    .put("ordinal", chunk.ordinal)
                    .put("text", chunk.text),
            )
        }
        atomicWrite(chunksFile, array.toString())
    }

    private fun mergeChunks(
        current: List<KnowledgeChunk>,
        added: List<KnowledgeChunk>,
    ): List<KnowledgeChunk> = current + added

    private fun readCollections(): List<YingKnowledgeCollection> =
        readCollections(collectionsFile)

    private fun readCollections(
        source: File,
    ): List<YingKnowledgeCollection> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        YingKnowledgeCollection(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            instructions = item.optString("instructions"),
                            createdAt = item.optLong("createdAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeCollections(collections: List<YingKnowledgeCollection>) {
        val array = JSONArray()
        collections.forEach { collection ->
            array.put(describeCollection(collection))
        }
        atomicWrite(collectionsFile, array.toString())
    }

    private fun describeCollection(
        collection: YingKnowledgeCollection,
    ): JSONObject = JSONObject()
        .put("id", collection.id)
        .put("name", collection.name)
        .put("instructions", collection.instructions)
        .put("createdAt", collection.createdAt)

    private fun cleanCollectionId(value: String): String =
        value.trim().lowercase().let { source ->
            if (source.isBlank()) return DEFAULT_COLLECTION_ID
            source
                .replace(Regex("\\s+"), "-")
                .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                .trim('-')
                .take(80)
                .ifBlank {
                    "c-${Integer.toHexString(source.hashCode())}"
                }
        }

    private fun vectorSimilarity(left: String, right: String): Double {
        val a = ngramVector(left)
        val b = ngramVector(right)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var aNorm = 0.0
        var bNorm = 0.0
        a.forEach { (token, count) ->
            aNorm += count * count
            dot += count * (b[token] ?: 0)
        }
        b.values.forEach { count ->
            bNorm += count * count
        }
        if (aNorm == 0.0 || bNorm == 0.0) return 0.0
        return dot / (kotlin.math.sqrt(aNorm) * kotlin.math.sqrt(bNorm))
    }

    private fun ngramVector(value: String): Map<String, Int> {
        val normalized = value.lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normalized.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, Int>()
        val compact = normalized.replace(" ", "")
        for (size in 2..4) {
            if (compact.length < size) continue
            for (index in 0..compact.length - size) {
                val token = compact.substring(index, index + size)
                result[token] = (result[token] ?: 0) + 1
            }
        }
        normalized.split(' ')
            .filter { it.isNotBlank() }
            .forEach { token ->
                result["w:$token"] = (result["w:$token"] ?: 0) + 2
            }
        return result
    }

    private fun atomicWrite(file: File, value: String) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(value)
        if (!temporary.renameTo(file)) {
            file.writeText(value)
            temporary.delete()
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private data class KnowledgeChunk(
        val id: String,
        val sourceId: String,
        val ordinal: Int,
        val text: String,
    )

    private data class RankedChunk(
        val source: YingKnowledgeSource,
        val chunk: KnowledgeChunk,
        val score: Double,
        val lexicalScore: Int,
        val vectorScore: Double,
        val semanticScore: Double,
    )

    companion object {
        private const val CHUNK_CHARS = 1_200
        private const val CHUNK_OVERLAP = 160
        private const val MAX_SOURCE_CHARS = 240_000
        private const val MAX_SOURCES = 200
        private const val MAX_COLLECTIONS = 40
        private const val MAX_INSTRUCTIONS_CHARS = 20_000
        private const val MIN_VECTOR_SCORE = 0.16
        private const val MIN_SEMANTIC_SCORE = 0.36
        const val DEFAULT_COLLECTION_ID = "inbox"
    }
}
