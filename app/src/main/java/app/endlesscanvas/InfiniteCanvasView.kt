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

class InfiniteCanvasView(
    context: Context,
    private val storage: File,
    private val onStrokeCountChanged: (Int) -> Unit = {}
) : View(context) {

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
    private var brushColor = Color.rgb(34, 36, 40)

    // Brush size is expressed in screen pixels. It is converted to world units
    // at stroke start, so the size control does not jump when the current zoom changes.
    private var brushWidthScreen = 4.2f

    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var hasViewport = false
    private var previousMidX = 0f
    private var previousMidY = 0f
    private var previousSpan = 0f
    private var multiTouchGesture = false

    private val io = Executors.newSingleThreadExecutor()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    init {
        isFocusable = true
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        loadProject()
    }

    fun setColor(color: Int) { brushColor = color }
    fun setTool(tool: Tool) { currentTool = tool; invalidate() }
    fun currentTool(): Tool = currentTool
    fun brushWidthOnScreen(): Float = brushWidthScreen

    fun setBrushWidth(value: Float) {
        brushWidthScreen = value.coerceIn(0.6f, 90f)
    }

    fun adjustBrush(delta: Float) {
        setBrushWidth(brushWidthScreen + delta)
    }

    fun undo() {
        if (strokes.isNotEmpty()) {
            redoStack.add(strokes.removeAt(strokes.lastIndex))
            persist()
            onStrokeCountChanged(strokes.size)
            invalidate()
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            strokes.add(redoStack.removeAt(redoStack.lastIndex))
            persist()
            onStrokeCountChanged(strokes.size)
            invalidate()
        }
    }

    fun clearCanvas() {
        strokes.clear()
        redoStack.clear()
        activeStroke = null
        persist()
        onStrokeCountChanged(0)
        invalidate()
    }

    fun centerView() {
        zoom = 1f
        panX = width / 2f
        panY = height / 2f
        hasViewport = true
        persist()
        invalidate()
    }

    fun zoomBy(factor: Float) {
        if (width <= 0 || height <= 0) return
        zoomAt(factor, width / 2f, height / 2f)
        persist()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!hasViewport && w > 0 && h > 0) {
            panX = w / 2f
            panY = h / 2f
            hasViewport = true
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(250, 250, 249))
        val save = canvas.save()
        canvas.translate(panX, panY)
        canvas.scale(zoom, zoom)
        strokes.forEach { drawStroke(canvas, it) }
        activeStroke?.let { drawStroke(canvas, it) }
        canvas.restoreToCount(save)
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        if (stroke.points.isEmpty()) return
        strokePaint.color = if (stroke.tool == Tool.ERASER) Color.rgb(250, 250, 249) else stroke.color
        strokePaint.strokeWidth = stroke.width
        if (stroke.points.size == 1) {
            dotPaint.color = strokePaint.color
            val point = stroke.points[0]
            canvas.drawCircle(point.x, point.y, stroke.width / 2f, dotPaint)
            return
        }
        val path = Path()
        val first = stroke.points.first()
        path.moveTo(first.x, first.y)
        for (i in 1 until stroke.points.size) {
            val a = stroke.points[i - 1]
            val b = stroke.points[i]
            path.quadTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
        }
        val last = stroke.points.last()
        path.lineTo(last.x, last.y)
        canvas.drawPath(path, strokePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                multiTouchGesture = false
                val point = toWorld(event.x, event.y)
                val widthWorld = (brushWidthScreen / zoom).coerceIn(0.000001f, 100000000f)
                val actualWidth = if (currentTool == Tool.ERASER) widthWorld * 3f else widthWorld
                activeStroke = Stroke(mutableListOf(point), brushColor, actualWidth, currentTool)
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                multiTouchGesture = true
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
                    multiTouchGesture = true
                    val midX = (event.getX(0) + event.getX(1)) / 2f
                    val midY = (event.getY(0) + event.getY(1)) / 2f
                    panX += midX - previousMidX
                    panY += midY - previousMidY
                    val currentSpan = span(event)
                    if (previousSpan > 0f && currentSpan > 0f) {
                        zoomAt((currentSpan / previousSpan).coerceIn(0.5f, 2f), midX, midY)
                    }
                    previousMidX = midX
                    previousMidY = midY
                    previousSpan = currentSpan
                } else if (!multiTouchGesture) {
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
                activeStroke?.let { stroke ->
                    if (stroke.points.isNotEmpty()) {
                        strokes.add(stroke)
                        redoStack.clear()
                        persist()
                        onStrokeCountChanged(strokes.size)
                    }
                }
                activeStroke = null
                multiTouchGesture = false
                previousSpan = 0f
                invalidate()
                return true
            }
        }
        return true
    }

    private fun appendPoint(stroke: Stroke, point: PointF) {
        val last = stroke.points.lastOrNull() ?: return
        if (hypot(point.x - last.x, point.y - last.y) > 0.00001f) {
            stroke.points.add(point)
        }
    }

    private fun span(event: MotionEvent): Float =
        hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1))

    private fun zoomAt(factor: Float, focusX: Float, focusY: Float) {
        // A very wide practical range; finite float precision is the only real limit.
        val nextZoom = (zoom * factor).coerceIn(0.000001f, 1000000f)
        val ratio = nextZoom / zoom
        panX = focusX - (focusX - panX) * ratio
        panY = focusY - (focusY - panY) * ratio
        zoom = nextZoom
    }

    private fun toWorld(x: Float, y: Float) = PointF((x - panX) / zoom, (y - panY) / zoom)

    private fun snapshot(): JSONObject {
        val array = JSONArray()
        strokes.forEach { stroke ->
            val item = JSONObject()
            item.put("color", stroke.color)
            item.put("width", stroke.width.toDouble())
            item.put("tool", stroke.tool.name)
            val points = JSONArray()
            stroke.points.forEach { point ->
                points.put(JSONArray().put(point.x.toDouble()).put(point.y.toDouble()))
            }
            item.put("points", points)
            array.put(item)
        }
        return JSONObject().apply {
            put("strokes", array)
            put("zoom", zoom.toDouble())
            put("panX", panX.toDouble())
            put("panY", panY.toDouble())
            put("brushWidthScreen", brushWidthScreen.toDouble())
        }
    }

    private fun persist() {
        val json = snapshot().toString()
        io.execute { writeAtomically(json) }
    }

    fun saveNow() {
        runCatching { storage.parentFile?.mkdirs(); storage.writeText(snapshot().toString()) }
    }

    private fun writeAtomically(value: String) {
        runCatching {
            storage.parentFile?.mkdirs()
            val temp = File(storage.parentFile, storage.name + ".tmp")
            temp.writeText(value)
            if (!temp.renameTo(storage)) {
                storage.writeText(value)
                temp.delete()
            }
        }
    }

    private fun loadProject() {
        if (!storage.exists()) return
        runCatching {
            val root = JSONObject(storage.readText())
            val array = root.optJSONArray("strokes") ?: JSONArray()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val pointsJson = item.optJSONArray("points") ?: JSONArray()
                val points = mutableListOf<PointF>()
                for (j in 0 until pointsJson.length()) {
                    val pair = pointsJson.getJSONArray(j)
                    points.add(PointF(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
                strokes.add(Stroke(
                    points,
                    item.optInt("color", brushColor),
                    item.optDouble("width", 4.2).toFloat(),
                    runCatching { Tool.valueOf(item.optString("tool", "PEN")) }.getOrDefault(Tool.PEN)
                ))
            }
            zoom = root.optDouble("zoom", 1.0).toFloat().coerceIn(0.000001f, 1000000f)
            panX = root.optDouble("panX", 0.0).toFloat()
            panY = root.optDouble("panY", 0.0).toFloat()
            brushWidthScreen = root.optDouble("brushWidthScreen", 4.2).toFloat().coerceIn(0.6f, 90f)
            hasViewport = root.has("panX") && root.has("panY") && !(panX == 0f && panY == 0f)
            onStrokeCountChanged(strokes.size)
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
        strokes.forEach { stroke ->
            val radius = stroke.width / 2f
            stroke.points.forEach { point ->
                minX = min(minX, point.x - radius)
                minY = min(minY, point.y - radius)
                maxX = max(maxX, point.x + radius)
                maxY = max(maxY, point.y + radius)
            }
        }
        val padding = 48f
        val outW = (maxX - minX + padding * 2).roundToInt().coerceIn(1, 8192)
        val outH = (maxY - minY + padding * 2).roundToInt().coerceIn(1, 8192)
        runCatching {
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val exportCanvas = Canvas(bitmap)
            exportCanvas.drawColor(Color.rgb(250, 250, 249))
            exportCanvas.translate(-minX + padding, -minY + padding)
            strokes.forEach { drawStroke(exportCanvas, it) }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "EndlessCanvas-" + System.currentTimeMillis() + ".png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/EndlessCanvas")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            bitmap.recycle()
            Toast.makeText(context, if (uri != null) "Saved in Pictures/EndlessCanvas" else "Export failed", Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(context, "Export failed: " + it.localizedMessage, Toast.LENGTH_LONG).show()
        }
    }
}
