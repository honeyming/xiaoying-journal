package com.xiaoying.journal

import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

data class YingInstalledSkill(
    val id: String,
    val version: String,
    val title: String,
    val instructions: String,
    val allowedTools: Set<String>,
    val enabled: Boolean,
    val digest: String,
    val parameters: JSONArray = JSONArray(),
    val workflow: JSONObject? = null,
    val networkDomains: Set<String> = emptySet(),
    val credentialGrants: JSONArray = JSONArray(),
    val sourceRef: String = "",
    val sourceCommit: String = "",
    val revoked: Boolean = false,
)

private data class YingSkillRevocation(
    val id: String,
    val digest: String,
    val revokedAt: String,
)

class YingSkillStore(root: File) {
    private val directory = File(root, "skills").apply { mkdirs() }
    private val indexFile = File(directory, "index.json")
    private val revocationFile = File(directory, "revoked.json")
    private val lock = Any()

    fun install(
        bundleJson: String,
        expectedDigest: String = "",
        permissionsApproved: Boolean = false,
    ): JSONObject {
        val digest = sha256(bundleJson)
        if (expectedDigest.isNotBlank()) {
            require(digest.equals(expectedDigest, ignoreCase = true)) {
                "Skill bundle digest does not match."
            }
        }
        val bundle = JSONObject(bundleJson)
        val id = cleanId(bundle.optString("id"))
        val version = bundle.optString("version").trim()
        val title = bundle.optString("title").trim()
        val instructions = bundle.optString("instructions").trim()
        require(id.isNotBlank()) { "Skill id is required." }
        require(version.isNotBlank()) { "Skill version is required." }
        require(title.isNotBlank()) { "Skill title is required." }
        require(instructions.isNotBlank()) { "Skill instructions are required." }
        require(instructions.length <= 20_000) {
            "Skill instructions are too long."
        }
        val allowedTools = bundle.optJSONArray("allowedTools") ?: JSONArray()
        val tools = buildSet {
            for (index in 0 until allowedTools.length()) {
                val tool = allowedTools.optString(index).trim()
                require(tool.isNotBlank()) { "Skill tool names cannot be blank." }
                require(
                    tool in YingToolRegistry.tools() ||
                        tool.startsWith("mcp."),
                ) { "Skill references an unknown tool: $tool" }
                add(tool)
            }
        }
        val parameters = validateParameters(
            bundle.optJSONArray("parameters") ?: JSONArray(),
        )
        val workflow = validateWorkflow(bundle.optJSONObject("workflow"))
        val networkDomains = validateNetworkDomains(
            bundle.optJSONArray("networkDomains"),
        )
        val credentialGrants = validateCredentialGrants(
            bundle.optJSONArray("credentialGrants"),
        )
        val sourceRef = bundle.optString("sourceRef").trim().take(300)
        val sourceCommit = bundle.optString("sourceCommit").trim()
        require(
            sourceCommit.isBlank() ||
                sourceCommit.matches(Regex("[a-fA-F0-9]{7,64}")),
        ) {
            "Skill source commit is invalid."
        }
        synchronized(lock) {
            val existing = readAll().associateBy { it.id }[id]
            require(
                readRevocations().none {
                    it.id == id && it.digest == digest
                },
            ) {
                "Skill $id@$version was revoked and cannot be reinstalled."
            }
            if (existing != null && existing.version == version) {
                require(existing.digest == digest) {
                    "Skill $id@$version is already installed with different content."
                }
                return describe(existing)
            }
            if (existing?.revoked == true) {
                require(permissionsApproved) {
                    "The revoked Skill can only be replaced by a new " +
                        "version after explicit permission approval."
                }
            } else if (existing != null && !permissionsApproved) {
                val addedTools = tools - existing.allowedTools
                val addedDomains =
                    networkDomains - existing.networkDomains
                val addedCredentials =
                    credentialSignatures(credentialGrants) -
                        credentialSignatures(
                            existing.credentialGrants,
                        )
                require(
                    addedTools.isEmpty() &&
                        addedDomains.isEmpty() &&
                        addedCredentials.isEmpty(),
                ) {
                    "Skill update adds permissions. Review and approve the " +
                        "new tools, network domains or credentials before " +
                        "installing."
                }
            }
            val skill = YingInstalledSkill(
                id = id,
                version = version,
                title = title,
                instructions = instructions,
                allowedTools = tools,
                enabled = true,
                digest = digest,
                parameters = parameters,
                workflow = workflow,
                networkDomains = networkDomains,
                credentialGrants = credentialGrants,
                sourceRef = sourceRef,
                sourceCommit = sourceCommit,
                revoked = false,
            )
            val next = readAll().filterNot { it.id == id } + skill
            writeInstallTransaction(skill, bundleJson, next)
            return describe(skill)
        }
    }

