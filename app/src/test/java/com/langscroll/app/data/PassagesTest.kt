package com.langscroll.app.data

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PassagesTest {
    private fun raw(lang: LearnLanguage) = File("src/main/assets/passages/${lang.code}.json").readText()

    @Test
    fun everyLevelHasPassages() {
        for (lang in LearnLanguage.entries) {
            val passages = PassageLibrary.parse(raw(lang), lang)
            for (level in Level.entries) {
                assertTrue("$lang $level", passages.count { it.level == level } >= 5)
            }
        }
    }

    @Test
    fun shuffledAnswerStillPointsAtTheRightOption() {
        for (lang in LearnLanguage.entries) {
            val json = JSONArray(raw(lang))
            val passages = PassageLibrary.parse(raw(lang), lang)
            passages.forEachIndexed { i, p ->
                val qs = json.getJSONObject(i).getJSONArray("questions")
                p.questions.forEachIndexed { qi, q ->
                    val correct = qs.getJSONObject(qi).getJSONArray("o").getString(0)
                    assertEquals(p.id, correct, q.options[q.answer])
                    assertEquals(4, q.options.size)
                }
            }
        }
    }

    @Test
    fun shuffleIsStableAndNotAlwaysFirst() {
        val a = PassageLibrary.parse(raw(LearnLanguage.GERMAN), LearnLanguage.GERMAN)
        val b = PassageLibrary.parse(raw(LearnLanguage.GERMAN), LearnLanguage.GERMAN)
        assertEquals(a.map { p -> p.questions.map { it.options } }, b.map { p -> p.questions.map { it.options } })
        val positions = a.flatMap { p -> p.questions.map { it.answer } }.toSet()
        assertTrue("answers should land in different positions", positions.size >= 3)
    }
}
