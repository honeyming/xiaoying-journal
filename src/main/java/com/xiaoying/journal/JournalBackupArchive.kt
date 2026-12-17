package com.xiaoying.journal

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

object JournalBackupArchive {
    private const val FORMAT = "xiaoying-journal-backup-v1"
    private const val PAYLOAD_VERSION = 2
    private const val INTEGRITY = "integrity.json"
    private const val PHONE_DATABASE = "database/journal-outbox.sqlite3"
    private const val WINDOWS_DATABASE = "索引/sync.sqlite3"

    data class ExtractedBackup(
        val root: File,
        val database: File,
        val kind: String,
    )

    fun write(
        output: File,
        entries: List<Pair<String, File>>,
        manifest: JSONObject,
    ) {
        output.parentFile?.mkdirs()
        val unique = linkedMapOf<String, File>()
        entries.forEach { (path, file) ->
            if (path.isNotBlank() && file.isFile) {
                unique.putIfAbsent(path, file)
            }
        }
        val records = JSONArray()
        var totalBytes = 0L
        unique.forEach { (path, file) ->
            val hashed = hashFile(file)
            totalBytes += hashed.size
            records.put(
                JSONObject()
                    .put("path", path)
                    .put("size", hashed.size)
                    .put("sha256", hashed.sha256),
            )
        }
        val manifestPayload = JSONObject(manifest.toString())
            .put("payload_version", PAYLOAD_VERSION)
            .put("commit", INTEGRITY)
            .put("entry_count", records.length())
            .put("total_bytes", totalBytes)
        val manifestBytes = manifestPayload.toString()
            .toByteArray(Charsets.UTF_8)
        val integrity = JSONObject()
            .put("format", FORMAT)
            .put("payload_version", PAYLOAD_VERSION)
            .put("entry_count", records.length())
            .put("total_bytes", totalBytes)
            .put("manifest_sha256", sha256(manifestBytes))
            .put("entries", records)
        ZipOutputStream(
            BufferedOutputStream(FileOutputStream(output)),
        ).use { archive ->
            archive.putNextEntry(ZipEntry("manifest.json"))
            archive.write(manifestBytes)
            archive.closeEntry()
            unique.forEach { (path, file) ->
                archive.putNextEntry(ZipEntry(path))
                file.inputStream().use { input -> input.copyTo(archive) }
                archive.closeEntry()
            }
            archive.putNextEntry(ZipEntry(INTEGRITY))
            archive.write(
                integrity.toString().toByteArray(Charsets.UTF_8),
            )
            archive.closeEntry()
        }
    }

    fun extract(source: File, destinationRoot: File): File {
        val backup = extractBackup(source, destinationRoot)
        if (backup.kind != "phone") {
            throw IOException("Phone backup database is missing")
        }
        return backup.database
    }

    fun verify(source: File): JSONObject {
        if (!source.isFile || source.length() <= 0L) {
            throw IOException("Backup file is unavailable")
        }
        if (JournalBackupCipher.isEncrypted(source)) {
            throw IOException("Encrypted backup must be verified after decryption")
        }
        ZipFile(source).use { archive ->
            val manifestEntry = archive.getEntry("manifest.json")
                ?: throw IOException("Backup manifest is missing")
            val manifestBytes = archive.getInputStream(manifestEntry)
                .use { it.readBytes() }
            val manifest = JSONObject(
                manifestBytes.toString(Charsets.UTF_8),
            )
            if (manifest.optString("format") != FORMAT) {
                throw IOException("Unsupported backup format")
            }
            val payloadVersion = manifest.optInt("payload_version", 1)
            val expected = if (payloadVersion >= 2) {
                integrityEntries(
                    archive = archive,
                    manifest = manifest,
                    manifestBytes = manifestBytes,
                )
            } else {
                emptyMap()
            }
            val seen = linkedSetOf<String>()
            archive.entries().asSequence().forEach { entry ->
                val name = entry.name
                if (entry.isDirectory || name == "manifest.json" || name == INTEGRITY) {
                    return@forEach
                }
                if (!isAllowedPath(name)) {
                    if (payloadVersion >= 2) {
                        throw IOException(
                            "Backup contains an unexpected entry: $name",
                        )
                    }
                    return@forEach
                }
                if (!seen.add(name)) {
                    throw IOException("Backup contains a duplicate entry")
                }
                val hashed = hashStream(archive.getInputStream(entry))
                if (payloadVersion >= 2) {
                    val expectedEntry = expected[name]
                        ?: throw IOException(
                            "Backup integrity has no entry for $name",
                        )
                    verifyEntry(name, expectedEntry, hashed)
                }
            }
            if (payloadVersion >= 2 && expected.keys != seen) {
                throw IOException(
                    "Backup integrity entry list is incomplete",
                )
            }
            return JSONObject()
                .put("ok", true)
                .put("entryCount", seen.size)
                .put("payloadVersion", payloadVersion)
        }
    }

