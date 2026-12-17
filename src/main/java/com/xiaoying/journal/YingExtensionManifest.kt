package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object YingExtensionManifest {
    const val SCHEMA_VERSION = 1

    fun namespace(kind: String, id: String): String {
        val cleanKind = kind.trim().lowercase()
        require(cleanKind in setOf("skill", "mcp"))
        return "$cleanKind:${id.trim().ifBlank { "unknown" }}"
    }

    fun skill(
        id: String,
        version: String,
        digest: String,
        sourceRef: String,
        sourceCommit: String,
        tools: Collection<String>,
        networkDomains: Collection<String>,
        credentialGrants: JSONArray,
        revoked: Boolean,
    ): JSONObject = JSONObject()
        .put("schema", SCHEMA_VERSION)
        .put("type", "skill")
        .put("namespace", namespace("skill", id))
        .put("version", version)
        .put("digest", digest.withDigestPrefix())
        .put(
            "source",
            JSONObject()
                .put("ref", sourceRef)
                .put("commit", sourceCommit),
        )
        .put(
            "permissions",
            JSONObject()
                .put("tools", JSONArray(tools.sorted()))
                .put("networkDomains", JSONArray(networkDomains.sorted()))
                .put("credentials", JSONArray(credentialGrants.toString())),
        )
        .put("revoked", revoked)

    fun mcp(
        id: String,
        url: String,
        digest: String,
        tools: Collection<String>,
        headerNames: Collection<String>,
        credentialPurpose: String,
        oauth: Boolean,
        oauthScopes: Collection<String>,
        revoked: Boolean,
    ): JSONObject = JSONObject()
        .put("schema", SCHEMA_VERSION)
        .put("type", "mcp")
        .put("namespace", namespace("mcp", id))
        .put("endpoint", url)
        .put("digest", digest.withDigestPrefix())
        .put(
            "permissions",
            JSONObject()
                .put("tools", JSONArray(tools.sorted()))
                .put("headers", JSONArray(headerNames.sorted()))
                .put("credentialPurpose", credentialPurpose)
                .put("oauth", oauth)
                .put("oauthScopes", JSONArray(oauthScopes.sorted())),
        )
        .put("revoked", revoked)

    private fun String.withDigestPrefix(): String =
        if (isBlank() || startsWith("sha256:")) {
            this
        } else {
            "sha256:$this"
        }
}
