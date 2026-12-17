package com.xiaoying.journal

import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

class YingWorkspaceStore(
    root: File,
    private val maxFileBytes: Long = 25L * 1024 * 1024,
    private val maxTotalBytes: Long = 250L * 1024 * 1024,
) {
    private val rootFile = root.canonicalFile
    private val rootPath = rootFile.toPath().toAbsolutePath().normalize()

    init {
        require(
            !rootPath.toString().isBlank(),
        ) { "Workspace root is required" }
        Files.createDirectories(rootPath)
        require(!Files.isSymbolicLink(rootPath)) {
            "Workspace root cannot be a symbolic link"
        }
    }

    fun list(relativePath: String = ""): JSONArray {
        val directory = resolve(relativePath, allowRoot = true)
        require(Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            "Workspace path is not a directory."
        }
        val items = Files.list(directory).use { stream ->
            stream
                .filter { !Files.isSymbolicLink(it) }
                .map(::describe)
                .sorted(compareBy { it.optString("name") })
                .toList()
        }
        return JSONArray().apply {
            items.forEach(::put)
        }
    }

    fun stat(relativePath: String): JSONObject =
        describe(resolve(relativePath))

    fun fileFor(relativePath: String): File =
        resolveExistingFile(relativePath).toFile()

    fun readText(
        relativePath: String,
        maxBytes: Long = 1_048_576,
    ): String {
        val file = resolveExistingFile(relativePath)
        val limit = maxBytes.coerceIn(1, maxFileBytes)
        require(Files.size(file) <= limit) {
            "Workspace text file is larger than the read limit."
        }
        return String(Files.readAllBytes(file), StandardCharsets.UTF_8)
    }

    fun writeText(
        relativePath: String,
        text: String,
        append: Boolean = false,
    ): JSONObject {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        return writeBytes(relativePath, bytes, append)
    }

    fun writeBytes(
        relativePath: String,
        bytes: ByteArray,
        append: Boolean = false,
    ): JSONObject {
        require(bytes.size.toLong() <= maxFileBytes) {
            "Workspace file exceeds the per-file limit."
        }
        val target = prepareTarget(relativePath)
        val previous = if (Files.isRegularFile(target)) {
            Files.size(target)
        } else {
            0L
        }
        enforceQuota(totalBytes() - previous + bytes.size)
        Files.createDirectories(target.parent)
        if (append) {
            Files.write(
                target,
                bytes,
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND,
            )
        } else {
            Files.write(target, bytes)
        }
        return describe(target)
    }

    fun writeStream(
        relativePath: String,
        input: InputStream,
        prefix: String,
    ): JSONObject {
        val target = prepareTarget(relativePath)
        Files.createDirectories(target.parent)
        val temporary = target.parent.resolve(
            ".${target.fileName}.$prefix-${UUID.randomUUID()}.tmp",
        )
        var written = 0L
        input.use {
            Files.newOutputStream(temporary).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    written += count
                    require(written <= maxFileBytes) {
                        "Workspace file exceeds the per-file limit."
                    }
                    output.write(buffer, 0, count)
                }
            }
        }
        val previous = if (Files.isRegularFile(target)) {
            Files.size(target)
        } else {
            0L
        }
        try {
            enforceQuota(totalBytes() - previous + written)
            Files.move(
                temporary,
                target,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            Files.deleteIfExists(temporary)
        }
        return describe(target)
    }

    fun createDirectory(relativePath: String): JSONObject {
        val target = prepareTarget(relativePath)
        Files.createDirectories(target)
        return describe(target)
    }

    fun copy(
        sourcePath: String,
        destinationPath: String,
        overwrite: Boolean = false,
    ): JSONObject {
        val source = resolveExistingFile(sourcePath)
        val destination = prepareTarget(destinationPath)
        require(overwrite || !Files.exists(destination)) {
            "Workspace destination already exists."
        }
        val previous = if (Files.isRegularFile(destination)) {
            Files.size(destination)
        } else {
            0L
        }
        enforceQuota(totalBytes() - previous + Files.size(source))
        Files.createDirectories(destination.parent)
        val options = if (overwrite) {
            arrayOf(
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.COPY_ATTRIBUTES,
            )
        } else {
            arrayOf(StandardCopyOption.COPY_ATTRIBUTES)
        }
        Files.copy(source, destination, *options)
        return describe(destination)
    }

    fun move(
        sourcePath: String,
        destinationPath: String,
        overwrite: Boolean = false,
    ): JSONObject {
        val source = resolveExistingFile(sourcePath)
        val destination = prepareTarget(destinationPath)
        require(overwrite || !Files.exists(destination)) {
            "Workspace destination already exists."
        }
        Files.createDirectories(destination.parent)
        val options = if (overwrite) {
            arrayOf(StandardCopyOption.REPLACE_EXISTING)
        } else {
            emptyArray()
        }
        Files.move(source, destination, *options)
        return describe(destination)
    }

    fun delete(relativePath: String, recursive: Boolean = false) {
        val target = resolve(relativePath)
        require(target != rootPath) { "Workspace root cannot be deleted." }
        if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
            val children = Files.list(target).use { it.findAny().isPresent }
            require(recursive || !children) {
                "Workspace directory is not empty."
            }
            if (recursive) {
                Files.walk(target).use { stream ->
                    stream.sorted(Comparator.reverseOrder()).forEach {
                        Files.deleteIfExists(it)
                    }
                }
            } else {
                Files.delete(target)
            }
            return
        }
        Files.deleteIfExists(target)
    }

    fun canonicalFile(relativePath: String): File =
        resolve(relativePath).toFile()

    fun walkFiles(relativePath: String = ""): List<JSONObject> {
        val root = resolve(relativePath, allowRoot = true)
        require(Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            "Workspace path is not a directory."
        }
        return Files.walk(root).use { stream ->
            stream
                .filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                .map(::describe)
                .toList()
        }
    }

    fun zip(
        sourcePaths: List<String>,
        destinationPath: String,
    ): JSONObject {
        require(sourcePaths.isNotEmpty()) { "ZIP source paths are required." }
        val destination = prepareTarget(destinationPath)
        require(!Files.exists(destination)) {
            "Workspace ZIP destination already exists."
        }
        val files = linkedMapOf<String, Path>()
        sourcePaths.forEach { sourcePath ->
            val source = resolve(sourcePath)
            if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
                walkFiles(sourcePath).forEach { item ->
                    val relative = item.getString("path")
                    files[relative] = resolve(relative)
                }
            } else {
                require(Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                    "ZIP source must be a file or directory."
                }
                files[sourcePath.replace('\\', '/')] = source
            }
        }
        Files.createDirectories(destination.parent)
        Files.newOutputStream(destination).use { output ->
            ZipOutputStream(output).use { zip ->
                files.forEach { (name, path) ->
                    zip.putNextEntry(ZipEntry(name))
                    Files.newInputStream(path).use { input ->
                        input.copyTo(zip)
                    }
                    zip.closeEntry()
                }
            }
        }
        enforceQuota(totalBytes())
        return describe(destination)
    }

    fun unzip(
        archivePath: String,
        destinationPath: String,
    ): JSONObject {
        val archive = resolveExistingFile(archivePath)
        val destination = resolve(destinationPath, allowRoot = true)
        Files.createDirectories(destination)
        var extractedBytes = 0L
        Files.newInputStream(archive).use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val relative = destinationPath
                        .trimEnd('/') +
                        "/" +
                        entry.name.replace('\\', '/')
                    val target = prepareTarget(relative)
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            extractedBytes += count
                            require(
                                extractedBytes <= maxTotalBytes,
                            ) { "Unzipped content exceeds the workspace quota." }
                            output.write(buffer, 0, count)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }
        enforceQuota(totalBytes())
        return JSONObject()
            .put("archive", archivePath)
            .put("destination", destinationPath)
            .put("bytes", extractedBytes)
    }

    fun totalBytes(): Long {
        if (!Files.exists(rootPath)) return 0L
        return Files.walk(rootPath).use { stream ->
            stream
                .filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }
                .mapToLong(Files::size)
                .sum()
        }
    }

    private fun resolveExistingFile(relativePath: String): Path {
        val path = resolve(relativePath)
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "Workspace path is not a regular file."
        }
        return path
    }

    private fun prepareTarget(relativePath: String): Path {
        val target = resolve(relativePath)
        var ancestor: Path? = target.parent
        while (ancestor != null && ancestor.startsWith(rootPath)) {
            if (Files.exists(ancestor, LinkOption.NOFOLLOW_LINKS)) {
                require(!Files.isSymbolicLink(ancestor)) {
                    "Workspace symbolic links are not allowed."
                }
            }
            if (ancestor == rootPath) break
            ancestor = ancestor.parent
        }
        return target
    }

    private fun resolve(
        relativePath: String,
        allowRoot: Boolean = false,
    ): Path {
        val raw = relativePath.trim().replace('\\', '/')
        require(raw.indexOf('\u0000') < 0) {
            "Workspace path contains an invalid character."
        }
        require(!raw.startsWith("/") && !Regex("^[A-Za-z]:").containsMatchIn(raw)) {
            "Workspace paths must be relative."
        }
        require(raw.length <= 240) { "Workspace path is too long." }
        val candidate = rootPath.resolve(raw).normalize()
        require(candidate.startsWith(rootPath)) {
            "Workspace path escapes the sandbox."
        }
        require(allowRoot || candidate != rootPath) {
            "A workspace file path is required."
        }
        var current = rootPath
        for (part in rootPath.relativize(candidate)) {
            current = current.resolve(part)
            if (Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
                require(!Files.isSymbolicLink(current)) {
                    "Workspace symbolic links are not allowed."
                }
            }
        }
        return candidate
    }

    private fun enforceQuota(total: Long) {
        require(total <= maxTotalBytes) {
            "Workspace storage limit would be exceeded."
        }
    }

    private fun describe(path: Path): JSONObject {
        val relative = rootPath.relativize(path).toString()
            .replace(File.separatorChar, '/')
        val isDirectory = Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
        return JSONObject()
            .put("name", path.fileName?.toString() ?: "")
            .put("path", relative)
            .put("type", if (isDirectory) "directory" else "file")
            .put(
                "size",
                if (isDirectory) 0L else {
                    runCatching { Files.size(path) }.getOrDefault(0L)
                },
            )
            .put("modified", Files.getLastModifiedTime(path).toMillis())
    }
}