    fun extractBackup(
        source: File,
        destinationRoot: File,
        password: String = "",
    ): ExtractedBackup {
        if (!source.isFile || source.length() <= 0L) {
            throw IOException("Backup file is unavailable")
        }
        if (JournalBackupCipher.isEncrypted(source)) {
            if (password.isBlank()) {
                throw IOException("Encrypted backup password is missing")
            }
            destinationRoot.deleteRecursively()
            destinationRoot.mkdirs()
            val decrypted = File(
                destinationRoot.parentFile,
                ".${destinationRoot.name}-decrypted.zip",
            )
            try {
                JournalBackupCipher.decrypt(
                    source,
                    decrypted,
                    password,
                )
                return extractBackup(decrypted, destinationRoot)
            } finally {
                decrypted.delete()
            }
        }
        destinationRoot.deleteRecursively()
        destinationRoot.mkdirs()
        val root = destinationRoot.canonicalFile
        ZipFile(source).use { archive ->
            val manifestEntry = archive.getEntry("manifest.json")
                ?: throw IOException("Backup manifest is missing")
            val manifestBytes = archive.getInputStream(manifestEntry)
                .use { it.readBytes() }
            val manifest = JSONObject(
                manifestBytes.toString(Charsets.UTF_8),
            )
            if (manifest.optString("format") != FORMAT) {
                throw IOException("Unsupported backup format")
            }
            val payloadVersion = manifest.optInt("payload_version", 1)
            val expected = if (payloadVersion >= 2) {
                integrityEntries(
                    archive = archive,
                    manifest = manifest,
                    manifestBytes = manifestBytes,
                )
            } else {
                null
            }
            val seen = linkedSetOf<String>()
            val entries = archive.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name
                if (
                    name.isBlank() ||
                    name.contains('\\') ||
                    name.startsWith("/") ||
                    Regex("^[A-Za-z]:").containsMatchIn(name) ||
                    name.split('/').any { it == ".." || it == "." }
                ) {
                    throw IOException("Backup contains an unsafe path")
                }
                if (
                    entry.isDirectory ||
                    name == "manifest.json" ||
                    name == INTEGRITY
                ) {
                    continue
                }
                if (!isAllowedPath(name)) {
                    if (payloadVersion >= 2) {
                        throw IOException(
                            "Backup contains an unexpected entry: $name",
                        )
                    }
                    continue
                }
                if (!seen.add(name)) {
                    throw IOException("Backup contains a duplicate entry")
                }
                val target = File(root, name).canonicalFile
                if (
                    target != root &&
                    !target.path.startsWith(root.path + File.separator)
                ) {
                    throw IOException("Backup contains an unsafe path")
                }
                target.parentFile?.mkdirs()
                val copied = copyAndHash(
                    archive.getInputStream(entry),
                    FileOutputStream(target),
                )
                val expectedEntry = expected?.get(name)
                if (payloadVersion >= 2) {
                    if (expectedEntry == null) {
                        throw IOException(
                            "Backup integrity has no entry for $name",
                        )
                    }
                    verifyEntry(name, expectedEntry, copied)
                }
            }
            if (payloadVersion >= 2) {
                val expectedPaths = expected?.keys.orEmpty()
                if (expectedPaths != seen) {
                    throw IOException(
                        "Backup integrity entry list is incomplete",
                    )
                }
            }
        }
        val phoneDatabase = File(root, PHONE_DATABASE)
        if (phoneDatabase.isFile && phoneDatabase.length() > 0L) {
            return ExtractedBackup(root, phoneDatabase, "phone")
        }
        val windowsDatabase = File(root, WINDOWS_DATABASE)
        if (windowsDatabase.isFile && windowsDatabase.length() > 0L) {
            return ExtractedBackup(root, windowsDatabase, "windows")
        }
        throw IOException("Backup database is missing")
    }

    private fun integrityEntries(
        archive: ZipFile,
        manifest: JSONObject,
        manifestBytes: ByteArray,
    ): Map<String, HashedFile> {
        val entry = archive.getEntry(INTEGRITY)
            ?: throw IOException("Backup integrity marker is missing")
        val integrity = JSONObject(
            archive.getInputStream(entry)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() },
        )
        if (
            integrity.optString("format") != FORMAT ||
            integrity.optInt("payload_version", 0) !=
            manifest.optInt("payload_version", 0)
        ) {
            throw IOException("Backup integrity metadata is invalid")
        }
        if (
            integrity.optString("manifest_sha256") !=
            sha256(manifestBytes)
        ) {
            throw IOException("Backup manifest integrity check failed")
        }
        val records = integrity.optJSONArray("entries")
            ?: throw IOException("Backup integrity entries are missing")
        if (integrity.optInt("entry_count", -1) != records.length()) {
            throw IOException("Backup integrity entry count is invalid")
        }
        val expected = linkedMapOf<String, HashedFile>()
        for (index in 0 until records.length()) {
            val record = records.optJSONObject(index)
                ?: throw IOException("Backup integrity entry is invalid")
            val path = record.optString("path")
            val size = record.optLong("size", -1L)
            val hash = record.optString("sha256")
            if (
                path.isBlank() ||
                size < 0L ||
                hash.length != 64 ||
                !expected.putIfAbsent(
                    path,
                    HashedFile(size, hash),
                ).let { it == null }
            ) {
                throw IOException("Backup integrity entry is invalid")
            }
        }
        return expected
    }

    private fun copyAndHash(
        source: java.io.InputStream,
        target: java.io.OutputStream,
    ): HashedFile {
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        val buffer = ByteArray(64 * 1024)
        source.use { input ->
            DigestInputStream(input, digest).use { hashed ->
                target.use { output ->
                    while (true) {
                        val count = hashed.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        size += count
                    }
                }
            }
        }
        return HashedFile(size, hex(digest.digest()))
    }

    private fun verifyEntry(
        path: String,
        expected: HashedFile,
        actual: HashedFile,
    ) {
        if (
            expected.size != actual.size ||
            expected.sha256 != actual.sha256
        ) {
            throw IOException("Backup integrity check failed for $path")
        }
    }

    private fun hashFile(file: File): HashedFile {
        return file.inputStream().use(::hashStream)
    }

    private fun hashStream(
        source: java.io.InputStream,
    ): HashedFile {
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        source.use { input ->
            DigestInputStream(input, digest).use { hashed ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = hashed.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    size += count
                }
            }
        }
        return HashedFile(size, hex(digest.digest()))
    }

    private fun isAllowedPath(name: String): Boolean =
        name.startsWith("database/") ||
            name.startsWith("files/") ||
            name.startsWith("索引/") ||
            name.startsWith("附件/") ||
            name.startsWith("缩略图/") ||
            name.startsWith("日记/") ||
            name.startsWith("品牌/") ||
            name == "心情词.md"

    private fun sha256(bytes: ByteArray): String =
        hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private data class HashedFile(
        val size: Long,
        val sha256: String,
    )
}
