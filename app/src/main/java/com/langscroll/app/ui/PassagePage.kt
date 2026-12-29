package com.langscroll.app.ui

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Passage
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SavedSentence
import com.langscroll.app.data.Sentence
import com.langscroll.app.data.Token

private val Good = Color(0xFF3DDC84)
private val Bad = Color(0xFFFF5370)
private val Muted = Color(0xFF8A8A90)

@Composable
fun PassagePage(
    passage: Passage,
    answers: List<Int?>,
    onAnswers: (List<Int?>) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    initialWord: Pair<Int, Int>? = null,
    initialPhraseEnd: Int? = null,
) {
    Column(modifier) {
        PassageText(passage, Modifier.weight(1f), initialWord, initialPhraseEnd)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF26262C)))
        QuestionPanel(passage, answers, onAnswers, Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------- top half: the passage

/** What is selected: a sentence index and a token range inside it (one word, or a phrase when end > token). */
private data class Pick(val sentence: Int, val token: Int, val end: Int = token) {
    fun covers(t: Int) = t in token..end
}

@Composable
private fun PassageText(passage: Passage, modifier: Modifier, initialWord: Pair<Int, Int>?, initialPhraseEnd: Int?) {
    val scale = Prefs.textScale
    val japanese = passage.language == LearnLanguage.JAPANESE
    var pick by remember(passage.id) { mutableStateOf(initialWord?.let { Pick(it.first, it.second, initialPhraseEnd ?: it.second) }) }
    var showAll by remember(passage.id) { mutableStateOf(Prefs.showEnglish) }
    LaunchedEffect(Prefs.showEnglish) { showAll = Prefs.showEnglish }
    val onWord: (Pick) -> Unit = { pick = if (pick?.sentence == it.sentence && pick?.covers(it.token) == true) null else it }

    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Accent.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(passage.level.label(passage.language), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(passage.title, color = Color.White, fontSize = (19 * scale).sp, fontWeight = FontWeight.Bold)
                    if (showAll && passage.titleEnglish.isNotEmpty()) {
                        Text(passage.titleEnglish, color = Highlight, fontSize = 13.sp)
                    }
                }
                IconButton(onClick = { showAll = !showAll }) {
                    Icon(
                        Icons.Filled.Translate, "Show English",
                        tint = if (showAll) Accent else Color.White,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            if (showAll) {
                // Sentence by sentence with the English underneath. Words stay tappable.
                passage.sentences.forEachIndexed { i, s ->
                    Text(
                        sentenceText(listOf(i to s), pick, japanese, onWord),
                        color = Color.White, fontSize = (18 * scale).sp, lineHeight = (28 * scale).sp,
                    )
                    if (s.reading != null) {
                        Text(s.reading, color = Muted, fontSize = (12 * scale).sp)
                    }
                    Text(s.english, color = Highlight, fontSize = (14 * scale).sp, lineHeight = (19 * scale).sp)
                    Spacer(Modifier.height(10.dp))
                }
            } else {
                // One flowing paragraph; tap any word to look it up.
                Text(
                    sentenceText(passage.sentences.withIndex().map { it.index to it.value }, pick, japanese, onWord),
                    color = Color.White, fontSize = (19 * scale).sp, lineHeight = (31 * scale).sp,
                )
                if (pick == null) {
                    Spacer(Modifier.height(12.dp))
                    Text("Tap any word to see what it means", color = Color(0xFF5C5C63), fontSize = 12.sp)
                }
            }
        }

        val p = pick
        val sentence = p?.let { passage.sentences.getOrNull(it.sentence) }
        if (p != null && sentence != null && sentence.tokens.getOrNull(p.token)?.word != null) {
            val words = sentence.tokens.withIndex().filter { it.value.word != null }.map { it.index }
            val next = words.firstOrNull { it > p.end }
            val prev = words.lastOrNull { it < p.end && it >= p.token }
            WordCard(
                passage, sentence, sentence.tokens.subList(p.token, p.end + 1), showSentence = !showAll,
                onClose = { pick = null },
                onGrow = next?.let { { pick = p.copy(end = it) } },
                onShrink = prev?.let { { pick = p.copy(end = it) } },
            )
        }
    }
}

/** Builds the passage text with every word as its own tappable link. */
private fun sentenceText(
    sentences: List<Pair<Int, Sentence>>,
    pick: Pick?,
    japanese: Boolean,
    onWord: (Pick) -> Unit,
) = buildAnnotatedString {
    sentences.forEachIndexed { n, (i, s) ->
        if (n > 0 && !japanese) append(" ")
        val inPicked = pick?.sentence == i
        val sentenceStyle = if (inPicked) SpanStyle(background = Accent.copy(alpha = 0.12f)) else SpanStyle()
        withStyle(sentenceStyle) {
            s.tokens.forEachIndexed { t, tok ->
                if (tok.word == null) {
                    if (inPicked && pick!!.covers(t) && t != pick.end) {
                        withStyle(SpanStyle(background = Accent.copy(alpha = 0.55f))) { append(tok.text) }
                    } else append(tok.text)
                    return@forEachIndexed
                }
                val here = Pick(i, t)
                val lit = inPicked && pick!!.covers(t)
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "w$i.$t",
                        styles = TextLinkStyles(style = SpanStyle(color = Color.White)),
                        linkInteractionListener = { onWord(here) },
                    )
                ) {
                    if (lit) {
                        withStyle(SpanStyle(background = Accent.copy(alpha = 0.55f))) { append(tok.text) }
                    } else append(tok.text)
                }
            }
        }
    }
}

