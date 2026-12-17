package com.xiaoying.journal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.File
import java.io.FileOutputStream

object JournalSubjectTools {
    fun changeBackground(
        source: File,
        cacheDir: File,
        backgroundColor: Int,
        onSuccess: (File) -> Unit,
        onFailure: (Throwable) -> Unit,
    ) {
        segment(
            source = source,
            onFailure = onFailure,
        ) { foreground ->
            val output = Bitmap.createBitmap(
                foreground.width,
                foreground.height,
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(output)
            canvas.drawColor(backgroundColor)
            canvas.drawBitmap(foreground, 0f, 0f, null)
            foreground.recycle()
            val folder = File(cacheDir, "journal-edits").apply { mkdirs() }
            val target = File(folder, "background-${System.currentTimeMillis()}.png")
            FileOutputStream(target).use {
                check(output.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            output.recycle()
            onSuccess(target)
        }
    }

    fun createSticker(
        source: File,
        cacheDir: File,
        onSuccess: (File) -> Unit,
        onFailure: (Throwable) -> Unit,
    ) {
        segment(
            source = source,
            onFailure = onFailure,
        ) { foreground ->
            val bounds = alphaBounds(foreground)
            val subject = Bitmap.createBitmap(
                foreground,
                bounds.left,
                bounds.top,
                bounds.width(),
                bounds.height(),
            )
            if (subject !== foreground) foreground.recycle()
            val edge = maxOf(subject.width, subject.height)
            val padding = maxOf(32, edge / 12)
            val output = Bitmap.createBitmap(
                subject.width + padding * 2,
                subject.height + padding * 2,
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(output)
            val card = RectF(
                padding * 0.15f,
                padding * 0.15f,
                output.width - padding * 0.15f,
                output.height - padding * 0.15f,
            )
            canvas.drawRoundRect(
                card,
                padding * 1.7f,
                padding * 1.7f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    setShadowLayer(16f, 0f, 4f, 0x66000000)
                },
            )
            val imageRect = RectF(
                padding.toFloat(),
                padding.toFloat(),
                (padding + subject.width).toFloat(),
                (padding + subject.height).toFloat(),
            )
            val clip = Path().apply {
                addRoundRect(
                    imageRect,
                    padding * 1.1f,
                    padding * 1.1f,
                    Path.Direction.CW,
                )
            }
            canvas.save()
            canvas.clipPath(clip)
            canvas.drawBitmap(subject, null, imageRect, null)
            canvas.restore()
            subject.recycle()
            val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
            val target = File(folder, "sticker-${System.currentTimeMillis()}.png")
            FileOutputStream(target).use {
                check(output.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            output.recycle()
            onSuccess(target)
        }
    }

    private fun segment(
        source: File,
        onFailure: (Throwable) -> Unit,
        onSuccess: (Bitmap) -> Unit,
    ) {
        val bitmap = runCatching {
            JournalImageTools.decodeUpright(source, 1800)
        }.getOrElse {
            onFailure(it)
            return
        }
        val segmenter = SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build(),
        )
        segmenter.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val foreground = result.foregroundBitmap
                if (foreground == null) {
                    onFailure(IllegalStateException("No foreground subject"))
                } else {
                    onSuccess(foreground)
                }
            }
            .addOnFailureListener(onFailure)
            .addOnCompleteListener {
                segmenter.close()
                bitmap.recycle()
            }
    }

    private fun alphaBounds(bitmap: Bitmap): android.graphics.Rect {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(
            pixels,
            0,
            bitmap.width,
            0,
            0,
            bitmap.width,
            bitmap.height,
        )
        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (Color.alpha(pixels[y * bitmap.width + x]) > 16) {
                    left = minOf(left, x)
                    top = minOf(top, y)
                    right = maxOf(right, x)
                    bottom = maxOf(bottom, y)
                }
            }
        }
        if (right < left || bottom < top) {
            return android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
        }
        return android.graphics.Rect(left, top, right + 1, bottom + 1)
    }
}
