package com.example.buddhaqualities

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import kotlin.random.Random

class MatrixRain(context: Context) : View(context) {

    private val glyphs = ("ｦｧｨｩｪｫｬｭｮｯｰｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉﾊﾋﾌﾍﾎﾏﾐﾑﾒﾓﾔﾕﾖﾗﾘﾙﾚﾛﾜﾝ" +
            "0123456789āīūṃṇñṭḍḷṅ").toCharArray()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint()
    private val gridPaint = Paint()
    private val density = context.resources.displayMetrics.density

    private var cell = 0f
    private var cols = 0
    private var rows = 0
    private var head = FloatArray(0)
    private var speed = FloatArray(0)
    private var trail = IntArray(0)
    private var chars = Array(0) { CharArray(0) }
    private var last = 0L
    private var running = false
    private var on = true

    init {
        paint.typeface = Typeface.MONOSPACE
        paint.textAlign = Paint.Align.CENTER
        gridPaint.color = Color.parseColor("#1200FF9C")
        gridPaint.strokeWidth = 1f
    }

    fun setRain(v: Boolean) { on = v; last = 0L; invalidate() }
    fun start() { if (!running) { running = true; last = 0L; invalidate() } }
    fun stop() { running = false }

    override fun onDetachedFromWindow() { running = false; super.onDetachedFromWindow() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cell = 13f * density
        cols = Math.ceil((w / cell).toDouble()).toInt() + 1
        rows = Math.ceil((h / cell).toDouble()).toInt() + 1
        paint.textSize = cell * 0.92f
        head = FloatArray(cols); speed = FloatArray(cols); trail = IntArray(cols)
        chars = Array(cols) { CharArray(24) }
        for (c in 0 until cols) spawn(c, true)
        glowPaint.shader = RadialGradient(
            w * 0.5f, h * 0.1f, Math.max(w, h) * 0.95f,
            intArrayOf(Color.parseColor("#1600FF9C"), Color.parseColor("#00000000")),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
    }

    private fun spawn(c: Int, initial: Boolean) {
        head[c] = if (initial) Random.nextInt(-rows, rows).toFloat()
                  else -Random.nextInt(2, rows + 2).toFloat()
        speed[c] = 4f + Random.nextInt(0, 9)
        trail[c] = 6 + Random.nextInt(0, 12)
        for (k in chars[c].indices) chars[c][k] = glyphs[Random.nextInt(glyphs.size)]
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.parseColor("#05080A"))
        if (glowPaint.shader != null) canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        if (cols == 0) return
        if (!on) {
            var x = 0f
            while (x < width) { canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint); x += cell }
            var y = 0f
            while (y < height) { canvas.drawLine(0f, y, width.toFloat(), y, gridPaint); y += cell * 3 }
            return
        }

        val now = android.os.SystemClock.uptimeMillis()
        if (last == 0L) last = now
        val dt = Math.min(0.12f, (now - last) / 1000f)
        last = now

        for (c in 0 until cols) {
            val prev = Math.floor(head[c].toDouble()).toInt()
            head[c] += speed[c] * dt
            val cur = Math.floor(head[c].toDouble()).toInt()
            var shift = cur - prev
            while (shift > 0) {
                val arr = chars[c]
                for (k in arr.size - 1 downTo 1) arr[k] = arr[k - 1]
                arr[0] = glyphs[Random.nextInt(glyphs.size)]
                shift--
            }
            if (cur - trail[c] > rows) { spawn(c, false); continue }

            val x = c * cell + cell * 0.5f
            for (k in 0 until trail[c]) {
                val row = cur - k
                if (row < 0 || row > rows) continue
                val y = (row + 1) * cell
                if (k == 0) {
                    paint.color = Color.parseColor("#E6FFF4")
                    paint.setShadowLayer(cell * 0.6f, 0f, 0f, Color.parseColor("#00FF9C"))
                } else {
                    paint.color = Color.parseColor("#00FF9C")
                    paint.alpha = (205 * (1f - k.toFloat() / trail[c])).toInt().coerceIn(0, 255)
                    paint.clearShadowLayer()
                }
                canvas.drawText(chars[c][k % chars[c].size].toString(), x, y, paint)
            }
        }
        paint.clearShadowLayer()
        if (running) postInvalidateDelayed(55)
    }
}

class CrtOverlay(context: Context) : View(context) {
    private val line = Paint()
    private val vig = Paint()
    private val density = context.resources.displayMetrics.density

    init { line.color = Color.parseColor("#16000000") }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        vig.shader = RadialGradient(
            w * 0.5f, h * 0.5f, Math.max(w, h) * 0.75f,
            intArrayOf(Color.parseColor("#00000000"), Color.parseColor("#8A000000")),
            floatArrayOf(0.5f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val step = Math.max(2f, 3f * density)
        var y = 0f
        while (y < height) {
            canvas.drawRect(0f, y, width.toFloat(), y + 1f, line)
            y += step
        }
        if (vig.shader != null) canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vig)
    }
}