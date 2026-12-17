package com.langscroll.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class SavedPhrase(
    val target: String,
    val english: String,
    val videoUrl: String,
    val videoTitle: String,
    val timeMs: Long,
    val language: String,
)

/** Settings and saved data. Backed by SharedPreferences and exposed as Compose state. */
object Prefs {
    private lateinit var sp: SharedPreferences

    var language by mutableStateOf(LearnLanguage.JAPANESE)
        private set
    var categoryId by mutableStateOf(LearnLanguage.MIX_ID)
        private set
    var subtitleMode by mutableStateOf(SubtitleMode.DUAL)
        private set
    var clipLength by mutableStateOf(ClipLength.S60)
        private set
    var allowAutoSubs by mutableStateOf(true)
        private set
    var textScale by mutableStateOf(1f)
        private set

    val saved = mutableStateListOf<SavedPhrase>()
    private val seen = LinkedHashSet<String>()

    fun init(context: Context) {
        sp = context.getSharedPreferences("langscroll", Context.MODE_PRIVATE)
        language = LearnLanguage.fromCode(sp.getString("language", null))
        categoryId = sp.getString("category_${language.code}", LearnLanguage.MIX_ID)!!
        subtitleMode = runCatching { SubtitleMode.valueOf(sp.getString("sub_mode", "")!!) }
            .getOrDefault(SubtitleMode.DUAL)
        clipLength = runCatching { ClipLength.valueOf(sp.getString("clip", "")!!) }
            .getOrDefault(ClipLength.S60)
        allowAutoSubs = sp.getBoolean("auto_subs", true)
        textScale = sp.getFloat("text_scale", 1f)
        seen.addAll(sp.getString("seen", "")!!.split(',').filter { it.isNotBlank() })
        loadSaved()
    }

    fun changeLanguage(l: LearnLanguage) {
        language = l
        categoryId = sp.getString("category_${l.code}", LearnLanguage.MIX_ID)!!
        sp.edit().putString("language", l.code).apply()
    }

    fun changeCategory(id: String) {
        categoryId = id
        sp.edit().putString("category_${language.code}", id).apply()
    }

    fun changeSubtitleMode(m: SubtitleMode) {
        subtitleMode = m
        sp.edit().putString("sub_mode", m.name).apply()
    }

    fun changeClipLength(c: ClipLength) {
        clipLength = c
        sp.edit().putString("clip", c.name).apply()
    }

    fun changeAllowAutoSubs(b: Boolean) {
        allowAutoSubs = b
        sp.edit().putBoolean("auto_subs", b).apply()
    }

    fun changeTextScale(f: Float) {
        textScale = f
        sp.edit().putFloat("text_scale", f).apply()
    }

    // ---- seen videos, so the feed doesn't repeat itself ----

    @Synchronized
    fun isSeen(id: String) = id in seen

    @Synchronized
    fun markSeen(id: String) {
        if (!seen.add(id)) return
        while (seen.size > 3000) seen.remove(seen.first())
        sp.edit().putString("seen", seen.joinToString(",")).apply()
    }

    @Synchronized
    fun clearSeen() {
        seen.clear()
        sp.edit().remove("seen").apply()
    }

    // ---- saved phrases ----

    fun savePhrase(p: SavedPhrase) {
        if (saved.any { it.target == p.target && it.videoUrl == p.videoUrl }) return
        saved.add(0, p)
        persistSaved()
    }

    fun removePhrase(p: SavedPhrase) {
        saved.remove(p)
        persistSaved()
    }

    private fun loadSaved() {
        saved.clear()
        val arr = runCatching { JSONArray(sp.getString("saved", "[]")) }.getOrNull() ?: return
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            saved.add(
                SavedPhrase(
                    o.optString("t"), o.optString("e"), o.optString("u"),
                    o.optString("v"), o.optLong("ms"), o.optString("l"),
                )
            )
        }
    }

    private fun persistSaved() {
        val arr = JSONArray()
        saved.forEach {
            arr.put(
                JSONObject().put("t", it.target).put("e", it.english).put("u", it.videoUrl)
                    .put("v", it.videoTitle).put("ms", it.timeMs).put("l", it.language)
            )
        }
        sp.edit().putString("saved", arr.toString()).apply()
    }
}
