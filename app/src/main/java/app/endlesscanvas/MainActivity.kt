package app.endlesscanvas

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var canvas: InfiniteCanvasView
    private lateinit var sizeLabel: TextView
    private lateinit var sizeSlider: SeekBar
    private lateinit var penButton: TextView
    private lateinit var eraserButton: TextView
    private lateinit var palette: LinearLayout

    private var activeColor = INK
    private var activeTool = InfiniteCanvasView.Tool.PEN
    private val colors = listOf(
        INK, Color.rgb(226, 76, 82), Color.rgb(242, 145, 62),
        Color.rgb(231, 190, 65), Color.rgb(75, 157, 111),
        Color.rgb(67, 133, 208), Color.rgb(132, 103, 194),
        Color.rgb(218, 112, 159), Color.WHITE
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = PAPER
        window.navigationBarColor = PAPER
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = FrameLayout(this).apply { setBackgroundColor(PAPER) }
        canvas = InfiniteCanvasView(this)
        root.addView(canvas, FrameLayout.LayoutParams(-1, -1))

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), 0, dp(17), 0)
            background = pill(Color.WHITE, 28)
            elevation = dp(5).toFloat()
        }
        val mark = TextView(this).apply {
            text = "e"
            textSize = 21f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(INK)
            }
        }
        brand.addView(mark, LinearLayout.LayoutParams(dp(31), dp(31)))
        val titleBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        titleBlock.addView(label("ENDLESS CANVAS", 11f, INK, true))
        titleBlock.addView(label("Untitled canvas", 10f, MUTED, false))
        brand.addView(titleBlock)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = pill(Color.WHITE, 26)
            elevation = dp(5).toFloat()
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        actions.addView(iconButton("↶", "Undo") { canvas.undo() })
        actions.addView(iconButton("↷", "Redo") { canvas.redo() })
        actions.addView(iconButton("⌖", "Center canvas") { canvas.centerView() })
        actions.addView(iconButton("⋯", "More options") { showMore() })

        topBar.addView(brand, LinearLayout.LayoutParams(0, dp(54), 1f))
        topBar.addView(actions, LinearLayout.LayoutParams(-2, dp(52)))
        val topParams = FrameLayout.LayoutParams(-1, dp(58), Gravity.TOP)
        topParams.setMargins(dp(15), dp(12), dp(15), 0)
        root.addView(topBar, topParams)

        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 25)
            elevation = dp(12).toFloat()
            setPadding(dp(13), dp(12), dp(13), dp(12))
        }

        val toolRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        penButton = toolTile("✎", "Pen") { selectTool(InfiniteCanvasView.Tool.PEN) }
        eraserButton = toolTile("◩", "Eraser") { selectTool(InfiniteCanvasView.Tool.ERASER) }
        toolRow.addView(penButton, weightedTile())
        toolRow.addView(eraserButton, weightedTile())
        toolRow.addView(verticalDivider())
        toolRow.addView(toolTile("−", "Smaller brush") {
            canvas.adjustBrush(-1.5f)
            sizeSlider.progress = (sizeSlider.progress - 4).coerceAtLeast(0)
            updateSizeLabel()
        }, weightedTile())
        toolRow.addView(toolTile("+", "Larger brush") {
            canvas.adjustBrush(1.5f)
            sizeSlider.progress = (sizeSlider.progress + 4).coerceAtMost(100)
            updateSizeLabel()
        }, weightedTile())
        toolRow.addView(verticalDivider())
        toolRow.addView(toolTile("⇧", "Export PNG") { canvas.exportPng() }, weightedTile())
        bottomPanel.addView(toolRow)

        val divider = View(this).apply { setBackgroundColor(LINE) }
        val dividerParams = LinearLayout.LayoutParams(-1, dp(1))
        dividerParams.setMargins(0, dp(11), 0, dp(9))
        bottomPanel.addView(divider, dividerParams)

        val colorHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        colorHeader.addView(label("COLOR", 9f, MUTED, true), LinearLayout.LayoutParams(0, -2, 1f))
        colorHeader.addView(label("BRUSH SIZE", 9f, MUTED, true))
        sizeLabel = label("4.2", 10f, INK, true)
        val sizeLabelParams = LinearLayout.LayoutParams(dp(31), -2)
        sizeLabelParams.marginStart = dp(7)
        colorHeader.addView(sizeLabel, sizeLabelParams)
        bottomPanel.addView(colorHeader)

        val controlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        palette = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        colors.forEach { color ->
            val swatch = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(dp(1), if (color == Color.WHITE) LINE else Color.TRANSPARENT)
                }
                contentDescription = "Select color"
                setOnClickListener {
                    activeColor = color
                    canvas.setColor(color)
                    selectTool(InfiniteCanvasView.Tool.PEN)
                    refreshPalette()
                }
            }
            val lp = LinearLayout.LayoutParams(dp(22), dp(22))
            lp.marginEnd = dp(9)
            palette.addView(swatch, lp)
        }
        controlRow.addView(palette, LinearLayout.LayoutParams(0, dp(38), 1f))
        sizeSlider = SeekBar(this).apply {
            max = 100
            progress = 14
            progressTintList = android.content.res.ColorStateList.valueOf(INK)
            thumbTintList = android.content.res.ColorStateList.valueOf(INK)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(LINE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val value = 0.8f + progress * 0.42f
                        canvas.setBrushWidth(value)
                        updateSizeLabel(value)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        controlRow.addView(sizeSlider, LinearLayout.LayoutParams(dp(112), dp(34)))
        bottomPanel.addView(controlRow)

        val bottomParams = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        bottomParams.setMargins(dp(13), 0, dp(13), dp(13))
        root.addView(bottomPanel, bottomParams)

        setContentView(root)
        selectTool(InfiniteCanvasView.Tool.PEN)
        refreshPalette()
        updateSizeLabel(4.2f)
    }

    private fun selectTool(tool: InfiniteCanvasView.Tool) {
        activeTool = tool
        canvas.setTool(tool)
        if (tool == InfiniteCanvasView.Tool.PEN) canvas.setColor(activeColor)
        styleTool(penButton, tool == InfiniteCanvasView.Tool.PEN)
        styleTool(eraserButton, tool == InfiniteCanvasView.Tool.ERASER)
    }

    private fun styleTool(view: TextView, selected: Boolean) {
        view.background = rounded(if (selected) SOFT else Color.TRANSPARENT, 15)
        view.setTextColor(if (selected) INK else MUTED)
    }

    private fun refreshPalette() {
        for (i in 0 until palette.childCount) {
            val view = palette.getChildAt(i)
            val selected = colors[i] == activeColor
            view.scaleX = if (selected) 1.17f else 1f
            view.scaleY = if (selected) 1.17f else 1f
            view.alpha = if (selected) 1f else 0.78f
        }
    }

    private fun updateSizeLabel(value: Float = 0.8f + sizeSlider.progress * 0.42f) {
        sizeLabel.text = String.format("%.1f", value)
    }

    private fun showMore() {
        val options = arrayOf("Clear canvas", "Reset canvas position", "About Endless Canvas")
        AlertDialog.Builder(this)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> AlertDialog.Builder(this)
                        .setTitle("Clear canvas?")
                        .setMessage("This removes all strokes from the current canvas.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear") { _, _ -> canvas.clearCanvas() }
                        .show()
                    1 -> canvas.centerView()
                    2 -> AlertDialog.Builder(this)
                        .setTitle("Endless Canvas")
                        .setMessage("A calm, spacious drawing canvas for Android.")
                        .setPositiveButton("OK", null).show()
                }
            }.show()
    }

    private fun iconButton(symbol: String, description: String, click: () -> Unit) =
        TextView(this).apply {
            text = symbol
            contentDescription = description
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(INK)
            setOnClickListener { click() }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(44))
        }

    private fun toolTile(symbol: String, description: String, click: () -> Unit) =
        TextView(this).apply {
            text = symbol
            contentDescription = description
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(MUTED)
            setOnClickListener { click() }
            background = rounded(Color.TRANSPARENT, 15)
            layoutParams = weightedTile()
        }

    private fun weightedTile() = LinearLayout.LayoutParams(0, dp(43), 1f)

    private fun verticalDivider(): View = View(this).apply {
        setBackgroundColor(LINE)
        val lp = LinearLayout.LayoutParams(dp(1), dp(25))
        lp.marginStart = dp(5)
        lp.marginEnd = dp(5)
        layoutParams = lp
    }

    private fun label(text: String, size: Float, color: Int, medium: Boolean) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (medium) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = if (size <= 11f) 0.07f else 0f
        }

    private fun pill(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private val PAPER = Color.rgb(249, 249, 247)
        private val INK = Color.rgb(34, 36, 40)
        private val MUTED = Color.rgb(137, 140, 146)
        private val LINE = Color.rgb(235, 236, 238)
        private val SOFT = Color.rgb(242, 243, 244)
    }
}