/** Pinned under the passage: the tapped word or phrase, its reading and meaning, and the whole sentence. */
@Composable
private fun WordCard(
    passage: Passage,
    sentence: Sentence,
    tokens: List<Token>,
    showSentence: Boolean,
    onClose: () -> Unit,
    onGrow: (() -> Unit)?,
    onShrink: (() -> Unit)?,
) {
    val context = LocalContext.current
    val scale = Prefs.textScale
    val japanese = passage.language == LearnLanguage.JAPANESE
    val words = tokens.filter { it.word != null }
    val single = words.size == 1
    val first = words.firstOrNull() ?: return
    val word = first.word!!
    val text = tokens.joinToString("") { it.text }.trim()
    val reading = if (!japanese || tokens.none { it.reading != null }) null
    else tokens.joinToString("") { it.reading ?: it.text }.trim()
    val meaning = if (single) word.meaning
    else words.joinToString("\n") { "${it.word!!.dictForm ?: it.text}: ${it.word.meaning}" }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1C1A22))
            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (single) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(text, color = Color.White, fontSize = (20 * scale).sp, fontWeight = FontWeight.Bold)
                        if (reading != null) {
                            Spacer(Modifier.width(8.dp))
                            Text(reading, color = Muted, fontSize = (13 * scale).sp, modifier = Modifier.padding(bottom = 2.dp))
                        }
                    }
                } else {
                    Text(text, color = Color.White, fontSize = (20 * scale).sp, fontWeight = FontWeight.Bold)
                    if (reading != null) Text(reading, color = Muted, fontSize = (13 * scale).sp)
                }
                if (single && word.dictForm != null) {
                    Text(
                        "from " + word.dictForm + (word.dictReading?.let { " ($it)" } ?: ""),
                        color = Muted, fontSize = (12 * scale).sp,
                    )
                }
                Text(
                    meaning, color = Highlight, fontSize = ((if (single) 15 else 13) * scale).sp,
                    maxLines = 4, lineHeight = ((if (single) 20 else 17) * scale).sp,
                )
            }
            IconButton(onClick = {
                Prefs.saveSentence(
                    SavedSentence(
                        text = if (single) word.dictForm ?: first.text else text,
                        english = meaning,
                        reading = if (single && word.dictForm != null) word.dictReading else reading,
                        passageTitle = passage.title,
                        language = passage.language.code,
                        isWord = true,
                        context = sentence.text,
                    )
                )
                Toast.makeText(context, if (single) "Word saved" else "Phrase saved", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Filled.BookmarkAdd, if (single) "Save word" else "Save phrase", tint = Color.White)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, "Close", tint = Muted, modifier = Modifier.size(18.dp))
            }
        }
        // grow the word into a phrase, one word at a time
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onShrink != null) PhraseChip("− last word", onShrink)
            if (onGrow != null) PhraseChip(if (single) "+ next word (make a phrase)" else "+ next word", onGrow)
        }
        if (showSentence) {
            Box(Modifier.padding(end = 14.dp, top = 6.dp, bottom = 4.dp).fillMaxWidth().height(1.dp).background(Color(0xFF2C2A33)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(sentence.english, color = Color(0xFFD8D8DE), fontSize = (13 * scale).sp)
                }
                IconButton(onClick = {
                    Prefs.saveSentence(
                        SavedSentence(sentence.text, sentence.english, sentence.reading, passage.title, passage.language.code)
                    )
                    Toast.makeText(context, "Sentence saved", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Filled.BookmarkAdd, "Save sentence", tint = Muted)
                }
            }
        }
    }
}

