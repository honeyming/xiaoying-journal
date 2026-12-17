package com.xiaoying.journal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

data class JournalStoredMedia(
    val hash: String,
    val byteSize: Long,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val durationMillis: Long,
    val original: File,
    val display: File,
    val thumbnail: File,
)

class JournalStorageManager(
    context: android.content.Context,
) {
    private val root = File(
        context.filesDir,
        "journal-media-objects",
    ).apply { mkdirs() }
    private val incoming = File(root, ".incoming").apply { mkdirs() }

    fun import(
        source: File,
        fileName: String,
        mimeType: String,
        createVariants: Boolean = true,
    ): JournalStoredMedia? {
        if (!source.isFile || source.length() <= 0L) return null
        val extension = extensionFor(fileName, mimeType)
        val temporary = File(
            incoming,
            UUID.randomUUID().toString() + ".part",
        )
        val digest = MessageDigest.getInstance("SHA-256")
        return runCatching {
            source.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val hash = digest.digest().joinToString("") {
                "%02x".format(it)
            }
            val directory = objectDirectory(hash).apply { mkdirs() }
            val original = File(directory, "original$extension")
            if (!original.isFile || original.length() == 0L) {
                source.inputStream().use { input ->
                    FileOutputStream(temporary).use { output ->
                        input.copyTo(output, 64 * 1024)
                        output.fd.sync()
                    }
                }
                moveAtomically(temporary, original)
            }
            val metadata = probe(original, mimeType)
            val variants = if (createVariants) {
                createDisplayVariants(
                    original,
                    directory,
                    mimeType,
                )
            } else {
                original to original
            }
            JournalStoredMedia(
                hash = hash,
                byteSize = original.length(),
                mimeType = mimeType.ifBlank {
                    extensionMimeType(extension)
                },
                width = metadata.width,
                height = metadata.height,
                orientation = metadata.orientation,
                durationMillis = metadata.durationMillis,
                original = original,
                display = variants.first,
                thumbnail = variants.second,
            )
        }.getOrElse {
            temporary.delete()
            null
        }
    }

    fun objectDirectory(hash: String): File {
        val normalized = hash.lowercase()
        require(normalized.matches(Regex("[0-9a-f]{64}"))) {
            "Invalid media content hash."
        }
        return File(File(root, normalized.take(2)), normalized)
    }

    fun storeThumbnail(hash: String, payload: ByteArray): File? {
        if (payload.isEmpty()) return null
        val directory = objectDirectory(hash).apply { mkdirs() }
        val target = File(directory, "thumbnail.jpg")
        return writeAtomically(target, payload)
    }

    fun ensureDisplayVariants(
        original: File,
        mimeType: String,
    ): Pair<File, File> {
        val directory = original.parentFile ?: return original to original
        return createDisplayVariants(original, directory, mimeType)
    }

    fun ensureOutboxDisplayVariant(
        original: File,
        mimeType: String,
    ): File? {
        if (
            !original.isFile ||
            original.length() <= 0L ||
            !mimeType.startsWith("image/") ||
            mimeType == "image/gif"
        ) {
            return null
        }
        val directory = original.parentFile ?: return null
        val target = File(
            directory,
            original.name.substringBeforeLast('.') + ".display.jpg",
        )
        if (!target.isFile || target.length() <= 0L) {
            writeScaledImage(original, target, MAX_DISPLAY_EDGE, 88)
        }
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    fun ensureOutboxTimelineVariant(
        original: File,
        mimeType: String,
    ): File? {
        if (
            !original.isFile || original.length() <= 0L ||
            !mimeType.startsWith("image/") ||
            mimeType == "image/gif"
        ) {
            return null
        }
        val directory = original.parentFile ?: return null
        val target = File(
            directory,
            original.name.substringBeforeLast('.') + ".timeline.jpg",
        )
        if (!target.isFile || target.length() <= 0L) {
            writeScaledImage(
                original,
                target,
                MAX_TIMELINE_EDGE,
                84,
            )
        }
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    fun timelineVariant(original: File): File? {
        val parent = original.parentFile ?: return null
        val target = File(parent, "timeline.jpg")
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    fun contains(file: File): Boolean =
        file.canonicalPath.startsWith(root.canonicalPath + File.separator)

    fun deleteObject(hash: String) {
        val directory = runCatching { objectDirectory(hash) }.getOrNull()
            ?: return
        directory.deleteRecursively()
        directory.parentFile
            ?.takeIf { it.listFiles().isNullOrEmpty() }
            ?.delete()
    }

    private fun probe(
        file: File,
        mimeType: String,
    ): MediaMetadata {
        if (mimeType.startsWith("image/")) {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val swapped = swapsDimensions(orientation)
            return MediaMetadata(
                width = if (swapped) bounds.outHeight else bounds.outWidth,
                height = if (swapped) bounds.outWidth else bounds.outHeight,
                orientation = orientation,
                durationMillis = 0L,
            )
        }
        if (!mimeType.startsWith("video/")) return MediaMetadata()
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?: 0
            val height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?: 0
            val duration = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 0L
            val swapped = rotation == 90 || rotation == 270
            MediaMetadata(
                width = if (swapped) height else width,
                height = if (swapped) width else height,
                orientation = rotation,
                durationMillis = duration,
            )
        } catch (_: Throwable) {
            MediaMetadata()
        } finally {
            retriever.release()
        }
    }

    private fun createDisplayVariants(
        original: File,
        directory: File,
        mimeType: String,
    ): Pair<File, File> {
        val display = File(directory, "display.jpg")
        val thumbnail = File(directory, "thumbnail.jpg")
        if (
            !mimeType.startsWith("image/") ||
            mimeType == "image/gif"
        ) {
            return original to original
        }
        runCatching {
            if (!display.isFile || display.length() == 0L) {
                writeScaledImage(original, display, MAX_DISPLAY_EDGE, 88)
            }
            val timeline = File(directory, "timeline.jpg")
            if (!timeline.isFile || timeline.length() == 0L) {
                writeScaledImage(
                    original,
                    timeline,
                    MAX_TIMELINE_EDGE,
                    84,
                )
            }
            if (!thumbnail.isFile || thumbnail.length() == 0L) {
                writeScaledImage(original, thumbnail, MAX_THUMBNAIL_EDGE, 84)
            }
        }
        val visible = display.takeIf {
            it.isFile && it.length() > 0L
        } ?: original
        val preview = thumbnail.takeIf {
            it.isFile && it.length() > 0L
        } ?: original
        return visible to preview
    }

    private fun writeScaledImage(
        source: File,
        target: File,
        maxEdge: Int,
        quality: Int,
    ) {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return
        var sample = 1
        while (
            bounds.outWidth / (sample * 2) >= maxEdge ||
            bounds.outHeight / (sample * 2) >= maxEdge
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            source.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return
        val oriented = applyOrientation(source, decoded)
        val scale = minOf(
            1f,
            maxEdge.toFloat() / maxOf(oriented.width, oriented.height),
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * scale).toInt().coerceAtLeast(1),
                (oriented.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            oriented
        }
        val flattened = scaled.config == Bitmap.Config.ARGB_8888 &&
            scaled.hasAlpha()
        val outputBitmap = if (flattened) {
            Bitmap.createBitmap(
                scaled.width,
                scaled.height,
                Bitmap.Config.ARGB_8888,
            ).also { canvasBitmap ->
                android.graphics.Canvas(canvasBitmap).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(scaled, 0f, 0f, null)
                }
            }
        } else {
            scaled
        }
        val temporary = File(
            target.parentFile,
            target.name + "." + UUID.randomUUID() + ".part",
        )
        runCatching {
            FileOutputStream(temporary).use { output ->
                check(
                    outputBitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        output,
                    ),
                )
                output.fd.sync()
            }
            moveAtomically(temporary, target)
        }.onFailure {
            temporary.delete()
        }
        if (outputBitmap !== scaled) outputBitmap.recycle()
        if (scaled !== oriented) scaled.recycle()
        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()
    }

    private fun applyOrientation(
        source: File,
        bitmap: Bitmap,
    ): Bitmap {
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.setScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
    }

    private fun writeAtomically(target: File, payload: ByteArray): File? {
        val temporary = File(
            target.parentFile,
            target.name + "." + UUID.randomUUID() + ".part",
        )
        return runCatching {
            FileOutputStream(temporary).use {
                it.write(payload)
                it.fd.sync()
            }
            moveAtomically(temporary, target)
            target
        }.getOrElse {
            temporary.delete()
            null
        }
    }

    private fun moveAtomically(source: File, target: File) {
        target.parentFile?.mkdirs()
        runCatching {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        }.getOrElse {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private fun swapsDimensions(orientation: Int): Boolean =
        orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE

    private fun extensionFor(fileName: String, mimeType: String): String {
        val canonical = when {
            mimeType == "image/jpeg" -> ".jpg"
            mimeType == "image/png" -> ".png"
            mimeType == "image/webp" -> ".webp"
            mimeType == "image/gif" -> ".gif"
            mimeType == "application/pdf" -> ".pdf"
            mimeType == "audio/mpeg" -> ".mp3"
            mimeType == "audio/wav" ||
                mimeType == "audio/x-wav" -> ".wav"
            mimeType == "audio/ogg" -> ".ogg"
            mimeType == "audio/flac" ||
                mimeType == "audio/x-flac" -> ".flac"
            mimeType.startsWith("audio/") -> ".m4a"
            mimeType == "video/webm" -> ".webm"
            mimeType.startsWith("video/") -> ".mp4"
            else -> null
        }
        if (canonical != null) return canonical
        val fromName = fileName.substringAfterLast('.', "")
            .lowercase()
            .takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
        return fromName?.let { ".$it" }.orEmpty()
    }

    private fun extensionMimeType(extension: String): String =
        when (extension) {
            ".jpg", ".jpeg" -> "image/jpeg"
            ".png" -> "image/png"
            ".webp" -> "image/webp"
            ".gif" -> "image/gif"
            ".pdf" -> "application/pdf"
            ".mp4", ".m4v" -> "video/mp4"
            ".m4a", ".aac" -> "audio/mp4"
            else -> "application/octet-stream"
        }

    private data class MediaMetadata(
        val width: Int = 0,
        val height: Int = 0,
        val orientation: Int = 0,
        val durationMillis: Long = 0L,
    )

    companion object {
        private const val MAX_DISPLAY_EDGE = 1600
        private const val MAX_TIMELINE_EDGE = 960
        private const val MAX_THUMBNAIL_EDGE = 360
    }
}