    fun list(): JSONArray = synchronized(lock) {
        JSONArray().apply {
            readAll().forEach { put(describe(it)) }
        }
    }

    fun syncBuiltin(bundleJson: String): JSONObject? =
        synchronized(lock) {
            val bundle = runCatching {
                JSONObject(bundleJson)
            }.getOrNull() ?: return@synchronized null
            val id = cleanId(bundle.optString("id"))
            val version = bundle.optString("version").trim()
            if (id.isBlank() || version.isBlank()) {
                return@synchronized null
            }
            val existing = readAll().firstOrNull { it.id == id }
                ?: return@synchronized null
            if (existing.revoked) {
                return@synchronized describe(existing)
            }
            val source = existing.sourceRef.trim()
            if (
                source.isNotBlank() &&
                !source.startsWith("builtin:", ignoreCase = true)
            ) {
                return@synchronized describe(existing)
            }
            if (compareVersions(existing.version, version) >= 0) {
                return@synchronized describe(existing)
            }
            val wasEnabled = existing.enabled
            val updated = install(
                bundleJson,
                permissionsApproved = true,
            )
            if (wasEnabled) {
                updated
            } else {
                setEnabled(id, false)
                readAll().firstOrNull { it.id == id }
                    ?.let(::describe)
                    ?: updated
            }
        }

    fun setEnabled(id: String, enabled: Boolean): JSONObject =
        synchronized(lock) {
            val all = readAll()
            val current = all.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("Skill $id is not installed.")
            require(!enabled || !current.revoked) {
                "Skill $id was revoked and cannot be enabled."
            }
            val next = all.map {
                if (it.id == id) it.copy(enabled = enabled) else it
            }
            writeAll(next)
            describe(current.copy(enabled = enabled))
        }

    fun revoke(id: String): JSONObject = synchronized(lock) {
        val all = readAll()
        val current = all.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Skill $id is not installed.")
        val next = current.copy(enabled = false, revoked = true)
        writeRevocations(
            (readRevocations().filterNot {
                it.id == id && it.digest == current.digest
            } + YingSkillRevocation(
                id = id,
                digest = current.digest,
                revokedAt = Instant.now().toString(),
            )).takeLast(200),
        )
        writeAll(all.map { if (it.id == id) next else it })
        describe(next)
    }

    fun remove(id: String) {
        synchronized(lock) {
            writeAll(readAll().filterNot { it.id == id })
            File(directory, "$id.json").delete()
        }
    }

    fun enabled(): List<YingInstalledSkill> = synchronized(lock) {
        readAll().filter { it.enabled }
    }

    fun find(id: String): YingInstalledSkill? = synchronized(lock) {
        readAll().firstOrNull { it.id == id && it.enabled }
    }

    fun mergeFrom(sourceIndex: File) {
        if (!sourceIndex.isFile) return
        synchronized(lock) {
            val current = readAll()
            val ids = current.map { it.id }.toSet()
            val additions = readAll(sourceIndex)
                .filter { it.id.isNotBlank() && it.id !in ids }
            if (additions.isEmpty()) return
            writeAll(current + additions)
            val sourceDirectory = sourceIndex.parentFile
            additions.forEach { skill ->
                val source = File(sourceDirectory, "${skill.id}.json")
                if (source.isFile) {
                    source.copyTo(
                        File(directory, source.name),
                        overwrite = true,
                    )
                }
            }
        }
    }

