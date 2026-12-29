package com.langscroll.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** A saved sentence, or a saved word when [isWord] is set ([context] is then the sentence it came from). */
data class SavedSentence(
    val text: String,
    val english: String,
    val reading: String?,
    val passageTitle: String,
    val language: String,
    val isWord: Boolean = false,
    val context: String? = null,
) {
    val key get() = (if (isWord) "w:" else "s:") + text
}

/** Flashcard progress for one saved item: Leitner [box] (0 = new or forgotten) and when it is due next. */
data class CardState(val box: Int, val due: Long)

/** Best result on a passage. */
data class Result(val correct: Int, val total: Int)

/** Settings and progress, backed by SharedPreferences and exposed as Compose state. */
object Prefs {
    private lateinit var sp: SharedPreferences

    var language by mutableStateOf(LearnLanguage.JAPANESE)
        private set
    /** null means all levels. */
    var level by mutableStateOf<Level?>(Level.A1)
        private set
    var showEnglish by mutableStateOf(false)
        private set
    var textScale by mutableStateOf(1f)
        private set

    val results = mutableStateMapOf<String, Result>()
    val saved = mutableStateListOf<SavedSentence>()
    val cards = mutableStateMapOf<String, CardState>()

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.getSharedPreferences("langscroll_reading", Context.MODE_PRIVATE)
        language = LearnLanguage.fromCode(sp.getString("language", null))
        level = levelFor(language)
        showEnglish = sp.getBoolean("show_english", false)
        textScale = sp.getFloat("text_scale", 1f)

        runCatching { JSONObject(sp.getString("results", "{}")!!) }.getOrNull()?.let { o ->
            o.keys().forEach { k ->
                val r = o.getJSONArray(k)
                results[k] = Result(r.getInt(0), r.getInt(1))
            }
        }
        runCatching { JSONObject(sp.getString("cards", "{}")!!) }.getOrNull()?.let { o ->
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                cards[k] = CardState(a.getInt(0), a.getLong(1))
            }
        }
        runCatching { JSONArray(sp.getString("saved", "[]")) }.getOrNull()?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                saved.add(
                    SavedSentence(
                        o.optString("t"), o.optString("e"), o.optString("r").ifBlank { null },
                        o.optString("p"), o.optString("l"),
                        o.optBoolean("w"), o.optString("c").ifBlank { null },
                    )
                )
            }
        }
    }

    private fun levelFor(l: LearnLanguage): Level? {
        val v = sp.getString("level_${l.code}", Level.A1.name)
        return if (v == "ALL") null else runCatching { Level.valueOf(v!!) }.getOrDefault(Level.A1)
    }

    fun changeLanguage(l: LearnLanguage) {
        language = l
        level = levelFor(l)
        sp.edit().putString("language", l.code).apply()
    }

    fun changeLevel(l: Level?) {
        level = l
        sp.edit().putString("level_${language.code}", l?.name ?: "ALL").apply()
    }

    fun changeShowEnglish(b: Boolean) {
        showEnglish = b
        sp.edit().putBoolean("show_english", b).apply()
    }

    fun changeTextScale(f: Float) {
        textScale = f
        sp.edit().putFloat("text_scale", f).apply()
    }

    /** Keeps the best score for each passage. */
    fun recordResult(passageId: String, correct: Int, total: Int) {
        val old = results[passageId]
        if (old != null && old.correct >= correct) return
        results[passageId] = Result(correct, total)
        val o = JSONObject()
        results.forEach { (k, v) -> o.put(k, JSONArray().put(v.correct).put(v.total)) }
        sp.edit().putString("results", o.toString()).apply()
    }

    fun resetProgress() {
        results.clear()
        sp.edit().remove("results").apply()
    }

    fun saveSentence(s: SavedSentence) {
        if (saved.any { it.key == s.key }) return
        saved.add(0, s)
        persistSaved()
    }

    fun removeSentence(s: SavedSentence) {
        saved.remove(s)
        persistSaved()
        if (cards.remove(s.key) != null) persistCards()
    }

    /** Days until a card comes back, by box. A card you knew moves up a box; one you didn't starts over. */
    private val intervalsDays = longArrayOf(0, 1, 3, 7, 14, 30, 60)

    fun isDue(s: SavedSentence, now: Long = System.currentTimeMillis()) = (cards[s.key]?.due ?: 0L) <= now

    fun gradeCard(s: SavedSentence, knew: Boolean, now: Long = System.currentTimeMillis()) {
        val old = cards[s.key]?.box ?: 0
        val box = if (knew) (old + 1).coerceAtMost(intervalsDays.size - 1) else 0
        cards[s.key] = CardState(box, now + intervalsDays[box] * 24 * 60 * 60 * 1000)
        persistCards()
    }

    fun resetCards() {
        cards.clear()
        persistCards()
    }

    private fun persistCards() {
        val o = JSONObject()
        cards.forEach { (k, v) -> o.put(k, JSONArray().put(v.box).put(v.due)) }
        sp.edit().putString("cards", o.toString()).apply()
    }

    private fun persistSaved() {
        val arr = JSONArray()
        saved.forEach {
            arr.put(
                JSONObject().put("t", it.text).put("e", it.english).put("r", it.reading ?: "")
                    .put("p", it.passageTitle).put("l", it.language)
                    .put("w", it.isWord).put("c", it.context ?: "")
            )
        }
        sp.edit().putString("saved", arr.toString()).apply()
    }
}
