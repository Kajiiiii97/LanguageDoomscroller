package com.langscroll.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitlesTest {

    @Test
    fun parsesManualJson3() {
        val raw = """
            {"events":[
              {"tStartMs":0,"dDurationMs":2000,"segs":[{"utf8":"こんにちは"}]},
              {"tStartMs":2000,"dDurationMs":1500,"segs":[{"utf8":"今日は\n"},{"utf8":"いい天気"}]},
              {"tStartMs":3500,"dDurationMs":10,"aAppend":1,"segs":[{"utf8":"\n"}]}
            ]}
        """.trimIndent()
        val cues = Subtitles.parseJson3(raw, joinWithoutSpaces = true)
        assertEquals(2, cues.size)
        assertEquals("今日はいい天気", cues[1].text)
        assertEquals(2000L, cues[1].startMs)
    }

    @Test
    fun cutsOverlappingAutoCues() {
        val raw = """
            {"events":[
              {"tStartMs":0,"dDurationMs":5000,"segs":[{"utf8":"hallo"},{"utf8":" zusammen"}]},
              {"tStartMs":2500,"dDurationMs":5000,"segs":[{"utf8":"wie geht's"}]}
            ]}
        """.trimIndent()
        val cues = Subtitles.parseJson3(raw, joinWithoutSpaces = false)
        assertEquals("hallo zusammen", cues[0].text)
        assertEquals(2500L, cues[0].endMs)
    }

    @Test
    fun rejectsHtmlErrorPages() {
        assertTrue(Subtitles.parseJson3("<html><title>Sorry...</title></html>", false).isEmpty())
        assertTrue(Subtitles.parseVtt("<html></html>", false).isEmpty())
    }

    @Test
    fun parsesVtt() {
        val raw = """
            WEBVTT
            Kind: captions
            Language: de

            00:00:01.000 --> 00:00:03.500
            Guten <c>Morgen</c>!

            00:00:03.500 --> 00:00:06.000
            Wie geht&#39;s dir?
        """.trimIndent()
        val cues = Subtitles.parseVtt(raw, false)
        assertEquals(2, cues.size)
        assertEquals("Guten Morgen!", cues[0].text)
        assertEquals(1000L, cues[0].startMs)
        assertEquals("Wie geht's dir?", cues[1].text)
    }

    @Test
    fun pairsEnglishByTime() {
        val target = listOf(Cue(0, 2000, "おはよう"), Cue(2000, 5000, "元気ですか"))
        val english = listOf(Cue(0, 2000, "Good morning"), Cue(2100, 3000, "How"), Cue(3000, 4900, "are you?"))
        val paired = Subtitles.pair(target, english)
        assertEquals("Good morning", paired[0].english)
        assertEquals("How are you?", paired[1].english)
    }

    @Test
    fun findsCurrentCue() {
        val cues = listOf(Cue(0, 1000, "a"), Cue(1000, 2000, "b"), Cue(5000, 6000, "c"))
        assertEquals(-1, Subtitles.indexAt(cues, -5))
        assertEquals(1, Subtitles.indexAt(cues, 1500))
        assertEquals(1, Subtitles.indexAt(cues, 3000))
        assertEquals(2, Subtitles.indexAt(cues, 5000))
    }

    @Test
    fun extractsVideoIds() {
        assertEquals("7Nbv3reNErw", FeedRepository.idOf("https://www.youtube.com/watch?v=7Nbv3reNErw"))
        assertEquals("abcdefghijk", FeedRepository.idOf("https://www.youtube.com/shorts/abcdefghijk"))
    }

    @Test
    fun mergesFragmentsIntoSentences() {
        val cues = listOf(
            Cue(0, 1000, "炒めていきたいと思います"),
            Cue(1000, 2000, "。はい。これぐらい"),
            Cue(2000, 3000, "炒めてください。"),
            Cue(5000, 6000, "次は"),
        )
        val merged = Subtitles.mergeSentences(cues, japanese = true)
        assertEquals(listOf("炒めていきたいと思います。", "はい。これぐらい炒めてください。", "次は"), merged.map { it.text })
        assertEquals(1000L, merged[1].startMs)
        assertEquals(3000L, merged[1].endMs)
    }

    @Test
    fun mergesGermanAcrossLines() {
        val cues = listOf(Cue(0, 1500, "Heute fahren wir"), Cue(1500, 3000, "an die Ostsee."), Cue(3000, 4000, "Los geht's!"))
        val merged = Subtitles.mergeSentences(cues, japanese = false)
        assertEquals(listOf("Heute fahren wir an die Ostsee.", "Los geht's!"), merged.map { it.text })
    }
}
