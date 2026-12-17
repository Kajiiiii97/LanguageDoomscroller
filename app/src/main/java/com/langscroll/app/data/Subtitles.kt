package com.langscroll.app.data

import org.json.JSONObject

/** One subtitle line. [english] is filled in by pairing with the translated track. */
data class Cue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val english: String = "",
)

object Subtitles {

    /**
     * Parses YouTube's json3 caption format.
     * Auto-generated tracks come as rolling, overlapping windows, so each cue is cut off
     * where the next one starts.
     */
    fun parseJson3(raw: String?, joinWithoutSpaces: Boolean): List<Cue> {
        if (raw.isNullOrBlank() || !raw.trimStart().startsWith("{")) return emptyList()
        val events = runCatching { JSONObject(raw).optJSONArray("events") }.getOrNull()
            ?: return emptyList()

        val rough = ArrayList<Cue>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            if (ev.optInt("aAppend", 0) == 1) continue
            val segs = ev.optJSONArray("segs") ?: continue
            val sb = StringBuilder()
            for (j in 0 until segs.length()) sb.append(segs.optJSONObject(j)?.optString("utf8").orEmpty())
            val text = clean(sb.toString(), joinWithoutSpaces)
            if (text.isEmpty()) continue
            val start = ev.optLong("tStartMs", 0)
            val dur = ev.optLong("dDurationMs", 2000).coerceAtLeast(300)
            rough.add(Cue(start, start + dur, text))
        }
        rough.sortBy { it.startMs }

        val out = ArrayList<Cue>(rough.size)
        for (i in rough.indices) {
            val c = rough[i]
            val nextStart = rough.getOrNull(i + 1)?.startMs
            val end = if (nextStart != null && nextStart > c.startMs) minOf(c.endMs, nextStart) else c.endMs
            val prev = out.lastOrNull()
            if (prev != null && prev.text == c.text) {
                out[out.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, end))
            } else {
                out.add(c.copy(endMs = end))
            }
        }
        return out
    }

    private val LEADING_PUNCT = Regex("^[。、！？!?.,]+\\s*")
    private val SENTENCE_END = Regex("[。！？!?.…」』）)♪]$")

    /**
     * Auto-generated captions come in fragments that break mid-sentence. Glue neighbours together
     * until a sentence ends, there is a pause, or the line gets long.
     */
    fun mergeSentences(cues: List<Cue>, japanese: Boolean): List<Cue> {
        val maxLen = if (japanese) 45 else 90
        val out = ArrayList<Cue>()
        for (raw in cues) {
            var c = raw
            // Punctuation that belongs to the previous fragment: "。はい" -> prev + "。", "はい"
            val lead = LEADING_PUNCT.find(c.text)?.value
            if (lead != null && out.isNotEmpty()) {
                val p = out.last()
                out[out.lastIndex] = p.copy(text = p.text + lead.trim())
                c = c.copy(text = c.text.substring(lead.length).trim())
                if (c.text.isEmpty()) continue
            }
            val prev = out.lastOrNull()
            val canJoin = prev != null &&
                !SENTENCE_END.containsMatchIn(prev.text) &&
                c.startMs - prev.endMs < 700 &&
                prev.text.length + c.text.length <= maxLen &&
                c.endMs - prev.startMs < 9000
            if (canJoin) {
                val sep = if (japanese) "" else " "
                out[out.lastIndex] = prev!!.copy(endMs = c.endMs, text = prev.text + sep + c.text)
            } else {
                out.add(c)
            }
        }
        return out
    }

    private val VTT_TIME = Regex("""((?:\d+:)?\d{2}:\d{2}\.\d{3})\s+-->\s+((?:\d+:)?\d{2}:\d{2}\.\d{3})""")
    private val VTT_TAG = Regex("<[^>]*>")

    /** Fallback parser for WebVTT, YouTube's other caption format. */
    fun parseVtt(raw: String?, joinWithoutSpaces: Boolean): List<Cue> {
        if (raw.isNullOrBlank() || !raw.trimStart().startsWith("WEBVTT")) return emptyList()
        val out = ArrayList<Cue>()
        val lines = raw.replace("\r", "").split('\n')
        var i = 0
        while (i < lines.size) {
            val m = VTT_TIME.find(lines[i])
            if (m == null) { i++; continue }
            val start = vttMs(m.groupValues[1])
            val end = vttMs(m.groupValues[2])
            i++
            val text = StringBuilder()
            while (i < lines.size && lines[i].isNotBlank()) {
                val line = VTT_TAG.replace(lines[i], "").trim()
                if (line.isNotEmpty()) {
                    if (text.isNotEmpty() && !joinWithoutSpaces) text.append(' ')
                    text.append(line)
                }
                i++
            }
            val t = clean(htmlDecode(text.toString()), joinWithoutSpaces)
            if (t.isNotEmpty()) out.add(Cue(start, end, t))
        }
        // Auto-generated VTT repeats the previous line as the first line of each cue.
        val dedup = ArrayList<Cue>(out.size)
        for (c in out) {
            val prev = dedup.lastOrNull()
            when {
                prev == null -> dedup.add(c)
                c.text == prev.text -> dedup[dedup.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, c.endMs))
                c.endMs - c.startMs < 50 -> Unit
                c.text.startsWith(prev.text) && !joinWithoutSpaces ->
                    dedup.add(c.copy(text = c.text.removePrefix(prev.text).trim()))
                else -> dedup.add(c)
            }
        }
        return dedup.filter { it.text.isNotEmpty() }
    }

    private fun vttMs(s: String): Long {
        val parts = s.split(':')
        val sec = parts.last().toDouble()
        val min = parts[parts.size - 2].toLong()
        val hr = if (parts.size == 3) parts[0].toLong() else 0L
        return ((hr * 3600 + min * 60) * 1000) + (sec * 1000).toLong()
    }

    private fun htmlDecode(s: String) = s
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")

    private fun clean(s: String, joinWithoutSpaces: Boolean): String {
        val joined = if (joinWithoutSpaces) s.replace("\n", "") else s.replace('\n', ' ')
        return joined.replace(Regex("\\s+"), " ").trim()
    }

    /**
     * Attaches English text to each target cue. English cues are matched by time overlap,
     * which works for both YouTube's auto-translation (same timing) and separate English tracks.
     */
    fun pair(target: List<Cue>, english: List<Cue>): List<Cue> {
        if (english.isEmpty()) return target
        return target.map { t ->
            val overlapping = english.filter { e -> overlap(t, e) > 0 }
            val chosen = when {
                overlapping.isEmpty() -> emptyList()
                // English cues that mostly sit inside this line
                else -> overlapping.filter { e ->
                    overlap(t, e) >= (e.endMs - e.startMs) / 2 || overlapping.size == 1
                }.ifEmpty { listOf(overlapping.maxBy { overlap(t, it) }) }
            }
            t.copy(english = chosen.joinToString(" ") { it.text }.trim())
        }
    }

    private fun overlap(a: Cue, b: Cue): Long =
        (minOf(a.endMs, b.endMs) - maxOf(a.startMs, b.startMs)).coerceAtLeast(0)

    /** Index of the cue on screen at [posMs], or the last one that already started. */
    fun indexAt(cues: List<Cue>, posMs: Long): Int {
        if (cues.isEmpty()) return -1
        var lo = 0
        var hi = cues.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (cues[mid].startMs <= posMs) {
                ans = mid; lo = mid + 1
            } else hi = mid - 1
        }
        return ans
    }
}
