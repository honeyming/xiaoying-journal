package com.xiaoying.journal

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors

class JournalPdfPreviewActivity : Activity() {
    private val rendererExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val file = File(path)
        if (!file.isFile) {
            finish()
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 14, 13))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(12), dp(10))
        }
        val title = TextView(this).apply {
            text = file.name
            textSize = 17f
            setTextColor(Color.rgb(245, 243, 240))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f,
            )
        }
        val close = Button(this).apply {
            text = "Close"
            setOnClickListener { finish() }
        }
        header.addView(title)
        header.addView(close)

        val status = TextView(this).apply {
            text = "Opening PDF..."
            textSize = 14f
            setTextColor(Color.rgb(170, 165, 160))
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        val pages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(24))
        }
        root.addView(header)
        root.addView(status)
        root.addView(
            ScrollView(this).apply {
                addView(pages)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
        setContentView(root)

        rendererExecutor.execute {
            runCatching {
                descriptor = ParcelFileDescriptor.open(
                    file,
                    ParcelFileDescriptor.MODE_READ_ONLY,
                )
                renderer = PdfRenderer(descriptor!!)
                val count = renderer!!.pageCount
                mainHandler.post {
                    status.text = if (count > 0) "" else "This PDF has no previewable pages."
                }
                val targetWidth = (
                    resources.displayMetrics.widthPixels - dp(24)
                    ).coerceAtLeast(dp(320))
                for (index in 0 until minOf(count, MAX_PAGES)) {
                    val page = renderer!!.openPage(index)
                    val scale = targetWidth.toFloat() / page.width
                    val width = targetWidth
                    val height = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(
                        width,
                        height,
                        Bitmap.Config.ARGB_8888,
                    )
                    page.render(
                        bitmap,
                        null,
                        null,
                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                    )
                    page.close()
                    mainHandler.post {
                        pages.addView(
                            ImageView(this).apply {
                                setImageBitmap(bitmap)
                                adjustViewBounds = true
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                setBackgroundColor(Color.WHITE)
                                contentDescription = "PDF page ${index + 1}"
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                ).apply {
                                    bottomMargin = dp(12)
                                }
                            },
                        )
                    }
                }
                if (count > MAX_PAGES) {
                    mainHandler.post {
                        pages.addView(
                            TextView(this).apply {
                                text = "Showing the first $MAX_PAGES pages"
                                textSize = 13f
                                setTextColor(Color.rgb(170, 165, 160))
                                gravity = Gravity.CENTER
                                setPadding(0, dp(8), 0, dp(20))
                            },
                        )
                    }
                }
            }.onFailure {
                mainHandler.post {
                    status.text = "Could not open this PDF: ${it.message.orEmpty()}"
                }
            }
        }
    }

    override fun onDestroy() {
        rendererExecutor.shutdownNow()
        runCatching { renderer?.close() }
        renderer = null
        runCatching { descriptor?.close() }
        descriptor = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PATH = "pdf_path"
        private const val MAX_PAGES = 40
    }
}
