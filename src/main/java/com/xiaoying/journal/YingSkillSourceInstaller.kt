package com.xiaoying.journal

import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class YingSkillSourceInstaller(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build(),
) {
    fun search(query: String): JSONArray {
        val clean = query.trim()
        require(clean.isNotBlank()) { "Skill search query is required." }
        val url = "https://api.github.com/search/repositories"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter(
                "q",
                "$clean SKILL.md in:readme",
            )
            .addQueryParameter("per_page", "10")
            .addQueryParameter("sort", "stars")
            .build()
        val root = getJson(url.toString())
        val items = root.optJSONArray("items") ?: JSONArray()
        return JSONArray().apply {
            for (index in 0 until minOf(items.length(), 10)) {
                val item = items.optJSONObject(index) ?: continue
                val fullName = item.optString("full_name")
                if (fullName.isBlank()) continue
                put(
                    JSONObject()
                        .put("id", "github:${slug(fullName)}")
                        .put("repo", fullName)
                        .put("title", fullName)
                        .put(
                            "description",
                            item.optString("description").take(300),
                        )
                        .put(
                            "stars",
                            item.optInt("stargazers_count", 0),
                        )
                        .put("url", item.optString("html_url"))
                        .put(
                            "defaultBranch",
                            item.optString("default_branch", "main"),
                        )
                        .put("source", "github"),
                )
            }
        }
    }

    fun inspect(repoReference: String): JSONObject {
        val (owner, repo) = parseRepoReference(repoReference)
        val metadata = getJson(
            "https://api.github.com/repos/$owner/$repo",
        )
        val branch = metadata.optString("default_branch", "main")
        val commit = resolveCommit(owner, repo, branch)
        val fullName = metadata.optString("full_name", "$owner/$repo")
        val tree = getJson(
            "https://api.github.com/repos/$owner/$repo/git/trees/" +
                "$commit?recursive=1",
        )
        val entries = tree.optJSONArray("tree") ?: JSONArray()
        val paths = skillPaths(entries)
        val selected = paths.take(MAX_CANDIDATES)
        val candidates = JSONArray()
        selected.forEachIndexed { index, path ->
            val result = runCatching {
                previewCandidate(
                    owner,
                    repo,
                    commit,
                    branch,
                    fullName,
                    metadata.optString(
                        "html_url",
                        "https://github.com/$fullName",
                    ),
                    path,
                    uniqueId = paths.size > 1 || index > 0,
                )
            }
            val candidate = result.getOrElse {
                JSONObject()
                    .put("repo", fullName)
                    .put("path", path)
                    .put(
                        "error",
                        it.message ?: "Could not read SKILL.md.",
                    )
            }
            candidates.put(candidate)
        }
        return JSONObject()
            .put("repo", fullName)
            .put("requestedRef", branch)
            .put("commit", commit)
            .put("candidates", candidates)
            .put("truncated", paths.size > selected.size)
            .put("total", paths.size)
    }

    fun install(
        repoReference: String,
        path: String = "",
        commit: String = "",
        expectedDigest: String = "",
    ): JSONObject {
        val (owner, repo) = parseRepoReference(repoReference)
        val metadata = getJson(
            "https://api.github.com/repos/$owner/$repo",
        )
        val branch = metadata.optString("default_branch", "main")
        val resolvedCommit = commit.trim().ifBlank {
            resolveCommit(owner, repo, branch)
        }
        require(resolvedCommit.matches(Regex("[a-fA-F0-9]{40}"))) {
            "Skill commit must be a full GitHub commit SHA."
        }
        val fullName = metadata.optString("full_name", "$owner/$repo")
        val tree = getJson(
            "https://api.github.com/repos/$owner/$repo/git/trees/" +
                "$resolvedCommit?recursive=1",
        )
        val paths = skillPaths(
            tree.optJSONArray("tree") ?: JSONArray(),
        )
        val selectedPath = path.trim()
        val candidates = if (selectedPath.isNotBlank()) {
            require(paths.any { it == selectedPath }) {
                "Selected SKILL.md is not in this repository."
            }
            listOf(selectedPath)
        } else {
            paths
        }
        require(candidates.isNotEmpty()) {
            "No SKILL.md was found in $fullName."
        }
        require(candidates.size == 1) {
            "This repository contains ${candidates.size} Skills. Choose one."
        }
        val path = candidates.first()
        val rawUrl = rawSkillUrl(owner, repo, resolvedCommit, path)
        val markdown = getText(rawUrl)
        val bundle = parseSkillMarkdown(
            fullName = fullName,
            version = resolvedCommit,
            markdown = markdown,
            sourceUrl = metadata.optString(
                "html_url",
                "https://github.com/$fullName",
            ),
            sourcePath = if (paths.size > 1) path else "",
            sourceRef = "github:$fullName@$resolvedCommit",
            sourceCommit = resolvedCommit,
        )
        if (expectedDigest.isNotBlank()) {
            require(
                sha256(bundle.toString())
                    .equals(expectedDigest, ignoreCase = true),
            ) {
                "Reviewed Skill content changed before installation."
            }
        }
        return bundle
            .put("sourcePath", path)
            .put("sourceRef", "github:$fullName@$resolvedCommit")
            .put("sourceCommit", resolvedCommit)
            .put("requestedRef", branch)
    }

    private fun previewCandidate(
        owner: String,
        repo: String,
        commit: String,
        requestedRef: String,
        fullName: String,
        repositoryUrl: String,
        path: String,
        uniqueId: Boolean,
    ): JSONObject {
        val markdown = getText(
            rawSkillUrl(owner, repo, commit, path),
        )
        val bundle = parseSkillMarkdown(
            fullName = fullName,
            version = commit,
            markdown = markdown,
            sourceUrl = repositoryUrl,
            sourcePath = if (uniqueId) path else "",
            sourceRef = "github:$fullName@$commit",
            sourceCommit = commit,
        )
            .put("sourcePath", path)
            .put("sourceRef", "github:$fullName@$commit")
            .put("sourceCommit", commit)
            .put("requestedRef", requestedRef)
        return JSONObject()
            .put("id", bundle.optString("id"))
            .put("repo", fullName)
            .put("path", path)
            .put("commit", commit)
            .put("version", bundle.optString("version"))
            .put("digest", sha256(bundle.toString()))
            .put("title", bundle.optString("title"))
            .put("description", bundle.optString("description"))
            .put(
                "instructionsPreview",
                bundle.optString("instructions").take(1_200),
            )
            .put(
                "instructionCount",
                bundle.optString("instructions").length,
            )
            .put(
                "allowedTools",
                bundle.optJSONArray("allowedTools") ?: JSONArray(),
            )
            .put(
                "toolCount",
                bundle.optJSONArray("allowedTools")?.length() ?: 0,
            )
            .put(
                "networkDomains",
                bundle.optJSONArray("networkDomains") ?: JSONArray(),
            )
            .put(
                "credentialGrants",
                bundle.optJSONArray("credentialGrants") ?: JSONArray(),
            )
            .put(
                "networkDomainCount",
                bundle.optJSONArray("networkDomains")?.length() ?: 0,
            )
            .put("sourceUrl", repositoryUrl)
            .put("sourceRef", bundle.optString("sourceRef"))
    }

    private fun rawSkillUrl(
        owner: String,
        repo: String,
        revision: String,
        path: String,
    ): String = "https://raw.githubusercontent.com/$owner/$repo/" +
        "$revision/" +
        path.split('/').joinToString("/") {
            java.net.URLEncoder.encode(it, "UTF-8")
                .replace("+", "%20")
        }

    companion object {
        fun parseRepoReference(value: String): Pair<String, String> {
            val clean = value.trim()
                .removeSuffix("/")
                .removeSuffix(".git")
            val path = when {
                clean.startsWith("https://github.com/") ->
                    clean.removePrefix("https://github.com/")
                clean.startsWith("http://github.com/") ->
                    clean.removePrefix("http://github.com/")
                else -> clean
            }
            val parts = path.split('/')
                .filter(String::isNotBlank)
            require(parts.size >= 2) {
                "Use a GitHub URL or owner/repository."
            }
            val owner = parts[0]
            val repo = parts[1]
            val safe = Regex("[A-Za-z0-9_.-]{1,100}")
            require(safe.matches(owner) && safe.matches(repo)) {
                "GitHub repository reference is invalid."
            }
            return owner to repo
        }

        fun parseSkillMarkdown(
            fullName: String,
            version: String,
            markdown: String,
            sourceUrl: String = "",
            sourcePath: String = "",
            sourceRef: String = "",
            sourceCommit: String = "",
        ): JSONObject {
            val clean = markdown.trim()
            require(clean.isNotBlank()) { "SKILL.md is empty." }
            val frontMatterMatch = Regex(
                "\\A---\\s*\\r?\\n([\\s\\S]*?)\\r?\\n---\\s*(?:\\r?\\n)?",
            ).find(clean)
            val metadata = frontMatterMatch?.groupValues?.get(1).orEmpty()
            val instructions = if (frontMatterMatch == null) {
                clean
            } else {
                clean.removeRange(
                    frontMatterMatch.range.first,
                    frontMatterMatch.range.last + 1,
                ).trim()
            }
            require(instructions.isNotBlank()) {
                "Skill instructions are empty."
            }
            val name = frontMatterValue(metadata, "name")
                .ifBlank { fullName.substringAfter('/', fullName) }
            val description = frontMatterValue(metadata, "description")
            val id = buildString {
                append("gh-")
                append(slug(fullName))
                val pathLabel = sourcePath.substringBeforeLast('/')
                    .substringAfterLast('/')
                if (pathLabel.isNotBlank()) {
                    append('-')
                    append(slug(pathLabel))
                }
            }.take(80)
            val allowedTools = inferAllowedTools(
                "$metadata\n$instructions",
            )
            val networkDomains = frontMatterList(
                metadata,
                "network-domains",
            ).takeIf { it.length() > 0 }
                ?: inferredNetworkDomains(allowedTools)
            val credentialGrants = frontMatterCredentials(metadata)
            val immutableVersion = sourceCommit
                .trim()
                .takeIf { it.matches(Regex("[a-fA-F0-9]{40}")) }
                ?.take(12)
                ?: version.ifBlank { "github" }
            return JSONObject()
                .put("id", id)
                .put("version", immutableVersion)
                .put("title", name.take(120))
                .put("description", description.take(300))
                .put("instructions", instructions.take(20_000))
                .put("allowedTools", allowedTools)
                .put("networkDomains", networkDomains)
                .put("credentialGrants", credentialGrants)
                .put("sourceUrl", sourceUrl)
                .put(
                    "sourceRef",
                    sourceRef.ifBlank { "github:$fullName" },
                )
                .put("sourceCommit", sourceCommit)
        }

        fun skillPaths(entries: JSONArray): List<String> =
            buildList {
                for (index in 0 until entries.length()) {
                    val item = entries.optJSONObject(index) ?: continue
                    if (item.optString("type") != "blob") continue
                    val path = item.optString("path")
                    if (
                        path.equals("SKILL.md", ignoreCase = true) ||
                        path.endsWith("/SKILL.md", ignoreCase = true)
                    ) {
                        add(path)
                    }
                }
            }.distinct().sortedWith(
                compareBy<String> {
                    it.count { character -> character == '/' }
                }.thenBy { it.lowercase() },
            )

        private fun frontMatterValue(
            metadata: String,
            key: String,
        ): String = Regex(
            "(?m)^\\s*${Regex.escape(key)}\\s*:\\s*(.+?)\\s*$",
            RegexOption.IGNORE_CASE,
        ).find(metadata)
            ?.groupValues
            ?.get(1)
            ?.trim()
            ?.trim('"', '\'')
            .orEmpty()

        private fun frontMatterList(
            metadata: String,
            key: String,
        ): JSONArray {
            val raw = frontMatterValue(metadata, key)
            if (raw.isBlank()) return JSONArray()
            val values = runCatching { JSONArray(raw) }.getOrElse {
                JSONArray(
                    raw.split(',')
                        .map(String::trim)
                        .filter(String::isNotBlank),
                )
            }
            return JSONArray().apply {
                for (index in 0 until values.length()) {
                    put(values.optString(index).trim())
                }
            }
        }

        private fun frontMatterCredentials(metadata: String): JSONArray {
            val raw = frontMatterValue(metadata, "credentials")
            if (raw.isBlank()) return JSONArray()
            return JSONArray(raw)
        }

        private fun inferredNetworkDomains(
            allowedTools: JSONArray,
        ): JSONArray {
            val tools = (0 until allowedTools.length())
                .map { allowedTools.optString(it) }
                .toSet()
            return if (
                "web_search" in tools ||
                "web_fetch" in tools
            ) {
                JSONArray().put("*")
            } else {
                JSONArray()
            }
        }

        private fun inferAllowedTools(text: String): JSONArray {
            val mappings = linkedMapOf(
                "search_notes" to listOf(
                    "search_notes", "search notes", "搜索随记", "查找随记",
                ),
                "read_note" to listOf(
                    "read_note", "read note", "读取随记", "查看随记",
                ),
                "read_media_index" to listOf(
                    "read_media_index", "media index", "媒体索引",
                ),
                "read_transcript_or_ocr" to listOf(
                    "read_transcript_or_ocr", "transcript", "ocr",
                    "转写", "识别文字",
                ),
                "list_places" to listOf(
                    "list_places", "places", "地点",
                ),
                "list_routes" to listOf(
                    "list_routes", "routes", "路线",
                ),
                "list_tasks" to listOf(
                    "list_tasks", "tasks", "任务",
                ),
                "stage_new_note" to listOf(
                    "stage_new_note", "create a note", "create draft",
                    "create a draft",
                    "创建随记", "新建草稿",
                ),
                "stage_editor_plan" to listOf(
                    "stage_editor_plan", "edit the post", "排版",
                    "编辑帖子",
                ),
                "image_extract_text" to listOf(
                    "image_extract_text", "image ocr", "图片识别",
                ),
                "image_edit" to listOf(
                    "image_edit", "edit image", "编辑图片",
                ),
                "image_ai" to listOf(
                    "image_ai", "process image", "图片分析",
                ),
                "web_search" to listOf(
                    "web_search", "web search", "搜索网页",
                ),
                "web_fetch" to listOf(
                    "web_fetch", "fetch page", "读取网页",
                ),
                "document_create" to listOf(
                    "document_create", "pdf", "docx", "pptx", "xlsx",
                    "生成文档",
                ),
                "document_preview" to listOf(
                    "document_preview", "preview document",
                    "预览文档", "预览模板",
                ),
                "spreadsheet_read" to listOf(
                    "spreadsheet_read", "read xlsx", "read csv",
                    "读取表格",
                ),
                "spreadsheet_update" to listOf(
                    "spreadsheet_update", "update xlsx",
                    "修改表格",
                ),
                "spreadsheet_report" to listOf(
                    "spreadsheet_report", "table report",
                    "表格报告",
                ),
                "mind_map_create" to listOf(
                    "mind_map_create", "mind map", "思维导图",
                ),
                "mind_map_read" to listOf(
                    "mind_map_read", "read mind map", "读取导图",
                ),
                "mind_map_update" to listOf(
                    "mind_map_update", "update mind map", "修改导图",
                ),
                "create_task" to listOf(
                    "create_task", "create task", "创建任务",
                ),
                "create_reminder" to listOf(
                    "create_reminder", "reminder", "提醒",
                ),
            )
            val lower = text.lowercase()
            val tools = JSONArray()
            mappings.forEach { (tool, phrases) ->
                if (phrases.any { lower.contains(it.lowercase()) }) {
                    tools.put(tool)
                }
            }
            if (tools.length() == 0) tools.put("search_notes")
            return tools
        }

        private fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }

        private fun slug(value: String): String =
            value.lowercase()
                .replace(Regex("[^a-z0-9._-]"), "-")
                .trim('-')
                .take(80)

        private const val MAX_CANDIDATES = 24
    }

    private fun resolveCommit(
        owner: String,
        repo: String,
        ref: String,
    ): String {
        val encodedRef = java.net.URLEncoder.encode(
            ref,
            "UTF-8",
        )
        val response = getText(
            "https://api.github.com/repos/$owner/$repo/commits" +
                "?sha=$encodedRef&per_page=1",
        )
        val commits = runCatching { JSONArray(response) }.getOrElse {
            throw IllegalStateException(
                "GitHub returned an invalid commit response.",
            )
        }
        val commit = commits.optJSONObject(0)
            ?.optString("sha")
            .orEmpty()
        require(commit.matches(Regex("[a-fA-F0-9]{40}"))) {
            "GitHub did not return an immutable commit."
        }
        return commit.lowercase()
    }

    private fun getJson(url: String): JSONObject {
        val text = getText(url)
        require(text.length <= 2_000_000) {
            "GitHub response is too large."
        }
        return runCatching { JSONObject(text) }.getOrElse {
            throw IllegalStateException(
                "GitHub returned an invalid JSON response.",
            )
        }
    }

    private fun getText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Xiaoying-Journal")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "GitHub request failed with HTTP ${response.code}.",
                )
            }
            val body = response.body?.string().orEmpty()
            require(body.length <= 2_000_000) {
                "GitHub response is too large."
            }
            return body
        }
    }
}
