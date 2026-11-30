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

    enum class Tool { PEN, ERASER, LASSO }
    enum class BrushPreset(val title: String, val symbol: String, val opacity: Int, val widthFactor: Float, val texture: Int) {
        STUDIO_PEN("Studio Pen", "✒", 100, 1.0f, 0),
        MONOLINE("Monoline", "│", 100, 0.9f, 0),
        TECHNICAL("Technical Pen", "⌁", 100, 0.58f, 0),
        BRUSH_PEN("Brush Pen", "〽", 100, 1.35f, 0),
        CALLIGRAPHY("Calligraphy", "斜", 95, 1.5f, 1),
        PENCIL("HB Pencil", "✎", 78, 0.82f, 2),
        SOFT_PENCIL("Soft Pencil", "﹏", 62, 1.0f, 2),
        GRAPHITE("Graphite", "▤", 88, 1.15f, 2),
        MARKER("Marker", "▰", 48, 2.8f, 0),
        HIGHLIGHTER("Highlighter", "▱", 32, 4.0f, 0),
        SOFT_BRUSH("Soft Airbrush", "◌", 30, 5.0f, 3),
        INK_WASH("Ink Wash", "◍", 42, 3.2f, 3),
        CHALK("Chalk", "⁙", 82, 1.5f, 2),
        CRAYON("Crayon", "▧", 88, 1.8f, 2),
        PIXEL("Pixel Brush", "▦", 100, 1.0f, 4),
        MECHANICAL_PENCIL("Mechanical Pencil", "✏", 92, 0.72f, 2),
        COLORED_PENCIL("Colored Pencil", "✎", 86, 1.05f, 2),
        CHARCOAL("Charcoal", "▨", 76, 1.65f, 6),
        SOFT_CHARCOAL("Soft Charcoal", "◍", 52, 2.2f, 3),
        PASTEL("Pastel", "▧", 88, 1.7f, 6),
        WATERCOLOR("Watercolor", "♧", 38, 3.4f, 3),
        GOUACHE("Gouache", "◉", 82, 2.6f, 5),
        OIL_PAINT("Oil Paint", "●", 94, 3.0f, 7),
        ROUND_BRUSH("Round Brush", "●", 100, 1.8f, 0),
        FLAT_BRUSH("Flat Brush", "▬", 94, 2.2f, 5),
        DRY_BRUSH("Dry Brush", "▤", 92, 1.9f, 6),
        SPLATTER("Splatter Brush", "⁙", 74, 2.0f, 4),
        FOUNTAIN_PEN("Fountain Pen", "✒", 100, 1.05f, 0),
        DIP_PEN("Dip Pen", "✍", 96, 1.3f, 1),
        FINE_LINER("Fine Liner", "│", 100, 0.48f, 0),
        FELT_TIP("Felt Tip", "▰", 88, 1.65f, 0),
        CHISEL_MARKER("Chisel Marker", "▱", 54, 3.1f, 5),
        SOFT_ERASER("Soft Eraser", "◩", 100, 3.8f, 3),
        HARD_ERASER("Hard Eraser", "▰", 100, 2.5f, 0),
        LARGE_ERASER("Large Eraser", "◧", 100, 7.0f, 0),
        ERASER("Precision Eraser", "◩", 100, 3.0f, 0)
    }

    private data class Stroke(
        val points: MutableList<PointF>,
        val color: Int,
        val width: Float,
        val tool: Tool,
        val layerId: String = "layer_base",
        val pressures: MutableList<Float> = mutableListOf(),
        val preset: BrushPreset = BrushPreset.STUDIO_PEN
    )

    private val strokes = mutableListOf<Stroke>()
    data class CanvasLayer(val id: String, var name: String, var visible: Boolean = true)
    private val layers = mutableListOf(CanvasLayer("layer_base", "Layer 1"))
    private var activeLayerId = "layer_base"
    private val lassoPoints = mutableListOf<PointF>()
    private val selected = linkedSetOf<Stroke>()
    private val redoStack = mutableListOf<Stroke>()
    private var activeStroke: Stroke? = null
    private var currentTool = Tool.PEN
    private var currentPreset = BrushPreset.STUDIO_PEN
    private var pressureEnabled = true
    private var brushSmoothing = true
    private var palmRejectionEnabled = true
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
    private var ignoreFingerUntilStylusUp = false
    private var hoverX = Float.NaN
    private var hoverY = Float.NaN

    private val io = Executors.newSingleThreadExecutor()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(70,120,230); style = Paint.Style.STROKE; strokeWidth = 1.5f; pathEffect = DashPathEffect(floatArrayOf(8f,6f),0f) }

    init {
        isFocusable = true
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        loadProject()
    }

    fun setColor(color: Int) { brushColor = color }
    fun setTool(tool: Tool) { currentTool = tool; if (tool == Tool.PEN && currentPreset.name.endsWith("ERASER")) currentPreset = BrushPreset.STUDIO_PEN; invalidate() }
    fun currentTool(): Tool = currentTool
    fun currentPreset(): BrushPreset = currentPreset
    fun brushPresets(): List<BrushPreset> = BrushPreset.values().toList()
    fun setBrushPreset(preset: BrushPreset) { currentPreset = preset; currentTool = if (preset.name.endsWith("ERASER")) Tool.ERASER else Tool.PEN; invalidate() }
    fun setPressureEnabled(enabled: Boolean) { pressureEnabled = enabled }
    fun setBrushSmoothing(enabled: Boolean) { brushSmoothing = enabled }
    fun setPalmRejectionEnabled(enabled: Boolean) { palmRejectionEnabled = enabled }
    fun layerNames(): List<String> = layers.map { (if (it.visible) "◉ " else "○ ") + it.name + if (it.id == activeLayerId) " ✓" else "" }
    fun addLayer() { val layer = CanvasLayer("layer_" + java.util.UUID.randomUUID().toString().take(8), "Layer " + (layers.size + 1)); layers.add(layer); activeLayerId = layer.id; persist(); invalidate() }
    fun selectLayer(index: Int) { if (index in layers.indices) { activeLayerId = layers[index].id; persist() } }
    fun toggleLayer(index: Int) { if (index in layers.indices) { layers[index].visible = !layers[index].visible; persist(); invalidate() } }
    fun renameLayer(index: Int, name: String) { if (index in layers.indices && name.isNotBlank()) { layers[index].name = name; persist() } }
    fun deleteLayer(index: Int) { if (layers.size > 1 && index in layers.indices) { val id = layers.removeAt(index).id; strokes.removeAll { it.layerId == id }; if (activeLayerId == id) activeLayerId = layers.last().id; selected.clear(); persist(); onStrokeCountChanged(strokes.size); invalidate() } }
    fun moveLayer(index: Int, delta: Int) { val target = index + delta; if (index in layers.indices && target in layers.indices) { val item = layers.removeAt(index); layers.add(target, item); persist(); invalidate() } }
    fun selectionCount(): Int = selected.size
    fun clearSelection() { selected.clear(); invalidate() }
    fun deleteSelection() { if (selected.isNotEmpty()) { strokes.removeAll(selected); selected.clear(); persist(); onStrokeCountChanged(strokes.size); invalidate() } }
    fun transformSelection(scale: Float, degrees: Float = 0f) {
        val pts = selected.flatMap { it.points }; if (pts.isEmpty()) return
        val cx = pts.map { it.x }.average().toFloat(); val cy = pts.map { it.y }.average().toFloat()
        val r = Math.toRadians(degrees.toDouble()); val c = kotlin.math.cos(r).toFloat(); val sn = kotlin.math.sin(r).toFloat()
        selected.forEach { stroke -> stroke.points.forEach { point -> val x=(point.x-cx)*scale; val y=(point.y-cy)*scale; point.x=cx+x*c-y*sn; point.y=cy+x*sn+y*c } }
        persist(); invalidate()
    }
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
        layers.filter { it.visible }.forEach { layer -> strokes.filter { it.layerId == layer.id }.forEach { drawStroke(canvas, it) } }
        activeStroke?.let { drawStroke(canvas, it) }
        if (lassoPoints.size > 1) { val path=Path(); path.moveTo(lassoPoints[0].x, lassoPoints[0].y); lassoPoints.drop(1).forEach { path.lineTo(it.x,it.y) }; canvas.drawPath(path, selectionPaint) }
        if (selected.isNotEmpty()) { val pts=selected.flatMap { it.points }; if (pts.isNotEmpty()) canvas.drawRect(pts.minOf { it.x },pts.minOf { it.y },pts.maxOf { it.x },pts.maxOf { it.y },selectionPaint) }
        canvas.restoreToCount(save)
        if (!hoverX.isNaN() && !hoverY.isNaN()) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(95, 105, 125); style = Paint.Style.STROKE; strokeWidth = 1.2f }
            canvas.drawCircle(hoverX, hoverY, 8f, p)
        }
    }

    private fun drawStroke(canvas: Canvas, stroke: Stroke) {
        if (stroke.points.isEmpty()) return
        val preset = stroke.preset
        strokePaint.color = if (stroke.tool == Tool.ERASER) Color.rgb(250, 250, 249) else stroke.color
        strokePaint.alpha = if (stroke.tool == Tool.ERASER) 255 else preset.opacity
        strokePaint.pathEffect = when (preset.texture) {
            2 -> DashPathEffect(floatArrayOf(1.2f, 1.0f), 0f)
            4 -> android.graphics.DiscretePathEffect(1f, 0f)
            5 -> DashPathEffect(floatArrayOf(5f, 1.4f), 0f)
            6 -> android.graphics.DiscretePathEffect(2.2f, 1.3f)
            7 -> CornerPathEffect(max(1f, stroke.width * 0.16f))
            else -> null
        }
        strokePaint.maskFilter = if (preset.texture == 3) BlurMaskFilter(stroke.width * 0.7f, BlurMaskFilter.Blur.NORMAL) else null
        if (stroke.points.size == 1) {
            dotPaint.color = strokePaint.color
            val point = stroke.points[0]
            val pressure = stroke.pressures.firstOrNull() ?: 1f
            dotPaint.alpha = strokePaint.alpha
            canvas.drawCircle(point.x, point.y, stroke.width * preset.widthFactor * pressure / 2f, dotPaint)
            dotPaint.alpha = 255
            strokePaint.alpha = 255
            strokePaint.pathEffect = null
            strokePaint.maskFilter = null
            return
        }
        for (i in 1 until stroke.points.size) {
            val a = stroke.points[i - 1]
            val b = stroke.points[i]
            val pa = stroke.pressures.getOrNull(i - 1) ?: 1f
            val pb = stroke.pressures.getOrNull(i) ?: pa
            strokePaint.strokeWidth = stroke.width * preset.widthFactor * ((pa + pb) / 2f)
            if (!brushSmoothing && preset.texture != 4) strokePaint.pathEffect = null
            canvas.drawLine(a.x, a.y, b.x, b.y, strokePaint)
        }
        strokePaint.alpha = 255
        strokePaint.pathEffect = null
        strokePaint.maskFilter = null
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER) {
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    hoverX = event.x
                    hoverY = event.y
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    hoverX = Float.NaN
                    hoverY = Float.NaN
                    invalidate()
                    return true
                }
            }
        }
        return super.onHoverEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val type = event.getToolType(0)
                val isStylus = type == MotionEvent.TOOL_TYPE_STYLUS || type == MotionEvent.TOOL_TYPE_ERASER
                if (isStylus && palmRejectionEnabled) ignoreFingerUntilStylusUp = true else if (!isStylus && palmRejectionEnabled && ignoreFingerUntilStylusUp) return true
                multiTouchGesture = false
                val point = toWorld(event.x, event.y)
                val eventTool = if (type == MotionEvent.TOOL_TYPE_ERASER) Tool.ERASER else currentTool
                if (eventTool == Tool.LASSO) { lassoPoints.clear(); lassoPoints.add(point); selected.clear(); invalidate(); return true }
                val widthWorld = (brushWidthScreen / zoom).coerceIn(0.000001f, 100000000f)
                val actualWidth = if (eventTool == Tool.ERASER) widthWorld * 3f else widthWorld
                val pressure = if (isStylus && pressureEnabled) normalizedPressure(event.pressure) else 1f
                val preset = if (eventTool == Tool.ERASER) BrushPreset.ERASER else currentPreset
                activeStroke = Stroke(mutableListOf(point), brushColor, actualWidth, eventTool, activeLayerId, mutableListOf(pressure), preset)
                invalidate()
                return true
            }

            MotionEvent.ACTION_BUTTON_PRESS -> {
                if (event.getToolType(event.actionIndex) == MotionEvent.TOOL_TYPE_STYLUS &&
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0) {
                    currentTool = if (currentTool == Tool.ERASER) Tool.PEN else Tool.ERASER
                    invalidate()
                    return true
                }
                return true
            }

            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                if (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER) {
                    hoverX = event.x
                    hoverY = event.y
                    invalidate()
                    return true
                }
            }

            MotionEvent.ACTION_HOVER_EXIT -> {
                hoverX = Float.NaN
                hoverY = Float.NaN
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
                    if (currentTool == Tool.LASSO) { lassoPoints.add(toWorld(event.x, event.y)); invalidate(); return true }
                    val stroke = activeStroke ?: return true
                    for (i in 0 until event.historySize) {
                        val pressure = if (pressureEnabled && (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER)) normalizedPressure(event.getHistoricalPressure(0, i)) else 1f
                        appendPoint(stroke, toWorld(event.getHistoricalX(0, i), event.getHistoricalY(0, i)), pressure)
                    }
                    val pressure = if (pressureEnabled && (event.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS || event.getToolType(0) == MotionEvent.TOOL_TYPE_ERASER)) normalizedPressure(event.pressure) else 1f
                    appendPoint(stroke, toWorld(event.x, event.y), pressure)
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                previousSpan = 0f
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (currentTool == Tool.LASSO && lassoPoints.size >= 3) {
                    strokes.filter { stroke -> layers.firstOrNull { it.id == stroke.layerId }?.visible != false }
                        .filter { stroke -> stroke.points.any { point -> pointInPolygon(point, lassoPoints) } }
                        .forEach { selected.add(it) }
                    lassoPoints.clear()
                }
                activeStroke?.let { stroke ->
                    if (stroke.points.isNotEmpty()) {
                        strokes.add(stroke)
                        redoStack.clear()
                        persist()
                        onStrokeCountChanged(strokes.size)
                    }
                }
                activeStroke = null
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) ignoreFingerUntilStylusUp = false
                multiTouchGesture = false
                previousSpan = 0f
                invalidate()
                return true
            }
        }
        return true
    }

    private fun pointInPolygon(p: PointF, poly: List<PointF>): Boolean {
        var inside = false; var j = poly.lastIndex
        for (i in poly.indices) { val a=poly[i]; val b=poly[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x-a.x)*(p.y-a.y)/((b.y-a.y).takeIf { kotlin.math.abs(it)>0.000001f } ?: 0.000001f)+a.x) inside=!inside
            j=i
        }
        return inside
    }

    private fun normalizedPressure(value: Float): Float =
        (0.25f + value.coerceIn(0f, 1f) * 1.10f).coerceIn(0.25f, 1.35f)

    private fun appendPoint(stroke: Stroke, point: PointF, pressure: Float = 1f) {
        val last = stroke.points.lastOrNull() ?: return
        if (hypot(point.x - last.x, point.y - last.y) > 0.00001f) {
            stroke.points.add(point)
            stroke.pressures.add(pressure)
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
            item.put("preset", stroke.preset.name)
            item.put("layerId", stroke.layerId)
            val pressureArray = JSONArray()
            stroke.points.indices.forEach { index -> pressureArray.put((stroke.pressures.getOrNull(index) ?: 1f).toDouble()) }
            item.put("pressures", pressureArray)
            val points = JSONArray()
            stroke.points.forEach { point ->
                points.put(JSONArray().put(point.x.toDouble()).put(point.y.toDouble()))
            }
            item.put("points", points)
            array.put(item)
        }
        return JSONObject().apply {
            val layerArray = JSONArray()
            layers.forEach { layer -> layerArray.put(JSONObject().put("id",layer.id).put("name",layer.name).put("visible",layer.visible)) }
            put("layers", layerArray)
            put("activeLayerId", activeLayerId)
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
            val layerArray = root.optJSONArray("layers")
            if (layerArray != null && layerArray.length() > 0) {
                layers.clear()
                for (i in 0 until layerArray.length()) { val l=layerArray.getJSONObject(i); layers.add(CanvasLayer(l.optString("id","layer_"+i),l.optString("name","Layer "+(i+1)),l.optBoolean("visible",true))) }
            }
            activeLayerId = root.optString("activeLayerId", layers.first().id)
            if (layers.none { it.id == activeLayerId }) activeLayerId = layers.first().id
            val array = root.optJSONArray("strokes") ?: JSONArray()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val pointsJson = item.optJSONArray("points") ?: JSONArray()
                val points = mutableListOf<PointF>()
                for (j in 0 until pointsJson.length()) {
                    val pair = pointsJson.getJSONArray(j)
                    points.add(PointF(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
                val pressureJson = item.optJSONArray("pressures")
                val pressures = MutableList(points.size) { index ->
                    (pressureJson?.optDouble(index, 1.0) ?: 1.0).toFloat().coerceIn(0.25f, 1.35f)
                }
                strokes.add(Stroke(
                    points,
                    item.optInt("color", brushColor),
                    item.optDouble("width", 4.2).toFloat(),
                    runCatching { Tool.valueOf(item.optString("tool", "PEN")) }.getOrDefault(Tool.PEN),
                    item.optString("layerId", layers.first().id),
                    pressures,
                    runCatching { BrushPreset.valueOf(item.optString("preset", "STUDIO_PEN")) }.getOrDefault(BrushPreset.STUDIO_PEN)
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
        val visibleLayerIds = layers.filter { it.visible }.map { it.id }.toSet()
        val exportStrokes = strokes.filter { it.layerId in visibleLayerIds }
        if (exportStrokes.isEmpty()) {
            Toast.makeText(context, "Nothing visible to export", Toast.LENGTH_SHORT).show()
            return
        }

        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        exportStrokes.forEach { stroke ->
            val pressureMax = (stroke.pressures.maxOrNull() ?: 1f).coerceAtLeast(1f)
            val radius = stroke.width * stroke.preset.widthFactor * pressureMax / 2f
            stroke.points.forEach { point ->
                minX = min(minX, point.x - radius)
                minY = min(minY, point.y - radius)
                maxX = max(maxX, point.x + radius)
                maxY = max(maxY, point.y + radius)
            }
        }

        val padding = 48f
        val contentW = max(1f, maxX - minX + padding * 2f)
        val contentH = max(1f, maxY - minY + padding * 2f)
        // Keep exports within practical phone memory limits while preserving the full drawing.
        val maxDimension = 4096f
        val maxPixels = 16_000_000f
        val scale = minOf(1f, maxDimension / max(contentW, contentH), sqrt(maxPixels / (contentW * contentH)))
        val outW = (contentW * scale).roundToInt().coerceAtLeast(1)
        val outH = (contentH * scale).roundToInt().coerceAtLeast(1)
        runCatching {
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val exportCanvas = Canvas(bitmap)
            exportCanvas.drawColor(Color.rgb(250, 250, 249))
            exportCanvas.scale(scale, scale)
            exportCanvas.translate(-minX + padding, -minY + padding)
            exportStrokes.forEach { drawStroke(exportCanvas, it) }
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
