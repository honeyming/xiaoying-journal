package com.xiaoying.journal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class JournalImageEditorView(context: Context) : View(context) {
    enum class Mode {
        VIEW,
        CROP,
        BRUSH,
        ERASER,
        MOSAIC,
        HEAL,
    }

    var mode: Mode = Mode.VIEW
        private set
    var brushColor: Int = Color.rgb(244, 167, 185)
        private set
    var brushWidth: Float = 10f
        private set
    var onChanged: (() -> Unit)? = null

    private var base: Bitmap? = null
    private var overlay: Bitmap? = null
    private var mosaic: Bitmap? = null
    private var healBitmap: Bitmap? = null
    private val operations = mutableListOf<Operation>()
    private var activeStroke: MutableList<PointF>? = null
    private var cropRect: RectF? = null
    private var draggingCorner: CropCorner? = null
    private var movingCrop = false
    private var lastCropPoint = PointF()
    private val displayRect = RectF()

    fun setImage(bitmap: Bitmap) {
        base?.takeIf { it !== bitmap }?.recycle()
        base = bitmap
        overlay?.recycle()
        overlay = Bitmap.createBitmap(
            bitmap.width,
            bitmap.height,
            Bitmap.Config.ARGB_8888,
        )
        operations.clear()
        activeStroke = null
        cropRect = null
        rebuildMosaic()
        mode = Mode.VIEW
        invalidate()
        onChanged?.invoke()
    }

    fun setMode(value: Mode) {
        mode = value
        if (value != Mode.CROP) cropRect = null
        activeStroke = null
        invalidate()
        onChanged?.invoke()
    }

    fun setBrush(color: Int) {
        brushColor = color
        if (mode == Mode.ERASER) mode = Mode.BRUSH
        invalidate()
        onChanged?.invoke()
    }

    fun setBrushWidth(value: Float) {
        brushWidth = value.coerceIn(4f, 48f)
        onChanged?.invoke()
    }

    fun addText(text: String, color: Int = brushColor) {
        val bitmap = base ?: return
        val value = text.trim()
        if (value.isBlank()) return
        val offset = (operations.size % 4) * bitmap.width * 0.025f
        operations.add(
            TextOperation(
                point = PointF(
                    bitmap.width * 0.5f + offset,
                    bitmap.height * 0.5f + offset,
                ),
                text = value,
                color = color,
                textSize = max(32f, min(bitmap.width, bitmap.height) * 0.065f),
            ),
        )
        invalidate()
        onChanged?.invoke()
    }

    fun undo() {
        if (operations.isNotEmpty()) {
            operations.removeAt(operations.lastIndex)
            invalidate()
            onChanged?.invoke()
        }
    }

    fun rotate(clockwise: Boolean) {
        val current = flatten() ?: return
        val matrix = Matrix().apply {
            postRotate(if (clockwise) 90f else -90f)
        }
        val rotated = Bitmap.createBitmap(
            current,
            0,
            0,
            current.width,
            current.height,
            matrix,
            true,
        )
        current.recycle()
        setImage(rotated)
    }

    fun flipHorizontal() {
        val current = flatten() ?: return
        val matrix = Matrix().apply {
            postScale(-1f, 1f, current.width / 2f, current.height / 2f)
        }
        val flipped = Bitmap.createBitmap(
            current,
            0,
            0,
            current.width,
            current.height,
            matrix,
            true,
        )
        current.recycle()
        setImage(flipped)
    }

    fun beginCrop() {
        val bitmap = base ?: return
        if (mode == Mode.CROP) return
        cropRect = RectF(
            bitmap.width * 0.08f,
            bitmap.height * 0.08f,
            bitmap.width * 0.92f,
            bitmap.height * 0.92f,
        )
        mode = Mode.CROP
        invalidate()
        onChanged?.invoke()
    }

    fun applyCrop(): Boolean {
        val bitmap = flatten() ?: return false
        val crop = cropRect ?: run {
            bitmap.recycle()
            return false
        }
        val left = crop.left.roundToIntInclusive(0, bitmap.width - 1)
        val top = crop.top.roundToIntInclusive(0, bitmap.height - 1)
        val right = crop.right.roundToIntInclusive(left + 1, bitmap.width)
        val bottom = crop.bottom.roundToIntInclusive(top + 1, bitmap.height)
        val cropped = Bitmap.createBitmap(
            bitmap,
            left,
            top,
            right - left,
            bottom - top,
        )
        bitmap.recycle()
        setImage(cropped)
        return true
    }

    fun cancelCrop() {
        cropRect = null
        mode = Mode.VIEW
        invalidate()
        onChanged?.invoke()
    }

    fun flatten(): Bitmap? {
        val source = base ?: return null
        renderOverlay()
        val result = source.copy(Bitmap.Config.ARGB_8888, true) ?: return null
        val canvas = Canvas(result)
        overlay?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        return result
    }

    fun destroy() {
        base?.recycle()
        base = null
        overlay?.recycle()
        overlay = null
        mosaic?.recycle()
        mosaic = null
        healBitmap?.recycle()
        healBitmap = null
        operations.clear()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val source = base ?: return
        updateDisplayRect(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, displayRect, paint)
        renderOverlay()
        overlay?.let {
            canvas.drawBitmap(it, null, displayRect, paint)
        }
        if (mode == Mode.CROP) drawCropOverlay(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (mode == Mode.CROP) return handleCropTouch(event)
        if (mode !in listOf(Mode.BRUSH, Mode.ERASER, Mode.MOSAIC, Mode.HEAL)) {
            return false
        }
        val bitmap = base ?: return false
        val point = screenToImage(event.x, event.y, bitmap) ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                activeStroke = mutableListOf(point)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val points = activeStroke ?: mutableListOf<PointF>().also {
                    activeStroke = it
                }
                val previous = points.lastOrNull()
                if (
                    previous == null ||
                    abs(point.x - previous.x) + abs(point.y - previous.y) > 2.5f
                ) {
                    points.add(point)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                val points = activeStroke.orEmpty().toList()
                activeStroke = null
                if (points.isNotEmpty()) {
                    operations.add(
                        StrokeOperation(
                            points = points,
                            color = brushColor,
                            width = brushWidth * bitmap.width / 1000f,
                            kind = when (mode) {
                                Mode.ERASER -> StrokeKind.ERASER
                                Mode.MOSAIC -> StrokeKind.MOSAIC
                                Mode.HEAL -> StrokeKind.HEAL
                                else -> StrokeKind.BRUSH
                            },
                        ),
                    )
                    invalidate()
                    onChanged?.invoke()
                }
                parent.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return false
    }

    private fun handleCropTouch(event: MotionEvent): Boolean {
        val bitmap = base ?: return false
        updateDisplayRect(bitmap)
        val image = screenToImage(event.x, event.y, bitmap) ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val crop = cropRect ?: return false
                val hitRadius = 34f / currentScale(bitmap)
                draggingCorner = nearestCorner(crop, image, hitRadius)
                movingCrop = draggingCorner == null && crop.contains(image.x, image.y)
                lastCropPoint.set(image)
                return draggingCorner != null || movingCrop
            }
            MotionEvent.ACTION_MOVE -> {
                val crop = cropRect ?: return false
                if (draggingCorner != null) {
                    updateCropCorner(crop, image)
                } else if (movingCrop) {
                    val dx = image.x - lastCropPoint.x
                    val dy = image.y - lastCropPoint.y
                    if (
                        crop.left + dx >= 0f &&
                        crop.right + dx <= bitmap.width &&
                        crop.top + dy >= 0f &&
                        crop.bottom + dy <= bitmap.height
                    ) {
                        crop.offset(dx, dy)
                    }
                }
                lastCropPoint.set(image)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                draggingCorner = null
                movingCrop = false
                return true
            }
        }
        return false
    }

    private fun renderOverlay() {
        val canvasBitmap = overlay ?: return
        val canvas = Canvas(canvasBitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        operations.forEach {
            it.draw(canvas, canvasBitmap, mosaic, healBitmap)
        }
        activeStroke?.takeIf { it.isNotEmpty() }?.let { points ->
            StrokeOperation(
                points = points,
                color = brushColor,
                width = brushWidth * canvasBitmap.width / 1000f,
                kind = when (mode) {
                    Mode.ERASER -> StrokeKind.ERASER
                    Mode.MOSAIC -> StrokeKind.MOSAIC
                    Mode.HEAL -> StrokeKind.HEAL
                    else -> StrokeKind.BRUSH
                },
            ).draw(canvas, canvasBitmap, mosaic, healBitmap)
        }
    }

    private fun drawCropOverlay(canvas: Canvas) {
        val crop = cropRect ?: return
        val bitmap = base ?: return
        val left = displayRect.left + crop.left / bitmap.width * displayRect.width()
        val top = displayRect.top + crop.top / bitmap.height * displayRect.height()
        val right = displayRect.left + crop.right / bitmap.width * displayRect.width()
        val bottom = displayRect.top + crop.bottom / bitmap.height * displayRect.height()
        val scrim = Paint().apply { color = 0x99000000.toInt() }
        canvas.drawRect(displayRect.left, displayRect.top, displayRect.right, top, scrim)
        canvas.drawRect(displayRect.left, bottom, displayRect.right, displayRect.bottom, scrim)
        canvas.drawRect(displayRect.left, top, left, bottom, scrim)
        canvas.drawRect(right, top, displayRect.right, bottom, scrim)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
        }
        canvas.drawRect(left, top, right, bottom, border)
        val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(244, 167, 185)
        }
        listOf(
            PointF(left, top),
            PointF(right, top),
            PointF(right, bottom),
            PointF(left, bottom),
        ).forEach { canvas.drawCircle(it.x, it.y, dp(9f), handle) }
    }

    private fun updateDisplayRect(bitmap: Bitmap) {
        val scale = min(
            width.toFloat() / bitmap.width,
            height.toFloat() / bitmap.height,
        )
        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        displayRect.set(
            (width - drawWidth) / 2f,
            (height - drawHeight) / 2f,
            (width + drawWidth) / 2f,
            (height + drawHeight) / 2f,
        )
    }

    private fun screenToImage(
        x: Float,
        y: Float,
        bitmap: Bitmap,
    ): PointF? {
        if (!displayRect.contains(x, y)) return null
        return PointF(
            (x - displayRect.left) / displayRect.width() * bitmap.width,
            (y - displayRect.top) / displayRect.height() * bitmap.height,
        )
    }

    private fun currentScale(bitmap: Bitmap): Float =
        displayRect.width() / bitmap.width

    private fun nearestCorner(
        rect: RectF,
        point: PointF,
        radius: Float,
    ): CropCorner? {
        val corners = listOf(
            CropCorner.TOP_LEFT to PointF(rect.left, rect.top),
            CropCorner.TOP_RIGHT to PointF(rect.right, rect.top),
            CropCorner.BOTTOM_RIGHT to PointF(rect.right, rect.bottom),
            CropCorner.BOTTOM_LEFT to PointF(rect.left, rect.bottom),
        )
        return corners
            .map { it.first to distance(point, it.second) }
            .filter { it.second <= radius }
            .minByOrNull { it.second }
            ?.first
    }

    private fun updateCropCorner(rect: RectF, point: PointF) {
        val minSize = 48f
        when (draggingCorner) {
            CropCorner.TOP_LEFT -> {
                rect.left = point.x.coerceIn(0f, rect.right - minSize)
                rect.top = point.y.coerceIn(0f, rect.bottom - minSize)
            }
            CropCorner.TOP_RIGHT -> {
                rect.right = point.x.coerceIn(rect.left + minSize, base!!.width.toFloat())
                rect.top = point.y.coerceIn(0f, rect.bottom - minSize)
            }
            CropCorner.BOTTOM_RIGHT -> {
                rect.right = point.x.coerceIn(rect.left + minSize, base!!.width.toFloat())
                rect.bottom = point.y.coerceIn(rect.top + minSize, base!!.height.toFloat())
            }
            CropCorner.BOTTOM_LEFT -> {
                rect.left = point.x.coerceIn(0f, rect.right - minSize)
                rect.bottom = point.y.coerceIn(rect.top + minSize, base!!.height.toFloat())
            }
            null -> Unit
        }
    }

    private fun rebuildMosaic() {
        mosaic?.recycle()
        healBitmap?.recycle()
        val source = base ?: run {
            mosaic = null
            healBitmap = null
            return
        }
        val factor = max(8, min(source.width, source.height) / 80)
        val small = Bitmap.createScaledBitmap(
            source,
            max(1, source.width / factor),
            max(1, source.height / factor),
            false,
        )
        mosaic = Bitmap.createScaledBitmap(
            small,
            source.width,
            source.height,
            false,
        )
        val healSmall = Bitmap.createScaledBitmap(
            source,
            max(1, source.width / 4),
            max(1, source.height / 4),
            true,
        )
        healBitmap = Bitmap.createScaledBitmap(
            healSmall,
            source.width,
            source.height,
            true,
        )
        healSmall.recycle()
        if (small !== mosaic) small.recycle()
    }

    private fun distance(a: PointF, b: PointF): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun dp(value: Float): Float =
        value * resources.displayMetrics.density

    private fun Float.roundToIntInclusive(minValue: Int, maxValue: Int): Int =
        toInt().coerceIn(minValue, maxValue)

    private sealed interface Operation {
        fun draw(
            canvas: Canvas,
            canvasBitmap: Bitmap,
            mosaic: Bitmap?,
            healBitmap: Bitmap?,
        )
    }

    private enum class StrokeKind {
        BRUSH,
        ERASER,
        MOSAIC,
        HEAL,
    }

    private data class StrokeOperation(
        val points: List<PointF>,
        val color: Int,
        val width: Float,
        val kind: StrokeKind,
    ) : Operation {
        override fun draw(
            canvas: Canvas,
            canvasBitmap: Bitmap,
            mosaic: Bitmap?,
            healBitmap: Bitmap?,
        ) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = width
                color = this@StrokeOperation.color
            }
            when (kind) {
                StrokeKind.ERASER -> {
                    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                }
                StrokeKind.MOSAIC -> {
                    val source = mosaic ?: return
                    paint.shader = BitmapShader(
                        source,
                        Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP,
                    )
                }
                StrokeKind.HEAL -> {
                    val source = healBitmap ?: return
                    paint.shader = BitmapShader(
                        source,
                        Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP,
                    )
                }
                StrokeKind.BRUSH -> Unit
            }
            val path = Path()
            points.firstOrNull()?.let { path.moveTo(it.x, it.y) }
            points.drop(1).forEach { path.lineTo(it.x, it.y) }
            if (points.size == 1) {
                val point = points.first()
                paint.style = Paint.Style.FILL
                if (kind == StrokeKind.MOSAIC || kind == StrokeKind.HEAL) {
                    val source = if (kind == StrokeKind.MOSAIC) {
                        mosaic
                    } else {
                        healBitmap
                    } ?: return
                    paint.shader = BitmapShader(
                        source,
                        Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(point.x, point.y, width / 2f, paint)
            } else {
                canvas.drawPath(path, paint)
            }
        }
    }

    private data class TextOperation(
        val point: PointF,
        val text: String,
        val color: Int,
        val textSize: Float,
    ) : Operation {
        override fun draw(
            canvas: Canvas,
            canvasBitmap: Bitmap,
            mosaic: Bitmap?,
            healBitmap: Bitmap?,
        ) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.color = this@TextOperation.color
                textSize = this@TextOperation.textSize
                textAlign = Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setShadowLayer(5f, 0f, 2f, 0x99000000.toInt())
            }
            val lines = text.split('\n')
            val totalHeight = lines.size * textSize * 1.15f
            var y = point.y - totalHeight / 2f + textSize
            lines.forEach { line ->
                canvas.drawText(line, point.x, y, paint)
                y += textSize * 1.15f
            }
        }
    }

    private enum class CropCorner {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_RIGHT,
        BOTTOM_LEFT,
    }
}
