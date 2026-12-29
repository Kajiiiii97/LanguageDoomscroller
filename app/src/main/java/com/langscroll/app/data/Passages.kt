package com.langscroll.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class LearnLanguage(val code: String, val label: String, val flag: String) {
    JAPANESE("ja", "Japanese", "🇯🇵"),
    GERMAN("de", "German", "🇩🇪");

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: JAPANESE
    }
}

/** CEFR levels. Japanese also shows the roughly matching JLPT level. */
enum class Level(val jlpt: String) {
    A1("N5"), A2("N4"), B1("N3"), B2("N2"), C1("N1");

    fun label(lang: LearnLanguage) = if (lang == LearnLanguage.JAPANESE) "$name · $jlpt" else name
}

/** What a tappable word means. [dictForm] is the base form when it differs from the word as written. */
data class Word(val meaning: String, val dictForm: String?, val dictReading: String?)

/** A piece of a sentence: a tappable [word], or punctuation and spaces when [word] is null. */
data class Token(val text: String, val word: Word?, val reading: String?)

/**
 * One sentence of a passage. [reading] is the kana reading for Japanese sentences with kanji.
 * [tokens] split the text into words; joined together they give back [text].
 */
data class Sentence(
    val text: String,
    val english: String,
    val reading: String?,
    val tokens: List<Token> = listOf(Token(text, null, null)),
)

/** A multiple-choice question. Options are already shuffled; [answer] indexes into them. */
data class Question(
    val text: String,
    val english: String,
    val options: List<String>,
    val answer: Int,
)

data class Passage(
    val id: String,
    val language: LearnLanguage,
    val level: Level,
    val title: String,
    val titleEnglish: String,
    val sentences: List<Sentence>,
    val questions: List<Question>,
)

/** Loads the passages bundled in assets/passages/<lang>.json. */
object PassageLibrary {
    private val cache = HashMap<LearnLanguage, List<Passage>>()

    fun get(context: Context, lang: LearnLanguage): List<Passage> = cache.getOrPut(lang) {
        val raw = context.assets.open("passages/${lang.code}.json").bufferedReader().use { it.readText() }
        parse(raw, lang)
    }

    /**
     * In the JSON the first option of every question is the right one, which keeps the files easy
     * to write. Options are shuffled here, the same way every time for a given passage.
     */
    fun parse(raw: String, lang: LearnLanguage): List<Passage> {
        val arr = JSONArray(raw)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            val rnd = Random(id.hashCode())
            val words = (o.optJSONArray("words") ?: JSONArray()).objects().map {
                Word(it.getString("m"), it.optString("d").ifBlank { null }, it.optString("dr").ifBlank { null })
            }
            Passage(
                id = id,
                language = lang,
                level = Level.valueOf(o.getString("level")),
                title = o.getString("title"),
                titleEnglish = o.optString("title_en"),
                sentences = o.getJSONArray("sentences").objects().map {
                    val text = it.getString("t")
                    val k = it.optJSONArray("k")
                    val tokens = if (k == null) listOf(Token(text, null, null)) else List(k.length()) { i ->
                        val a = k.optJSONArray(i)
                        if (a == null) Token(k.getString(i), null, null)
                        else Token(a.getString(0), words.getOrNull(a.getInt(1)), a.optString(2).ifBlank { null })
                    }
                    Sentence(text, it.getString("e"), it.optString("r").ifBlank { null }, tokens)
                },
                questions = o.getJSONArray("questions").objects().map { q ->
                    val opts = q.getJSONArray("o").let { a -> List(a.length()) { a.getString(it) } }
                    val order = opts.indices.shuffled(rnd)
                    Question(
                        text = q.getString("q"),
                        english = q.optString("e"),
                        options = order.map { opts[it] },
                        answer = order.indexOf(0),
                    )
                },
            )
        }
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
}