@Composable
private fun PhraseChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Color(0xFF3A3842), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) { Text(label, color = Color(0xFFCFCFD6), fontSize = 12.sp) }
}

// ---------------------------------------------------------------- bottom half: the questions

@Composable
private fun QuestionPanel(
    passage: Passage,
    answers: List<Int?>,
    onAnswers: (List<Int?>) -> Unit,
    modifier: Modifier,
) {
    val total = passage.questions.size
    val firstOpen = answers.indexOfFirst { it == null }
    var viewing by remember(passage.id) { mutableIntStateOf(if (firstOpen == -1) total else firstOpen) }
    val correct = passage.questions.indices.count { answers[it] == passage.questions[it].answer }

    LaunchedEffect(answers) {
        if (answers.none { it == null }) Prefs.recordResult(passage.id, correct, total)
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0C0F))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        // progress dots
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (viewing < total) "Question ${viewing + 1} of $total" else "Results",
                color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f),
            )
            passage.questions.indices.forEach { i ->
                val a = answers[i]
                val c = when {
                    a == null -> Color(0xFF34343A)
                    a == passage.questions[i].answer -> Good
                    else -> Bad
                }
                Box(
                    Modifier
                        .padding(start = 5.dp)
                        .size(if (i == viewing) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(c)
                        .clickable { viewing = i }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (viewing >= total) {
            Results(correct, total, onRetry = {
                onAnswers(List(total) { null })
                viewing = 0
            })
            return@Column
        }

        val q = passage.questions[viewing]
        val chosen = answers[viewing]
        var showQEnglish by remember(passage.id, viewing) { mutableStateOf(false) }

        Row(verticalAlignment = Alignment.Top) {
            Text(
                q.text, color = Color.White, fontSize = (18 * Prefs.textScale).sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showQEnglish = !showQEnglish }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Translate, "Translate question", tint = Muted, modifier = Modifier.size(18.dp))
            }
        }
        if ((showQEnglish || Prefs.showEnglish) && q.english.isNotEmpty()) {
            Text(q.english, color = Highlight, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))

        q.options.forEachIndexed { i, opt ->
            val isAnswer = i == q.answer
            val target = when {
                chosen == null -> Color(0xFF17171B)
                isAnswer -> Good.copy(alpha = 0.22f)
                i == chosen -> Bad.copy(alpha = 0.22f)
                else -> Color(0xFF121215)
            }
            val bg by animateColorAsState(target, label = "opt")
            val border = when {
                chosen == null -> Color(0xFF2E2E34)
                isAnswer -> Good
                i == chosen -> Bad
                else -> Color(0xFF222226)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .border(BorderStroke(1.dp, border), RoundedCornerShape(12.dp))
                    .clickable(enabled = chosen == null) {
                        onAnswers(answers.toMutableList().also { it[viewing] = i })
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ABCD"[i].toString(), color = Muted, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp),
                )
                Text(
                    opt,
                    color = if (chosen != null && !isAnswer && i != chosen) Color(0xFF66666C) else Color.White,
                    fontSize = (16 * Prefs.textScale).sp,
                    modifier = Modifier.weight(1f),
                )
                if (chosen != null && isAnswer) Text("✓", color = Good, fontWeight = FontWeight.Bold)
                if (chosen == i && !isAnswer) Text("✗", color = Bad, fontWeight = FontWeight.Bold)
            }
        }

        if (chosen != null) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (chosen == q.answer) "Correct!" else "Not quite",
                    color = if (chosen == q.answer) Good else Bad,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val next = answers.indexOfFirst { it == null }
                        viewing = if (next == -1) total else next
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                ) {
                    Text(if (answers.any { it == null }) "Next" else "See results")
                }
            }
        }
    }
}

@Composable
private fun Results(correct: Int, total: Int, onRetry: () -> Unit) {
    val msg = when {
        correct == total -> "Perfect!"
        correct * 2 >= total -> "Nice work"
        else -> "Keep going, read it again"
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text("$correct / $total", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        Text(msg, color = if (correct == total) Good else Color(0xFFCCCCCC), fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onRetry) { Text("Try again") }
        }
        Spacer(Modifier.height(16.dp))
        Text("Swipe up for the next passage ↑", color = Muted, fontSize = 13.sp)
    }
}