    fun snapshotState(): JSONObject = synchronized(lock) {
        val files = JSONObject()
        directory.listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.sortedBy { it.name }
            ?.forEach { file ->
                files.put(
                    file.name,
                    Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(file.readBytes()),
                )
            }
        JSONObject().put("files", files)
    }

    fun restoreState(snapshot: JSONObject) {
        synchronized(lock) {
            val files = snapshot.optJSONObject("files") ?: JSONObject()
            val names = files.keys().asSequence().toSet()
            directory.listFiles()
                ?.filter {
                    it.isFile &&
                        it.extension == "json" &&
                        it.name !in names
                }
                ?.forEach(File::delete)
            names.forEach { name ->
                require(
                    name.matches(Regex("[A-Za-z0-9._-]{1,120}\\.json")),
                ) { "Skill snapshot contains an invalid file name." }
                val bytes = Base64.getUrlDecoder()
                    .decode(files.optString(name))
                val target = File(directory, name)
                val temporary = File(directory, "$name.restore.tmp")
                temporary.writeBytes(bytes)
                if (!temporary.renameTo(target)) {
                    target.writeBytes(bytes)
                    temporary.delete()
                }
            }
        }
    }

    private fun readAll(): List<YingInstalledSkill> {
        val revocations = readRevocations()
        return readAll(indexFile).map { skill ->
            if (
                revocations.any {
                    it.id == skill.id && it.digest == skill.digest
                }
            ) {
                skill.copy(enabled = false, revoked = true)
            } else {
                skill
            }
        }
    }

