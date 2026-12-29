package com.langscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Level
import com.langscroll.app.data.PassageLibrary
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SavedSentence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders reading pages with the real bundled passages, so the layout can be checked without a phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [33])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, lang: LearnLanguage, id: String, answers: List<Int?>, english: Boolean = false, word: Boolean = false, phrase: Int = 0) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Prefs.init(ctx)
        Prefs.changeLanguage(lang)
        Prefs.changeLevel(Level.A1)
        Prefs.changeShowEnglish(english)
        val all = PassageLibrary.get(ctx, lang)
        val passage = all.first { it.id == id }
        // pick the first word in the second sentence that shows a dictionary form, to show the word card
        val pick = if (!word) null else passage.sentences.withIndex().drop(1).firstNotNullOf { (i, s) ->
            s.tokens.indexOfFirst { it.word?.dictForm != null }.takeIf { it >= 0 }?.let { i to it }
        }
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Color.Black)) {
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    TopBar(all, {}, {}, {}, {})
                    PassagePage(passage, answers, {}, Modifier.weight(1f), initialWord = pick,
                        initialPhraseEnd = pick?.let { (si, ti) ->
                            passage.sentences[si].tokens.withIndex().filter { it.value.word != null && it.index >= ti }
                                .map { it.index }.getOrNull(phrase)
                        })
                }
            }
        }
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    @Test fun japaneseFresh() = shot("ja_a1_question", LearnLanguage.JAPANESE, "ja-a1-kazoku", listOf(null, null, null, null))

    @Test fun japaneseAnswered() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = PassageLibrary.get(ctx, LearnLanguage.JAPANESE).first { it.id == "ja-a1-kazoku" }.questions
        // first right, second wrong
        shot("ja_a1_answered", LearnLanguage.JAPANESE, "ja-a1-kazoku", listOf(q[0].answer, (q[1].answer + 1) % 4, null, null))
    }

    @Test fun germanEnglish() = shot("de_b1_english", LearnLanguage.GERMAN, "de-b1-umzug", listOf(null, null, null, null), english = true)

    @Test fun japaneseWord() = shot("ja_b1_word", LearnLanguage.JAPANESE, "ja-b1-hikkoshi", listOf(null, null, null, null), word = true)

    @Test fun germanWord() = shot("de_a2_word", LearnLanguage.GERMAN, "de-a2-urlaub", listOf(null, null, null, null), word = true)

    @Test fun japanesePhrase() = shot("ja_b1_phrase", LearnLanguage.JAPANESE, "ja-b1-hikkoshi", listOf(null, null, null, null), word = true, phrase = 2)

    private fun cards(name: String, flipped: Boolean) {
        Prefs.init(ApplicationProvider.getApplicationContext())
        val deck = listOf(
            SavedSentence("聞く", "to hear; to ask", "きく", "引っ越し", "ja", isWord = true,
                context = "東京は家賃が高いと聞いていたが、実際に部屋を探してみると、想像以上だった。"),
        )
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Color.Black)) {
                FlashcardContent(deck, {}, startFlipped = flipped)
            }
        }
        compose.mainClock.advanceTimeBy(1000)
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    @Test fun flashcardFront() = cards("card_front", false)

    @Test fun flashcardBack() = cards("card_back", true)
}
