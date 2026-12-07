package com.example.buddhaqualities

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object Palette {
    val BG = Color.parseColor("#05080A")
    val PANEL = Color.parseColor("#E60C1116")
    val HEADER = Color.parseColor("#F2080D11")
    val GRID = Color.parseColor("#1E2A2E")
    val TEXT = Color.parseColor("#D7FFE9")
    val DIM = Color.parseColor("#7FA396")
    val NEON = Color.parseColor("#00FF9C")
    val CYAN = Color.parseColor("#00E5FF")
    val MAGENTA = Color.parseColor("#FF2D95")
    val AMBER = Color.parseColor("#FFB000")
    val VIOLET = Color.parseColor("#B14BFF")
    val ACCENTS = intArrayOf(NEON, CYAN, MAGENTA, AMBER, VIOLET)
}

class Panel(val root: LinearLayout, val body: LinearLayout)

class Ui(private val a: Activity) {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    fun dp(v: Int): Int = (v * a.resources.displayMetrics.density).toInt()
    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
    fun pad2(v: Int): String = if (v < 10) "0$v" else v.toString()

    fun cleanTitle(s: String): String {
        val i = s.indexOf(". ")
        return if (i in 0..2) s.substring(i + 2) else s
    }

    fun mono(
        text: String, size: Float, color: Int,
        bold: Boolean = false, italic: Boolean = false, spacing: Float = 0f
    ): TextView {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return TextView(a).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(Typeface.MONOSPACE, style)
            letterSpacing = spacing
            setLineSpacing(dp(2).toFloat(), 1f)
        }
    }

    fun neon(text: String, size: Float, color: Int, glow: Int = color): TextView =
        mono(text, size, color, bold = true).apply {
            setShadowLayer(dp(6).toFloat(), 0f, 0f, withAlpha(glow, 170))
        }

    fun key(text: String, accent: Int, solid: Boolean): TextView {
        val gd = stroke(accent, if (solid) accent else Color.parseColor("#0D1116"), 3f)
        return TextView(a).apply {
            this.text = text
            textSize = 13f
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.1f
            setTextColor(if (solid) Palette.BG else accent)
            if (!solid) setShadowLayer(dp(5).toFloat(), 0f, 0f, withAlpha(accent, 150))
            background = RippleDrawable(
                ColorStateList.valueOf(if (solid) withAlpha(Color.WHITE, 90) else withAlpha(accent, 70)),
                gd, null)
            setPadding(dp(10), dp(13), dp(10), dp(13))
        }
    }

    fun miniKey(text: String, accent: Int): TextView =
        mono(text, 12f, accent, bold = true).apply {
            gravity = Gravity.CENTER
            background = RippleDrawable(
                ColorStateList.valueOf(withAlpha(accent, 70)),
                stroke(withAlpha(accent, 130), Color.parseColor("#0D1116"), 3f), null)
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }

    fun input(text: String, hint: String, lines: Int = 1): EditText =
        EditText(a).apply {
            setText(text)
            this.hint = hint
            textSize = 14f
            setTextColor(Palette.TEXT)
            setHintTextColor(withAlpha(Palette.DIM, 190))
            typeface = Typeface.MONOSPACE
            background = stroke(withAlpha(Palette.CYAN, 90), Color.parseColor("#0D1116"), 3f)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            if (lines > 1) {
                minLines = lines
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            } else {
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
            }
        }

    fun chip(text: String, accent: Int): TextView =
        mono(text, 10f, accent, bold = true, spacing = 0.12f).apply {
            background = stroke(withAlpha(accent, 120), withAlpha(accent, 22), 2f)
            setPadding(dp(7), dp(4), dp(7), dp(4))
        }

    fun panel(accent: Int, clickable: Boolean = false): Panel {
        val gd = stroke(withAlpha(accent, 110), Palette.PANEL, 4f)
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            background = if (clickable)
                RippleDrawable(ColorStateList.valueOf(withAlpha(accent, 70)), gd, null) else gd
        }
        root.addView(View(a).apply { setBackgroundColor(withAlpha(accent, 210)) },
            LinearLayout.LayoutParams(dp(3), MP))
        val body = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(12))
        }
        root.addView(body, LinearLayout.LayoutParams(0, WC, 1f))
        return Panel(root, body)
    }

    fun accentNote(text: String, accent: Int): LinearLayout {
        val box = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        box.addView(View(a).apply { setBackgroundColor(withAlpha(accent, 130)) },
            LinearLayout.LayoutParams(dp(2), MP))
        box.addView(mono(text, 12.5f, Palette.DIM),
            LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = dp(10) })
        return box
    }

    fun segments(done: Int, total: Int): LinearLayout {
        val bar = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        if (total > 20) {
            bar.addView(View(a).apply { background = stroke(Palette.NEON, Palette.NEON, 3f) },
                LinearLayout.LayoutParams(0, MP, done.toFloat()))
            if (total - done > 0) {
                bar.addView(View(a).apply { setBackgroundColor(Palette.GRID) },
                    LinearLayout.LayoutParams(0, MP, (total - done).toFloat()))
            }
            return bar
        }
        for (i in 0 until total) {
            val filled = i < done
            bar.addView(View(a).apply {
                background = if (filled) stroke(withAlpha(Color.WHITE, 110), Palette.NEON, 1f)
                             else stroke(Palette.GRID, Palette.GRID, 1f)
            }, LinearLayout.LayoutParams(0, MP, 1f).apply {
                rightMargin = if (i == total - 1) 0 else dp(3)
            })
        }
        return bar
    }

    fun stroke(border: Int, fill: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp.toInt().coerceAtLeast(1)).toFloat()
            setColor(fill)
            setStroke(dp(1), border)
        }

    fun gapIn(parent: LinearLayout, h: Int) {
        parent.addView(View(a), LinearLayout.LayoutParams(MP, dp(h)))
    }

    fun row(): LinearLayout = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
}