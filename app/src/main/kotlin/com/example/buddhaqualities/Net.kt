package com.example.buddhaqualities

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class CatalogEntry(val file: String, val title: String, val note: String)

object Net {

    const val BASE = "https://raw.githubusercontent.com/Alexandr4812/dhamma-archive/main/data/"

    fun fetch(path: String): String {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.requestMethod = "GET"
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "DhammaArchive")
        try {
            val code = c.responseCode
            if (code != 200) throw Exception("HTTP " + code + " (репозиторий должен быть публичным)")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    fun catalog(): List<CatalogEntry> {
        val arr = JSONObject(fetch("index.json")).optJSONArray("sheets") ?: JSONArray()
        val out = mutableListOf<CatalogEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val f = o.optString("file")
            if (f.isEmpty()) continue
            out.add(CatalogEntry(f, o.optString("title", f), o.optString("note")))
        }
        return out
    }
}