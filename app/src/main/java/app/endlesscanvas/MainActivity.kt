package app.endlesscanvas

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var canvas: InfiniteCanvasView
    private lateinit var palette: LinearLayout
    private var activeColor = Color.rgb(32, 34, 39)
    private val colors = listOf(
        Color.rgb(32, 34, 39), Color.rgb(232, 75, 75), Color.rgb(242, 151, 54),
        Color.rgb(235, 199, 70), Color.rgb(72, 166, 112), Color.rgb(63, 135, 220),
        Color.rgb(137, 103, 205), Color.rgb(226, 105, 163), Color.WHITE
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(247, 247, 249)
        window.navigationBarColor = Color.rgb(247, 247, 249)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(247, 247, 249))
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(7), dp(14), dp(7))
        }
        val brand = TextView(this).apply {
            text = "endless canvas"
            textSize = 19f
            setTextColor(Color.rgb(31, 33, 38))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = -0.025f
        }
        top.addView(brand, LinearLayout.LayoutParams(0, dp(48), 1f))
        top.addView(action("↶", "Undo") { canvas.undo() })
        top.addView(action("↷", "Redo") { canvas.redo() })
        top.addView(action("⌖", "Center view") { canvas.centerView() })
        page.addView(top)

        canvas = InfiniteCanvasView(this)
        page.addView(canvas, LinearLayout.LayoutParams(-1, 0, 1f))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.WHITE)
            elevation = dp(8).toFloat()
        }
        val toolRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toolRow.addView(tool("✎", "Pen") {
            canvas.setTool(InfiniteCanvasView.Tool.PEN)
            canvas.setColor(activeColor)
        })
        toolRow.addView(tool("◩", "Eraser") { canvas.setTool(InfiniteCanvasView.Tool.ERASER) })
        toolRow.addView(tool("−", "Smaller") { canvas.adjustBrush(-1.5f) })
        toolRow.addView(tool("+", "Larger") { canvas.adjustBrush(1.5f) })
        toolRow.addView(tool("↶", "Undo") { canvas.undo() })
        toolRow.addView(tool("↷", "Redo") { canvas.redo() })
        toolRow.addView(tool("⇧", "Export") { canvas.exportPng() })
        toolRow.addView(tool("⋯", "More") { showMore() })
        dock.addView(toolRow)

        palette = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(12), dp(2), dp(2))
        }
        colors.forEach { color ->
            val swatch = View(this).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(color)
                    setStroke(dp(1), if (color == Color.WHITE) Color.LTGRAY else Color.TRANSPARENT)
                }
                setOnClickListener {
                    activeColor = color
                    canvas.setColor(color)
                    canvas.setTool(InfiniteCanvasView.Tool.PEN)
                    refreshPalette()
                }
            }
            val lp = LinearLayout.LayoutParams(dp(29), dp(29))
            lp.marginEnd = dp(12)
            palette.addView(swatch, lp)
        }
        dock.addView(palette)
        val helper = TextView(this).apply {
            text = "One finger to draw   ·   Two fingers to move and zoom"
            textSize = 11f
            setTextColor(Color.rgb(135, 137, 144))
            setPadding(dp(2), dp(8), 0, 0)
        }
        dock.addView(helper)
        page.addView(dock)
        setContentView(page)
        refreshPalette()
    }

    private fun showMore() {
        val options = arrayOf("Clear this canvas", "Reset zoom and position", "About")
        AlertDialog.Builder(this)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> AlertDialog.Builder(this)
                        .setTitle("Clear canvas?")
                        .setMessage("All strokes in this canvas will be removed.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Clear") { _, _ -> canvas.clearCanvas() }
                        .show()
                    1 -> canvas.centerView()
                    2 -> AlertDialog.Builder(this)
                        .setTitle("Endless Canvas")
                        .setMessage("An independent infinite-canvas drawing app for Android. Early development build.")
                        .setPositiveButton("OK", null).show()
                }
            }.show()
    }

    private fun refreshPalette() {
        for (i in 0 until palette.childCount) {
            val v = palette.getChildAt(i)
            val chosen = colors[i] == activeColor
            v.scaleX = if (chosen) 1.16f else 1f
            v.scaleY = if (chosen) 1.16f else 1f
            v.alpha = if (chosen) 1f else 0.72f
        }
    }

    private fun action(symbol: String, description: String, click: () -> Unit) =
        tool(symbol, description, click)

    private fun tool(symbol: String, description: String, click: () -> Unit) =
        TextView(this).apply {
            text = symbol
            contentDescription = description
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(48, 50, 56))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.WHITE)
            }
            val lp = LinearLayout.LayoutParams(dp(42), dp(42))
            lp.marginStart = dp(3)
            lp.marginEnd = dp(3)
            layoutParams = lp
            setOnClickListener { click() }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
