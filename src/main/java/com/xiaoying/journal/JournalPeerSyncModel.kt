package com.xiaoying.journal

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONObject

object JournalPeerSyncKeys {
    const val ENTRY = "entry"
    const val ATTACHMENT = "attachment"
    const val ENTRY_METADATA = "entry-metadata"
    const val ENTRY_VERSION = "entry-version"
    const val CALENDAR = "calendar"
    const val TEMPLATE = "template"
    const val STYLE_PACKAGE = "style-package"
    const val YING_MEMORY = "ying-memory"
    const val YING_SETTINGS = "ying-settings"

    fun entry(clientEntryId: String): String =
        key(ENTRY, clientEntryId)

    fun attachment(
        clientEntryId: String,
        attachmentId: String,
    ): String = key(ATTACHMENT, clientEntryId, attachmentId)

    fun entryMetadata(clientEntryId: String): String =
        key(ENTRY_METADATA, clientEntryId)

    fun entryVersion(
        clientEntryId: String,
        versionId: String,
    ): String = key(ENTRY_VERSION, clientEntryId, versionId)

    fun calendarEvent(id: String): String =
        key(CALENDAR, id)

    fun template(id: String): String =
        key(TEMPLATE, id)

    fun stylePackage(id: String): String =
        key(STYLE_PACKAGE, id)

    fun yingMemory(id: String): String =
        key(YING_MEMORY, id)

    fun yingSettings(scope: String): String =
        key(YING_SETTINGS, scope)

    fun conflict(originalKey: String, remoteContentHash: String): String =
        originalKey + ":conflict:" + remoteContentHash.take(16)

    private fun key(type: String, vararg parts: String): String {
        require(parts.isNotEmpty()) { "A peer sync business key is required." }
        val encoded = parts.map { value ->
            val clean = value.trim()
            require(clean.isNotBlank()) {
                "Peer sync key parts cannot be blank."
            }
            URLEncoder.encode(clean, StandardCharsets.UTF_8.name())
                .replace("+", "%20")
        }
        return type + ":" + encoded.joinToString(":")
    }
}

object JournalPeerFacets {
    const val CONTENT = "content"
    const val FLAGS = "flags"
    const val METADATA = "metadata"
    const val MEDIA = "media"
    const val ROUTE = "route"
    const val SETTINGS = "settings"

    fun of(
        data: JSONObject,
        updatedAtUtc: String,
    ): JournalPeerFacetValue = JournalPeerFacetValue(
        hash = hash(data),
        updatedAtUtc = JournalPeerSyncTime.normalizeUtc(updatedAtUtc),
        data = JSONObject(data.toString()),
    )

    fun hash(data: JSONObject): String {
        val canonical = canonicalJson(data)
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    internal fun canonicalJson(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys()
            .asSequence()
            .sorted()
            .joinToString(prefix = "{", postfix = "}") { key ->
                JSONObject.quote(key) + ":" +
                    canonicalJson(value.opt(key))
            }
        is JSONArray -> (0 until value.length())
            .joinToString(prefix = "[", postfix = "]") { index ->
                canonicalJson(value.opt(index))
            }
        is String -> JSONObject.quote(value)
        is Boolean, is Number -> value.toString()
        else -> JSONObject.quote(value.toString())
    }
}

data class JournalPeerFacetValue(
    val hash: String,
    val updatedAtUtc: String,
    val data: JSONObject,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("hash", hash)
        .put("updated_at_utc", updatedAtUtc)
        .put("data", JSONObject(data.toString()))

    companion object {
        fun fromJson(value: JSONObject): JournalPeerFacetValue =
            JournalPeerFacetValue(
                hash = value.optString("hash"),
                updatedAtUtc = JournalPeerSyncTime.normalizeUtc(
                    value.optString("updated_at_utc"),
                ),
                data = value.optJSONObject("data")?.let {
                    JSONObject(it.toString())
                } ?: JSONObject(),
            )
    }
}

data class JournalPeerRecord(
    val entityType: String,
    val businessKey: String,
    val updatedAtUtc: String,
    val facets: Map<String, JournalPeerFacetValue>,
    val deletedAtUtc: String? = null,
    val payload: JSONObject = JSONObject(),
) {
    val isDeleted: Boolean
        get() = !deletedAtUtc.isNullOrBlank()

    fun facet(name: String): JournalPeerFacetValue =
        requireNotNull(facets[name]) { "Missing peer sync facet: $name" }

    fun toJson(): JSONObject {
        val output = JSONObject(payload.toString())
        val facetJson = JSONObject()
        facets.toSortedMap().forEach { (name, value) ->
            facetJson.put(name, value.toJson())
        }
        return output
            .put("entity_type", entityType)
            .put("business_key", businessKey)
            .put("updated_at_utc", updatedAtUtc)
            .put(
                "deleted_at_utc",
                deletedAtUtc.orEmpty(),
            )
            .put("facets", facetJson)
    }

    companion object {
        fun fromJson(value: JSONObject): JournalPeerRecord {
            val facetSource = value.optJSONObject("facets")
                ?: JSONObject()
            val facets = linkedMapOf<String, JournalPeerFacetValue>()
            val names = facetSource.keys()
            while (names.hasNext()) {
                val name = names.next()
                facetSource.optJSONObject(name)?.let {
                    facets[name] = JournalPeerFacetValue.fromJson(it)
                }
            }
            return JournalPeerRecord(
                entityType = value.optString("entity_type"),
                businessKey = value.optString("business_key"),
                updatedAtUtc = JournalPeerSyncTime.normalizeUtc(
                    value.optString("updated_at_utc"),
                ),
                deletedAtUtc = value.optString("deleted_at_utc")
                    .takeIf(String::isNotBlank)
                    ?.let(JournalPeerSyncTime::normalizeUtc),
                facets = facets,
                payload = JSONObject(value.toString()),
            )
        }
    }
}

object JournalPeerSyncTime {
    fun normalizeUtc(value: String): String {
        val clean = value.trim()
        require(clean.isNotBlank()) { "A peer sync timestamp is required." }
        return runCatching {
            Instant.parse(clean).toString()
        }.recoverCatching {
            OffsetDateTime.parse(clean).toInstant().toString()
        }.getOrElse {
            throw IllegalArgumentException(
                "Invalid peer sync timestamp: $value",
            )
        }
    }

    fun maxUtc(left: String, right: String): String {
        val a = Instant.parse(normalizeUtc(left))
        val b = Instant.parse(normalizeUtc(right))
        return if (a >= b) a.toString() else b.toString()
    }
}
