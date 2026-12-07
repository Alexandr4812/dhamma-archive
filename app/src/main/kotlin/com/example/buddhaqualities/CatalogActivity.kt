package com.example.buddhaqualities

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class CatalogActivity : Activity() {

    private val ui = Ui(this)
    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private val NEON = Palette.NEON
    private val CYAN = Palette.CYAN
    private val AMBER = Palette.AMBER
    private val MAGENTA = Palette.MAGENTA
    private val TEXT = Palette.TEXT
    private val DIM = Palette.DIM

    private lateinit var content: LinearLayout
    private lateinit var scroller: ScrollView

    private var entries: List<CatalogEntry> = emptyList()
    private var status = "Загружаю список…"
    private var loading = true
    private var busy = false
    private val done = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(30))
        }
        scroller = ScrollView(this).apply {
            setBackgroundColor(Palette.BG)
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(MP, WC))
        }

        val back = TextView(this).apply {
            text = "[◀]"
            textSize = 15f
            setTextColor(NEON)
            gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "GITHUB // ШПАРГАЛКИ"
            textSize = 14f
            setTextColor(TEXT)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Palette.HEADER)
            setPadding(ui.dp(8), ui.dp(12), ui.dp(12), ui.dp(12))
            addView(back, LinearLayout.LayoutParams(ui.dp(44), ui.dp(34)))
            addView(title, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(8) })
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.BG)
            addView(header, LinearLayout.LayoutParams(MP, WC))
            addView(scroller, LinearLayout.LayoutParams(MP, 0, 1f))
        })

        load()
    }

    private fun load() {
        loading = true
        status = "Загружаю список…"
        render()
        Thread {
            try {
                val list = Net.catalog()
                runOnUiThread {
                    entries = list
                    loading = false
                    status = if (list.isEmpty()) "Каталог пуст — добавьте data/index.json" else ""
                    render()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loading = false
                    entries = emptyList()
                    status = "Нет связи или ошибка: " + e.message
                    render()
                }
            }
        }.start()
    }

    private fun download(e: CatalogEntry) {
        if (busy) { toast("Подождите, идёт загрузка"); return }
        busy = true
        status = "Скачиваю: " + e.title
        render()
        Thread {
            try {
                val text = Net.fetch(e.file)
                runOnUiThread {
                    val n = Store.importNew(text)
                    busy = false
                    done.add(e.file)
                    status = ""
                    toast(if (n > 0) "Добавлено разделов: " + n else "Уже есть — ничего не добавлено")
                    render()
                }
            } catch (ex: Exception) {
                runOnUiThread {
                    busy = false
                    status = "Ошибка: " + ex.message
                    toast("Не скачалось: " + ex.message)
                    render()
                }
            }
        }.start()
    }

    private fun downloadAll() {
        if (busy) { toast("Подождите, идёт загрузка"); return }
        if (entries.isEmpty()) { toast("Список пуст"); return }
        busy = true
        status = "Скачиваю все разделы…"
        render()
        Thread {
            var failed = 0
            val ok = mutableListOf<String>()
            for (e in entries) {
                try {
                    ok.add(Net.fetch(e.file))
                } catch (ex: Exception) {
                    failed++
                }
            }
            runOnUiThread {
                var added = 0
                for (text in ok) added += Store.importNew(text)
                for (e in entries) done.add(e.file)
                busy = false
                status = if (failed > 0) "Не скачалось файлов: " + failed else ""
                toast("Добавлено разделов: " + added)
                render()
            }
        }.start()
    }

    private fun render() {
        content.removeAllViews()

        val head = ui.panel(CYAN)
        head.body.addView(ui.mono("// КАТАЛОГ ШПАРГАЛОК", 10.5f, CYAN, spacing = 0.16f))
        gapIn(head.body, 6)
        head.body.addView(ui.mono("› Разделы добавятся в «МОИ» — их можно править.", 12f, DIM))
        head.body.addView(ui.mono(Net.BASE, 9.5f, ui.withAlpha(NEON, 190)))
        if (status.isNotEmpty()) {
            gapIn(head.body, 6)
            head.body.addView(ui.mono(status, 12f, if (loading || busy) CYAN else AMBER))
        }
        content.addView(head.root)
        gap(12)

        val tools = ui.row()
        val all = ui.key(if (busy) "ЗАГРУЗКА…" else "СКАЧАТЬ ВСЕ", NEON, true)
        all.setOnClickListener { downloadAll() }
        val refresh = ui.key("ОБНОВИТЬ", CYAN, false)
        refresh.setOnClickListener { load() }
        tools.addView(all, LinearLayout.LayoutParams(0, WC, 1f).apply { rightMargin = ui.dp(6) })
        tools.addView(refresh, LinearLayout.LayoutParams(0, WC, 1f).apply { leftMargin = ui.dp(6) })
        content.addView(tools)
        gap(14)

        for (i in entries.indices) {
            val e = entries[i]
            val accent = Palette.ACCENTS[i % Palette.ACCENTS.size]
            val card = ui.panel(accent)
            val top = ui.row()
            top.addView(ui.mono("[" + ui.pad2(i + 1) + "]", 12f, accent, bold = true),
                LinearLayout.LayoutParams(WC, WC).apply { rightMargin = ui.dp(8) })
            top.addView(ui.neon(e.title, 16f, TEXT, accent), LinearLayout.LayoutParams(0, WC, 1f))
            if (e.file in done) top.addView(ui.mono("✓", 14f, NEON), LinearLayout.LayoutParams(WC, WC))
            card.body.addView(top)
            if (e.note.isNotEmpty()) card.body.addView(ui.mono(e.note, 11.5f, DIM))
            card.body.addView(ui.mono(e.file, 10f, ui.withAlpha(accent, 190), spacing = 0.1f))
            gapIn(card.body, 8)
            val get = ui.miniKey(if (e.file in done) "СКАЧАТЬ СНОВА" else "СКАЧАТЬ И ДОБАВИТЬ", accent)
            get.setOnClickListener { download(e) }
            card.body.addView(get, LinearLayout.LayoutParams(MP, WC))
            content.addView(card.root)
            gap(8)
        }

        if (!loading && entries.isEmpty()) {
            val empty = ui.panel(AMBER)
            empty.body.addView(ui.mono("// СПИСОК ПУСТ", 11f, AMBER, bold = true, spacing = 0.14f))
            gapIn(empty.body, 4)
            empty.body.addView(ui.mono("Проверьте связь и наличие файла data/index.json в репозитории.", 12f, DIM))
            content.addView(empty.root)
            gap(12)
        }

        val info = ui.panel(MAGENTA)
        info.body.addView(ui.mono("// КАК ПОПОЛНИТЬ КАТАЛОГ", 10.5f, MAGENTA, bold = true, spacing = 0.14f))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› В приложении: ДАННЫЕ → ОТКРЫТЬ JSON → КОПИРОВАТЬ.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› На GitHub: data/имя.json — вставить этот JSON.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› В data/index.json добавить строку с file, title, note.", 12f, DIM))
        gapIn(info.body, 4)
        info.body.addView(ui.mono("› Повторное скачивание не создаёт дублей.", 12f, DIM))
        content.addView(info.root)
    }

    private fun gap(h: Int) = ui.gapIn(content, h)
    private fun gapIn(parent: LinearLayout, h: Int) = ui.gapIn(parent, h)

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}