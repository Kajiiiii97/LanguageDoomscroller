package com.langscroll.app.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.langscroll.app.net.YtDownloader
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

/** Hits real YouTube. Only runs with -Dlive=true. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class LiveFeedTest {
    @Test
    fun feedPipeline() = runBlocking {
        assumeTrue(System.getProperty("live") == "true")
        Prefs.init(ApplicationProvider.getApplicationContext())
        NewPipe.init(YtDownloader.instance, Localization("en", "US"), ContentCountry("US"))
        for (lang in LearnLanguage.entries) {
            for (cat in listOf(lang.mix, lang.categories.first { it.channels.isEmpty() || it.id == "travel" })) {
                val repo = FeedRepository(lang, cat)
                var ok = 0
                repeat(2) {
                    val batch = repo.takeCandidates(4)
                    batch.forEach { println("  [${lang.code}/${cat.id}] cand: ${it.name.take(60)}") }
                    val got = batch.mapNotNull { repo.resolve(it) }
                    got.firstOrNull()?.let { f ->
                        println("  SAMPLE ${f.title} | auto=${f.autoSubs} english=${f.hasEnglish} clip=${f.clipStartMs}-${f.clipEndMs} dash=${f.video.dashManifest != null}")
                        f.cues.filter { it.startMs >= f.clipStartMs }.take(4).forEach { c -> println("     ${c.startMs}: ${c.text}  ->  ${c.english}") }
                    }
                    ok += got.size
                }
                println("RESULT ${lang.code}/${cat.id}: ok=$ok  ${repo.stats}")
            }
        }
    }
}