    private fun readAll(source: File): List<YingInstalledSkill> {
        if (!source.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(source.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val tools = item.optJSONArray("allowedTools") ?: JSONArray()
                    add(
                        YingInstalledSkill(
                            id = item.optString("id"),
                            version = item.optString("version"),
                            title = item.optString("title"),
                            instructions = item.optString("instructions"),
                            allowedTools = buildSet {
                                for (toolIndex in 0 until tools.length()) {
                                    add(tools.optString(toolIndex))
                                }
                            },
                            enabled = item.optBoolean("enabled", true),
                            digest = item.optString("digest"),
                            parameters = validateParameters(
                                item.optJSONArray("parameters")
                                    ?: JSONArray(),
                            ),
                            workflow = validateWorkflow(
                                item.optJSONObject("workflow"),
                            ),
                            networkDomains = validateNetworkDomains(
                                item.optJSONArray("networkDomains"),
                            ),
                            credentialGrants = validateCredentialGrants(
                                item.optJSONArray("credentialGrants"),
                            ),
                            sourceRef = item.optString("sourceRef"),
                            sourceCommit = item.optString("sourceCommit"),
                            revoked = item.optBoolean("revoked", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAll(skills: List<YingInstalledSkill>) {
        val array = JSONArray()
        skills.sortedBy { it.id }.forEach { skill ->
            array.put(
                describe(skill)
                    .put("instructions", skill.instructions)
                    .put("allowedTools", JSONArray(skill.allowedTools.sorted()))
                    .put(
                        "networkDomains",
                        JSONArray(skill.networkDomains.sorted()),
                    )
                    .put(
                        "credentialGrants",
                        JSONArray(skill.credentialGrants.toString()),
                    )
                    .put("sourceRef", skill.sourceRef)
                    .put("sourceCommit", skill.sourceCommit)
                    .put("revoked", skill.revoked)
                    .put("parameters", skill.parameters)
                    .put("workflow", skill.workflow ?: JSONObject.NULL),
            )
        }
        val temporary = File(directory, "index.json.tmp")
        temporary.writeText(array.toString())
        if (!temporary.renameTo(indexFile)) {
            indexFile.writeText(array.toString())
            temporary.delete()
        }
    }

    private fun describe(skill: YingInstalledSkill): JSONObject =
        JSONObject()
            .put("id", skill.id)
            .put(
                "namespace",
                YingExtensionManifest.namespace("skill", skill.id),
            )
            .put("version", skill.version)
            .put("title", skill.title)
            .put("enabled", skill.enabled)
            .put("digest", skill.digest)
            .put("toolCount", skill.allowedTools.size)
            .put(
                "allowedTools",
                JSONArray(skill.allowedTools.sorted()),
            )
            .put(
                "networkDomains",
                JSONArray(skill.networkDomains.sorted()),
            )
            .put("networkDomainCount", skill.networkDomains.size)
            .put(
                "credentialGrants",
                JSONArray(skill.credentialGrants.toString()),
            )
            .put(
                "credentialCount",
                skill.credentialGrants.length(),
            )
            .put("sourceRef", skill.sourceRef)
            .put("sourceCommit", skill.sourceCommit)
            .put("revoked", skill.revoked)
            .put("parameterCount", skill.parameters.length())
            .put(
                "workflowType",
                skill.workflow?.optString("type").orEmpty(),
            )
            .put(
                "manifest",
                YingExtensionManifest.skill(
                    id = skill.id,
                    version = skill.version,
                    digest = skill.digest,
                    sourceRef = skill.sourceRef,
                    sourceCommit = skill.sourceCommit,
                    tools = skill.allowedTools,
                    networkDomains = skill.networkDomains,
                    credentialGrants = skill.credentialGrants,
                    revoked = skill.revoked,
                ),
            )

    private fun validateParameters(source: JSONArray): JSONArray {
        require(source.length() <= 8) {
            "A Skill can define at most 8 parameters."
        }
        val result = JSONArray()
        val names = mutableSetOf<String>()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index)
                ?: throw IllegalArgumentException(
                    "Skill parameter $index is invalid.",
                )
            val name = item.optString("name").trim()
            require(name.matches(Regex("[A-Za-z][A-Za-z0-9_-]{0,40}"))) {
                "Skill parameter name is invalid."
            }
            require(names.add(name)) {
                "Skill parameter names must be unique."
            }
            val type = item.optString("type")
            require(type in setOf("string", "integer", "boolean", "date")) {
                "Skill parameter $name has an unsupported type."
            }
            val safe = JSONObject()
                .put("name", name)
                .put("type", type)
                .put("required", item.optBoolean("required", false))
            item.opt("default")?.let { safe.put("default", it) }
            when (type) {
                "integer" -> {
                    item.opt("min")?.let { safe.put("min", it) }
                    item.opt("max")?.let { safe.put("max", it) }
                }
                "string" -> {
                    item.optInt("maxLength", 240)
                        .coerceIn(1, 4_000)
                        .let { safe.put("maxLength", it) }
                }
                "date" -> {
                    item.optString("default")
                        .takeIf(String::isNotBlank)
                        ?.let {
                            require(
                                runCatching {
                                    java.time.LocalDate.parse(it)
                                }.isSuccess,
                            ) { "Skill date default is invalid." }
                        }
                }
            }
            result.put(safe)
        }
        return result
    }

    private fun compareVersions(left: String, right: String): Int {
        val a = left.split(Regex("[^0-9]+"))
            .filter(String::isNotBlank)
            .mapNotNull(String::toIntOrNull)
        val b = right.split(Regex("[^0-9]+"))
            .filter(String::isNotBlank)
            .mapNotNull(String::toIntOrNull)
        val count = maxOf(a.size, b.size)
        for (index in 0 until count) {
            val difference = (a.getOrNull(index) ?: 0) -
                (b.getOrNull(index) ?: 0)
            if (difference != 0) return difference
        }
        return 0
    }

    private fun validateWorkflow(source: JSONObject?): JSONObject? {
        if (source == null) return null
        require(source.toString().length <= 8_000) {
            "Skill workflow is too large."
        }
        val type = source.optString("type").trim()
        require(type in setOf("period-review", "research-note")) {
            "Skill workflow type is unsupported."
        }
        return JSONObject()
            .put("type", type)
            .put("version", source.optInt("version", 1))
    }

    private fun validateNetworkDomains(source: JSONArray?): Set<String> {
        if (source == null) return emptySet()
        require(source.length() <= 20) {
            "A Skill can declare at most 20 network domains."
        }
        val domains = mutableSetOf<String>()
        for (index in 0 until source.length()) {
            val clean = source.optString(index).trim().lowercase()
            require(clean.isNotBlank()) {
                "Skill network domains cannot be blank."
            }
            if (clean == "*") {
                domains += clean
                continue
            }
            require(
                !clean.contains("://") &&
                    !clean.contains('/') &&
                    !clean.contains('@') &&
                    !clean.contains(' '),
            ) {
                "Skill network domain is invalid: $clean"
            }
            val host = clean.removePrefix("*.")
            require(
                host.matches(
                    Regex(
                        "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+" +
                            "[a-z]{2,63}",
                    ),
                ),
            ) {
                "Skill network domain is invalid: $clean"
            }
            domains += clean
        }
        return domains
    }

    private fun validateCredentialGrants(source: JSONArray?): JSONArray {
        if (source == null) return JSONArray()
        require(source.length() <= 8) {
            "A Skill can declare at most 8 credentials."
        }
        val result = JSONArray()
        val names = mutableSetOf<String>()
        for (index in 0 until source.length()) {
            val item = source.optJSONObject(index)
                ?: throw IllegalArgumentException(
                    "Skill credential $index is invalid.",
                )
            val name = item.optString("name").trim().lowercase()
            val purpose = item.optString("purpose").trim()
            require(name.matches(Regex("[a-z0-9][a-z0-9._-]{0,63}"))) {
                "Skill credential name is invalid."
            }
            require(purpose.length in 1..200) {
                "Skill credential purpose is required."
            }
            require(names.add(name)) {
                "Skill credential names must be unique."
            }
            result.put(
                JSONObject()
                    .put("name", name)
                    .put("purpose", purpose),
            )
        }
        return result
    }

    private fun credentialSignatures(grants: JSONArray): Set<String> =
        buildSet {
            for (index in 0 until grants.length()) {
                val grant = grants.optJSONObject(index) ?: continue
                add(
                    grant.optString("name") + ":" +
                        grant.optString("purpose"),
                )
            }
        }

    private fun writeInstallTransaction(
        skill: YingInstalledSkill,
        bundleJson: String,
        next: List<YingInstalledSkill>,
    ) {
        val bundleFile = File(directory, "${skill.id}.json")
        val previousIndex = indexFile.takeIf(File::isFile)?.readBytes()
        val previousBundle =
            bundleFile.takeIf(File::isFile)?.readBytes()
        try {
            writeBytesAtomically(
                bundleFile,
                bundleJson.toByteArray(Charsets.UTF_8),
            )
            writeAll(next)
        } catch (error: Exception) {
            restoreBytes(indexFile, previousIndex)
            restoreBytes(bundleFile, previousBundle)
            throw error
        }
    }

    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val temporary = File(directory, "${target.name}.tmp")
        temporary.writeBytes(bytes)
        if (!temporary.renameTo(target)) {
            target.writeBytes(bytes)
            temporary.delete()
        }
    }

    private fun restoreBytes(target: File, bytes: ByteArray?) {
        if (bytes == null) {
            if (target.isFile) target.delete()
        } else {
            writeBytesAtomically(target, bytes)
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun cleanId(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "-")
            .trim('-')
            .take(80)

    private fun readRevocations(): List<YingSkillRevocation> {
        if (!revocationFile.isFile) return emptyList()
        return runCatching {
            val array = JSONArray(revocationFile.readText())
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val digest = item.optString("digest").trim()
                    if (id.isBlank() || digest.isBlank()) continue
                    add(
                        YingSkillRevocation(
                            id = id,
                            digest = digest,
                            revokedAt = item.optString("revokedAt"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRevocations(items: List<YingSkillRevocation>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("digest", item.digest)
                    .put("revokedAt", item.revokedAt),
            )
        }
        val temporary = File(directory, "revoked.json.tmp")
        temporary.writeText(array.toString())
        if (!temporary.renameTo(revocationFile)) {
            revocationFile.writeText(array.toString())
            temporary.delete()
        }
    }
}
