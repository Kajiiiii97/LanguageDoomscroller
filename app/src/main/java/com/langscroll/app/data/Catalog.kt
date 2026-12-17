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
            Category(
                "vlog", "Daily life",
                channels = listOf("@HikakinTV", "@Hajimesyacho", "@fischers", "@TokaiOnAir"),
                queries = listOf("一人暮らしの日常", "社会人の休日ルーティン", "モーニングルーティン 社会人", "主婦の一日"),
            ),
            Category(
                "food", "Food",
                channels = listOf("@kurashiru", "@kohkentetsukitchen", "@ryuji825"),
                queries = listOf("簡単レシピの作り方", "食べ歩き 商店街", "自炊 一人暮らし 料理"),
            ),
            Category(
                "travel", "Travel",
                channels = emptyList(),
                queries = listOf("京都を散歩してみた", "日本の温泉 ひとり旅", "日帰り旅行 おすすめ", "東京 散歩 下町"),
            ),
            Category(
                "learn", "Easy Japanese",
                channels = listOf("@Onomappu", "@yuyunihongopodcast", "@NihongoConTeppei"),
                queries = listOf("やさしい日本語", "日本語ポッドキャスト", "日本語 聴解 練習"),
            ),
            Category(
                "comedy", "Comedy",
                channels = emptyList(),
                queries = listOf("コント", "漫才 ネタ", "お笑い コント 爆笑"),
            ),
            Category(
                "news", "News",
                channels = listOf("@ANNnewsCH", "@tbsnewsdig", "@ntv_news", "@FNNnewsCH", "@nhk"),
                queries = listOf("ニュース 解説"),
            ),
            Category(
                "games", "Games",
                channels = listOf("@HikakinGames", "@kuzuha"),
                queries = listOf("ゲーム実況 マイクラ", "ゲーム実況 実況プレイ"),
            ),
            Category(
                "culture", "Culture & Facts",
                channels = listOf("@QuizKnock", "@NKTofficial", "@NewsPicks", "@ReHacQ"),
                queries = listOf("歴史解説", "雑学 解説"),
            ),
        ),
    ),
    GERMAN(
        code = "de",
        label = "German",
        flag = "🇩🇪",
        region = "DE",
        categories = listOf(
            Category(
                "vlog", "Alltag",
                channels = listOf("@YKollektiv", "@funk"),
                queries = listOf("vlog deutsch alltag", "ein tag in meinem leben deutsch", "morgenroutine deutsch"),
            ),
            Category(
                "food", "Kochen",
                channels = listOf("@SallysWelt", "@Chefkoch"),
                queries = listOf("rezept kochen einfach", "schnelle rezepte für jeden tag"),
            ),
            Category(
                "travel", "Reisen",
                channels = listOf("@FritzMeinecke"),
                queries = listOf("reise vlog deutsch", "städtetrip deutschland", "wandern in den alpen"),
            ),
            Category(
                "learn", "Easy German",
                channels = listOf("@EasyGerman", "@dwlearngerman"),
                queries = listOf("Deutsch lernen comprehensible input", "deutsch lernen podcast"),
            ),
            Category(
                "comedy", "Comedy",
                channels = listOf("@extra3", "@ZDFMagazinRoyale", "@browserballett"),
                queries = listOf("sketch comedy deutsch"),
            ),
            Category(
                "news", "Nachrichten",
                channels = listOf("@tagesschau", "@dwdeutsch"),
                queries = listOf("nachrichten erklärt"),
            ),
            Category(
                "science", "Wissen",
                channels = listOf("@terraxhistory", "@Simplicissimus", "@MrWissen2go", "@breakingLab", "@Doktorwhatson", "@Wissenswert", "@ArteDE", "@HerrAnwalt"),
                queries = listOf("doku deutsch wissen"),
            ),
            Category(
                "games", "Gaming",
                channels = listOf("@gronkh", "@PietSmiet", "@Paluten", "@Varion"),
                queries = listOf("let's play deutsch"),
            ),
        ),
    );

    /** "Mix" is every category of the language at once. */
    val mix: Category
        get() = Category(MIX_ID, "Mix", categories.flatMap { it.channels }, categories.flatMap { it.queries })

    fun category(id: String): Category =
        if (id == MIX_ID) mix else categories.firstOrNull { it.id == id } ?: mix

    val allCategories: List<Category> get() = listOf(mix) + categories

    companion object {
        const val MIX_ID = "mix"
        fun fromCode(code: String?): LearnLanguage = entries.firstOrNull { it.code == code } ?: JAPANESE
    }
}

/** Where a category's videos come from: channels known to speak the language, plus searches. */
data class Category(
    val id: String,
    val label: String,
    val channels: List<String>,
    val queries: List<String>,
)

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
