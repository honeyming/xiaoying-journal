package com.xiaoying.journal

import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingImaClientTest {
    @Test
    fun storesImaCredentialsEncryptedAndNeverExposesThemInStatus() {
        val root = Files.createTempDirectory("ying-ima-credentials").toFile()
        val store = YingImaCredentialStore(
            root,
            object : YingSecretCipher {
                override fun encrypt(value: String): String =
                    "cipher-" + value.reversed()

                override fun decrypt(value: String): String =
                    value.removePrefix("cipher-").reversed()
            },
        )
        store.save("client-id", "api-key-secret")

        val raw = root.resolve("ima/credentials.json")
        assertFalse(raw.readText().contains("client-id"))
        assertFalse(raw.readText().contains("api-key-secret"))
        assertEquals("client-id", store.load()?.clientId)
        assertEquals("api-key-secret", store.load()?.apiKey)
        assertTrue(store.status().getBoolean("configured"))
        assertFalse(store.status().has("apiKey"))

        store.clear()
        assertFalse(store.status().getBoolean("configured"))
    }

    @Test
    fun mapsImaToolsToOfficialOpenApiPaths() {
        val root = Files.createTempDirectory("ying-ima-api").toFile()
        val store = YingImaCredentialStore(root).apply {
            save("client", "key")
        }
        var path = ""
        var body = JSONObject()
        val client = YingImaClient(
            credentials = store,
            transport = YingImaTransport { requestPath, requestBody, _ ->
                path = requestPath
                body = requestBody
                JSONObject()
                    .put("code", 0)
                    .put("msg", "success")
                    .put("data", JSONObject())
            },
        )

        client.execute(
            YingToolRegistry.validate(
                YingToolCall(
                    id = "1",
                    tool = "ima_note_search",
                    arguments = JSONObject()
                        .put("query", "排期")
                        .put("content", true),
                ),
            ),
        )

        assertEquals("openapi/note/v1/search_note", path)
        assertEquals(1, body.getInt("search_type"))
        assertEquals(
            "排期",
            body.getJSONObject("query_info").getString("content"),
        )
    }

    @Test
    fun savesRecallSourcesAndAutoRecallsOnlySelectedKnowledgeBases() {
        val root = Files.createTempDirectory("ying-ima-recall").toFile()
        val store = YingImaCredentialStore(root).apply {
            save("client", "key")
            saveKnowledgeSelection(
                JSONArray()
                    .put(
                        JSONObject()
                            .put("id", "kb-a")
                            .put("name", "示例知识库"),
                    )
                    .put(
                        JSONObject()
                            .put("id", "kb-b")
                            .put("name", "GitHub"),
                    ),
            )
        }
        val queried = mutableListOf<String>()
        val client = YingImaClient(
            credentials = store,
            transport = object : YingImaTransport {
                override fun post(
                    path: String,
                    body: JSONObject,
                    credentials: YingImaCredentials,
                ): JSONObject {
                    assertEquals("openapi/wiki/v1/search_knowledge_base", path)
                    return JSONObject()
                        .put("code", 0)
                        .put("msg", "success")
                        .put(
                            "data",
                            JSONObject().put(
                                "info_list",
                                JSONArray()
                                    .put(
                                        JSONObject()
                                            .put("kb_id", "kb-a")
                                            .put("kb_name", "示例知识库")
                                            .put("content_count", "45"),
                                    )
                                    .put(
                                        JSONObject()
                                            .put("kb_id", "kb-b")
                                            .put("kb_name", "GitHub")
                                            .put("content_count", 2),
                                    ),
                            ),
                        )
                }

                override fun postQuick(
                    path: String,
                    body: JSONObject,
                    credentials: YingImaCredentials,
                ): JSONObject {
                    assertEquals("openapi/wiki/v1/search_knowledge", path)
                    val baseId = body.getString("knowledge_base_id")
                    queried += baseId
                    return JSONObject()
                        .put("code", 0)
                        .put("msg", "success")
                        .put(
                            "data",
                            JSONObject().put(
                                "info_list",
                                JSONArray().put(
                                    JSONObject()
                                        .put("media_id", "media-$baseId")
                                        .put("title", "青溪河路线")
                                        .put("parent_folder_id", "folder-1")
                                        .put(
                                            "highlight_content",
                                            "<em>青溪河</em> 路线记录",
                                        ),
                                ),
                            ),
                        )
                }
            },
        )

        val bases = client.listKnowledgeBases()
            .getJSONArray("bases")
        assertEquals(2, bases.length())
        assertEquals("示例知识库", bases.getJSONObject(0).getString("name"))
        assertEquals(45L, bases.getJSONObject(0).getLong("contentCount"))
        assertEquals(2, client.knowledgeSelection().length())

        val recalled = client.autoRecall("青溪河路线", 6)!!
        val citations = recalled.getJSONArray("citations")
        assertEquals(listOf("kb-a", "kb-b"), queried)
        assertEquals(2, citations.length())
        assertEquals("I1", citations.getJSONObject(0).getString("id"))
        assertEquals("ima", citations.getJSONObject(0).getString("via"))
        assertEquals(
            "青溪河 路线记录",
            citations.getJSONObject(0).getString("excerpt"),
        )
        assertEquals(
            "示例知识库",
            citations.getJSONObject(0).getString("knowledgeBase"),
        )
    }
}
