package app.endlesscanvas

import android.content.ContentValues
import android.content.Context
import android.graphics.*
import android.os.Environment
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.*

class InfiniteCanvasView(context: Context) : View(context) {
    enum class Tool { PEN, ERASER }
    private data class Stroke(
        val points: MutableList<PointF>,
        val color: Int,
        val width: Float,
        val tool: Tool
    )

    private val strokes = mutableListOf<Stroke>()
    private val redoStack = mutableListOf<Stroke>()
    private var activeStroke: Stroke? = null
    private var currentTool = Tool.PEN
    private var brushColor = Color.rgb(32, 34, 39)
    private var brushWidth = 4.2f

    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var previousMidX = 0f
    private var previousMidY = 0f
    private var previousSpan = 0f
    private var wasMultiTouch = false
    private var movedWithGesture = false

    private val storage = File(context.filesDir, "canvas-v1.json")
    private val io = Executors.newSingleThreadExecutor()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(232, 233, 237)
        strokeWidth = 0.8f
    }

    init {
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        isFocusable = true
        loadProject()
    }

    fun setColor(color: Int) { brushColor = color }
    fun setTool(tool: Tool) { currentTool = tool }
    fun adjustBrush(delta: Float) { brushWidth = (brushWidth + delta).coerceIn(0.8f, 42f) }
    fun setBrushWidth(value: Float) { brushWidth = value.coerceIn(0.8f, 42f) }
    fun undo() {
        if (strokes.isNotEmpty()) {
            redoStack.add(strokes.removeAt(strokes.lastIndex))
            persist()
            invalidate()
        }
    }
    fun redo() {
        if (redoStack.isNotEmpty()) {
            strokes.add(redoStack.removeAt(redoStack.lastIndex))
            persist()
            invalidate()
        }
    }
    fun clearCanvas() {
        strokes.clear()
        redoStack.clear()
        activeStroke = null
        persist()
        invalidate()
    }
    fun centerView() {
        zoom = 1f
        panX = width / 2f
        panY = height / 2f
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (oldw == 0 && oldh == 0 && panX == 0f && panY == 0f) {
            panX = w / 2f
            panY = h / 2f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(251, 251, 252))
        val checkpoint = canvas.save()
        canvas.translate(panX, panY)
        canvas.scale(zoom, zoom)
        drawGrid(canvas)
        strokes.forEach { drawStroke(canvas, it) }
        activeStroke?.let { drawStroke(canvas, it) }
        canvas.restoreToCount(checkpoint)
    }

    private fun drawGrid(canvas: Canvas) {
        val spacing = if (zoom < 0.35f) 144f else if (zoom < 0.8f) 72f else 36f
        val left = -panX / zoom
        val top = -panY / zoom
        val right = left + width / zoom
        val bottom = top + height / zoom
        var x = floor(left / spacing) * spacing
        while (x <= right) {
            canvas.drawLine(x, top, x, bottom, gridPaint)
            x += spacing
        }
        var y = floor(top / spacing) * spacing
        while (y <= bottom) {
            canvas.drawLine(left, y, right, y, gridPaint)
            y += spacing
        }
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        if (stroke.points.isEmpty()) return
        strokePaint.color = if (stroke.tool == Tool.ERASER) Color.rgb(251, 251, 252) else stroke.color
        strokePaint.strokeWidth = if (stroke.tool == Tool.ERASER) stroke.width * 3f else stroke.width
        if (stroke.points.size == 1) {
            dotPaint.color = strokePaint.color
            val p = stroke.points[0]
            canvas.drawCircle(p.x, p.y, strokePaint.strokeWidth / 2f, dotPaint)
            return
        }
        val path = Path()
        val first = stroke.points.first()
        path.moveTo(first.x, first.y)
        for (i in 1 until stroke.points.size) {
            val previous = stroke.points[i - 1]
            val point = stroke.points[i]
            val midX = (previous.x + point.x) / 2f
            val midY = (previous.y + point.y) / 2f
            path.quadTo(previous.x, previous.y, midX, midY)
        }
        val last = stroke.points.last()
        path.lineTo(last.x, last.y)
        canvas.drawPath(path, strokePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                wasMultiTouch = false
                movedWithGesture = false
                val point = toWorld(event.x, event.y)
                activeStroke = Stroke(mutableListOf(point), brushColor, brushWidth, currentTool)
                invalidate()
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                wasMultiTouch = true
                activeStroke = null
                if (event.pointerCount >= 2) {
                    previousMidX = (event.getX(0) + event.getX(1)) / 2f
                    previousMidY = (event.getY(0) + event.getY(1)) / 2f
                    previousSpan = span(event)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    wasMultiTouch = true
                    movedWithGesture = true
                    val midX = (event.getX(0) + event.getX(1)) / 2f
                    val midY = (event.getY(0) + event.getY(1)) / 2f
                    panX += midX - previousMidX
                    panY += midY - previousMidY
                    val newSpan = span(event)
                    if (previousSpan > 0f && newSpan > 0f) {
                        zoomAt((newSpan / previousSpan).coerceIn(0.7f, 1.4f), midX, midY)
                    }
                    previousMidX = midX
                    previousMidY = midY
                    previousSpan = newSpan
                } else if (!wasMultiTouch) {
                    val stroke = activeStroke ?: return true
                    for (i in 0 until event.historySize) {
                        appendPoint(stroke, toWorld(event.getHistoricalX(0, i), event.getHistoricalY(0, i)))
                    }
                    appendPoint(stroke, toWorld(event.x, event.y))
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                previousSpan = 0f
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activeStroke?.let {
                    if (it.points.isNotEmpty()) {
                        strokes.add(it)
                        redoStack.clear()
                        persist()
                    }
                }
                activeStroke = null
                wasMultiTouch = false
                invalidate()
                return true
            }
        }
        return true
    }

    private fun appendPoint(stroke: Stroke, point: PointF) {
        val last = stroke.points.lastOrNull() ?: return
        if (hypot(point.x - last.x, point.y - last.y) > 0.12f) stroke.points.add(point)
    }

    private fun span(event: MotionEvent): Float =
        hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1))

    private fun zoomAt(factor: Float, focusX: Float, focusY: Float) {
        val next = (zoom * factor).coerceIn(0.035f, 48f)
        val ratio = next / zoom
        panX = focusX - (focusX - panX) * ratio
        panY = focusY - (focusY - panY) * ratio
        zoom = next
    }

    private fun toWorld(x: Float, y: Float) = PointF((x - panX) / zoom, (y - panY) / zoom)

    private fun persist() {
        val snapshot = JSONArray()
        strokes.forEach { stroke ->
            val item = JSONObject()
            item.put("color", stroke.color)
            item.put("width", stroke.width.toDouble())
            item.put("tool", stroke.tool.name)
            val points = JSONArray()
            stroke.points.forEach { p ->
                points.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
            }
            item.put("points", points)
            snapshot.put(item)
        }
        val serialized = snapshot.toString()
        io.execute {
            runCatching {
                val temp = File(storage.parentFile, "canvas-v1.tmp")
                temp.writeText(serialized)
                if (!temp.renameTo(storage)) {
                    storage.writeText(serialized)
                    temp.delete()
                }
            }
        }
    }

    private fun loadProject() {
        if (!storage.exists()) return
        runCatching {
            val root = JSONArray(storage.readText())
            for (i in 0 until root.length()) {
                val item = root.getJSONObject(i)
                val pointsJson = item.getJSONArray("points")
                val points = mutableListOf<PointF>()
                for (j in 0 until pointsJson.length()) {
                    val pair = pointsJson.getJSONArray(j)
                    points.add(PointF(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
                strokes.add(
                    Stroke(
                        points,
                        item.getInt("color"),
                        item.getDouble("width").toFloat(),
                        Tool.valueOf(item.getString("tool"))
                    )
                )
            }
        }
    }

    fun exportPng() {
        if (strokes.isEmpty()) {
            Toast.makeText(context, "Nothing to export yet", Toast.LENGTH_SHORT).show()
            return
        }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        strokes.forEach { s ->
            val pad = if (s.tool == Tool.ERASER) s.width * 2f else s.width
            s.points.forEach { p ->
                minX = min(minX, p.x - pad)
                minY = min(minY, p.y - pad)
                maxX = max(maxX, p.x + pad)
                maxY = max(maxY, p.y + pad)
            }
        }
        val padding = 48f
        val outW = (maxX - minX + padding * 2).roundToInt().coerceIn(1, 8192)
        val outH = (maxY - minY + padding * 2).roundToInt().coerceIn(1, 8192)
        runCatching {
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val exportCanvas = Canvas(bitmap)
            exportCanvas.drawColor(Color.rgb(251, 251, 252))
            exportCanvas.translate(-minX + padding, -minY + padding)
            strokes.forEach { drawStroke(exportCanvas, it) }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "EndlessCanvas-${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EndlessCanvas")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            bitmap.recycle()
            Toast.makeText(context, if (uri != null) "Saved in Pictures/EndlessCanvas" else "Export failed", Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
