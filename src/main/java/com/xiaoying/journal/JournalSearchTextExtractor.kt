package com.xiaoying.journal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.min

data class JournalExtractedAttachmentText(
    val text: String,
    val source: String,
    val blocks: List<JournalExtractedTextBlock> = emptyList(),
)

data class JournalExtractedTextBlock(
    val text: String,
    val page: Int = 1,
    val left: Int? = null,
    val top: Int? = null,
    val right: Int? = null,
    val bottom: Int? = null,
)

class JournalSearchTextExtractor {
    fun extract(
        file: File,
        mimeType: String,
    ): JournalExtractedAttachmentText {
        val recognizer = TextRecognition.getClient(
            ChineseTextRecognizerOptions.Builder().build(),
        )
        return try {
            when {
                mimeType.startsWith("image/") -> {
                    val bitmap = decodeBitmap(file)
                        ?: return JournalExtractedAttachmentText(
                            "",
                            "image-ocr",
                        )
                    try {
                        val recognized = recognize(bitmap, 1, recognizer)
                        JournalExtractedAttachmentText(
                            text = recognized.text,
                            source = "image-ocr",
                            blocks = recognized.blocks,
                        )
                    } finally {
                        bitmap.recycle()
                    }
                }
                mimeType == "application/pdf" -> {
                    val recognized = recognizePdf(file, recognizer)
                    JournalExtractedAttachmentText(
                        text = recognized.text,
                        source = "pdf-ocr",
                        blocks = recognized.blocks,
                    )
                }
                else -> JournalExtractedAttachmentText("", "")
            }
        } finally {
            recognizer.close()
        }
    }

    private fun decodeBitmap(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (
            bounds.outWidth / sample > MAX_IMAGE_EDGE ||
            bounds.outHeight / sample > MAX_IMAGE_EDGE
        ) {
            sample *= 2
        }
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
            },
        )
    }

    private fun recognizePdf(
        file: File,
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
    ): RecognizedText {
        val parts = mutableListOf<String>()
        val blocks = mutableListOf<JournalExtractedTextBlock>()
        ParcelFileDescriptor.open(
            file,
            ParcelFileDescriptor.MODE_READ_ONLY,
        ).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = min(renderer.pageCount, MAX_PDF_PAGES)
                for (index in 0 until count) {
                    renderer.openPage(index).use { page ->
                        if (page.width <= 0 || page.height <= 0) {
                            return@use
                        }
                        val scale = min(
                            MAX_PDF_EDGE.toFloat() / page.width,
                            MAX_PDF_EDGE.toFloat() / page.height,
                        ).coerceAtLeast(0.5f)
                        val width = (page.width * scale)
                            .toInt()
                            .coerceAtLeast(1)
                        val height = (page.height * scale)
                            .toInt()
                            .coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(
                            width,
                            height,
                            Bitmap.Config.ARGB_8888,
                        )
                        try {
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                Matrix().apply {
                                    setScale(
                                        width.toFloat() / page.width,
                                        height.toFloat() / page.height,
                                    )
                                },
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                            )
                            val recognized = recognize(
                                bitmap,
                                index + 1,
                                recognizer,
                            )
                            if (recognized.text.isNotBlank()) {
                                parts += recognized.text
                                blocks += recognized.blocks
                            }
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
        return RecognizedText(
            text = parts.joinToString("\n").take(MAX_TEXT_CHARS),
            blocks = blocks.take(MAX_BLOCKS),
        )
    }

    private fun recognize(
        bitmap: Bitmap,
        page: Int,
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
    ): RecognizedText {
        val result = Tasks.await(
            recognizer.process(InputImage.fromBitmap(bitmap, 0)),
            20,
            TimeUnit.SECONDS,
        )
        val blocks = result.textBlocks.mapNotNull { block ->
            val text = block.text.trim()
            if (text.isBlank()) return@mapNotNull null
            val box = block.boundingBox
            JournalExtractedTextBlock(
                text = text,
                page = page,
                left = box?.left,
                top = box?.top,
                right = box?.right,
                bottom = box?.bottom,
            )
        }
        return RecognizedText(
            text = result.text.trim(),
            blocks = blocks.take(MAX_BLOCKS),
        )
    }

    private data class RecognizedText(
        val text: String,
        val blocks: List<JournalExtractedTextBlock>,
    )

    companion object {
        private const val MAX_IMAGE_EDGE = 2400
        private const val MAX_PDF_EDGE = 1600
        private const val MAX_PDF_PAGES = 12
        private const val MAX_BLOCKS = 500
        private const val MAX_TEXT_CHARS = 30_000
    }
}
