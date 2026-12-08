package com.example.buddhaqualities

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Scroller
import android.widget.TextView
import android.widget.Toast
import kotlin.random.Random
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan

class MainActivity : Activity() {

    private companion object {
        const val HUB = 0
        const val SHEET = 1
        const val TABLE = 2
        const val QUIZ = 3
        const val ED_SHEET = 4
        const val ED_TABLE = 5
        const val ED_ROW = 6
        const val DATA = 7
        const val EXIT_WINDOW_MS = 2000L
        const val RAIN_KEY = "rain_v2"
        const val RAIN_DEFAULT = false
        const val PRINT_INK_KEY = "print_ink"
        const val PRINT_INK_DEFAULT = "mono"
        const val REPEAT_INTERVAL_KEY = "repeat_interval"
        const val REPEAT_ENABLED_KEY = "repeat_enabled"
        const val DEFAULT_REPEAT_DAYS = 14
        const val REPEAT_ENABLED_DEFAULT = true
        const val HUB_MOTTO = "Asajjhāyamalā  mantā, anuṭṭhānamalā gharā; Malaṃ vaṇṇassa kosajjaṃ, pamādo rakkhato malaṃ."
        const val HUB_MOTTO_RU = "«Неповторение — скверна для священных текстов; отсутствие ухода — скверна для дома; лень — скверна для красоты; беспечность — скверна для стража.» · Дхаммапада 241"
    }

    private data class Screen(
        val kind: Int,
        val sheet: Int = 0,
        val table: Int = 0,
        val row: Int = 0,
        val quiz: List<Int> = emptyList(),
        val index: Int = 0,
        val revealed: Boolean = false,
        var scrollY: Int = 0
    )

    private val ui = Ui(this)
    private val timer = Handler(Looper.getMainLooper())
    private val commits = mutableListOf<() -> Unit>()

    private val NEON = Palette.NEON
    private val CYAN = Palette.CYAN
    private val MAGENTA = Palette.MAGENTA
    private val AMBER = Palette.AMBER
    private val TEXT = Palette.TEXT
    private val DIM = Palette.DIM
    private val VIOLET = Palette.VIOLET

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private val stack = mutableListOf(Screen(HUB))
    private var lastBackPress = 0L
    private var animateReveal = false
    private var rainOn = false
    private var printMono = true
    private var printWebView: WebView? = null
    private var dataOpen = -1
    private var dataText = ""
    private var dataBox: EditText? = null
    
    private var hubAnimated = false
    private var lastHubReviewState = ""
    private var repeatIntervalDays = DEFAULT_REPEAT_DAYS
    private var repeatEnabled = REPEAT_ENABLED_DEFAULT
    private var customDaysInput: EditText? = null

