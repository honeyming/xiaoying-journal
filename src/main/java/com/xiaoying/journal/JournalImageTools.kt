package com.xiaoying.journal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.json.JSONObject

object JournalImageTools {
    fun preview(
        source: File,
        cacheDir: File,
        maxEdge: Int,
    ): File {
        val folder = File(cacheDir, "journal-image-previews").apply { mkdirs() }
        val key = (
            source.absolutePath +
                ":" + source.length() +
                ":" + source.lastModified() +
                ":" + maxEdge
            ).hashCode().toUInt().toString(16)
        val target = File(folder, "$key.jpg")
        if (
            target.isFile &&
            target.length() > 0L &&
            target.lastModified() >= source.lastModified()
        ) {
            return target
        }
        val bitmap = decodeUpright(source, maxEdge)
        try {
            writeJpeg(bitmap, target)
        } finally {
            bitmap.recycle()
        }
        return target
    }

    fun enhance(
        source: File,
        cacheDir: File,
        mode: String,
    ): File {
        val decoded = decodeUpright(source, 2200)
        val enhanced = when (mode) {
            "portrait" -> applyColorMatrix(
                decoded,
                ColorMatrix().apply {
                    setSaturation(1.05f)
                    postConcat(
                        ColorMatrix(
                            floatArrayOf(
                                1.04f, 0f, 0f, 0f, 7f,
                                0f, 1.04f, 0f, 0f, 7f,
                                0f, 0f, 1.04f, 0f, 7f,
                                0f, 0f, 0f, 1f, 0f,
                            ),
                        ),
                    )
                },
            )
            "brighten" -> applyColorMatrix(
                decoded,
                ColorMatrix().apply { setScale(1.12f, 1.12f, 1.12f, 1f) },
            )
            "contrast" -> applyColorMatrix(
                decoded,
                ColorMatrix(
                    floatArrayOf(
                        1.3f, 0f, 0f, 0f, -38f,
                        0f, 1.3f, 0f, 0f, -38f,
                        0f, 0f, 1.3f, 0f, -38f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            "mono" -> applyColorMatrix(
                decoded,
                ColorMatrix().apply { setSaturation(0f) },
            )
            "style_vivid" -> applyColorMatrix(
                decoded,
                ColorMatrix().apply {
                    setSaturation(1.32f)
                    postConcat(contrastMatrix(1.06f))
                },
            )
            "style_warm" -> applyColorMatrix(decoded, warmMatrix())
            "style_cool" -> applyColorMatrix(decoded, coolMatrix())
            "style_film" -> applyColorMatrix(decoded, filmMatrix())
            "filter_warm" -> applyColorMatrix(decoded, warmMatrix())
            "filter_cool" -> applyColorMatrix(decoded, coolMatrix())
            "filter_mono" -> applyColorMatrix(
                decoded,
                ColorMatrix().apply { setSaturation(0f) },
            )
            "filter_vintage" -> applyColorMatrix(decoded, filmMatrix())
            "retouch" -> soften(decoded)
            "sharpen" -> sharpen(decoded)
            else -> {
                val matrix = ColorMatrix().apply {
                    setSaturation(1.08f)
                    postConcat(
                        ColorMatrix(
                            floatArrayOf(
                                1.08f, 0f, 0f, 0f, 4f,
                                0f, 1.08f, 0f, 0f, 4f,
                                0f, 0f, 1.08f, 0f, 4f,
                                0f, 0f, 0f, 1f, 0f,
                            ),
                        ),
                    )
                }
                applyColorMatrix(decoded, matrix)
            }
        }
        if (enhanced !== decoded) decoded.recycle()
        val folder = File(cacheDir, "journal-edits").apply { mkdirs() }
        val target = File(folder, "enhanced-${UUID.randomUUID()}.jpg")
        writeJpeg(enhanced, target)
        enhanced.recycle()
        return target
    }

    fun createSticker(
        source: File,
        cacheDir: File,
    ): File {
        val decoded = decodeUpright(source, 1800)
        val edge = minOf(decoded.width, decoded.height)
        val left = (decoded.width - edge) / 2
        val top = (decoded.height - edge) / 2
        val crop = Bitmap.createBitmap(decoded, left, top, edge, edge)
        if (crop !== decoded) decoded.recycle()
        val padding = maxOf(48, edge / 14)
        val output = Bitmap.createBitmap(
            edge + padding * 2,
            edge + padding * 2,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val outer = RectF(
            padding * 0.2f,
            padding * 0.2f,
            output.width - padding * 0.2f,
            output.height - padding * 0.2f,
        )
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(18f, 0f, 5f, 0x66000000)
        }
        canvas.drawRoundRect(outer, padding * 1.8f, padding * 1.8f, borderPaint)
        val imageRect = RectF(
            padding.toFloat(),
            padding.toFloat(),
            (padding + edge).toFloat(),
            (padding + edge).toFloat(),
        )
        val clip = Path().apply {
            addRoundRect(imageRect, padding * 1.25f, padding * 1.25f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawBitmap(crop, null, imageRect, null)
        canvas.restore()
        crop.recycle()
        val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
        val target = File(folder, "sticker-${System.currentTimeMillis()}.png")
        FileOutputStream(target).use { outputStream ->
            check(output.compress(Bitmap.CompressFormat.PNG, 100, outputStream))
        }
        output.recycle()
        return target
    }

    fun expand(
        source: File,
        cacheDir: File,
    ): File {
        val decoded = decodeUpright(source, 2200)
        val paddingX = maxOf(64, decoded.width / 10)
        val paddingY = maxOf(64, decoded.height / 10)
        val output = Bitmap.createBitmap(
            decoded.width + paddingX * 2,
            decoded.height + paddingY * 2,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val fill = maxOf(
            output.width.toFloat() / decoded.width,
            output.height.toFloat() / decoded.height,
        )
        val fillWidth = decoded.width * fill
        val fillHeight = decoded.height * fill
        val background = Bitmap.createScaledBitmap(
            decoded,
            output.width / 6,
            output.height / 6,
            true,
        )
        val backgroundUp = Bitmap.createScaledBitmap(
            background,
            output.width,
            output.height,
            true,
        )
        canvas.drawBitmap(
            backgroundUp,
            null,
            RectF(
                (output.width - fillWidth) / 2f,
                (output.height - fillHeight) / 2f,
                (output.width + fillWidth) / 2f,
                (output.height + fillHeight) / 2f,
            ),
            Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 135 },
        )
        canvas.drawBitmap(
            decoded,
            paddingX.toFloat(),
            paddingY.toFloat(),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        background.recycle()
        backgroundUp.recycle()
        decoded.recycle()
        val folder = File(cacheDir, "journal-edits").apply { mkdirs() }
        val target = File(folder, "expanded-${System.currentTimeMillis()}.jpg")
        writeJpeg(output, target)
        output.recycle()
        return target
    }

    fun upscale(
        source: File,
        cacheDir: File,
    ): File {
        val decoded = decodeUpright(source, 3000)
        val scale = minOf(
            2f,
            4096f / maxOf(decoded.width, decoded.height),
        ).coerceAtLeast(1f)
        val width = maxOf(1, (decoded.width * scale).toInt())
        val height = maxOf(1, (decoded.height * scale).toInt())
        val output = Bitmap.createScaledBitmap(
            decoded,
            width,
            height,
            true,
        )
        decoded.recycle()
        val folder = File(cacheDir, "journal-edits").apply { mkdirs() }
        val target = File(folder, "upscaled-${System.currentTimeMillis()}.jpg")
        writeJpeg(output, target)
        output.recycle()
        return target
    }

    fun createInfoMarkdown(
        cacheDir: File,
        sourceName: String,
        labels: List<String>,
        text: String,
    ): File {
        val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
        val safeName = sourceName
            .substringBeforeLast('.', sourceName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(48)
            .ifBlank { "image" }
        val target = File(
            folder,
            "image-info-${System.currentTimeMillis()}-$safeName.md",
        )
        val labelText = labels.take(8).joinToString(", ")
            .ifBlank { "No confident scene labels" }
        val bodyText = text.trim().ifBlank { "No readable text detected" }
        target.writeText(
            buildString {
                appendLine("# Image information: $sourceName")
                appendLine()
                appendLine("- Source file: `$sourceName`")
                appendLine("- Scene labels: $labelText")
                appendLine()
                appendLine("## Visible text")
                appendLine()
                appendLine(bodyText)
            },
            Charsets.UTF_8,
        )
        return target
    }

    fun remember(
        context: Context,
        source: File,
        attachmentId: String,
        fileName: String,
        mimeType: String,
    ): File {
        val folder = File(context.filesDir, "journal-memories").apply { mkdirs() }
        val safeName = fileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
            .ifBlank { "image" }
        val target = File(folder, "${System.currentTimeMillis()}-$safeName")
        source.copyTo(target, overwrite = false)
        val index = File(folder, "index.jsonl")
        index.appendText(
            JSONObject()
                .put("saved_at", JournalProtocol.nowIso())
                .put("attachment_id", attachmentId)
                .put("file_name", fileName)
                .put("mime_type", mimeType)
                .put("path", target.absolutePath)
                .toString() + "\n",
            Charsets.UTF_8,
        )
        return target
    }

    internal fun decodeUpright(source: File, maxEdge: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        var sample = 1
        while (
            bounds.outWidth / sample > maxEdge ||
            bounds.outHeight / sample > maxEdge
        ) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            source.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: error("Could not decode image")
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
        if (matrix.isIdentity) return decoded
        val oriented = Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true,
        )
        if (oriented !== decoded) decoded.recycle()
        return oriented
    }

    private fun applyColorMatrix(bitmap: Bitmap, matrix: ColorMatrix): Bitmap {
        val output = Bitmap.createBitmap(
            bitmap.width,
            bitmap.height,
            Bitmap.Config.ARGB_8888,
        )
        Canvas(output).drawBitmap(
            bitmap,
            0f,
            0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(matrix)
            },
        )
        return output
    }

    private fun contrastMatrix(value: Float): ColorMatrix {
        val translate = 128f * (1f - value)
        return ColorMatrix(
            floatArrayOf(
                value, 0f, 0f, 0f, translate,
                0f, value, 0f, 0f, translate,
                0f, 0f, value, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    private fun warmMatrix(): ColorMatrix =
        ColorMatrix(
            floatArrayOf(
                1.08f, 0f, 0f, 0f, 10f,
                0f, 1.02f, 0f, 0f, 2f,
                0f, 0f, 0.94f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )

    private fun coolMatrix(): ColorMatrix =
        ColorMatrix(
            floatArrayOf(
                0.95f, 0f, 0f, 0f, -4f,
                0f, 1.01f, 0f, 0f, 1f,
                0f, 0f, 1.09f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )

    private fun filmMatrix(): ColorMatrix =
        ColorMatrix().apply {
            setSaturation(0.82f)
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.03f, 0f, 0f, 3f,
                        0.02f, 1.02f, 0f, 0f, 2f,
                        0f, 0.03f, 0.92f, 0f, -2f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }

    private fun soften(bitmap: Bitmap): Bitmap {
        val small = Bitmap.createScaledBitmap(
            bitmap,
            maxOf(1, bitmap.width / 3),
            maxOf(1, bitmap.height / 3),
            true,
        )
        val blurred = Bitmap.createScaledBitmap(
            small,
            bitmap.width,
            bitmap.height,
            true,
        )
        val output = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(output).drawBitmap(
            blurred,
            0f,
            0f,
            Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 44 },
        )
        small.recycle()
        blurred.recycle()
        return output
    }

    private fun sharpen(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val output = IntArray(pixels.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val center = pixels[y * width + x]
                if (x == 0 || y == 0 || x == width - 1 || y == height - 1) {
                    output[y * width + x] = center
                    continue
                }
                val left = pixels[y * width + x - 1]
                val right = pixels[y * width + x + 1]
                val top = pixels[(y - 1) * width + x]
                val bottom = pixels[(y + 1) * width + x]
                val r = (center shr 16 and 0xff) * 5 -
                    (left shr 16 and 0xff) -
                    (right shr 16 and 0xff) -
                    (top shr 16 and 0xff) -
                    (bottom shr 16 and 0xff)
                val g = (center shr 8 and 0xff) * 5 -
                    (left shr 8 and 0xff) -
                    (right shr 8 and 0xff) -
                    (top shr 8 and 0xff) -
                    (bottom shr 8 and 0xff)
                val b = (center and 0xff) * 5 -
                    (left and 0xff) -
                    (right and 0xff) -
                    (top and 0xff) -
                    (bottom and 0xff)
                output[y * width + x] =
                    (center and -0x1000000) or
                        (r.coerceIn(0, 255) shl 16) or
                        (g.coerceIn(0, 255) shl 8) or
                        b.coerceIn(0, 255)
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        return result
    }

    private fun writeJpeg(bitmap: Bitmap, target: File) {
        var quality = 90
        while (true) {
            FileOutputStream(target).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
            }
            if (target.length() <= 8L * 1024 * 1024 || quality <= 65) break
            quality -= 5
        }
        check(target.length() <= 8L * 1024 * 1024)
    }
}
