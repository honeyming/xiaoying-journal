package com.xiaoying.journal

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class JournalImageEditorActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var editorView: JournalImageEditorView
    private lateinit var normalTools: LinearLayout
    private lateinit var cropTools: LinearLayout
    private lateinit var status: TextView
    private val modeButtons = mutableMapOf<JournalImageEditorView.Mode, Button>()
    private var sourceFile: File = File("")
    private var sourceName = "image"
    private var selectedColor = Color.rgb(244, 167, 185)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sourceFile = File(intent.getStringExtra(EXTRA_PATH).orEmpty())
        sourceName = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank {
            sourceFile.name
        }
        if (!sourceFile.isFile) {
            Toast.makeText(this, "This image is unavailable.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        setContentView(buildLayout())
        loadImage()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        if (::editorView.isInitialized) editorView.destroy()
        super.onDestroy()
    }

    private fun buildLayout(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 14, 13))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val close = Button(this).apply {
            text = "Close"
            setOnClickListener { finish() }
        }.also { styleButton(it, accent = false) }
        val title = TextView(this).apply {
            text = "Edit image"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        val save = Button(this).apply {
            text = "Save copy"
            setOnClickListener { saveCopy() }
        }.also { styleButton(it, accent = true) }
        header.addView(close, LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(title, LinearLayout.LayoutParams(0, dp(48), 1.7f))
        header.addView(save, LinearLayout.LayoutParams(0, dp(48), 1.2f))
        root.addView(header)

        editorView = JournalImageEditorView(this).apply {
            setBackgroundColor(Color.BLACK)
            onChanged = { updateToolUi() }
        }
        root.addView(
            editorView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )

        val palette = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(5), dp(12), dp(3))
        }
        val colors = listOf(
            Color.rgb(244, 167, 185),
            Color.WHITE,
            Color.BLACK,
            Color.rgb(255, 214, 102),
            Color.rgb(103, 195, 255),
            Color.rgb(132, 220, 160),
        )
        colors.forEach { color ->
            val button = Button(this).apply {
                text = if (color == selectedColor) "●" else " "
                textSize = 18f
                setTextColor(if (color == Color.BLACK) Color.WHITE else color)
                backgroundTintList = ColorStateList.valueOf(color)
                setOnClickListener {
                    selectedColor = color
                    editorView.setBrush(color)
                    refreshPalette(palette, colors)
                }
            }
            palette.addView(
                button,
                LinearLayout.LayoutParams(dp(42), dp(36)).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                },
            )
        }
        root.addView(palette)

        val sizeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), dp(2))
        }
        sizeRow.addView(
            TextView(this).apply {
                text = "Brush"
                setTextColor(Color.rgb(184, 176, 170))
                textSize = 12f
            },
            LinearLayout.LayoutParams(dp(46), dp(32)),
        )
        sizeRow.addView(
            SeekBar(this).apply {
                max = 44
                progress = 6
                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            seekBar: SeekBar?,
                            progress: Int,
                            fromUser: Boolean,
                        ) {
                            editorView.setBrushWidth((progress + 4).toFloat())
                        }

                        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                    },
                )
            },
            LinearLayout.LayoutParams(0, dp(32), 1f),
        )
        root.addView(sizeRow)

        status = TextView(this).apply {
            text = "A new copy will be added to your draft."
            textSize = 12f
            setTextColor(Color.rgb(184, 176, 170))
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(2), dp(16), dp(2))
        }
        root.addView(status)

        normalTools = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(5), dp(8), 0)
        }
        val normalRowOne = toolRow()
        val normalRowTwo = toolRow()
        normalTools.addView(normalRowOne)
        normalTools.addView(normalRowTwo)
        addTool(normalRowOne, "Crop") {
            editorView.beginCrop()
            showCropTools()
        }
        addTool(normalRowOne, "Brush") {
            editorView.setMode(JournalImageEditorView.Mode.BRUSH)
        }
        addTool(normalRowOne, "Eraser") {
            editorView.setMode(JournalImageEditorView.Mode.ERASER)
        }
        addTool(normalRowTwo, "Mosaic") {
            editorView.setMode(JournalImageEditorView.Mode.MOSAIC)
        }
        addTool(normalRowTwo, "Remove") {
            editorView.setMode(JournalImageEditorView.Mode.HEAL)
            status.text = "Paint over a small object to soften it away."
        }
        addTool(normalRowTwo, "Undo") { editorView.undo() }
        root.addView(normalTools)

        val secondTools = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), dp(14))
        }
        val actionRowOne = toolRow()
        val actionRowTwo = toolRow()
        secondTools.addView(actionRowOne)
        secondTools.addView(actionRowTwo)
        addTool(actionRowOne, "Text") { showTextDialog() }
        addTool(actionRowOne, "Emoji") { showEmojiDialog() }
        addTool(actionRowOne, "Flip") { editorView.flipHorizontal() }
        addTool(actionRowTwo, "Rotate left") { editorView.rotate(false) }
        addTool(actionRowTwo, "Rotate right") { editorView.rotate(true) }
        root.addView(secondTools)

        cropTools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(dp(12), dp(5), dp(12), dp(14))
        }
        addTool(cropTools, "Cancel crop") {
            editorView.cancelCrop()
            showNormalTools()
        }
        addTool(cropTools, "Apply crop") {
            if (editorView.applyCrop()) {
                showNormalTools()
            }
        }
        root.addView(cropTools)
        return root
    }

    private fun addTool(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            textSize = 13f
            maxLines = 1
            minWidth = 0
            minHeight = 0
            setPadding(dp(3), 0, dp(3), 0)
            setOnClickListener { action() }
        }.also { styleButton(it, accent = false) }
        if (label in setOf("Crop", "Brush", "Eraser", "Mosaic", "Remove")) {
            val mode = when (label) {
                "Crop" -> JournalImageEditorView.Mode.CROP
                "Brush" -> JournalImageEditorView.Mode.BRUSH
                "Eraser" -> JournalImageEditorView.Mode.ERASER
                "Remove" -> JournalImageEditorView.Mode.HEAL
                else -> JournalImageEditorView.Mode.MOSAIC
            }
            modeButtons[mode] = button
        }
        parent.addView(
            button,
            LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            },
        )
    }

    private fun toolRow(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

    private fun showCropTools() {
        normalTools.visibility = View.GONE
        cropTools.visibility = View.VISIBLE
        status.text = "Drag crop edges or corners, then tap Apply crop."
        updateToolUi()
    }

    private fun showNormalTools() {
        cropTools.visibility = View.GONE
        normalTools.visibility = View.VISIBLE
        status.text = "A new copy will be added to your draft."
        updateToolUi()
    }

    private fun updateToolUi() {
        modeButtons.forEach { (mode, button) ->
            val active = editorView.mode == mode
            button.backgroundTintList = ColorStateList.valueOf(
                if (active) Color.rgb(244, 167, 185) else Color.rgb(45, 40, 38),
            )
            button.setTextColor(
                if (active) Color.rgb(40, 25, 31) else Color.WHITE,
            )
        }
    }

    private fun refreshPalette(parent: LinearLayout, colors: List<Int>) {
        for (index in 0 until parent.childCount) {
            val button = parent.getChildAt(index) as? Button ?: continue
            button.text = if (colors[index] == selectedColor) "●" else " "
        }
    }

    private fun showTextDialog() {
        val input = EditText(this).apply {
            hint = "Type text"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(150, 144, 140))
            setBackgroundColor(Color.rgb(35, 31, 29))
            minLines = 2
            maxLines = 5
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle("Add text")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                editorView.addText(input.text.toString(), selectedColor)
            }
            .show()
    }

    private fun showEmojiDialog() {
        val input = EditText(this).apply {
            setText("😊")
            setSelection(text.length)
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(35, 31, 29))
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), 0)
            addView(
                TextView(this@JournalImageEditorActivity).apply {
                    text = "Type or paste any emoji"
                    setTextColor(Color.rgb(184, 176, 170))
                    textSize = 13f
                },
            )
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle("Add emoji")
            .setView(wrapper)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                editorView.addText(input.text.toString())
            }
            .show()
    }

    private fun loadImage() {
        setBusy(true, "Loading image...")
        worker.execute {
            val loaded = runCatching {
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
                var sample = 1
                while (
                    bounds.outWidth / sample > MAX_EDGE ||
                    bounds.outHeight / sample > MAX_EDGE
                ) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    sourceFile.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                    },
                ) ?: error("Could not decode image")
            }.map(::applyExifOrientation)
            runOnUiThread {
                loaded.onSuccess {
                    editorView.setImage(it)
                    setBusy(false, "A new copy will be added to your draft.")
                    when (intent.getStringExtra(EXTRA_START_MODE)) {
                        "mosaic" -> editorView.setMode(
                            JournalImageEditorView.Mode.MOSAIC,
                        )
                        "heal" -> {
                            editorView.setMode(JournalImageEditorView.Mode.HEAL)
                            status.text = "Paint over a small object to soften it away."
                        }
                        "text" -> showTextDialog()
                    }
                }.onFailure {
                    Toast.makeText(
                        this,
                        "Could not open this image.",
                        Toast.LENGTH_SHORT,
                    ).show()
                    finish()
                }
            }
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(sourceFile.absolutePath).getAttributeInt(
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
        val oriented = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
        if (oriented !== bitmap) bitmap.recycle()
        return oriented
    }

    private fun saveCopy() {
        if (editorView.mode == JournalImageEditorView.Mode.CROP) {
            Toast.makeText(
                this,
                "Apply or cancel the crop before saving.",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val rendered = editorView.flatten() ?: return
        setBusy(true, "Saving edited copy...")
        worker.execute {
            val result = runCatching {
                val folder = File(cacheDir, "journal-drafts").apply { mkdirs() }
                val safeBase = sourceName
                    .substringBeforeLast('.', sourceName)
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .take(48)
                    .ifBlank { "image" }
                val target = File(
                    folder,
                    "edited-${System.currentTimeMillis()}-$safeBase.jpg",
                )
                var quality = 90
                while (true) {
                    FileOutputStream(target).use { output ->
                        check(
                            rendered.compress(
                                Bitmap.CompressFormat.JPEG,
                                quality,
                                output,
                            ),
                        )
                    }
                    if (target.length() <= SAVE_TARGET_BYTES || quality <= 65) {
                        break
                    }
                    quality -= 5
                }
                rendered.recycle()
                check(target.length() <= SAVE_TARGET_BYTES) {
                    "Edited image is still too large"
                }
                target
            }
            runOnUiThread {
                result.onSuccess { target ->
                    setResult(
                        RESULT_OK,
                        Intent()
                            .putExtra(EXTRA_RESULT_PATH, target.absolutePath)
                            .putExtra(EXTRA_RESULT_NAME, target.name)
                            .putExtra(EXTRA_RESULT_MIME, "image/jpeg"),
                    )
                    finish()
                }.onFailure {
                    setBusy(false, "Could not save the edited copy.")
                }
            }
        }
    }

    private fun setBusy(busy: Boolean, message: String) {
        status.text = message
        normalTools.isEnabled = !busy
        cropTools.isEnabled = !busy
    }

    private fun styleButton(button: Button, accent: Boolean) {
        button.isAllCaps = false
        button.setTextColor(
            if (accent) Color.rgb(40, 25, 31) else Color.WHITE,
        )
        button.backgroundTintList = ColorStateList.valueOf(
            if (accent) Color.rgb(244, 167, 185) else Color.rgb(45, 40, 38),
        )
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PATH = "image_path"
        const val EXTRA_NAME = "image_name"
        const val EXTRA_START_MODE = "editor_start_mode"
        const val EXTRA_RESULT_PATH = "edited_image_path"
        const val EXTRA_RESULT_NAME = "edited_image_name"
        const val EXTRA_RESULT_MIME = "edited_image_mime"
        private const val MAX_EDGE = 2560
        private const val SAVE_TARGET_BYTES = 8 * 1024 * 1024
    }
}