    private lateinit var rain: MatrixRain
    private lateinit var headerBack: TextView
    private lateinit var headerTitle: TextView
    private lateinit var rainKey: TextView
    private lateinit var scroller: ScrollView
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        val prefs = getSharedPreferences("navaguna", MODE_PRIVATE)
        rainOn = prefs.getBoolean(RAIN_KEY, RAIN_DEFAULT)
        printMono = prefs.getString(PRINT_INK_KEY, PRINT_INK_DEFAULT) != "color"
        repeatIntervalDays = prefs.getInt(REPEAT_INTERVAL_KEY, DEFAULT_REPEAT_DAYS)
        repeatEnabled = prefs.getBoolean(REPEAT_ENABLED_KEY, REPEAT_ENABLED_DEFAULT)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(30))
        }
        scroller = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.TRANSPARENT)
            addView(content, ViewGroup.LayoutParams(MP, WC))
        }

        headerBack = TextView(this).apply {
            text = "[◀]"
            textSize = 15f
            setTextColor(NEON)
            gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            background = RippleDrawable(ColorStateList.valueOf(ui.withAlpha(NEON, 70)),
                ui.stroke(ui.withAlpha(NEON, 90), Color.TRANSPARENT, 3f), null)
            setOnClickListener { goBack() }
        }
        headerTitle = TextView(this).apply {
            textSize = 14f
            setTextColor(TEXT)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.06f
            setMaxLines(1)
            setEllipsize(TextUtils.TruncateAt.END)
            setShadowLayer(ui.dp(5).toFloat(), 0f, 0f, ui.withAlpha(NEON, 150))
        }
        rainKey = TextView(this).apply {
            textSize = 10f
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7))
            setOnClickListener { toggleRain() }
        }

        val headerRow = ui.row().apply {
            setPadding(ui.dp(8), ui.dp(9), ui.dp(10), ui.dp(9))
            addView(headerBack, LinearLayout.LayoutParams(ui.dp(44), ui.dp(34)))
            addView(headerTitle, LinearLayout.LayoutParams(0, WC, 1f).apply {
                leftMargin = ui.dp(8); rightMargin = ui.dp(8)
            })
            addView(rainKey, LinearLayout.LayoutParams(WC, WC))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.HEADER)
            addView(headerRow, LinearLayout.LayoutParams(MP, WC))
            addView(View(this@MainActivity).apply { setBackgroundColor(ui.withAlpha(NEON, 130)) },
                LinearLayout.LayoutParams(MP, ui.dp(1)))
            addView(View(this@MainActivity).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(ui.withAlpha(NEON, 55), Color.TRANSPARENT))
            }, LinearLayout.LayoutParams(MP, ui.dp(6)))
        }

        val uiLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.TRANSPARENT)
            addView(header, LinearLayout.LayoutParams(MP, WC))
            addView(scroller, LinearLayout.LayoutParams(MP, 0, 1f))
        }

        rain = MatrixRain(this)
        rain.setRain(rainOn)

        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Palette.BG)
            addView(rain, FrameLayout.LayoutParams(MP, MP))
            addView(uiLayer, FrameLayout.LayoutParams(MP, MP))
            addView(CrtOverlay(this@MainActivity), FrameLayout.LayoutParams(MP, MP))
        })

        if (savedInstanceState != null) restore(savedInstanceState)
        paintRainKey()
    }

    override fun onResume() {
        super.onResume()
        rain.start()
        render()
    }

    override fun onPause() {
        super.onPause()
        commit()
        rain.stop()
        timer.removeCallbacksAndMessages(null)
    }

    private fun current(): Screen = stack[stack.size - 1]
    private fun sheetOf(s: Screen): Sheet = SHEETS[s.sheet.coerceIn(0, SHEETS.size - 1)]

    private fun commit() {
        if (commits.isEmpty()) return
        for (c in commits) c()
        commits.clear()
    }

    private fun push(s: Screen) {
        commit()
        current().scrollY = scroller.scrollY
        stack.add(s)
        render()
    }

    private fun replaceTop(s: Screen) {
        commit()
        stack[stack.size - 1] = s
        render()
    }

    private fun goBack() {
        commit()
        if (stack.size > 1) {
            stack.removeAt(stack.size - 1)
            render()
        }
    }

    private fun goHome() {
        commit()
        stack.clear()
        stack.add(Screen(HUB))
        render()
    }

    override fun onBackPressed() {
        if (stack.size > 1) { goBack(); return }
        val now = System.currentTimeMillis()
        if (now - lastBackPress < EXIT_WINDOW_MS) {
            lastBackPress = 0L
            moveTaskToBack(true)
        } else {
            lastBackPress = now
            toast("Нажмите «Назад» ещё раз, чтобы свернуть приложение")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        commit()
        val s = current()
        outState.putInt("kind", s.kind)
        outState.putInt("sheet", s.sheet)
        outState.putInt("table", s.table)
        outState.putInt("row", s.row)
        outState.putIntArray("quiz", s.quiz.toIntArray())
        outState.putInt("index", s.index)
        outState.putBoolean("revealed", s.revealed)
        outState.putInt("scroll", scroller.scrollY)
    }

    private fun restore(b: Bundle) {
        stack.clear()
        stack.add(Screen(HUB))
        val kind = b.getInt("kind", HUB)
        if (kind == DATA) { stack.add(Screen(DATA)); return }

        val sh = b.getInt("sheet", 0).coerceIn(0, SHEETS.size - 1)
        val tables = SHEETS[sh].tables
        val tb = b.getInt("table", 0).coerceIn(0, (tables.size - 1).coerceAtLeast(0))
        val rw = b.getInt("row", 0)

        if (kind != HUB) stack.add(Screen(SHEET, sh))
        if ((kind == TABLE || kind == QUIZ) && tables.isNotEmpty()) stack.add(Screen(TABLE, sh, tb))
        if (kind == QUIZ && tables.isNotEmpty()) {
            val q = b.getIntArray("quiz")?.toList() ?: emptyList()
            if (q.isNotEmpty()) {
                stack.add(Screen(QUIZ, sh, tb, 0, q,
                    b.getInt("index", 0).coerceIn(0, q.size - 1),
                    b.getBoolean("revealed", false)))
            }
        }
        if (kind == ED_SHEET || kind == ED_TABLE || kind == ED_ROW) stack.add(Screen(ED_SHEET, sh))
        if ((kind == ED_TABLE || kind == ED_ROW) && tables.isNotEmpty()) stack.add(Screen(ED_TABLE, sh, tb))
        if (kind == ED_ROW && tables.isNotEmpty() && rw in tables[tb].rows.indices) {
            stack.add(Screen(ED_ROW, sh, tb, rw))
        }
        current().scrollY = b.getInt("scroll", 0)
    }

    private fun toggleRain() {
        rainOn = !rainOn
        getSharedPreferences("navaguna", MODE_PRIVATE).edit().putBoolean(RAIN_KEY, rainOn).apply()
        rain.setRain(rainOn)
        paintRainKey()
        toast(if (rainOn) "ДОЖДЬ КОДА: ВКЛ" else "РЕЖИМ ПОКОЯ: дождь выключен")
    }

    private fun paintRainKey() {
        val c = if (rainOn) CYAN else DIM
        rainKey.text = if (rainOn) "◉ ДОЖДЬ" else "◎ ПОКОЙ"
        rainKey.setTextColor(c)
        rainKey.background = RippleDrawable(ColorStateList.valueOf(ui.withAlpha(c, 60)),
            ui.stroke(ui.withAlpha(c, 110), Color.TRANSPARENT, 3f), null)
    }

    private fun togglePrintInk() {
        printMono = !printMono
        getSharedPreferences("navaguna", MODE_PRIVATE).edit()
            .putString(PRINT_INK_KEY, if (printMono) "mono" else "color").apply()
        render()
    }

    private fun printSheet(sheet: Int) {
        val sh = sheetOf(Screen(SHEET, sheet))
        val html = buildHtml(sh, null, printMono)
        printHtml(html, sh.title.ifEmpty { "Раздел" }, printMono)
    }

    private fun printTable(sheet: Int, table: Int) {
        val sh = sheetOf(Screen(SHEET, sheet))
        if (table !in sh.tables.indices) return
        val html = buildHtml(sh, table, printMono)
        printHtml(html, sh.tables[table].title.ifEmpty { "Таблица" }, printMono)
    }

    private fun printHtml(html: String, jobName: String, mono: Boolean) {
        val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
        val wv = WebView(this)
        printWebView = wv
        wv.setBackgroundColor(Color.WHITE)
        wv.settings.defaultTextEncodingName = "utf-8"
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                try {
                    val adapter = view!!.createPrintDocumentAdapter(jobName)
                    val pi = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .setColorMode(
                            if (mono) PrintAttributes.COLOR_MODE_MONOCHROME
                            else PrintAttributes.COLOR_MODE_COLOR)
                        .build()
                    pm.print(jobName, adapter, pi)
                } catch (e: Exception) {
                    toast("Не удалось открыть печать: " + e.message)
                }
            }
        }
        wv.loadDataWithBaseURL(null, html, "text/html; charset=utf-8", "utf-8", null)
        toast("Готовлю документ…")
    }

    private fun buildHtml(sheet: Sheet, onlyTable: Int?, mono: Boolean): String {
        val fg = if (mono) "#000000" else "#1A1A1A"
        val accent = if (mono) "#000000" else "#5C3A14"
        val accent2 = if (mono) "#000000" else "#8A5A22"
        val border = if (mono) "#BBBBBB" else "#D8CDB4"
        val rule = if (mono) "#000000" else "#5C3A14"
        val dim = if (mono) "#333333" else "#5A5045"
        val note = if (mono) "#666666" else "#C8791A"

        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;")

        val sb = StringBuilder()
        sb.append("""<!DOCTYPE html><html><head><meta charset="utf-8">
<title>${esc(sheet.title)}</title>
<style>
@page { margin: 14mm; }
* { background: transparent !important; box-shadow: none !important;
    -webkit-print-color-adjust: economy; print-color-adjust: economy; }
html, body { background: #FFFFFF !important; }
body { color:$fg; font-family:'Noto Sans','Roboto','DejaVu Sans',sans-serif;
       font-size:10.5pt; line-height:1.4; margin:0; padding:0; }
h1 { color:$accent; font-size:17pt; margin:0 0 2mm 0;
     border-bottom:0.3mm solid $rule; padding-bottom:1.5mm; }
h2 { color:$accent2; font-size:13pt; margin:6mm 0 2mm 0;
     border-bottom:0.2mm solid $border; padding-bottom:1mm; }
.tag { color:$dim; font-size:9pt; letter-spacing:0.08em; }
.sub { color:$fg; font-size:11pt; margin-bottom:2mm; }
.card { border:0.2mm solid $border; padding:3mm; margin:2mm 0; page-break-inside:avoid; }
.num { font-weight:bold; font-size:9.5pt;
       font-family:'Noto Sans Mono','Roboto Mono',monospace; }
.rus { color:$dim; font-style:italic; font-size:9.5pt; }
.mean { font-size:10.5pt; }
.note { border-left:0.2mm solid $note; padding-left:5px; margin-top:1.5mm;
        color:$dim; font-size:9.5pt; }
.formula { color:$accent; font-size:10.5pt; margin:3mm 0; font-style:italic;
           font-family:'Noto Sans Mono','Roboto Mono',monospace; }
table { width:100%; border-collapse:collapse; margin:2mm 0; font-size:10pt; }
th { color:$accent; text-align:left; padding:1.5mm 2mm; font-size:9.5pt;
     border-bottom:0.3mm solid $rule; }
td { border-bottom:0.15mm solid $border; padding:1.8mm 2mm; vertical-align:top; }
tr { page-break-inside:avoid; }
.pali { color:$accent; font-weight:bold;
        font-family:'Noto Sans Mono','Roboto Mono',monospace; }
.footer { margin-top:6mm; padding-top:1.5mm; border-top:0.15mm solid $border;
          color:$dim; font-size:8pt; text-align:center; }
</style></head><body>
""")

        sb.append("<div class='tag'>// ${esc(sheet.tag)}</div>\n")
        sb.append("<h1>${esc(sheet.title)}</h1>\n")
        if (sheet.subtitle.isNotEmpty()) {
            sb.append("<div class='sub'>").append(esc(sheet.subtitle)).append("</div>\n")
        }
        if (sheet.formula.isNotEmpty()) {
            sb.append("<div class='formula'>").append(esc(sheet.formula)).append("</div>\n")
        }

        val tables = if (onlyTable != null && onlyTable in sheet.tables.indices)
            listOf(sheet.tables[onlyTable]) else sheet.tables

        for (t in tables) {
            sb.append("<h2>${esc(t.title)}</h2>\n")
            if (t.source.isNotEmpty()) {
                sb.append("<div class='tag'>${esc(t.source)}</div>\n")
            }

            val hasMean = t.rows.any { it.mean.isNotEmpty() }
            val hasRus = t.rows.any { it.rus.isNotEmpty() }
            val hasNote = t.rows.any { it.note.isNotEmpty() }

            sb.append("<table><tr><th style='width:8%'>№</th><th style='width:30%'>Pāḷi</th>")
            if (hasRus) sb.append("<th style='width:18%'>Передача</th>")
            if (hasMean) sb.append("<th>Значение</th>")
            sb.append("</tr>\n")

            for (r in t.rows) {
                sb.append("<tr><td>")
                if (r.no.isNotEmpty()) sb.append("<span class='num'>").append(esc(r.no)).append("</span>")
                sb.append("</td><td class='pali'>").append(esc(r.pali)).append("</td>")
                if (hasRus) {
                    sb.append("<td class='rus'>").append(esc(r.rus)).append("</td>")
                }
                if (hasMean) {
                    sb.append("<td><div class='mean'>").append(esc(r.mean)).append("</div>")
                    if (hasNote && r.note.isNotEmpty()) {
                        sb.append("<div class='note'>").append(esc(r.note)).append("</div>")
                    }
                    sb.append("</td>")
                } else if (hasNote && r.note.isNotEmpty()) {
                    sb.append("<td><div class='note'>").append(esc(r.note)).append("</div></td>")
                }
                sb.append("</tr>\n")
            }
            sb.append("</table>\n")
        }

        if (onlyTable == null && sheet.notes.isNotEmpty()) {
            sb.append("<h2>Примечания</h2>\n")
            sb.append("<div class='card'>")
            for (n in sheet.notes) {
                sb.append("<div style='margin-bottom:1.5mm'>› ").append(esc(n)).append("</div>")
            }
            sb.append("</div>\n")
        }

        sb.append("<div class='footer'>Dhamma Archive · ${esc(sheet.title)} · ")
            .append(if (mono) "экономная печать · ч/б" else "печать с акцентами · белый фон")
            .append("</div>")
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun render() {
        commit()
        timer.removeCallbacksAndMessages(null)
        val s = current()
        val savedScroll = scroller.scrollY
        content.removeAllViews()

        if (s.kind != HUB) hubAnimated = false
        
        when (s.kind) {
            SHEET -> renderSheet(s)
            TABLE -> renderTable(s)
            QUIZ -> renderQuiz(s)
            ED_SHEET -> renderEditSheet(s)
            ED_TABLE -> renderEditTable(s)
            ED_ROW -> renderEditRow(s)
            DATA -> renderData()
            else -> renderHub()
        }

        headerBack.visibility = if (s.kind == HUB) View.INVISIBLE else View.VISIBLE
        headerTitle.text = when (s.kind) {
            SHEET -> ui.cleanTitle(sheetOf(s).title)
            TABLE -> ui.cleanTitle(sheetOf(s).tables[s.table].title)
            QUIZ -> "ПОВТОРЕНИЕ " + ui.pad2(s.index + 1) + "/" + ui.pad2(s.quiz.size)
            ED_SHEET -> "РЕДАКТОР · РАЗДЕЛ"
            ED_TABLE -> "РЕДАКТОР · ТАБЛИЦА"
            ED_ROW -> "РЕДАКТОР · ЗАПИСЬ"
            DATA -> "ДАННЫЕ // JSON"
            else -> "DHAMMA ARCHIVE // РАЗДЕЛЫ"
        }

        val y = if (savedScroll > 0) savedScroll else s.scrollY
        scroller.post { scroller.scrollTo(0, y) }
    }

    private fun renderHub() {
        var tables = 0
        var rows = 0
        for (sh in SHEETS) {
            tables += sh.tables.size
            for (t in sh.tables) rows += t.rows.size
        }

        var reviewedCount = 0
        for (i in SHEETS.indices) if (isReviewed(i)) reviewedCount++

        val currentReviewState = SHEETS.indices.joinToString(",") { if (isReviewed(it)) "1" else "0" }
        lastHubReviewState = currentReviewState

        val shouldAnimate = !hubAnimated
        if (shouldAnimate) hubAnimated = true

        val hero = ui.panel(NEON)
        hero.body.addView(ui.mono("// ТЕРМИНАЛ ПАМЯТИ · OFFLINE", 10.5f, CYAN, spacing = 0.16f))
        gapIn(hero.body, 4)
        hero.body.addView(ui.neon("DHAMMA ARCHIVE", 24f, NEON))
        hero.body.addView(ui.mono("ШПАРГАЛКИ ДЛЯ ЗАУЧИВАНИЯ", 11f, DIM, spacing = 0.1f))
        gapIn(hero.body, 8)
        val motto = ui.mono("", 12f, ui.withAlpha(NEON, 200))
        hero.body.addView(motto)
        hero.body.addView(ui.mono(HUB_MOTTO_RU, 11f, DIM))
        gapIn(hero.body, 10)
        val chips = ui.row()
        chips.addView(ui.chip("РАЗДЕЛОВ " + SHEETS.size, NEON),
            LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
        chips.addView(ui.chip("ТАБЛИЦ $tables", CYAN),
            LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
        chips.addView(ui.chip("СТРОК $rows", MAGENTA),
            LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
        chips.addView(ui.chip("ПОВТОРЕНО $reviewedCount / " + SHEETS.size, NEON),
            LinearLayout.LayoutParams(WC, WC))
        hero.body.addView(chips)
        content.addView(hero.root)
        gap(12)
        
        if (shouldAnimate) {
            typeInto(motto, HUB_MOTTO)
        } else {
            motto.text = HUB_MOTTO
        }

        val tools = ui.row()
        val add = ui.key("+ РАЗДЕЛ", NEON, true)
        add.setOnClickListener { push(Screen(ED_SHEET, Store.newSheet())) }
        val data = ui.key("ДАННЫЕ", CYAN, false)
        data.setOnClickListener { push(Screen(DATA)) }
        tools.addView(add, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        tools.addView(data, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(tools)
        gap(8)

        val resetAll = ui.key("СБРОСИТЬ ВСЕ ОТМЕТКИ", DIM, false)
        resetAll.setOnClickListener {
            if (reviewedCount == 0) { toast("Нет отметок"); return@setOnClickListener }
            confirm("Сбросить все отметки о повторении?") {
                val prefs = getSharedPreferences("navaguna", MODE_PRIVATE)
                val edit = prefs.edit()
                for (i in SHEETS.indices) {
                    edit.remove("reviewed_$i")
                    edit.remove("reviewed_time_$i")
                }
                edit.apply()
                current().scrollY = scroller.scrollY
                render()
            }
        }
        content.addView(resetAll)
        gap(14)

        val intervalPanel = ui.panel(CYAN)
        intervalPanel.body.addView(ui.mono("// ИНТЕРВАЛ ПОВТОРЕНИЯ", 11f, CYAN, bold = true, spacing = 0.12f))
        gapIn(intervalPanel.body, 6)
        
        val toggleRow = ui.row()
        val toggleLabel = ui.mono("Автоматическое снятие галочек", 10f, DIM)
        val toggleBtn = TextView(this).apply {
            text = if (repeatEnabled) "☑ ВКЛ" else "☐ ВЫКЛ"
            textSize = 11f
            setTextColor(if (repeatEnabled) NEON else DIM)
            setShadowLayer(ui.dp(3).toFloat(), 0f, 0f, if (repeatEnabled) NEON else Color.TRANSPARENT)
            gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
            background = RippleDrawable(ColorStateList.valueOf(ui.withAlpha(NEON, 70)),
                ui.stroke(if (repeatEnabled) NEON else DIM, Color.TRANSPARENT, 3f), null)
            setOnClickListener {
                repeatEnabled = !repeatEnabled
                getSharedPreferences("navaguna", MODE_PRIVATE).edit()
                    .putBoolean(REPEAT_ENABLED_KEY, repeatEnabled)
                    .apply()
                render()
            }
        }
        toggleRow.addView(toggleLabel, LinearLayout.LayoutParams(0, WC, 1f))
        toggleRow.addView(toggleBtn, LinearLayout.LayoutParams(WC, WC))
        intervalPanel.body.addView(toggleRow)
        
        if (repeatEnabled) {
            gapIn(intervalPanel.body, 8)
            intervalPanel.body.addView(ui.mono(
                "Галочка снимется автоматически через выбранный срок.",
                10f, DIM))
            gapIn(intervalPanel.body, 8)

            val intervalRow = ui.row()
            intArrayOf(7, 14, 30).forEach { days ->
                val btn = ui.miniKey(
                    "$days дн",
                    if (repeatIntervalDays == days) NEON else CYAN
                )
                btn.setOnClickListener {
                    repeatIntervalDays = days
                    getSharedPreferences("navaguna", MODE_PRIVATE).edit()
                        .putInt(REPEAT_INTERVAL_KEY, days)
                        .apply()
                    render()
                }
                intervalRow.addView(btn, LinearLayout.LayoutParams(0, WC, 1f).apply {
                    rightMargin = ui.dp(4)
                })
            }
            
            val customRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val customLabel = ui.mono("СВОЙ:", 10f, DIM)
            val customInput = ui.input(
                if (repeatIntervalDays !in intArrayOf(7, 14, 30)) repeatIntervalDays.toString() else "",
                "дни",
                1
            ).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                layoutParams = LinearLayout.LayoutParams(0, WC, 1f).apply {
                    leftMargin = ui.dp(6)
                    rightMargin = ui.dp(6)
                }
            }
            customDaysInput = customInput
            val customBtn = ui.miniKey("OK", NEON)
            customBtn.setOnClickListener {
                val days = customInput.text.toString().toIntOrNull()
                if (days != null && days > 0) {
                    repeatIntervalDays = days
                    getSharedPreferences("navaguna", MODE_PRIVATE).edit()
                        .putInt(REPEAT_INTERVAL_KEY, days)
                        .apply()
                    render()
                } else {
                    toast("Введите число больше 0")
                }
            }
            customRow.addView(customLabel)
            customRow.addView(customInput)
            customRow.addView(customBtn)
            
            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            container.addView(intervalRow)
            gapIn(container, 6)
            container.addView(customRow)
            intervalPanel.body.addView(container)
            
            gapIn(intervalPanel.body, 8)
            intervalPanel.body.addView(ui.mono("Сейчас: $repeatIntervalDays дней", 10f, DIM))
        }
        
        content.addView(intervalPanel.root)
        gap(14)

        content.addView(ui.mono("// ВЫБЕРИТЕ РАЗДЕЛ", 10.5f, DIM, spacing = 0.18f))
        gap(8)

        for (i in SHEETS.indices) {
            val sh = SHEETS[i]
            val reviewed = isReviewed(i)
            val p = ui.panel(sh.accent, clickable = true)

            val top = ui.row()
            val numColor = if (reviewed) NEON else sh.accent
            top.addView(ui.mono("[" + ui.pad2(i + 1) + "]", 12f, numColor, bold = true),
                LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(8) })
            top.addView(ui.neon(sh.title, 16f, if (reviewed) NEON else TEXT,
                if (reviewed) NEON else sh.accent), LinearLayout.LayoutParams(0, WC, 1f))

            val toggle = TextView(this).apply {
                text = if (reviewed) "☑" else "☐"
                textSize = 22f
                setTextColor(if (reviewed) NEON else ui.withAlpha(sh.accent, 200))
                setShadowLayer(ui.dp(4).toFloat(), 0f, 0f,
                    if (reviewed) NEON else Color.TRANSPARENT)
                gravity = Gravity.CENTER
                setPadding(ui.dp(6), 0, ui.dp(2), 0)
                setOnClickListener {
                    if (isReviewed(i)) {
                        getSharedPreferences("navaguna", MODE_PRIVATE).edit()
                            .putBoolean("reviewed_$i", false)
                            .remove("reviewed_time_$i")
                            .apply()
                    } else {
                        markReviewed(i)
                    }
                    current().scrollY = scroller.scrollY
                    render()
                }
            }
            top.addView(toggle, LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
            top.addView(ui.mono("", 12f, if (reviewed) NEON else sh.accent),
                LinearLayout.LayoutParams(WC, WC))
            p.body.addView(top)

            if (sh.subtitle.isNotEmpty()) {
                p.body.addView(ui.mono(sh.subtitle, 11.5f,
                    if (reviewed) ui.withAlpha(NEON, 200) else DIM))
            }
            
            val reviewedTime = getSharedPreferences("navaguna", MODE_PRIVATE)
                .getLong("reviewed_time_$i", 0L)
            val timeInfo = if (reviewed && reviewedTime > 0 && repeatEnabled) {
                val daysAgo = ((System.currentTimeMillis() - reviewedTime) / (1000 * 60 * 60 * 24)).toInt()
                " · $daysAgo дн. назад"
            } else ""
            
            p.body.addView(ui.mono(
                (if (Store.isMine(i)) "МОЙ · " else "") + sh.tag +
                    " · ТАБЛИЦ " + sh.tables.size + " · СТРОК " + rowsIn(sh) +
                    (if (reviewed) " · ✓ ПОВТОРЕНО$timeInfo" else ""),
                10f, if (reviewed) ui.withAlpha(NEON, 220) else ui.withAlpha(sh.accent, 200),
                spacing = 0.12f))
            p.root.setOnClickListener { push(Screen(SHEET, i)) }
            content.addView(p.root)
            gap(8)
        }

        gap(4)
        val info = ui.panel(CYAN)
        info.body.addView(ui.mono("// ХРАНИЛИЩЕ", 11f, CYAN, bold = true, spacing = 0.14f))
        gapIn(info.body, 6)
        info.body.addView(ui.mono("› «☐ / ☑» — отметить раздел как повторённый.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› «+ РАЗДЕЛ» — новая шпаргалка.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› «ДАННЫЕ» — JSON по разделам, обмен и печать.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› Печать/сохранение в PDF — на экране раздела и таблицы.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› По умолчанию — режим покоя. Дождь кода включается в шапке.", 12f, DIM))
        content.addView(info.root)
    }

    private fun renderSheet(s: Screen) {
        val sh = sheetOf(s)

        val hero = ui.panel(sh.accent)
        hero.body.addView(ui.mono("// " + sh.tag, 10.5f, sh.accent, spacing = 0.16f))
        gapIn(hero.body, 4)
        hero.body.addView(ui.neon(sh.title, 22f, sh.accent))
        if (sh.subtitle.isNotEmpty()) hero.body.addView(ui.mono(sh.subtitle, 11.5f, DIM))
        if (sh.formula.isNotEmpty()) {
            gapIn(hero.body, 8)
            val f = ui.mono("", 12f, ui.withAlpha(sh.accent, 200))
            hero.body.addView(f)
            typeInto(f, sh.formula)
        }
        gapIn(hero.body, 10)
        val chips = ui.row()
        chips.addView(ui.chip("ТАБЛИЦ " + sh.tables.size, sh.accent),
            LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
        chips.addView(ui.chip("СТРОК " + rowsIn(sh), CYAN), LinearLayout.LayoutParams(WC, WC))
        hero.body.addView(chips)
        content.addView(hero.root)
        gap(10)

        val actionsTop = ui.row()
        if (Store.isMine(s.sheet)) {
            val edit = ui.key("✎ РЕДАКТИРОВАТЬ", AMBER, false)
            edit.setOnClickListener { push(Screen(ED_SHEET, s.sheet)) }
            actionsTop.addView(edit, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        } else {
            val copy = ui.key("МОЯ КОПИЯ", AMBER, false)
            copy.setOnClickListener {
                val i = Store.duplicate(s.sheet)
                toast("Копия создана — её можно менять")
                replaceTop(Screen(SHEET, i))
            }
            actionsTop.addView(copy, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        }
        val printBtn = ui.key("🖨 ПЕЧАТЬ / PDF", CYAN, true)
        printBtn.setOnClickListener { printSheet(s.sheet) }
        actionsTop.addView(printBtn, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(actionsTop)
        gap(12)

        content.addView(ui.mono("// ТАБЛИЦЫ РАЗДЕЛА", 10.5f, DIM, spacing = 0.18f))
        gap(8)

        for (i in sh.tables.indices) {
            val t = sh.tables[i]
            val accent = Palette.ACCENTS[i % Palette.ACCENTS.size]
            val p = ui.panel(accent, clickable = true)
            val top = ui.row()
            top.addView(ui.mono("[" + ui.pad2(i + 1) + "]", 12f, accent, bold = true),
                LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(8) })
            top.addView(ui.mono(ui.cleanTitle(t.title), 14.5f, TEXT, bold = true),
                LinearLayout.LayoutParams(0, WC, 1f))
            top.addView(ui.mono("", 12f, accent), LinearLayout.LayoutParams(WC, WC))
            p.body.addView(top)
            if (t.source.isNotEmpty()) p.body.addView(ui.mono(t.source, 11f, DIM))
            p.body.addView(ui.mono("ЗАПИСЕЙ " + t.rows.size, 10f, ui.withAlpha(accent, 200), spacing = 0.14f))
            p.root.setOnClickListener { push(Screen(TABLE, s.sheet, i)) }
            content.addView(p.root)
            gap(8)
        }

        if (sh.notes.isNotEmpty()) {
            gap(4)
            val notes = ui.panel(AMBER)
            notes.body.addView(ui.mono("// ПРИМЕЧАНИЯ К АРХИВУ", 11f, AMBER, bold = true, spacing = 0.14f))
            gapIn(notes.body, 6)
            for (n in sh.notes) {
                notes.body.addView(ui.mono("› $n", 12f, DIM).apply { setPadding(0, 0, 0, ui.dp(6)) })
            }
            content.addView(notes.root)
        }
    }

    private fun renderTable(s: Screen) {
        val sh = sheetOf(s)
        if (s.table !in sh.tables.indices) { goBack(); return }
        val t = sh.tables[s.table]

        val head = ui.panel(CYAN)
        head.body.addView(ui.mono("// " + sh.tag + " · ТАБЛИЦА " + ui.pad2(s.table + 1),
            10.5f, CYAN, spacing = 0.14f))
        head.body.addView(ui.neon(ui.cleanTitle(t.title), 18f, TEXT, CYAN))
        if (t.source.isNotEmpty()) head.body.addView(ui.mono(t.source, 11f, DIM))
        content.addView(head.root)
        gap(10)

        val actions = ui.row()
        val five = ui.key("СЛУЧАЙНЫЕ ×5", NEON, true)
        five.setOnClickListener { startQuiz(s.sheet, s.table, 5) }
        val all = ui.key("ВСЕ ×" + t.rows.size, CYAN, false)
        all.setOnClickListener { startQuiz(s.sheet, s.table, t.rows.size) }
        actions.addView(five, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        actions.addView(all, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(actions)
        gap(8)

        val printBtn = ui.key("🖨 ПЕЧАТЬ / PDF", CYAN, true)
        printBtn.setOnClickListener { printTable(s.sheet, s.table) }
        content.addView(printBtn)
        gap(14)

        for (i in t.rows.indices) {
            content.addView(rowCard(t.rows[i], Palette.ACCENTS[i % Palette.ACCENTS.size]))
            gap(8)
        }
    }

    private fun rowCard(r: Row, accent: Int): LinearLayout {
        val p = ui.panel(accent)
        val top = ui.row()
        if (r.no.isNotEmpty()) {
            top.addView(ui.mono("[" + ui.pad2(r.no.toIntOrNull() ?: 0) + "]", 12f, accent, bold = true),
                LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(8) })
        }
        top.addView(ui.neon(r.pali, 16f, NEON), LinearLayout.LayoutParams(0, WC, 1f))
        p.body.addView(top)
        if (r.rus.isNotEmpty()) p.body.addView(ui.mono("(" + r.rus + ")", 11.5f, DIM, italic = true))
        if (r.mean.isNotEmpty()) p.body.addView(ui.mono(r.mean, 14.5f, TEXT))
        if (r.note.isNotEmpty()) {
            gapIn(p.body, 6)
            p.body.addView(ui.accentNote(r.note, accent))
        }
        return p.root
    }

    private fun startQuiz(sheet: Int, table: Int, count: Int) {
        val rows = SHEETS[sheet].tables[table].rows
        if (rows.isEmpty()) { toast("В таблице пока нет записей"); return }
        push(Screen(QUIZ, sheet, table, 0,
            rows.indices.shuffled().take(count.coerceIn(1, rows.size)), 0, false))
    }

    private fun renderQuiz(s: Screen) {
        val sh = sheetOf(s)
        if (s.table !in sh.tables.indices) { goBack(); return }
        val table = sh.tables[s.table]
        val rows = table.rows
        if (s.quiz.isEmpty() || s.index !in s.quiz.indices || s.quiz[s.index] !in rows.indices) {
            goBack(); return
        }
        val r = rows[s.quiz[s.index]]
        val listMode = r.mean.isEmpty()

        content.addView(ui.segments(s.index + 1, s.quiz.size), LinearLayout.LayoutParams(MP, ui.dp(6)))
        gap(8)
        content.addView(ui.mono("// ЗАПРОС " + ui.pad2(s.index + 1) + " / " + ui.pad2(s.quiz.size) +
                " · " + ui.cleanTitle(table.title), 10.5f, CYAN, spacing = 0.12f))
        gap(8)

        val q = ui.panel(NEON)
        var answerView: TextView? = null

        if (listMode) {
            q.body.addView(ui.neon(ui.cleanTitle(table.title), 20f, NEON))
            q.body.addView(ui.mono("ПУНКТ " + ui.pad2(r.no.toIntOrNull() ?: (s.quiz[s.index] + 1)),
                12f, DIM, spacing = 0.14f))
            gapIn(q.body, 10)
            if (s.revealed) {
                answerView = ui.neon(r.pali, 18f, TEXT, NEON)
                q.body.addView(answerView)
                if (r.note.isNotEmpty()) {
                    gapIn(q.body, 6)
                    q.body.addView(ui.accentNote(r.note, CYAN))
                }
            } else {
                q.body.addView(ui.mono("// вспомните этот пункт, затем расшифруйте запись", 12.5f, DIM))
            }
        } else {
            q.body.addView(ui.neon(r.pali, 22f, NEON))
            if (r.rus.isNotEmpty()) q.body.addView(ui.mono("(" + r.rus + ")", 12f, DIM, italic = true))
            gapIn(q.body, 10)
            if (s.revealed) {
                answerView = ui.neon(r.mean, 17f, TEXT, NEON)
                q.body.addView(answerView)
                if (r.note.isNotEmpty()) {
                    gapIn(q.body, 6)
                    q.body.addView(ui.accentNote(r.note, CYAN))
                }
            } else {
                q.body.addView(ui.mono("// вспомните значение, затем расшифруйте запись", 12.5f, DIM))
            }
        }
        content.addView(q.root)
        gap(12)

        if (s.revealed) {
            if (animateReveal && answerView != null) decode(answerView, if (listMode) r.pali else r.mean)
            val last = s.index + 1 >= s.quiz.size
            val next = ui.key(if (last) "ЗАВЕРШИТЬ ✔" else "ДАЛЬШЕ ▶", NEON, true)
            next.setOnClickListener {
                if (last) goBack()
                else replaceTop(s.copy(index = s.index + 1, revealed = false, scrollY = 0))
            }
            content.addView(next)
        } else {
            val show = ui.key("РАСШИФРОВАТЬ ▓", NEON, true)
            show.setOnClickListener {
                animateReveal = true
                replaceTop(s.copy(revealed = true))
            }
            content.addView(show)
        }
        animateReveal = false

        gap(8)
        val back = ui.key("◀ К ТАБЛИЦЕ", MAGENTA, false)
        back.setOnClickListener { goBack() }
        content.addView(back)
    }

    private fun renderEditSheet(s: Screen) {
        if (!Store.isMine(s.sheet)) { goHome(); return }
        val idx = s.sheet
        val sh = SHEETS[idx]
        var accent = sh.accent

        val p = ui.panel(AMBER)
        p.body.addView(ui.mono("// РЕДАКТОР РАЗДЕЛА · сохраняется само", 10.5f, AMBER, spacing = 0.14f))
        gapIn(p.body, 8)
        val title = field(p.body, "НАЗВАНИЕ", sh.title, "Например: Абхидхаматтха-сангаха")
        val subtitle = field(p.body, "ПОДЗАГОЛОВОК", sh.subtitle, "Короткое описание")
        val tag = field(p.body, "ЯРЛЫК", sh.tag, "Например: АБХИДХАММА")
        val formula = field(p.body, "СТРОКА ДЛЯ ПЕЧАТИ", sh.formula, "Палийская строка или пусто", 2)
        val notes = field(p.body, "ПРИМЕЧАНИЯ (по одному в строке)",
            sh.notes.joinToString("\n"), "Каждая строка — отдельное примечание", 3)

        p.body.addView(ui.mono("ЦВЕТ РАЗДЕЛА", 10f, DIM, spacing = 0.14f))
        val swatches = mutableListOf<View>()
        val sw = ui.row().apply { setPadding(0, ui.dp(4), 0, ui.dp(4)) }
        for (c in Palette.ACCENTS) {
            val v = View(this)
            v.setOnClickListener {
                accent = c
                paintSwatches(swatches, accent)
            }
            sw.addView(v, LinearLayout.LayoutParams(ui.dp(38), ui.dp(28)).apply { rightMargin = ui.dp(6) })
            swatches.add(v)
        }
        paintSwatches(swatches, accent)
        p.body.addView(sw)
        content.addView(p.root)
        gap(12)

        commits.add {
            val t = title.text.toString().trim()
            Store.updateSheet(idx) { old ->
                old.copy(
                    title = if (t.isEmpty()) "Без названия" else t,
                    subtitle = subtitle.text.toString().trim(),
                    tag = tag.text.toString().trim(),
                    formula = formula.text.toString().trim(),
                    accent = accent,
                    notes = notes.text.toString().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                )
            }
        }

        val done = ui.key("ГОТОВО ✔", NEON, true)
        done.setOnClickListener { goBack() }
        content.addView(done)
        gap(14)

        content.addView(ui.mono("// ТАБЛИЦЫ · " + sh.tables.size, 10.5f, DIM, spacing = 0.18f))
        gap(8)

        for (i in sh.tables.indices) {
            val t = sh.tables[i]
            val a = Palette.ACCENTS[i % Palette.ACCENTS.size]
            val card = ui.panel(a)
            card.body.addView(ui.neon("[" + ui.pad2(i + 1) + "] " + ui.cleanTitle(t.title), 15f, TEXT, a))
            card.body.addView(ui.mono("ЗАПИСЕЙ " + t.rows.size, 10.5f, DIM, spacing = 0.12f))
            gapIn(card.body, 8)
            val bar = ui.row()
            val open = ui.miniKey("✎ ОТКРЫТЬ", a)
            open.setOnClickListener { push(Screen(ED_TABLE, idx, i)) }
            val up = ui.miniKey("▲", DIM)
            up.setOnClickListener { commit(); Store.moveTable(idx, i, -1); render() }
            val down = ui.miniKey("▼", DIM)
            down.setOnClickListener { commit(); Store.moveTable(idx, i, 1); render() }
            val del = ui.miniKey("✕", MAGENTA)
            del.setOnClickListener {
                confirm("Удалить таблицу «" + t.title + "»?") {
                    commit(); Store.removeTable(idx, i); render()
                }
            }
            bar.addView(open, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
            bar.addView(up, LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
            bar.addView(down, LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
            bar.addView(del, LinearLayout.LayoutParams(WC, WC))
            card.body.addView(bar)
            content.addView(card.root)
            gap(8)
        }

        val addTable = ui.key("+ ТАБЛИЦА", CYAN, true)
        addTable.setOnClickListener {
            commit()
            val i = Store.addTable(idx, "Новая таблица")
            if (i >= 0) push(Screen(ED_TABLE, idx, i))
        }
        content.addView(addTable)
        gap(16)

        val delSheet = ui.key("УДАЛИТЬ РАЗДЕЛ", MAGENTA, false)
        delSheet.setOnClickListener {
            confirm("Удалить раздел «" + sh.title + "»?") {
                commits.clear()
                Store.removeSheet(idx)
                goHome()
            }
        }
        content.addView(delSheet)
    }

    private fun renderEditTable(s: Screen) {
        if (!Store.isMine(s.sheet)) { goHome(); return }
        val sh = SHEETS[s.sheet]
        if (s.table !in sh.tables.indices) { goBack(); return }
        val idx = s.sheet
        val ti = s.table
        val t = sh.tables[ti]

        val p = ui.panel(CYAN)
        p.body.addView(ui.mono("// РЕДАКТОР ТАБЛИЦЫ · сохраняется само", 10.5f, CYAN, spacing = 0.14f))
        gapIn(p.body, 8)
        val title = field(p.body, "НАЗВАНИЕ ТАБЛИЦЫ", t.title, "Например: Пять ниварана")
        val source = field(p.body, "ИСТОЧНИК / ПОДПИСЬ", t.source, "Сутта, глава, пояснение")
        content.addView(p.root)
        gap(12)

        commits.add {
            val x = title.text.toString().trim()
            Store.updateTable(idx, ti) { old ->
                old.copy(title = if (x.isEmpty()) "Таблица" else x, source = source.text.toString().trim())
            }
        }

        val done = ui.key("ГОТОВО ✔", NEON, true)
        done.setOnClickListener { goBack() }
        content.addView(done)
        gap(14)

        content.addView(ui.mono("// ЗАПИСИ · " + t.rows.size, 10.5f, DIM, spacing = 0.18f))
        gap(8)

        for (i in t.rows.indices) {
            val r = t.rows[i]
            val a = Palette.ACCENTS[i % Palette.ACCENTS.size]
            val card = ui.panel(a)
            val head = if (r.pali.isEmpty()) "(пустая запись)" else r.pali
            card.body.addView(ui.neon("[" + ui.pad2(i + 1) + "] " + head, 15f, TEXT, a))
            val preview = if (r.mean.isEmpty()) "— пункт списка —" else r.mean
            card.body.addView(ui.mono(short(preview, 90), 11.5f, DIM))
            gapIn(card.body, 8)
            val bar = ui.row()
            val open = ui.miniKey("✎ ПРАВИТЬ", a)
            open.setOnClickListener { push(Screen(ED_ROW, idx, ti, i)) }
            val up = ui.miniKey("▲", DIM)
            up.setOnClickListener { commit(); Store.moveRow(idx, ti, i, -1); render() }
            val down = ui.miniKey("▼", DIM)
            down.setOnClickListener { commit(); Store.moveRow(idx, ti, i, 1); render() }
            val del = ui.miniKey("✕", MAGENTA)
            del.setOnClickListener {
                confirm("Удалить запись «" + head + "»?") {
                    commit(); Store.removeRow(idx, ti, i); render()
                }
            }
            bar.addView(open, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
            bar.addView(up, LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
            bar.addView(down, LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(6) })
            bar.addView(del, LinearLayout.LayoutParams(WC, WC))
            card.body.addView(bar)
            content.addView(card.root)
            gap(8)
        }

        val addRow = ui.key("+ ЗАПИСЬ", CYAN, true)
        addRow.setOnClickListener {
            commit()
            val i = Store.addRow(idx, ti)
            if (i >= 0) push(Screen(ED_ROW, idx, ti, i))
        }
        content.addView(addRow)
        gap(16)

        val delTable = ui.key("УДАЛИТЬ ТАБЛИЦУ", MAGENTA, false)
        delTable.setOnClickListener {
            confirm("Удалить таблицу «" + t.title + "»?") {
                commits.clear()
                Store.removeTable(idx, ti)
                goBack()
            }
        }
        content.addView(delTable)
    }

    // ============================================================
    //  РЕДАКТОР ЗАПИСИ
    // ============================================================
    private fun renderEditRow(s: Screen) {
        if (!Store.isMine(s.sheet)) { goHome(); return }
        val sh = SHEETS[s.sheet]
        if (s.table !in sh.tables.indices) { goBack(); return }
        val rows = sh.tables[s.table].rows
        if (s.row !in rows.indices) { goBack(); return }
        val idx = s.sheet
        val ti = s.table
        val ri = s.row
        val r = rows[ri]

        val p = ui.panel(NEON)
        p.body.addView(ui.mono("// ЗАПИСЬ " + ui.pad2(ri + 1) + " · сохраняется само", 10.5f, NEON, spacing = 0.14f))
        gapIn(p.body, 8)
        val no = field(p.body, "НОМЕР", r.no, "1, 2, 3… или пусто")
        val pali = field(p.body, "ТЕРМИН / ПУНКТ", r.pali, "Mettā или текст пункта")
        val rus = field(p.body, "РУССКАЯ ПЕРЕДАЧА", r.rus, "метта (можно пусто)")
        val mean = field(p.body, "ЗНАЧЕНИЕ / ПЕРЕВОД", r.mean, "Пусто = пункт списка", 2)
        val note = field(p.body, "ПОЯСНЕНИЕ", r.note, "Комментарий, ссылка на сутту", 3)
        content.addView(p.root)
        gap(10)

        commits.add {
            Store.updateRow(idx, ti, ri) { old ->
                old.copy(
                    no = no.text.toString().trim(),
                    pali = pali.text.toString().trim(),
                    rus = rus.text.toString().trim(),
                    mean = mean.text.toString().trim(),
                    note = note.text.toString().trim()
                )
            }
        }

        val hint = ui.panel(CYAN)
        hint.body.addView(ui.mono("// ПОДСКАЗКА", 10.5f, CYAN, spacing = 0.14f))
        gapIn(hint.body, 4)
        hint.body.addView(ui.mono(
            "› Если ЗНАЧЕНИЕ пустое — это пункт списка: в повторении вопросом станет название таблицы и номер пункта.",
            12f, DIM))
        content.addView(hint.root)
        gap(12)

        val done = ui.key("ГОТОВО ✔", NEON, true)
        done.setOnClickListener { goBack() }
        content.addView(done)
        gap(8)

        val del = ui.key("УДАЛИТЬ ЗАПИСЬ", MAGENTA, false)
        del.setOnClickListener {
            confirm("Удалить эту запись?") {
                commits.clear()
                Store.removeRow(idx, ti, ri)
                goBack()
            }
        }
        content.addView(del)
    }

    // ============================================================
    //  ДАННЫЕ: СПИСОК РАЗДЕЛОВ + ОБМЕН
    // ============================================================
    private fun renderData() {
        val head = ui.panel(CYAN)
        head.body.addView(ui.mono("// МОИ РАЗДЕЛЫ · " + Store.myCount, 10.5f, CYAN, spacing = 0.16f))
        gapIn(head.body, 6)
        head.body.addView(ui.mono("› «ОТКРЫТЬ JSON» — текст только этого раздела.", 12f, DIM))
        head.body.addView(ui.mono("", 12f, DIM))
        head.body.addView(ui.mono("Файл резервной копии:", 11f, DIM))
        head.body.addView(ui.mono(Store.backupFile().absolutePath, 10f, ui.withAlpha(NEON, 200)))
        content.addView(head.root)
        gap(12)

        val hubBtn = ui.key("СКАЧАТЬ ШПАРГАЛКИ С GITHUB", VIOLET, true)
        hubBtn.setOnClickListener {
            startActivity(android.content.Intent(this, CatalogActivity::class.java))
        }
        content.addView(hubBtn)
        gap(12)

        if (Store.myCount == 0) {
            val empty = ui.panel(AMBER)
            empty.body.addView(ui.mono("// ПОКА ПУСТО", 11f, AMBER, bold = true, spacing = 0.14f))
            gapIn(empty.body, 4)
            empty.body.addView(ui.mono("Создайте раздел кнопкой «+ РАЗДЕЛ» или скачайте с GitHub.", 12f, DIM))
            content.addView(empty.root)
            gap(12)
        }

        for (i in Store.builtIn.size until Store.all.size) {
            val sh = Store.all[i]
            val open = dataOpen == i
            val card = ui.panel(sh.accent)

            val top = ui.row()
            top.addView(ui.mono(if (open) "▾" else "▸", 14f, sh.accent, bold = true),
                LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(8) })
            top.addView(ui.neon(sh.title, 15f, TEXT, sh.accent), LinearLayout.LayoutParams(0, WC, 1f))
            top.addView(ui.mono("[" + ui.pad2(i - Store.builtIn.size + 1) + "]", 11f, sh.accent),
                LinearLayout.LayoutParams(WC, WC))
            card.body.addView(top)
            card.body.addView(ui.mono("ТАБЛИЦ " + sh.tables.size + " · СТРОК " + rowsIn(sh),
                10f, DIM, spacing = 0.12f))
            gapIn(card.body, 8)

            val toggle = ui.miniKey(if (open) "СВЕРНУТЬ" else "ОТКРЫТЬ JSON", sh.accent)
            toggle.setOnClickListener {
                dataOpen = if (open) -1 else i
                render()
            }
            card.body.addView(toggle, LinearLayout.LayoutParams(MP, WC))

            if (open) {
                val json = Store.dumpSheet(i)
                gapIn(card.body, 8)
                val view = ui.mono(json, 10f, ui.withAlpha(TEXT, 225))
                view.setTextIsSelectable(true)
                val inner = ScrollView(this)
                inner.isVerticalScrollBarEnabled = true
                inner.addView(view, ViewGroup.LayoutParams(MP, WC))
                ownScroll(inner)
                card.body.addView(inner, LinearLayout.LayoutParams(MP, ui.dp(200)))
                gapIn(card.body, 8)
                val one = ui.row()
                val copyOne = ui.miniKey("КОПИРОВАТЬ", NEON)
                copyOne.setOnClickListener {
                    copyText(json)
                    toast("JSON раздела скопирован")
                }
                val toBox = ui.miniKey("В ПОЛЕ ОБМЕНА", CYAN)
                toBox.setOnClickListener {
                    dataBox?.setText(json)
                    toast("JSON раздела в поле обмена")
                }
                one.addView(copyOne, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
                one.addView(toBox, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
                card.body.addView(one)
            }

            content.addView(card.root)
            gap(8)
        }

        gap(4)
        val p = ui.panel(NEON)
        p.body.addView(ui.mono("// ПОЛЕ ОБМЕНА", 10.5f, NEON, spacing = 0.16f))
        gapIn(p.body, 4)
        p.body.addView(ui.mono("› листается внутри окна — кнопки всегда рядом", 11f, DIM))
        gapIn(p.body, 6)
        val box = ui.input(dataText, "Здесь JSON для копирования или импорта", 4)
        box.setScroller(Scroller(this))
        box.isVerticalScrollBarEnabled = true
        box.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        ownScroll(box)
        dataBox = box
        p.body.addView(box, LinearLayout.LayoutParams(MP, ui.dp(190)))
        content.addView(p.root)
        gap(10)
        commits.add { dataText = box.text.toString() }

        val r1 = ui.row()
        val dumpAll = ui.key("ВЫГРУЗИТЬ ВСЁ", NEON, true)
        dumpAll.setOnClickListener { box.setText(Store.dump()) }
        val copy = ui.key("КОПИРОВАТЬ ПОЛЕ", CYAN, false)
        copy.setOnClickListener {
            copyText(box.text.toString())
            toast("JSON скопирован в буфер")
        }
        r1.addView(dumpAll, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        r1.addView(copy, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(r1)
        gap(8)

        val r2 = ui.row()
        val paste = ui.key("ВСТАВИТЬ", CYAN, false)
        paste.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val txt = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
            if (txt.isEmpty()) toast("Буфер пуст") else box.setText(txt)
        }
        val add = ui.key("ИМПОРТ +", NEON, true)
        add.setOnClickListener {
            try {
                val n = Store.importJson(box.text.toString(), false)
                toast("Добавлено разделов: $n")
                render()
            } catch (e: Exception) {
                toast("Не разобрал JSON: " + e.message)
            }
        }
        r2.addView(paste, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        r2.addView(add, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(r2)
        gap(8)

        val replace = ui.key("ИМПОРТ С ЗАМЕНОЙ ВСЕХ МОИХ", MAGENTA, false)
        replace.setOnClickListener {
            confirm("Заменить все мои разделы текстом из поля?") {
                try {
                    val n = Store.importJson(box.text.toString(), true)
                    toast("Загружено разделов: $n")
                    render()
                } catch (e: Exception) {
                    toast("Не разобрал JSON: " + e.message)
                }
            }
        }
        content.addView(replace)
        gap(14)

        val r3 = ui.row()
        val toFile = ui.key("В ФАЙЛ", AMBER, true)
        toFile.setOnClickListener {
            try {
                val path = Store.writeBackup()
                toast("Сохранено: $path")
            } catch (e: Exception) {
                toast("Не удалось записать файл: " + e.message)
            }
        }
        val fromFile = ui.key("ИЗ ФАЙЛА", AMBER, false)
        fromFile.setOnClickListener {
            val txt = Store.readBackup()
            if (txt.isEmpty()) toast("Файл копии не найден")
            else { box.setText(txt); toast("Копия загружена в поле") }
        }
        r3.addView(toFile, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        r3.addView(fromFile, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(r3)
        gap(14)

        val themeCard = ui.panel(VIOLET)
        themeCard.body.addView(ui.mono("// ПЕЧАТЬ / PDF · ЭКОНОМИЯ ЧЕРНИЛ",
            11f, VIOLET, bold = true, spacing = 0.14f))
        gapIn(themeCard.body, 6)
        themeCard.body.addView(ui.mono("Фон всегда белый, заливок нет.", 12f, DIM))
        themeCard.body.addView(ui.mono(
            "Сейчас: " + if (printMono) "ч/б — минимум чернил" else "цветные заголовки и линии",
            12f, DIM))
        gapIn(themeCard.body, 8)
        val toggleInk = ui.key(
            if (printMono) "ВКЛЮЧИТЬ ЦВЕТНЫЕ АКЦЕНТЫ" else "ВКЛЮЧИТЬ ЭКОНОМНЫЙ Ч/Б", VIOLET, true)
        toggleInk.setOnClickListener { togglePrintInk() }
        themeCard.body.addView(toggleInk)
        content.addView(themeCard.root)
        gap(12)

        val info = ui.panel(AMBER)
        info.body.addView(ui.mono("// КАК ПЕРЕНОСИТЬ", 10.5f, AMBER, spacing = 0.14f))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› Один раздел: ОТКРЫТЬ JSON → КОПИРОВАТЬ.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› Все сразу: ВЫГРУЗИТЬ ВСЁ → КОПИРОВАТЬ ПОЛЕ.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› На другом устройстве: ВСТАВИТЬ → ИМПОРТ +.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› С GitHub: кнопка сверху — каталог готовых шпаргалок.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› В диалоге печати есть пункт «Сохранить как PDF».", 12f, DIM))
        content.addView(info.root)
    }

    // ============================================================
    //  МЕЛКИЕ ПОМОЩНИКИ
    // ============================================================
    private fun ownScroll(v: View) {
        v.setOnTouchListener { view, event ->
            view.parent?.requestDisallowInterceptTouchEvent(true)
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL) {
                view.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }
    }

    private fun field(parent: LinearLayout, label: String, value: String, hint: String, lines: Int = 1): EditText {
        parent.addView(ui.mono(label, 10f, DIM, spacing = 0.14f))
        val e = ui.input(value, hint, lines)
        parent.addView(e, LinearLayout.LayoutParams(MP, WC).apply {
            topMargin = ui.dp(4); bottomMargin = ui.dp(10)
        })
        return e
    }

    private fun rowsIn(sh: Sheet): Int {
        var n = 0
        for (t in sh.tables) n += t.rows.size
        return n
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun isReviewed(sheetIndex: Int): Boolean {
        val prefs = getSharedPreferences("navaguna", MODE_PRIVATE)
        val reviewed = prefs.getBoolean("reviewed_$sheetIndex", false)
        if (!reviewed) return false

        if (isReviewExpired(sheetIndex)) {
            prefs.edit()
                .putBoolean("reviewed_$sheetIndex", false)
                .remove("reviewed_time_$sheetIndex")
                .apply()
            return false
        }

        return true
    }

    private fun setReviewed(sheetIndex: Int, value: Boolean) {
        if (value) {
            markReviewed(sheetIndex)
        } else {
            getSharedPreferences("navaguna", MODE_PRIVATE).edit()
                .putBoolean("reviewed_$sheetIndex", false)
                .remove("reviewed_time_$sheetIndex")
                .apply()
        }
    }

    private fun markReviewed(sheetIndex: Int) {
        getSharedPreferences("navaguna", MODE_PRIVATE).edit()
            .putBoolean("reviewed_$sheetIndex", true)
            .putLong("reviewed_time_$sheetIndex", System.currentTimeMillis())
            .apply()
    }

    private fun isReviewExpired(sheetIndex: Int): Boolean {
        if (!repeatEnabled) return false
        val prefs = getSharedPreferences("navaguna", MODE_PRIVATE)
        val reviewed = prefs.getBoolean("reviewed_$sheetIndex", false)
        if (!reviewed) return false

        val reviewedTime = prefs.getLong("reviewed_time_$sheetIndex", 0L)
        val now = System.currentTimeMillis()
        val daysSince = (now - reviewedTime) / (1000 * 60 * 60 * 24)

        return daysSince >= repeatIntervalDays
    }

    private fun copyText(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("dhamma-sheets", text))
    }

    private fun paintSwatches(list: List<View>, selected: Int) {
        for (i in list.indices) {
            val c = Palette.ACCENTS[i % Palette.ACCENTS.size]
            list[i].background = ui.stroke(
                if (c == selected) Color.WHITE else ui.withAlpha(c, 120), c, 3f)
        }
    }

    private fun confirm(title: String, action: () -> Unit) {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title)
            .setMessage("Действие нельзя отменить.")
            .setPositiveButton("УДАЛИТЬ") { _, _ -> action() }
            .setNegativeButton("ОТМЕНА", null)
            .show()
    }

    private fun short(s: String, n: Int): String = if (s.length > n) s.substring(0, n) + "…" else s

    private fun typeInto(tv: TextView, full: String) {
        var i = 0
        val cursor = "█"
        val r = object : Runnable {
            override fun run() {
                i++
                val shown = full.substring(0, i.coerceAtMost(full.length))
                val sb = SpannableStringBuilder(shown).append(cursor)
                sb.setSpan(
                    ForegroundColorSpan(NEON),
                    shown.length, shown.length + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                tv.text = sb
                if (i < full.length) timer.postDelayed(this, 10) else blink(tv, full)
            }
        }
        timer.postDelayed(r, 220)
    }

    private fun blink(tv: TextView, base: String) {
        var on = true
        val cursor = "█"
        val r = object : Runnable {
            override fun run() {
                on = !on
                val sb = SpannableStringBuilder(base).append(cursor)
                sb.setSpan(
                    ForegroundColorSpan(if (on) NEON else Color.TRANSPARENT),
                    base.length, base.length + 1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                tv.text = sb
                timer.postDelayed(this, 520)
            }
        }
        timer.postDelayed(r, 520)
    }

    private fun decode(tv: TextView, target: String) {
        val pool = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉ0123456789#%&".toCharArray()
        val steps = 11
        var i = 0
        val r = object : Runnable {
            override fun run() {
                i++
                val shown = target.length * i / steps
                val sb = StringBuilder()
                for (k in target.indices) {
                    val ch = target[k]
                    sb.append(if (k < shown || ch == ' ') ch else pool[Random.nextInt(pool.size)])
                }
                tv.text = sb.toString()
                if (i < steps) timer.postDelayed(this, 34) else tv.text = target
            }
        }
        timer.post(r)
    }

    private fun gap(h: Int) = ui.gapIn(content, h)
    private fun gapIn(parent: LinearLayout, h: Int) = ui.gapIn(parent, h)
}