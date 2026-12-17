package com.xiaoying.journal

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YingKnowledgeStoreTest {
    @Test
    fun ingestsSearchesAndCitesSources() {
        val store = YingKnowledgeStore(
            Files.createTempDirectory("ying-knowledge").toFile(),
        )
        val ingested = store.ingest(
            title = "Travel notes",
            path = "notes/travel.md",
            mimeType = "text/markdown",
            text = "The cycling route follows the river. " +
                "The best stop is near the bridge.",
        )
        val result = store.search("river bridge")

        assertEquals(
            ingested.getJSONObject("source").getString("id"),
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("sourceId"),
        )
        assertEquals(
            "K1",
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("id"),
        )
        assertTrue(
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("excerpt")
                .contains("cycling route"),
        )
        assertEquals(
            "keyword",
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("via"),
        )
        assertFalse(result.getBoolean("totalIsLowerBound"))
        assertFalse(result.getBoolean("semanticAvailable"))
    }

    @Test
    fun marksLimitedSearchResultsAsALowerBound() {
        val store = YingKnowledgeStore(
            Files.createTempDirectory("ying-knowledge-bound").toFile(),
        )
        repeat(2) { index ->
            store.ingest(
                title = "Route $index",
                path = "route-$index.md",
                mimeType = "text/markdown",
                text = "The river route crosses the bridge.",
            )
        }

        val result = store.search("river bridge", limit = 1)

        assertEquals(1, result.getJSONArray("citations").length())
        assertTrue(result.getBoolean("totalIsLowerBound"))
    }

    @Test
    fun reusesIdenticalSourceAndSupportsRemoval() {
        val store = YingKnowledgeStore(
            Files.createTempDirectory("ying-knowledge-reuse").toFile(),
        )
        val first = store.ingest(
            "A",
            "a.txt",
            "text/plain",
            "same content",
        )
        val second = store.ingest(
            "A",
            "a.txt",
            "text/plain",
            "same content",
        )

        assertTrue(second.getBoolean("reused"))
        val id = first.getJSONObject("source").getString("id")
        assertEquals("same content", store.read(id).getString("text"))
        store.remove(id)
        assertEquals(0, store.list().length())
        assertThrows(IllegalArgumentException::class.java) {
            store.read(id)
        }
    }

    @Test
    fun scopesSearchToProjectCollections() {
        val store = YingKnowledgeStore(
            Files.createTempDirectory("ying-knowledge-collections").toFile(),
        )
        val project = store.createCollection("Motorcycle")
        store.ingest(
            "Journal",
            "journal.md",
            "text/markdown",
            "A calm journal entry about the river.",
        )
        store.ingest(
            "Route",
            "route.md",
            "text/markdown",
            "The motorcycle route crosses the bridge.",
            collectionId = project.getString("id"),
        )

        val result = store.search(
            "river bridge motorcycle",
            collectionId = project.getString("id"),
        )

        assertEquals(2, store.listCollections().length())
        assertEquals(
            "route.md",
            result.getJSONArray("citations")
                .getJSONObject(0)
                .getString("path"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            store.removeCollection(project.getString("id"))
        }
    }
}
