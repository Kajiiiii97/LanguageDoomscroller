package com.langscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.langscroll.app.data.Cue
import com.langscroll.app.data.FeedItem
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.PlayableStream
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SubtitleMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the feed layout with fake data, so it can be checked without a phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [33])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val jaCues = listOf(
        Cue(0, 2000, "おはようございます！", "Good morning!"),
        Cue(2000, 5000, "今日は京都の市場に来ました", "Today I came to a market in Kyoto"),
        Cue(5000, 8000, "見てください、このお団子", "Look at these dumplings"),
        Cue(8000, 11000, "めっちゃ美味しそうじゃないですか", "Don't they look super tasty?"),
        Cue(11000, 14000, "一本だけ買ってみます", "I'll try buying just one"),
        Cue(14000, 17000, "うん、甘くて柔らかい", "Mm, sweet and soft"),
    )
    private val deCues = listOf(
        Cue(0, 2000, "Hallo und herzlich willkommen!", "Hello and welcome!"),
        Cue(2000, 5000, "Heute fahren wir an die Ostsee.", "Today we're driving to the Baltic Sea."),
        Cue(5000, 8000, "Das Wetter ist leider nicht so gut.", "Unfortunately the weather isn't great."),
        Cue(8000, 11000, "Aber wir machen das Beste daraus.", "But we'll make the best of it."),
    )

    private fun item(cues: List<Cue>, title: String) = FeedItem(
        id = "abcdefghijk", url = "https://www.youtube.com/watch?v=abcdefghijk", title = title,
        uploader = "Some Channel", durationSec = 600,
        video = PlayableStream("https://example.com", null), audio = null,
        cues = cues, autoSubs = false, hasEnglish = true, clipStartMs = 0, clipEndMs = 0,
        categoryLabel = "Food",
    )

    private fun shot(name: String, lang: LearnLanguage, mode: SubtitleMode, item: FeedItem, pos: Long) {
        Prefs.init(ApplicationProvider.getApplicationContext())
        Prefs.changeLanguage(lang)
        Prefs.changeSubtitleMode(mode)
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Color.Black)) {
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    TopBar({}, {}, {}, {})
                    Box(
                        Modifier.weight(1f).fillMaxWidth().background(Color.Black),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(
                                Brush.linearGradient(listOf(Color(0xFF3A6073), Color(0xFF16222A)))
                            ),
                            contentAlignment = Alignment.Center,
                        ) { Text("video", color = Color.White.copy(alpha = 0.5f)) }
                    }
                    SubtitlePanel(
                        item = item, positionMs = pos, playing = true, speed = 1f,
                        onSeek = {}, onTogglePlay = {}, onToggleSlow = {}, onSave = {},
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    @Test fun japaneseDual() = shot("ja_dual", LearnLanguage.JAPANESE, SubtitleMode.DUAL, item(jaCues, "京都 食べ歩き vlog"), 6000)
    @Test fun japaneseReveal() = shot("ja_reveal", LearnLanguage.JAPANESE, SubtitleMode.REVEAL, item(jaCues, "京都 食べ歩き vlog"), 3000)
    @Test fun germanTargetOnly() = shot("de_target", LearnLanguage.GERMAN, SubtitleMode.TARGET_ONLY, item(deCues, "Roadtrip an die Ostsee"), 3000)
    @Test fun germanEnglishOnly() = shot("de_english", LearnLanguage.GERMAN, SubtitleMode.ENGLISH_ONLY, item(deCues, "Roadtrip an die Ostsee"), 6000)
}
