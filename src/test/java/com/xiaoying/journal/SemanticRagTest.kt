package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticRagTest {
    @Test
    fun wordPieceTokenizerHandlesCjkAndContinuationPieces() {
        val tokenizer = BertWordPieceTokenizer(
            vocab = mapOf(
                "[PAD]" to 0,
                "[CLS]" to 1,
                "[SEP]" to 2,
                "[UNK]" to 3,
                "un" to 4,
                "##aff" to 5,
                "##able" to 6,
                "青" to 7,
                "岚" to 8,
                "湖" to 9,
            ),
        )

        val encoded = tokenizer.encode(
            text = "unaffable青岚湖",
            maxLength = 16,
        )

        assertArrayEquals(
            longArrayOf(1, 4, 5, 6, 7, 8, 9, 2),
            encoded.inputIds,
        )
        assertArrayEquals(
            longArrayOf(1, 1, 1, 1, 1, 1, 1, 1),
            encoded.attentionMask,
        )
    }

    @Test
    fun queryInstructionIsOnlyAppliedToQueries() {
        val query = BgeEmbeddingText.query("河边散心")
        val document = BgeEmbeddingText.document("河边散心")

        assertTrue(query.startsWith(BgeEmbeddingText.QUERY_INSTRUCTION))
        assertEquals("河边散心", document)
    }

    @Test
    fun meanPoolingAndNormalizationProduceUnitVector() {
        val pooled = SemanticMath.normalize(
            SemanticMath.meanPool(
                hidden = arrayOf(
                    floatArrayOf(1f, 3f),
                    floatArrayOf(3f, 1f),
                    floatArrayOf(99f, 99f),
                ),
                attentionMask = longArrayOf(1, 1, 0),
            ),
        )

        assertArrayEquals(
            floatArrayOf(0.70710677f, 0.70710677f),
            pooled,
            0.00001f,
        )
    }

    @Test
    fun semanticIndexReusesUnchangedVectorsAndReencodesChangedText() {
        val encoder = FakeEncoder()
        val index = SemanticVectorIndex(
            file = Files.createTempDirectory("semantic-index")
                .resolve("vectors.json")
                .toFile(),
            modelId = "fake-v1",
        )
        val first = listOf(
            SemanticDocument("a", "river ride"),
            SemanticDocument("b", "hospital visit"),
        )

        index.ensure(first, encoder)
        index.ensure(first, encoder)

        assertEquals(2, encoder.documentCalls)
        index.ensure(
            listOf(
                SemanticDocument("a", "river ride updated"),
                SemanticDocument("b", "hospital visit"),
            ),
            encoder,
        )
        assertEquals(3, encoder.documentCalls)
    }

    @Test
    fun semanticIndexServesRepeatedQueriesFromMemory() {
        val encoder = FakeEncoder()
        val file = Files.createTempDirectory("semantic-memory")
            .resolve("vectors.json")
            .toFile()
        val index = SemanticVectorIndex(file, "fake-v1")
        val documents = listOf(
            SemanticDocument("a", "river ride"),
            SemanticDocument("b", "hospital visit"),
        )

        index.ensure(documents, encoder)
        assertEquals(2, encoder.documentCalls)
        assertTrue(file.delete())

        val scores = index.scores(
            floatArrayOf(1f, 0f),
            documents,
            encoder,
        )

        assertEquals(2, encoder.documentCalls)
        assertEquals(1.0, scores.getValue("a"), 0.0001)
    }

    @Test
    fun semanticRetrievalFindsRelatedPostWithoutExactKeyword() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "river")
                        .put("local_date", "2026-12-01")
                        .put(
                            "created_at_utc",
                            "2026-12-01T01:00:00Z",
                        )
                        .put(
                            "body",
                            "沿青岚湖湖滨路慢慢骑行，看一眼水面",
                        )
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "medicine")
                        .put("local_date", "2026-12-02")
                        .put(
                            "created_at_utc",
                            "2026-12-02T01:00:00Z",
                        )
                        .put("body", "去医院拿药")
                        .put("attachments", JSONArray()),
                ),
        )
        val semantic = object : JournalSemanticRetriever {
            override fun retrieve(
                payload: JSONObject,
                query: String,
            ): Map<String, Double> = mapOf(
                "river" to 0.82,
                "medicine" to 0.31,
            )
        }

        val result = JournalLocalMemory.search(
            payload = payload,
            query = "上次去河边散心了吗",
            semantic = semantic,
        )
        val top = result.getJSONArray("items").getJSONObject(0)

        assertEquals("semantic", result.getString("retrieval_mode"))
        assertEquals("river", top.getJSONObject("entry").getString("id"))
        assertTrue(top.getDouble("semantic_score") > 0.8)
    }

    @Test
    fun rrfRewardsAPostSupportedByBothSemanticAndLexicalRoutes() {
        val payload = JSONObject().put(
            "items",
            JSONArray()
                .put(
                    JSONObject()
                        .put("id", "semantic-only")
                        .put("local_date", "2026-12-01")
                        .put(
                            "created_at_utc",
                            "2026-12-01T01:00:00Z",
                        )
                        .put("body", "只在河边慢慢走")
                        .put("attachments", JSONArray()),
                )
                .put(
                    JSONObject()
                        .put("id", "both-routes")
                        .put("local_date", "2026-12-02")
                        .put(
                            "created_at_utc",
                            "2026-12-02T01:00:00Z",
                        )
                        .put("body", "潮白河骑行，放松心情")
                        .put("attachments", JSONArray()),
                ),
        )
        val semantic = object : JournalSemanticRetriever {
            override fun retrieve(
                payload: JSONObject,
                query: String,
            ): Map<String, Double> = mapOf(
                "semantic-only" to 0.90,
                "both-routes" to 0.62,
            )
        }

        val result = JournalLocalMemory.search(
            payload,
            "放松心情",
            semantic = semantic,
        )
        val top = result.getJSONArray("items").getJSONObject(0)

        assertEquals(
            "both-routes",
            top.getJSONObject("entry").getString("id"),
        )
        assertEquals(2, top.getInt("semantic_rank"))
        assertEquals(1, top.getInt("lexical_rank"))
        assertTrue(top.getDouble("rrf_score") > 1.8)
        assertEquals(
            "semantic-only",
            result.getJSONArray("items")
                .getJSONObject(1)
                .getJSONObject("entry")
                .getString("id"),
        )
    }

    @Test
    fun missingSemanticRetrieverReportsLexicalFallback() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "a")
                    .put("local_date", "2026-12-01")
                    .put("created_at_utc", "2026-12-01T01:00:00Z")
                    .put("body", "青岚湖半日游")
                    .put("attachments", JSONArray()),
            ),
        )

        val result = JournalLocalMemory.search(payload, "青岚湖")

        assertEquals("lexical", result.getString("retrieval_mode"))
        assertEquals(
            1,
            result.getJSONArray("items").length(),
        )
    }

    @Test
    fun knowledgeSearchUsesSemanticVectorsWithoutSharedKeywords() {
        val store = YingKnowledgeStore(
            Files.createTempDirectory("semantic-knowledge").toFile(),
            encoderProvider = { KnowledgeEncoder() },
        )
        store.ingest(
            title = "Ride",
            path = "ride.md",
            mimeType = "text/markdown",
            text = "青岚湖湖滨路，沿河慢慢骑行。",
        )
        store.ingest(
            title = "Hospital",
            path = "hospital.md",
            mimeType = "text/markdown",
            text = "去医院拿复诊报告。",
        )

        val result = store.search("看看水面放松一下")

        assertEquals("semantic", result.getString("retrieval_mode"))
        assertEquals(
            "ride.md",
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("path"),
        )
        assertTrue(
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getDouble("semanticScore") > 0.9,
        )
    }

    @Test
    fun semanticAskDoesNotCiteUnrelatedRecentPostsWhenNothingMatches() {
        val payload = JSONObject().put(
            "items",
            JSONArray().put(
                JSONObject()
                    .put("id", "hospital")
                    .put("local_date", "2026-12-02")
                    .put("created_at_utc", "2026-12-02T01:00:00Z")
                    .put("body", "去医院拿复诊报告。")
                    .put("attachments", JSONArray()),
            ),
        )
        val semantic = object : JournalSemanticRetriever {
            override fun retrieve(
                payload: JSONObject,
                query: String,
            ): Map<String, Double> = mapOf("hospital" to 0.2)
        }

        val result = JournalLocalMemory.ask(
            payload,
            "上次看海是什么时候",
            semantic = semantic,
        )

        assertEquals(0, result.getJSONArray("citations").length())
        assertTrue(result.getString("answer").contains("没有找到"))
    }

    private class FakeEncoder : SemanticTextEncoder {
        override val id: String = "fake-v1"
        var documentCalls: Int = 0
        private var queryCalls: Int = 0

        override fun encodeQuery(text: String): FloatArray? {
            queryCalls += 1
            return floatArrayOf(1f, 0f)
        }

        override fun encodeDocument(text: String): FloatArray? {
            documentCalls += 1
            return if ("river" in text) {
                floatArrayOf(1f, 0f)
            } else {
                floatArrayOf(0f, 1f)
            }
        }
    }

    private class KnowledgeEncoder : SemanticTextEncoder {
        override val id: String = PhoneSemanticRag.MODEL_ID

        override fun encodeQuery(text: String): FloatArray? =
            if ("水面" in text) {
                floatArrayOf(1f, 0f)
            } else {
                floatArrayOf(0f, 1f)
            }

        override fun encodeDocument(text: String): FloatArray? =
            if ("青岚湖" in text) {
                floatArrayOf(1f, 0f)
            } else {
                floatArrayOf(0f, 1f)
            }
    }
}
