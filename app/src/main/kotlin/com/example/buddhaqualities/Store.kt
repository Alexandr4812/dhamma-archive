package com.example.buddhaqualities

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object Store {

    val builtIn: List<Sheet> = listOf(BuddhaQualities.sheet, Brahmaviharas.sheet)

    private val user = mutableListOf<Sheet>()
    private lateinit var app: Context

    val all: List<Sheet> get() = builtIn + user
    val myCount: Int get() = user.size

    fun init(ctx: Context) {
        app = ctx.applicationContext
        load()
    }

    fun isMine(index: Int): Boolean = index >= builtIn.size && index < all.size
    private fun u(index: Int): Int = index - builtIn.size

    private fun inner(): File = File(app.filesDir, "sheets.json")
    fun backupFile(): File = File(app.getExternalFilesDir(null) ?: app.filesDir, "dhamma-sheets.json")

    fun load() {
        user.clear()
        val f = inner()
        if (!f.exists()) return
        try { user.addAll(parse(f.readText())) } catch (e: Exception) { user.clear() }
    }

    fun save() {
        try { inner().writeText(dump()) } catch (e: Exception) { }
    }

    private fun hex(c: Int): String = String.format("#%08X", c)

    private fun color(s: String, def: Int): Int =
        try { Color.parseColor(s) } catch (e: Exception) { def }

    fun dump(): String {
        val arr = JSONArray()
        for (s in user) arr.put(toJson(s))
        return JSONObject().put("sheets", arr).toString(2)
    }

    fun dumpSheet(index: Int): String {
        if (!isMine(index)) return ""
        val arr = JSONArray().put(toJson(user[u(index)]))
        return JSONObject().put("sheets", arr).toString(2)
    }

    fun dumpSelected(indices: List<Int>): String {
        val arr = JSONArray()
        for (i in indices) if (isMine(i)) arr.put(toJson(user[u(i)]))
        return JSONObject().put("sheets", arr).toString(2)
    }

    private fun toJson(s: Sheet): JSONObject {
        val o = JSONObject()
        o.put("id", s.id)
        o.put("title", s.title)
        o.put("subtitle", s.subtitle)
        o.put("tag", s.tag)
        o.put("accent", hex(s.accent))
        o.put("formula", s.formula)
        val ts = JSONArray()
        for (t in s.tables) {
            val to = JSONObject()
            to.put("title", t.title)
            to.put("source", t.source)
            val rs = JSONArray()
            for (r in t.rows) {
                rs.put(JSONObject()
                    .put("no", r.no).put("pali", r.pali).put("rus", r.rus)
                    .put("mean", r.mean).put("note", r.note))
            }
            to.put("rows", rs)
            ts.put(to)
        }
        o.put("tables", ts)
        val ns = JSONArray()
        for (n in s.notes) ns.put(n)
        o.put("notes", ns)
        return o
    }

    fun parse(text: String): List<Sheet> {
        val out = mutableListOf<Sheet>()
        if (text.isBlank()) return out
        val arr = JSONObject(text).optJSONArray("sheets") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tables = mutableListOf<Table>()
            val ts = o.optJSONArray("tables") ?: JSONArray()
            for (j in 0 until ts.length()) {
                val to = ts.optJSONObject(j) ?: continue
                val rows = mutableListOf<Row>()
                val rs = to.optJSONArray("rows") ?: JSONArray()
                for (k in 0 until rs.length()) {
                    val ro = rs.optJSONObject(k) ?: continue
                    rows.add(Row(
                        ro.optString("no"), ro.optString("pali"), ro.optString("rus"),
                        ro.optString("mean"), ro.optString("note")
                    ))
                }
                tables.add(Table(to.optString("title", "Таблица"), to.optString("source"), rows))
            }
            val notes = mutableListOf<String>()
            val ns = o.optJSONArray("notes") ?: JSONArray()
            for (j in 0 until ns.length()) notes.add(ns.optString(j))
            out.add(Sheet(
                id = o.optString("id", "user" + System.currentTimeMillis() + i),
                title = o.optString("title", "Раздел"),
                subtitle = o.optString("subtitle"),
                tag = o.optString("tag", "МОЙ РАЗДЕЛ"),
                accent = color(o.optString("accent"), Palette.CYAN),
                formula = o.optString("formula"),
                tables = tables,
                notes = notes
            ))
        }
        return out
    }

    fun importJson(text: String, replace: Boolean): Int {
        val list = parse(text)
        if (replace) user.clear()
        user.addAll(list)
        save()
        return list.size
    }

    fun importNew(text: String): Int {
        val list = parse(text)
        val ids = all.map { it.id }.toMutableSet()
        val titles = all.map { it.title }.toMutableSet()
        var added = 0
        for (s in list) {
            if (s.id in ids || s.title in titles) continue
            user.add(s)
            ids.add(s.id)
            titles.add(s.title)
            added++
        }
        if (added > 0) save()
        return added
    }

    fun writeBackup(): String {
        val f = backupFile()
        f.writeText(dump())
        return f.absolutePath
    }

    fun readBackup(): String {
        val f = backupFile()
        return if (f.exists()) f.readText() else ""
    }

    fun newSheet(): Int {
        user.add(Sheet(
            id = "user" + System.currentTimeMillis(),
            title = "Новый раздел",
            subtitle = "",
            tag = "МОЙ РАЗДЕЛ",
            accent = Palette.CYAN,
            formula = "",
            tables = emptyList(),
            notes = emptyList()
        ))
        save()
        return all.size - 1
    }

    fun updateSheet(index: Int, f: (Sheet) -> Sheet) {
        if (!isMine(index)) return
        val i = u(index)
        user[i] = f(user[i])
        save()
    }

    fun removeSheet(index: Int) {
        if (!isMine(index)) return
        user.removeAt(u(index))
        save()
    }

    fun duplicate(index: Int): Int {
        if (index !in all.indices) return index
        val s = all[index]
        user.add(s.copy(
            id = "user" + System.currentTimeMillis(),
            title = s.title + " (копия)",
            tag = "МОЙ РАЗДЕЛ"
        ))
        save()
        return all.size - 1
    }

    fun addTable(sheet: Int, title: String): Int {
        if (!isMine(sheet)) return -1
        val i = u(sheet)
        val list = user[i].tables.toMutableList()
        list.add(Table(title, "", emptyList()))
        user[i] = user[i].copy(tables = list)
        save()
        return list.size - 1
    }

    fun updateTable(sheet: Int, table: Int, f: (Table) -> Table) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val list = user[i].tables.toMutableList()
        if (table !in list.indices) return
        list[table] = f(list[table])
        user[i] = user[i].copy(tables = list)
        save()
    }

    fun removeTable(sheet: Int, table: Int) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val list = user[i].tables.toMutableList()
        if (table !in list.indices) return
        list.removeAt(table)
        user[i] = user[i].copy(tables = list)
        save()
    }

    fun moveTable(sheet: Int, table: Int, delta: Int) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val list = user[i].tables.toMutableList()
        val to = table + delta
        if (table !in list.indices || to !in list.indices) return
        val t = list[table]; list[table] = list[to]; list[to] = t
        user[i] = user[i].copy(tables = list)
        save()
    }

    fun addRow(sheet: Int, table: Int): Int {
        if (!isMine(sheet)) return -1
        val i = u(sheet)
        val tables = user[i].tables.toMutableList()
        if (table !in tables.indices) return -1
        val rows = tables[table].rows.toMutableList()
        rows.add(Row((rows.size + 1).toString(), "", "", "", ""))
        tables[table] = tables[table].copy(rows = rows)
        user[i] = user[i].copy(tables = tables)
        save()
        return rows.size - 1
    }

    fun updateRow(sheet: Int, table: Int, row: Int, f: (Row) -> Row) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val tables = user[i].tables.toMutableList()
        if (table !in tables.indices) return
        val rows = tables[table].rows.toMutableList()
        if (row !in rows.indices) return
        rows[row] = f(rows[row])
        tables[table] = tables[table].copy(rows = rows)
        user[i] = user[i].copy(tables = tables)
        save()
    }

    fun removeRow(sheet: Int, table: Int, row: Int) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val tables = user[i].tables.toMutableList()
        if (table !in tables.indices) return
        val rows = tables[table].rows.toMutableList()
        if (row !in rows.indices) return
        rows.removeAt(row)
        tables[table] = tables[table].copy(rows = rows)
        user[i] = user[i].copy(tables = tables)
        save()
    }

    fun moveRow(sheet: Int, table: Int, row: Int, delta: Int) {
        if (!isMine(sheet)) return
        val i = u(sheet)
        val tables = user[i].tables.toMutableList()
        if (table !in tables.indices) return
        val rows = tables[table].rows.toMutableList()
        val to = row + delta
        if (row !in rows.indices || to !in rows.indices) return
        val r = rows[row]; rows[row] = rows[to]; rows[to] = r
        tables[table] = tables[table].copy(rows = rows)
        user[i] = user[i].copy(tables = tables)
        save()
    }
}