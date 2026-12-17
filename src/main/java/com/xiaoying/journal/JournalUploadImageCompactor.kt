package com.xiaoying.journal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object JournalUploadImageCompactor {
    private const val MAX_UPLOAD_BYTES = 8L * 1024 * 1024
    private const val MAX_EDGE = 2200

    fun shouldCompact(file: File, mimeType: String): Boolean =
        mimeType.startsWith("image/") &&
            file.isFile &&
            file.length() > MAX_UPLOAD_BYTES

    fun compact(source: File, cacheDir: File): File {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        check(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (
            bounds.outWidth / sample > MAX_EDGE ||
            bounds.outHeight / sample > MAX_EDGE
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            source.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            },
        ) ?: error("Could not decode image")
        val oriented = applyExifOrientation(source, decoded)
        val folder = File(cacheDir, "journal-upload").apply { mkdirs() }
        val target = File(folder, "upload-${UUID.randomUUID()}.jpg")
        var quality = 88
        while (true) {
            FileOutputStream(target).use { output ->
                check(
                    oriented.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        output,
                    ),
                )
            }
            if (target.length() <= MAX_UPLOAD_BYTES || quality <= 62) {
                break
            }
            quality -= 5
        }
        if (oriented !== decoded) decoded.recycle()
        oriented.recycle()
        check(target.length() <= MAX_UPLOAD_BYTES) {
            "Could not reduce image below upload limit"
        }
        return target
    }

    private fun applyExifOrientation(source: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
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
}
