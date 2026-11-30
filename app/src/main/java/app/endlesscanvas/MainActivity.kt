package app.endlesscanvas

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var store: ProjectStore
    private var currentProject: CanvasProject? = null
    private var canvas: InfiniteCanvasView? = null
    private var activeColor = INK
    private var penButton: TextView? = null
    private var eraserButton: TextView? = null
    private var lassoButton: TextView? = null
    private var sizeValue: TextView? = null
    private val colors = listOf(INK, Color.rgb(227,78,84), Color.rgb(240,145,62), Color.rgb(229,190,67), Color.rgb(77,157,111), Color.rgb(69,133,207), Color.rgb(133,103,194), Color.rgb(218,111,158), Color.WHITE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProjectStore(this)
        applySystemBars()
        showHome()
    }

    private fun applySystemBars() {
        window.statusBarColor = PAPER
        window.navigationBarColor = PAPER
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    private fun showHome() {
        canvas = null
        currentProject = null
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(15, 17, 21)) }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(24), dp(22), dp(30)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("ENDLESS", 12f, Color.rgb(135, 222, 196), true))
        brand.addView(text("Canvas Studio", 25f, Color.WHITE, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(roundButton("⚙", "Settings") {
            AlertDialog.Builder(this).setTitle("Settings").setMessage("Your workspace and drawings are stored locally on this device.").setPositiveButton("OK", null).show()
        }.apply { background = rounded(Color.rgb(34, 37, 44), 15); setTextColor(Color.WHITE) })
        content.addView(header)
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(27, 31, 38), 22)
            setPadding(dp(19), dp(19), dp(19), dp(18))
        }
        intro.addView(text("A blank space.", 23f, Color.WHITE, true))
        intro.addView(text("Your ideas, without borders.", 13f, Color.rgb(165, 171, 181), false),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        val create = TextView(this).apply {
            text = "＋   Create new canvas"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(14, 24, 22)); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = rounded(Color.rgb(135, 222, 196), 14); setPadding(dp(18), 0, dp(18), 0)
            setOnClickListener { createProject() }
        }
        intro.addView(create, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(17) })
        content.addView(intro, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(25) })
        val projects = store.all()
        val section = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        section.addView(text("Your canvases", 19f, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(54), 1f))
        section.addView(text("${projects.size} projects", 11f, Color.rgb(145, 151, 161), false))
        content.addView(section, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(17) })
        if (projects.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(Color.rgb(27, 31, 38), 19); setPadding(dp(20), dp(27), dp(20), dp(27))
            }
            empty.addView(text("Nothing here yet", 16f, Color.WHITE, true))
            empty.addView(text("Create a canvas and start drawing.", 12f, Color.rgb(150, 157, 168), false),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(7) })
            content.addView(empty)
        } else {
            projects.forEachIndexed { index, project ->
                content.addView(projectCard(project), LinearLayout.LayoutParams(-1, -2).apply { topMargin = if (index == 0) 0 else dp(10) })
            }
        }
        content.addView(text("LOCAL LIBRARY  ·  YOUR WORK STAYS ON THIS DEVICE", 9f, Color.rgb(105, 112, 123), true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(10) })
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1, -1)); setContentView(root)
    }

    private fun projectCard(project: CanvasProject): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(27, 31, 38), 19)
            setPadding(dp(12), dp(12), dp(12), dp(12)); setOnClickListener { openProject(project) }
        }
        val preview = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(39, 48, 55), Color.rgb(28, 38, 43), Color.rgb(43, 48, 59))).apply { cornerRadius = dp(13).toFloat() }
        }
        preview.addView(TextView(this).apply {
            text = "∞"; textSize = 48f; gravity = Gravity.CENTER; setTextColor(Color.rgb(135, 222, 196)); alpha = 0.72f
        }, FrameLayout.LayoutParams(-1, -1))
        card.addView(preview, LinearLayout.LayoutParams(-1, dp(112)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(3), dp(12), 0, dp(1)) }
        val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        details.addView(text(project.name, 14f, Color.WHITE, true))
        val date = SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(project.updatedAt))
        details.addView(text("${project.strokeCount} strokes  ·  $date", 10f, Color.rgb(145, 151, 161), false),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
        info.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
        info.addView(roundButton("⋯", "Project options") { projectMenu(project) }.apply {
            background = rounded(Color.rgb(39, 43, 51), 13); setTextColor(Color.WHITE)
        })
        card.addView(info)
        return card
    }

    private fun createProject() {
        val input = EditText(this).apply { hint = "Untitled canvas"; setSingleLine(true); setTextColor(INK) }
        AlertDialog.Builder(this).setTitle("Create a canvas").setMessage("Give your new space a name.").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                openProject(store.create(input.text.toString().ifBlank { "Untitled Canvas" }))
            }.show()
    }

    private fun projectMenu(project: CanvasProject) {
        val actions = arrayOf("Open", "Rename", "Duplicate", "Delete")
        AlertDialog.Builder(this).setItems(actions) { _, which ->
            when (which) {
                0 -> openProject(project)
                1 -> renameProject(project)
                2 -> {
                    if (store.duplicate(project.id) == null) {
                        Toast.makeText(this, "Could not duplicate project", Toast.LENGTH_SHORT).show()
                    }
                    showHome()
                }
                3 -> AlertDialog.Builder(this).setTitle("Delete project?")
                    .setMessage("\"" + project.name + "\" will be removed from this device.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ -> store.delete(project.id); showHome() }.show()
            }
        }.show()
    }

    private fun renameProject(project: CanvasProject) {
        val input = EditText(this).apply { setText(project.name); setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Rename project").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ -> store.rename(project.id, input.text.toString()); showHome() }.show()
    }

    private fun openProject(project: CanvasProject) {
        currentProject = project
        val root = FrameLayout(this).apply { setBackgroundColor(PAPER) }
        val drawing = InfiniteCanvasView(this, store.fileFor(project.id)) { count -> store.updateStats(project.id, count) }
        canvas = drawing
        root.addView(drawing, FrameLayout.LayoutParams(-1, -1))

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(studioButton("‹", "Back to projects") { drawing.saveNow(); showHome() })
        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        titleBlock.addView(text(project.name, 13f, INK, true))
        titleBlock.addView(text("CANVAS", 9f, MUTED, true))
        top.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(studioButton("↶", "Undo") { drawing.undo() })
        top.addView(studioButton("↷", "Redo") { drawing.redo() })
        top.addView(studioButton("⌖", "Recenter") { drawing.centerView() })
        top.addView(studioButton("▤", "Layers") { layerManager(drawing) })
        top.addView(studioButton("◇", "Selection") { selectionMenu(drawing) })
        top.addView(studioButton("⋯", "More") { editorMenu(project, drawing) })
        root.addView(top, FrameLayout.LayoutParams(-1, dp(52), Gravity.TOP).apply { setMargins(dp(12), dp(10), dp(12), 0) })

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(27, 31, 38), 24)
            elevation = dp(10).toFloat(); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val toolRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        penButton = toolButton("✎", "Pen") { drawing.setTool(InfiniteCanvasView.Tool.PEN); styleTools() }
        eraserButton = toolButton("◩", "Eraser") { drawing.setTool(InfiniteCanvasView.Tool.ERASER); styleTools() }
        lassoButton = toolButton("⌁", "Lasso") { drawing.setTool(InfiniteCanvasView.Tool.LASSO); styleTools() }
        toolRow.addView(penButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        toolRow.addView(eraserButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        toolRow.addView(lassoButton, LinearLayout.LayoutParams(0, dp(42), 1f))
        toolRow.addView(toolButton("−", "Smaller") { drawing.adjustBrush(-1f); updateSize() }, LinearLayout.LayoutParams(0, dp(42), 1f))
        toolRow.addView(toolButton("+", "Larger") { drawing.adjustBrush(1f); updateSize() }, LinearLayout.LayoutParams(0, dp(42), 1f))
        toolRow.addView(toolButton("⇧", "Export PNG") { drawing.exportPng() }, LinearLayout.LayoutParams(0, dp(42), 1f))
        dock.addView(toolRow)

        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
        colors.forEach { color ->
            val swatch = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(dp(1), if (color == Color.WHITE) LINE else Color.TRANSPARENT) }
                setOnClickListener { activeColor = color; drawing.setColor(color); drawing.setTool(InfiniteCanvasView.Tool.PEN); styleTools() }
            }
            colorRow.addView(swatch, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) })
        }
        dock.addView(colorRow)

        val sizeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        sizeRow.addView(text("SIZE", 9f, Color.rgb(150, 157, 168), true))
        sizeValue = text("4.2 px", 10f, Color.WHITE, true)
        sizeRow.addView(sizeValue, LinearLayout.LayoutParams(dp(52), -2).apply { marginStart = dp(8) })
        val slider = SeekBar(this).apply {
            max = 100; progress = 10
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(135, 222, 196))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(135, 222, 196))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val px = 1f + progress * 0.55f
                        drawing.setBrushWidth(px)
                        sizeValue?.text = String.format(Locale.getDefault(), "%.1f px", px)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        sizeRow.addView(slider, LinearLayout.LayoutParams(0, dp(32), 1f))
        dock.addView(sizeRow)

        val zoomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        zoomRow.addView(text("PINCH TO EXPLORE", 9f, Color.rgb(150, 157, 168), true), LinearLayout.LayoutParams(0, -2, 1f))
        zoomRow.addView(studioButton("−", "Zoom out") { drawing.zoomBy(0.75f) })
        zoomRow.addView(studioButton("+", "Zoom in") { drawing.zoomBy(1.33f) })
        dock.addView(zoomRow)

        val proRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, 0) }
        proRow.addView(toolButton("✒  Brushes", "Brush library") { brushLibrary(drawing) }, LinearLayout.LayoutParams(0, dp(40), 1f))
        proRow.addView(toolButton("◉  Palette", "Color palette") { paletteDialog(drawing) }, LinearLayout.LayoutParams(0, dp(40), 1f))
        proRow.addView(toolButton("⚙  Studio", "Studio settings") { studioSettings(drawing) }, LinearLayout.LayoutParams(0, dp(40), 1f))
        dock.addView(proRow)
        root.addView(dock, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
        setContentView(root)
        styleTools()
    }


    private fun brushLibrary(drawing: InfiniteCanvasView) {
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(6), dp(6), dp(6), dp(6)) }
        val presets = drawing.brushPresets()
        presets.forEach { preset ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = rounded(if (drawing.currentPreset() == preset) SOFT else Color.WHITE, 14)
                setOnClickListener {
                    drawing.setBrushPreset(preset)
                    styleTools()
                    Toast.makeText(this@MainActivity, preset.title + " selected", Toast.LENGTH_SHORT).show()
                }
            }
            item.addView(text(preset.symbol, 23f, INK, true), LinearLayout.LayoutParams(dp(42), dp(42)))
            val name = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            name.addView(text(preset.title, 13f, INK, true))
            name.addView(text(if (preset.name.endsWith("ERASER")) "Eraser · tap to select" else "Brush · tap to select", 10f, MUTED, false))
            item.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            val preview = object : View(this@MainActivity) {
                private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = INK
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeWidth = dp(3).toFloat() * preset.widthFactor
                    alpha = preset.opacity
                    if (preset.texture == 2) pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 2f), 0f)
                    if (preset.texture == 3) maskFilter = android.graphics.BlurMaskFilter(dp(3).toFloat(), android.graphics.BlurMaskFilter.Blur.NORMAL)
                }
                override fun onDraw(canvas: android.graphics.Canvas) {
                    super.onDraw(canvas)
                    canvas.drawLine(dp(5).toFloat(), height / 2f, width - dp(5).toFloat(), height / 2f, paint)
                }
            }
            item.addView(preview, LinearLayout.LayoutParams(dp(76), dp(38)))
            list.addView(item, LinearLayout.LayoutParams(-1, dp(58)).apply { bottomMargin = dp(5) })
        }
        scroll.addView(list)
        AlertDialog.Builder(this).setTitle("Brush Studio · " + presets.size + " tools")
            .setView(scroll)
            .setNegativeButton("Close", null).show()
    }

    private fun paletteDialog(drawing: InfiniteCanvasView) {
        val extended = listOf(
            Color.rgb(25,27,32), Color.rgb(77,81,91), Color.rgb(132,137,148), Color.WHITE,
            Color.rgb(174,49,58), Color.rgb(227,78,84), Color.rgb(246,126,82), Color.rgb(240,145,62),
            Color.rgb(229,190,67), Color.rgb(245,221,130), Color.rgb(77,157,111), Color.rgb(47,118,86),
            Color.rgb(69,133,207), Color.rgb(63,94,171), Color.rgb(133,103,194), Color.rgb(175,133,218),
            Color.rgb(218,111,158), Color.rgb(241,166,193), Color.rgb(117,83,68), Color.rgb(193,153,124)
        )
        val grid = android.widget.GridLayout(this).apply { columnCount = 5; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        extended.forEach { color ->
            val swatch = TextView(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(dp(1), LINE) }
                setOnClickListener { activeColor = color; drawing.setColor(color); drawing.setTool(InfiniteCanvasView.Tool.PEN); styleTools() }
            }
            grid.addView(swatch, android.widget.GridLayout.LayoutParams().apply {
                width = dp(43); height = dp(43); setMargins(dp(5), dp(5), dp(5), dp(5))
            })
        }
        AlertDialog.Builder(this).setTitle("Color library · 20 colors").setView(grid)
            .setNegativeButton("Close", null).show()
    }

    private fun studioSettings(drawing: InfiniteCanvasView) {
        val prefs = getSharedPreferences("studio-settings", MODE_PRIVATE)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(4)) }
        val pressure = CheckBox(this).apply {
            text = "Stylus pressure sensitivity"
            isChecked = prefs.getBoolean("pressure", true)
        }
        val smoothing = CheckBox(this).apply {
            text = "Stroke smoothing"
            isChecked = prefs.getBoolean("smoothing", true)
        }
        val palm = CheckBox(this).apply {
            text = "Palm touch guard (S Pen)"
            isChecked = prefs.getBoolean("palm", true)
        }
        val haptics = CheckBox(this).apply {
            text = "Interface haptic feedback"
            isChecked = prefs.getBoolean("haptics", false)
        }
        panel.addView(pressure); panel.addView(smoothing); panel.addView(palm); panel.addView(haptics)
        panel.addView(text("Settings are saved on this device. Some stylus features depend on hardware support.", 11f, MUTED, false))
        AlertDialog.Builder(this).setTitle("Studio settings").setView(panel)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply") { _, _ ->
                prefs.edit().putBoolean("pressure", pressure.isChecked)
                    .putBoolean("smoothing", smoothing.isChecked)
                    .putBoolean("palm", palm.isChecked)
                    .putBoolean("haptics", haptics.isChecked).apply()
                drawing.setPressureEnabled(pressure.isChecked)
                drawing.setBrushSmoothing(smoothing.isChecked)
                drawing.setPalmRejectionEnabled(palm.isChecked)
                Toast.makeText(this, "Studio settings saved", Toast.LENGTH_SHORT).show()
            }.show()
        drawing.setPressureEnabled(prefs.getBoolean("pressure", true))
        drawing.setBrushSmoothing(prefs.getBoolean("smoothing", true))
        drawing.setPalmRejectionEnabled(prefs.getBoolean("palm", true))
    }

    private fun layerManager(drawing: InfiniteCanvasView) {
        val names = drawing.layerNames().toTypedArray()
        AlertDialog.Builder(this).setTitle("Layers")
            .setItems(names) { _, index ->
                val actions = arrayOf("Set active", "Show / hide", "Rename", "Move up", "Move down", "Delete")
                AlertDialog.Builder(this).setTitle(names[index]).setItems(actions) { _, action ->
                    when (action) {
                        0 -> drawing.selectLayer(index)
                        1 -> drawing.toggleLayer(index)
                        2 -> {
                            val input = EditText(this).apply { setText(names[index].replace("◉ ", "").replace("○ ", "").replace(" ✓", "")) }
                            AlertDialog.Builder(this).setTitle("Rename layer").setView(input)
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Save") { _, _ -> drawing.renameLayer(index, input.text.toString()) }.show()
                        }
                        3 -> drawing.moveLayer(index, -1)
                        4 -> drawing.moveLayer(index, 1)
                        5 -> AlertDialog.Builder(this).setTitle("Delete layer?")
                            .setMessage("All strokes on this layer will be removed.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete") { _, _ -> drawing.deleteLayer(index) }.show()
                    }
                }.setNegativeButton("Close", null).show()
            }.setPositiveButton("＋ New layer") { _, _ -> drawing.addLayer() }
            .setNegativeButton("Done", null).show()
    }

    private fun selectionMenu(drawing: InfiniteCanvasView) {
        val options = arrayOf("Scale to 50%", "Scale to 150%", "Rotate 90°", "Delete selection", "Clear selection")
        AlertDialog.Builder(this).setTitle("Selection · " + drawing.selectionCount() + " strokes")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> drawing.transformSelection(0.5f)
                    1 -> drawing.transformSelection(1.5f)
                    2 -> drawing.transformSelection(1f, 90f)
                    3 -> drawing.deleteSelection()
                    4 -> drawing.clearSelection()
                }
            }.show()
    }

    private fun editorMenu(project: CanvasProject, drawing: InfiniteCanvasView) {
        val options = arrayOf("Rename project", "Clear canvas", "Export PNG", "Project details", "Samsung S Pen controls")
        AlertDialog.Builder(this).setItems(options) { _, which ->
            when (which) {
                0 -> renameProjectFromEditor(project, drawing)
                1 -> AlertDialog.Builder(this).setTitle("Clear canvas?").setNegativeButton("Cancel", null)
                    .setPositiveButton("Clear") { _, _ -> drawing.clearCanvas() }.show()
                2 -> drawing.exportPng()
                3 -> AlertDialog.Builder(this).setTitle(project.name)
                    .setMessage("Stored locally on this device. " + project.strokeCount + " strokes.")
                    .setPositiveButton("OK", null).show()
                4 -> AlertDialog.Builder(this).setTitle("Samsung S Pen")
                    .setMessage("Pressure sensitivity: supported on compatible S Pen devices.\\n\\nHover cursor: shown when the device reports stylus hover.\\n\\nEraser tip: switches to the eraser automatically when exposed by the pen.\\n\\nSide button: toggles the eraser on devices that report the primary stylus button.\\n\\nPalm handling: finger input is ignored while the stylus interaction is active.\\n\\nAvailability depends on the Samsung device, Android version and pen hardware.")
                    .setPositiveButton("Got it", null).show()
            }
        }.show()
    }

    private fun renameProjectFromEditor(project: CanvasProject, drawing: InfiniteCanvasView) {
        val input = EditText(this).apply { setText(project.name) }
        AlertDialog.Builder(this).setTitle("Rename project").setView(input).setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                store.rename(project.id, input.text.toString()); drawing.saveNow()
                openProject(store.all().first { it.id == project.id })
            }.show()
    }

    private fun styleTools() {
        penButton?.let {
            it.background = rounded(if (canvas?.currentTool() == InfiniteCanvasView.Tool.PEN) Color.rgb(135, 222, 196) else Color.TRANSPARENT, 13)
            it.setTextColor(if (canvas?.currentTool() == InfiniteCanvasView.Tool.PEN) Color.rgb(15, 25, 22) else Color.WHITE)
        }
        eraserButton?.let {
            it.background = rounded(if (canvas?.currentTool() == InfiniteCanvasView.Tool.ERASER) Color.rgb(135, 222, 196) else Color.TRANSPARENT, 13)
            it.setTextColor(if (canvas?.currentTool() == InfiniteCanvasView.Tool.ERASER) Color.rgb(15, 25, 22) else Color.WHITE)
        }
        lassoButton?.let {
            it.background = rounded(if (canvas?.currentTool() == InfiniteCanvasView.Tool.LASSO) Color.rgb(135, 222, 196) else Color.TRANSPARENT, 13)
            it.setTextColor(if (canvas?.currentTool() == InfiniteCanvasView.Tool.LASSO) Color.rgb(15, 25, 22) else Color.WHITE)
        }
    }

    private fun updateSize() { sizeValue?.text = String.format(Locale.getDefault(), "%.1f px", canvas?.brushWidthOnScreen() ?: 4.2f) }

    private fun toolButton(symbol: String, description: String, action: () -> Unit) =
        TextView(this).apply {
            text = symbol; contentDescription = description; gravity = Gravity.CENTER; textSize = 20f
            setTextColor(Color.WHITE); background = rounded(Color.TRANSPARENT, 13); setOnClickListener {
                if (getSharedPreferences("studio-settings", MODE_PRIVATE).getBoolean("haptics", false)) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
        }

    private fun studioButton(symbol: String, description: String, action: () -> Unit) =
        roundButton(symbol, description, action).apply {
            background = rounded(Color.rgb(34, 38, 46), 14)
            setTextColor(Color.WHITE)
            elevation = dp(1).toFloat()
        }

    private fun roundButton(symbol: String, description: String, action: () -> Unit) =
        TextView(this).apply {
            text = symbol; contentDescription = description; gravity = Gravity.CENTER; textSize = 19f
            setTextColor(INK); background = rounded(Color.WHITE, 15); elevation = dp(2).toFloat()
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginStart = dp(3); marginEnd = dp(3) }
        }

    private fun text(value: String, size: Float, color: Int, medium: Boolean) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onPause() { canvas?.saveNow(); super.onPause() }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (canvas != null) { canvas?.saveNow(); showHome() } else super.onBackPressed()
    }

    companion object {
        private val PAPER = Color.rgb(249,249,247)
        private val INK = Color.rgb(34,36,40)
        private val MUTED = Color.rgb(137,140,146)
        private val LINE = Color.rgb(235,236,238)
        private val SOFT = Color.rgb(241,242,245)
    }
}
