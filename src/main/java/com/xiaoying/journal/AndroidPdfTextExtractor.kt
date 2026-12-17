package com.xiaoying.journal

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File

class AndroidPdfTextExtractor(context: Context) {
    private val extractor = PdfBoxTextExtractor()

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun extract(file: File): List<YingPdfPage> = extractor.extract(file)
}

class PdfBoxTextExtractor {
    fun extract(file: File): List<YingPdfPage> {
        PDDocument.load(file).use { document ->
            val pages = (0 until document.numberOfPages).associateWith {
                val page = document.getPage(it)
                val box = page.mediaBox
                YingPdfPage(
                    page = it + 1,
                    width = box.width.toInt().coerceAtLeast(1),
                    height = box.height.toInt().coerceAtLeast(1),
                )
            }.toMutableMap()
            val stripper = object : PDFTextStripper() {
                override fun startPage(page: PDPage) {
                    super.startPage(page)
                }

                override fun writeString(
                    text: String,
                    textPositions: MutableList<TextPosition>,
                ) {
                    val clean = text.replace('\u00a0', ' ').trim()
                    if (clean.isBlank()) return
                    val pageNumber = currentPageNo
                    val current = pages[pageNumber - 1]
                        ?: return
                    val box = if (textPositions.isEmpty()) {
                        null
                    } else {
                        intArrayOf(
                            textPositions.minOf { it.xDirAdj.toInt() },
                            textPositions.minOf { it.yDirAdj.toInt() },
                            textPositions.maxOf {
                                (it.xDirAdj + it.widthDirAdj).toInt()
                            },
                            textPositions.maxOf {
                                (it.yDirAdj + it.heightDir).toInt()
                            },
                        )
                    }
                    pages[pageNumber - 1] = current.copy(
                        text = (current.text + "\n" + clean).trim(),
                        blocks = current.blocks + YingDocumentBlock(
                            type = "text",
                            page = pageNumber,
                            text = clean,
                            left = box?.get(0),
                            top = box?.get(1),
                            right = box?.get(2),
                            bottom = box?.get(3),
                        ),
                    )
                }
            }
            stripper.sortByPosition = true
            stripper.startPage = 1
            stripper.endPage = document.numberOfPages
            stripper.getText(document)
            return pages.values.sortedBy { it.page }
        }
    }
}
