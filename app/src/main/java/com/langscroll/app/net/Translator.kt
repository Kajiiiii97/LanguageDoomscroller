package com.langscroll.app.net

import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray

/**
 * Line-by-line translation through Google Translate's free web endpoint.
 * Lines are sent newline-separated in a few big requests and split back apart.
 */
object Translator {
    private const val URL = "https://translate.googleapis.com/translate_a/single"
    private const val MAX_CHARS = 3500

    /** Returns one translation per input line, or null if it failed. */
    fun translateLines(lines: List<String>, from: String, to: String = "en"): List<String>? {
        if (lines.isEmpty()) return emptyList()
        val out = ArrayList<String>(lines.size)
        var chunk = ArrayList<String>()
        var size = 0
        for (line in lines) {
            val clean = line.replace('\n', ' ')
            if (size + clean.length + 1 > MAX_CHARS && chunk.isNotEmpty()) {
                out += translateChunk(chunk, from, to) ?: return null
                chunk = ArrayList()
                size = 0
            }
            chunk.add(clean)
            size += clean.length + 1
        }
        if (chunk.isNotEmpty()) out += translateChunk(chunk, from, to) ?: return null
        return out
    }

    private fun translateChunk(lines: List<String>, from: String, to: String): List<String>? {
        val joined = translate(lines.joinToString("\n"), from, to) ?: return null
        val parts = joined.split('\n').map { it.trim() }
        if (parts.size == lines.size) return parts
        // Line breaks got lost somewhere: fall back to one request per line.
        return lines.map { translate(it, from, to)?.trim() ?: return null }
    }

    private fun translate(text: String, from: String, to: String): String? = try {
        val req = Request.Builder()
            .url("$URL?client=gtx&sl=$from&tl=$to&dt=t")
            .header("User-Agent", YtDownloader.USER_AGENT)
            .post(FormBody.Builder().add("q", text).build())
            .build()
        YtDownloader.instance.client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val body = res.body?.string() ?: return null
            val segs = JSONArray(body).getJSONArray(0)
            buildString {
                for (i in 0 until segs.length()) {
                    val seg = segs.optJSONArray(i) ?: continue
                    if (!seg.isNull(0)) append(seg.optString(0))
                }
            }
        }
    } catch (e: Exception) {
        null
    }
}
