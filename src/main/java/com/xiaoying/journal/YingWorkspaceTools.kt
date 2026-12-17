package com.xiaoying.journal

import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

class YingWorkspaceTools(
    private val store: YingWorkspaceStore,
    private val terminal: YingWorkspaceTerminal = YingWorkspaceTerminal(store),
) {
    fun executeUndoable(validated: YingValidatedToolCall): JSONObject {
        return when (validated.call.tool) {
            "workspace_write_text" -> executeUndoableText(validated)
            "workspace_mkdir" -> executeUndoableMkdir(validated)
            "workspace_copy" -> executeUndoableCopy(validated)
            "workspace_move" -> executeUndoableMove(validated)
            "workspace_delete" -> executeUndoableDelete(validated)
            "workspace_terminal" -> executeUndoableTerminal(validated)
            else -> execute(validated)
        }
    }

    private fun executeUndoableTerminal(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val plan = terminal.plan(
            validated.call.arguments.optString("command"),
        )
        val args = plan.arguments
        return when (plan.name) {
            "mkdir" -> executeUndoableMkdir(
                rewrite(
                    validated,
                    "workspace_mkdir",
                    JSONObject().put("path", requireArg(args, 0, "path")),
                ),
            )
            "cp" -> executeUndoableCopy(
                rewrite(
                    validated,
                    "workspace_copy",
                    JSONObject()
                        .put(
                            "sourcePath",
                            requireArg(args, 0, "sourcePath"),
                        )
                        .put(
                            "destinationPath",
                            requireArg(args, 1, "destinationPath"),
                        ),
                ),
            )
            "mv" -> executeUndoableMove(
                rewrite(
                    validated,
                    "workspace_move",
                    JSONObject()
                        .put(
                            "sourcePath",
                            requireArg(args, 0, "sourcePath"),
                        )
                        .put(
                            "destinationPath",
                            requireArg(args, 1, "destinationPath"),
                        ),
                ),
            )
            "rm" -> {
                val path = args.firstOrNull { !it.startsWith("-") }
                    ?: throw IllegalArgumentException("path is required.")
                executeUndoableDelete(
                    rewrite(
                        validated,
                        "workspace_delete",
                        JSONObject()
                            .put("path", path)
                            .put(
                                "recursive",
                                args.contains("-r") || args.contains("-rf"),
                            ),
                    ),
                )
            }
            "zip" -> {
                val destination = requireArg(
                    args,
                    0,
                    "destinationPath",
                )
                executeFileMutation(listOf(destination)) {
                    execute(validated)
                }
            }
            "unzip" -> executeUndoableUnzip(validated, args)
            else -> execute(validated)
                .put(
                    "_mutationPreview",
                    "Read-only workspace command.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
    }

    private fun executeUndoableUnzip(
        validated: YingValidatedToolCall,
        args: List<String>,
    ): JSONObject {
        val destination = requireArg(args, 1, "destinationPath")
        val existed = runCatching { store.stat(destination) }.isSuccess
        val result = execute(validated)
        if (existed) {
            return result
                .put(
                    "_mutationPreview",
                    "Extract into existing directory $destination.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Create $destination from an archive.",
            undoKind = "workspace_created_path",
            undoData = JSONObject()
                .put("kind", "workspace_created_path")
                .put("path", destination)
                .put("type", "directory"),
            beforeDigest = YingMutationContract.digest(MISSING_FILE),
        )
    }

    private fun rewrite(
        validated: YingValidatedToolCall,
        tool: String,
        arguments: JSONObject,
    ): YingValidatedToolCall = YingValidatedToolCall(
        YingToolCall(
            validated.call.id,
            tool,
            arguments,
        ),
        validated.effect,
    )

    private fun requireArg(
        args: List<String>,
        index: Int,
        label: String,
    ): String = args.getOrNull(index)?.takeIf(String::isNotBlank)
        ?: throw IllegalArgumentException("$label is required.")

    private fun executeUndoableText(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val path = validated.call.arguments.optString("path")
        val beforeStat = runCatching { store.stat(path) }.getOrNull()
        val existed = beforeStat != null
        val beforeSize = beforeStat?.optLong("size", 0L) ?: 0L
        val before = if (
            existed &&
            beforeSize <= MAX_UNDO_TEXT_BYTES
        ) {
            store.readText(path, MAX_UNDO_TEXT_BYTES)
        } else {
            null
        }
        val result = execute(validated)
        if (
            beforeSize > MAX_UNDO_TEXT_BYTES ||
            result.optLong("size", 0L) > MAX_UNDO_TEXT_BYTES
        ) {
            return result
                .put(
                    "_mutationPreview",
                    "Updated $path; this file is too large for safe Undo.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        val after = store.readText(path, MAX_UNDO_TEXT_BYTES)
        return result
            .put(
                "_mutationPreview",
                if (existed) {
                    "Replace $path with the requested text."
                } else {
                    "Create $path with the requested text."
                },
            )
            .put(
                "_mutationBeforeDigest",
                YingMutationContract.digest(before ?: MISSING_FILE),
            )
            .put(
                "_mutationAfterDigest",
                YingMutationContract.digest(after),
            )
            .put("_mutationUndoKind", "workspace_text")
            .put("_mutationReversible", true)
            .put(
                "_mutationUndoData",
                JSONObject()
                    .put("kind", "workspace_text")
                    .put("path", path)
                    .put("existed", existed)
                    .put("before", before ?: JSONObject.NULL)
                    .put(
                        "afterDigest",
                        YingMutationContract.digest(after),
                    ),
            )
    }

    private fun executeUndoableMkdir(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val path = validated.call.arguments.optString("path")
        val existed = runCatching { store.stat(path) }.isSuccess
        val result = execute(validated)
        if (existed) {
            return result
                .put("_mutationPreview", "Keep existing directory $path.")
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Create directory $path.",
            undoKind = "workspace_created_path",
            undoData = JSONObject()
                .put("kind", "workspace_created_path")
                .put("path", path)
                .put("type", "directory"),
            beforeDigest = YingMutationContract.digest(MISSING_FILE),
        )
    }

    private fun executeUndoableCopy(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val args = validated.call.arguments
        val sourcePath = args.optString("sourcePath")
        val destinationPath = args.optString("destinationPath")
        val overwrite = args.optBoolean("overwrite", false)
        val destinationExisted =
            runCatching { store.stat(destinationPath) }.isSuccess
        val result = execute(validated)
        if (overwrite && destinationExisted) {
            return result
                .put(
                    "_mutationPreview",
                    "Overwrite $destinationPath from $sourcePath.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Copy $sourcePath to $destinationPath.",
            undoKind = "workspace_created_path",
            undoData = JSONObject()
                .put("kind", "workspace_created_path")
                .put("path", destinationPath)
                .put("type", "file"),
            beforeDigest = runCatching {
                store.stat(sourcePath)
                    .optString("path")
            }.getOrDefault(""),
        )
    }

    private fun executeUndoableMove(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val args = validated.call.arguments
        val sourcePath = args.optString("sourcePath")
        val destinationPath = args.optString("destinationPath")
        val overwrite = args.optBoolean("overwrite", false)
        val destinationExisted =
            runCatching { store.stat(destinationPath) }.isSuccess
        val result = execute(validated)
        if (overwrite || destinationExisted) {
            return result
                .put(
                    "_mutationPreview",
                    "Move $sourcePath to $destinationPath.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Move $sourcePath to $destinationPath.",
            undoKind = "workspace_move",
            undoData = JSONObject()
                .put("kind", "workspace_move")
                .put("sourcePath", sourcePath)
                .put("destinationPath", destinationPath),
            beforeDigest = runCatching {
                store.stat(sourcePath).optString("path")
            }.getOrDefault(""),
        )
    }

    private fun executeUndoableDelete(
        validated: YingValidatedToolCall,
    ): JSONObject {
        val path = validated.call.arguments.optString("path")
        val beforeStat = runCatching { store.stat(path) }.getOrNull()
        val canRestoreFile =
            beforeStat?.optString("type") == "file" &&
                beforeStat.optLong("size", 0L) <= MAX_UNDO_TEXT_BYTES
        val bytes = if (canRestoreFile) {
            store.canonicalFile(path).readBytes()
        } else {
            null
        }
        val result = execute(validated)
        if (bytes == null) {
            return result
                .put(
                    "_mutationPreview",
                    "Delete $path; this item is too large or is a directory.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Delete $path.",
            undoKind = "workspace_deleted_file",
            undoData = JSONObject()
                .put("kind", "workspace_deleted_file")
                .put("path", path)
                .put(
                    "bytes",
                    Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(bytes),
                ),
            beforeDigest = YingMutationContract.digest(
                Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(bytes),
            ),
        )
    }

    fun executeFileMutation(
        targetPaths: List<String>,
        action: () -> JSONObject,
    ): JSONObject {
        val targets = targetPaths
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        val before = targets.associateWith(::snapshotFile)
        val result = action()
        val files = JSONArray()
        var reversible = before.isNotEmpty()
        targets.forEach { path ->
            val beforeSnapshot = before.getValue(path)
            val afterSnapshot = snapshotFile(path)
            if (beforeSnapshot.contents == null && beforeSnapshot.exists) {
                reversible = false
            }
            if (
                beforeSnapshot.exists &&
                afterSnapshot.contents == null &&
                afterSnapshot.exists
            ) {
                reversible = false
            }
            files.put(
                JSONObject()
                    .put("path", path)
                    .put("existed", beforeSnapshot.exists)
                    .put(
                        "before",
                        beforeSnapshot.contents
                            ?.let(::encodeBytes)
                            ?: JSONObject.NULL,
                    )
                    .put("afterExists", afterSnapshot.exists)
                    .put(
                        "afterDigest",
                        afterSnapshot.digest,
                    ),
            )
        }
        if (!reversible) {
            return result
                .put(
                    "_mutationPreview",
                    "Generate ${targets.joinToString()}.",
                )
                .put("_mutationUndoKind", "none")
                .put("_mutationReversible", false)
        }
        return decorateMutation(
            result = result,
            preview = "Generate ${targets.joinToString()}.",
            undoKind = "workspace_files",
            undoData = JSONObject()
                .put("kind", "workspace_files")
                .put("files", files),
            beforeDigest = files.toString(),
        )
    }

    fun undoMutation(undoData: JSONObject): JSONObject {
        preflightUndo(undoData)
        return when (undoData.optString("kind")) {
            "workspace_text" -> {
                val path = undoData.optString("path")
                if (undoData.optBoolean("existed", false)) {
                    store.writeText(
                        path,
                        undoData.optString("before"),
                        append = false,
                    )
                } else {
                    store.delete(path)
                }
                JSONObject()
                    .put("ok", true)
                    .put("path", path)
                    .put(
                        "restored",
                        undoData.optBoolean("existed", false),
                    )
            }
            "workspace_created_path" -> {
                val path = undoData.optString("path")
                store.delete(
                    path,
                    recursive =
                        undoData.optString("type") == "directory",
                )
                JSONObject()
                    .put("ok", true)
                    .put("path", path)
                    .put("removed", true)
            }
            "workspace_move" -> {
                val source = undoData.optString("sourcePath")
                val destination = undoData.optString("destinationPath")
                store.move(destination, source)
                JSONObject()
                    .put("ok", true)
                    .put("path", source)
                    .put("from", destination)
            }
            "workspace_deleted_file" -> {
                val path = undoData.optString("path")
                val bytes = Base64.getUrlDecoder()
                    .decode(undoData.optString("bytes"))
                store.writeBytes(path, bytes)
                JSONObject()
                    .put("ok", true)
                    .put("path", path)
                    .put("restored", true)
            }
            "workspace_files" -> {
                val files = undoData.getJSONArray("files")
                for (index in files.length() - 1 downTo 0) {
                    val file = files.getJSONObject(index)
                    val path = file.getString("path")
                    if (file.optBoolean("existed")) {
                        store.writeBytes(
                            path,
                            decodeBytes(file.getString("before")),
                        )
                    } else if (
                        runCatching { store.stat(path) }.isSuccess
                    ) {
                        store.delete(path)
                    }
                }
                JSONObject()
                    .put("ok", true)
                    .put("restored", files.length())
            }
            else -> throw IllegalArgumentException(
                "This workspace mutation cannot be undone.",
            )
        }
    }

    fun preflightUndo(undoData: JSONObject) {
        when (undoData.optString("kind")) {
            "workspace_text" -> {
                val path = undoData.optString("path")
                val expectedDigest = undoData.optString("afterDigest")
                val current = if (runCatching { store.stat(path) }.isSuccess) {
                    store.readText(path, MAX_UNDO_TEXT_BYTES)
                } else {
                    null
                }
                check(
                    YingMutationContract.digest(current ?: MISSING_FILE) ==
                        expectedDigest,
                ) {
                    "Workspace file changed after Ying's edit; " +
                        "undo was not applied."
                }
            }
            "workspace_created_path" -> {
                val path = undoData.optString("path")
                check(runCatching { store.stat(path) }.isSuccess) {
                    "The created workspace path is already gone."
                }
                if (undoData.optString("type") == "directory") {
                    check(store.list(path).length() == 0) {
                        "The created directory now contains new content."
                    }
                }
            }
            "workspace_move" -> {
                val source = undoData.optString("sourcePath")
                val destination = undoData.optString("destinationPath")
                check(runCatching { store.stat(destination) }.isSuccess) {
                    "The moved workspace file is no longer at its new path."
                }
                check(runCatching { store.stat(source) }.isFailure) {
                    "The original workspace path is occupied by a newer file."
                }
            }
            "workspace_deleted_file" -> {
                val path = undoData.optString("path")
                check(runCatching { store.stat(path) }.isFailure) {
                    "The deleted path now contains newer content."
                }
            }
            "workspace_files" -> {
                val files = undoData.getJSONArray("files")
                for (index in 0 until files.length()) {
                    val file = files.getJSONObject(index)
                    val current = snapshotFile(file.getString("path"))
                    check(current.exists == file.optBoolean("afterExists")) {
                        "A generated workspace file changed before Undo."
                    }
                    check(current.digest == file.optString("afterDigest")) {
                        "A generated workspace file changed before Undo."
                    }
                }
            }
            else -> throw IllegalArgumentException(
                "This workspace mutation cannot be undone.",
            )
        }
    }

    private fun decorateMutation(
        result: JSONObject,
        preview: String,
        undoKind: String,
        undoData: JSONObject,
        beforeDigest: String,
    ): JSONObject = result
        .put("_mutationPreview", preview)
        .put(
            "_mutationBeforeDigest",
            YingMutationContract.digest(beforeDigest),
        )
        .put(
            "_mutationAfterDigest",
            YingMutationContract.digest(result.toString()),
        )
        .put("_mutationUndoKind", undoKind)
        .put("_mutationReversible", true)
        .put("_mutationUndoData", undoData)

    private fun snapshotFile(path: String): FileSnapshot {
        val stat = runCatching { store.stat(path) }.getOrNull()
            ?: return FileSnapshot(
                exists = false,
                contents = null,
                digest = YingMutationContract.digest(MISSING_FILE),
            )
        if (
            stat.optString("type") != "file" ||
            stat.optLong("size", 0L) > MAX_UNDO_TEXT_BYTES
        ) {
            return FileSnapshot(
                exists = true,
                contents = null,
                digest = YingMutationContract.digest(stat.toString()),
            )
        }
        val bytes = store.canonicalFile(path).readBytes()
        return FileSnapshot(
            exists = true,
            contents = bytes,
            digest = YingMutationContract.digest(encodeBytes(bytes)),
        )
    }

    private fun encodeBytes(bytes: ByteArray): String =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(bytes)

    private fun decodeBytes(value: String): ByteArray =
        Base64.getUrlDecoder().decode(value)

    private data class FileSnapshot(
        val exists: Boolean,
        val contents: ByteArray?,
        val digest: String,
    )

    fun execute(validated: YingValidatedToolCall): JSONObject {
        val args = validated.call.arguments
        return when (validated.call.tool) {
            "workspace_list" -> JSONObject()
                .put("path", args.optString("path"))
                .put("items", store.list(args.optString("path")))
            "workspace_stat" -> store.stat(args.optString("path"))
            "workspace_read_text" -> JSONObject()
                .put("path", args.optString("path"))
                .put(
                    "text",
                    store.readText(
                        args.optString("path"),
                        args.optLong("maxBytes", 1_048_576),
                    ),
                )
            "workspace_write_text" -> store.writeText(
                args.optString("path"),
                args.optString("text"),
                args.optBoolean("append", false),
            )
            "workspace_mkdir" -> store.createDirectory(args.optString("path"))
            "workspace_copy" -> store.copy(
                args.optString("sourcePath"),
                args.optString("destinationPath"),
                args.optBoolean("overwrite", false),
            )
            "workspace_move" -> store.move(
                args.optString("sourcePath"),
                args.optString("destinationPath"),
                args.optBoolean("overwrite", false),
            )
            "workspace_delete" -> {
                store.delete(
                    args.optString("path"),
                    args.optBoolean("recursive", false),
                )
                JSONObject()
                    .put("deleted", true)
                    .put("path", args.optString("path"))
            }
            "workspace_terminal" -> terminal.execute(
                args.optString("command"),
            )
            else -> JSONObject()
                .put("available", false)
                .put("tool", validated.call.tool)
        }
    }

    companion object {
        private const val MAX_UNDO_TEXT_BYTES = 1_048_576L
        private const val MISSING_FILE = "\u0000missing"
    }
}

class YingWorkspaceTerminal(
    private val store: YingWorkspaceStore,
) {
    fun plan(command: String): YingWorkspaceTerminalPlan {
        val source = command.trim()
        require(source.isNotEmpty()) { "Workspace command is required." }
        require(source.length <= 2_000) { "Workspace command is too long." }
        require('\n' !in source && '\r' !in source) {
            "Workspace command cannot contain newlines."
        }
        require(!Regex("""[|&;<>`$]""").containsMatchIn(source)) {
            "Workspace command contains unsupported shell syntax."
        }
        val parts = parseArguments(source)
        require(parts.isNotEmpty()) { "Workspace command is required." }
        return YingWorkspaceTerminalPlan(
            name = parts.first().lowercase(),
            arguments = parts.drop(1),
        )
    }

    fun execute(command: String): JSONObject {
        val plan = plan(command)
        val commandName = plan.name
        val args = plan.arguments
        val result = when (commandName) {
            "pwd" -> JSONObject().put("path", "/workspace")
            "ls" -> JSONObject()
                .put("path", args.firstOrNull().orEmpty())
                .put("items", store.list(args.firstOrNull().orEmpty()))
            "find" -> find(args)
            "grep" -> grep(args)
            "cat" -> store.readText(requireArg(args, 0, "path"))
            "head" -> headOrTail(args, fromEnd = false)
            "tail" -> headOrTail(args, fromEnd = true)
            "wc" -> wordCount(args)
            "stat" -> store.stat(requireArg(args, 0, "path"))
            "mkdir" -> store.createDirectory(requireArg(args, 0, "path"))
            "cp" -> copyOrMove(args, move = false)
            "mv" -> copyOrMove(args, move = true)
            "rm" -> remove(args)
            "zip" -> archive(args)
            "unzip" -> extractArchive(args)
            else -> throw IllegalArgumentException(
                "Unsupported workspace command: $commandName",
            )
        }
        return JSONObject()
            .put("command", command.trim())
            .put("commandName", commandName)
            .put("result", result)
    }

    private fun find(args: List<String>): JSONObject {
        val base = args.getOrNull(0)?.takeUnless { it.startsWith("-") }
            .orEmpty()
        val query = args.getOrNull(if (base.isBlank()) 0 else 1)
            .orEmpty()
            .lowercase()
        val items = JSONArray()
        store.walkFiles(base).forEach { item ->
            if (
                query.isBlank() ||
                item.optString("path").lowercase().contains(query)
            ) {
                items.put(item)
            }
        }
        return JSONObject().put("items", items)
    }

    private fun grep(args: List<String>): JSONObject {
        val pattern = requireArg(args, 0, "pattern")
        val base = args.getOrNull(1).orEmpty()
        val expression = runCatching { Regex(pattern) }.getOrNull()
        val matches = JSONArray()
        store.walkFiles(base).forEach { item ->
            if (item.optLong("size") > 1_048_576) return@forEach
            val path = item.optString("path")
            val text = runCatching { store.readText(path) }.getOrNull()
                ?: return@forEach
            text.lineSequence().forEachIndexed { index, line ->
                val found = expression?.containsMatchIn(line)
                    ?: line.contains(pattern, ignoreCase = true)
                if (found && matches.length() < 2_000) {
                    matches.put(
                        JSONObject()
                            .put("path", path)
                            .put("line", index + 1)
                            .put("text", line.take(500)),
                    )
                }
            }
        }
        return JSONObject()
            .put("pattern", pattern)
            .put("matches", matches)
    }

    private fun headOrTail(args: List<String>, fromEnd: Boolean): String {
        val count = args.firstOrNull { it.matches(Regex("-\\d+")) }
            ?.drop(1)
            ?.toIntOrNull()
            ?.coerceIn(1, 500)
            ?: 20
        val path = args.firstOrNull { !it.startsWith("-") }
            ?: throw IllegalArgumentException("path is required.")
        val lines = store.readText(path).lineSequence().toList()
        return (
            if (fromEnd) lines.takeLast(count) else lines.take(count)
        ).joinToString("\n")
    }

    private fun wordCount(args: List<String>): JSONObject {
        val path = requireArg(args, 0, "path")
        val text = store.readText(path)
        return JSONObject()
            .put("lines", text.lineSequence().count())
            .put("words", text.trim().split(Regex("\\s+")).count {
                it.isNotBlank()
            })
            .put("characters", text.length)
    }

    private fun copyOrMove(args: List<String>, move: Boolean): JSONObject {
        val source = requireArg(args, 0, "sourcePath")
        val destination = requireArg(args, 1, "destinationPath")
        return if (move) {
            store.move(source, destination)
        } else {
            store.copy(source, destination)
        }
    }

    private fun remove(args: List<String>): JSONObject {
        val recursive = args.contains("-r") || args.contains("-rf")
        val path = args.firstOrNull { !it.startsWith("-") }
            ?: throw IllegalArgumentException("path is required.")
        store.delete(path, recursive)
        return JSONObject().put("deleted", path)
    }

    private fun archive(args: List<String>): JSONObject {
        val destination = requireArg(args, 0, "destinationPath")
        val sources = args.drop(1).filter { !it.startsWith("-") }
        require(sources.isNotEmpty()) { "zip requires a source path." }
        return store.zip(sources, destination)
    }

    private fun extractArchive(args: List<String>): JSONObject {
        val archive = requireArg(args, 0, "archivePath")
        val destination = requireArg(args, 1, "destinationPath")
        return store.unzip(archive, destination)
    }

    private fun parseArguments(command: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quote = '\u0000'
        command.forEach { character ->
            when {
                quote != '\u0000' && character == quote -> quote = '\u0000'
                quote == '\u0000' && (character == '"' || character == '\'') ->
                    quote = character
                quote == '\u0000' && character.isWhitespace() -> {
                    if (current.isNotEmpty()) {
                        result += current.toString()
                        current.setLength(0)
                    }
                }
                else -> current.append(character)
            }
        }
        require(quote == '\u0000') { "Workspace command has an open quote." }
        if (current.isNotEmpty()) result += current.toString()
        return result
    }

    private fun requireArg(
        args: List<String>,
        index: Int,
        label: String,
    ): String = args.getOrNull(index)?.takeIf { it.isNotBlank() }
        ?: throw IllegalArgumentException("$label is required.")
}

data class YingWorkspaceTerminalPlan(
    val name: String,
    val arguments: List<String>,
)
