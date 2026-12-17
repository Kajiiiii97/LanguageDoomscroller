package com.langscroll.app.data

/** A language you can learn in the app. */
enum class LearnLanguage(
    val code: String,
    val label: String,
    val flag: String,
    val region: String,
    val categories: List<Category>,
) {
    JAPANESE(
        code = "ja",
        label = "Japanese",
        flag = "🇯🇵",
        region = "JP",
        categories = listOf(
            Category("vlog", "Daily life", listOf("日常 vlog", "一人暮らし vlog", "モーニングルーティン", "休日 vlog")),
            Category("food", "Food", listOf("料理 レシピ 簡単", "食べ歩き", "自炊 vlog", "お弁当 作り")),
            Category("travel", "Travel", listOf("日本 旅行 vlog", "東京 散歩", "京都 旅行", "温泉 旅")),
            Category("learn", "Easy Japanese", listOf("Japanese comprehensible input", "やさしい日本語", "日本語 ポッドキャスト 初級", "日本語 聴解 練習")),
            Category("comedy", "Comedy", listOf("漫才", "コント", "お笑い ネタ")),
            Category("news", "News", listOf("ニュース 解説", "NHK ニュース", "時事 解説")),
            Category("games", "Games & Anime", listOf("ゲーム実況", "アニメ 考察", "ゲーム 解説")),
            Category("culture", "Culture & Facts", listOf("雑学", "日本の歴史 解説", "日本文化 解説")),
        ),
    ),
    GERMAN(
        code = "de",
        label = "German",
        flag = "🇩🇪",
        region = "DE",
        categories = listOf(
            Category("vlog", "Alltag", listOf("vlog deutsch alltag", "ein tag in meinem leben", "morgenroutine deutsch")),
            Category("food", "Kochen", listOf("rezept kochen deutsch", "schnelle rezepte", "backen rezept")),
            Category("travel", "Reisen", listOf("reise vlog deutsch", "städtetrip deutschland", "wandern vlog deutsch")),
            Category("learn", "Easy German", listOf("Easy German", "Deutsch lernen comprehensible input", "Super Easy German", "deutsch lernen podcast")),
            Category("comedy", "Comedy", listOf("comedy deutsch", "sketch deutsch", "stand up comedy deutsch")),
            Category("news", "Nachrichten", listOf("tagesschau", "nachrichten erklärt", "logo nachrichten")),
            Category("science", "Wissen", listOf("Terra X", "doku deutsch wissen", "Galileo", "maiLab")),
            Category("games", "Gaming", listOf("let's play deutsch", "gaming deutsch")),
        ),
    );

    /** "Mix" is every category of the language at once. */
    val mix: Category get() = Category(MIX_ID, "Mix", categories.flatMap { it.queries })

    fun category(id: String): Category =
        if (id == MIX_ID) mix else categories.firstOrNull { it.id == id } ?: mix

    val allCategories: List<Category> get() = listOf(mix) + categories

    companion object {
        const val MIX_ID = "mix"
        fun fromCode(code: String?): LearnLanguage = entries.firstOrNull { it.code == code } ?: JAPANESE
    }
}

data class Category(val id: String, val label: String, val queries: List<String>)

enum class SubtitleMode(val label: String, val description: String) {
    TARGET_ONLY("Target only", "Only the language you are learning"),
    DUAL("Dual", "Target language with English underneath"),
    REVEAL("Tap to reveal", "Target language, tap a line to see English"),
    ENGLISH_ONLY("English only", "Only the English translation"),
}

enum class ClipLength(val label: String, val seconds: Int) {
    S30("30 s", 30),
    S60("1 min", 60),
    S120("2 min", 120),
    FULL("Full video", 0),
}
