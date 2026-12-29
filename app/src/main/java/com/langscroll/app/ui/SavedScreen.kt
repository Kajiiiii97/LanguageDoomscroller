package com.langscroll.app.ui

import androidx.compose.foundation.background
import com.langscroll.app.data.SavedSentence
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.Style
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs

@Composable
fun SavedScreen(onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Text("Saved", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            var words by remember { mutableStateOf(true) }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to "Words & phrases", false to "Sentences").forEach { (w, label) ->
                    val n = Prefs.saved.count { it.isWord == w }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (words == w) Accent else Color(0xFF1C1C21))
                            .clickable { words = w }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("$label ($n)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            var lang by remember { mutableStateOf<String?>(null) }
            val langs = Prefs.saved.map { it.language }.distinct()
            if (langs.size > 1) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf<String?>(null) + langs).forEach { code ->
                        val label = code?.let { LearnLanguage.fromCode(it).let { l -> "${l.flag} ${l.label}" } } ?: "All"
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, if (lang == code) Accent else Color(0xFF34343A), RoundedCornerShape(50))
                                .clickable { lang = code }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text(label, color = Color.White, fontSize = 12.sp) }
                    }
                }
            }
            val list = Prefs.saved.filter { it.isWord == words && (lang == null || it.language == lang) }
            var deck by remember { mutableStateOf<List<SavedSentence>?>(null) }
            deck?.let { FlashcardScreen(it, onClose = { deck = null }) }
            if (list.isNotEmpty()) {
                val due = list.filter { Prefs.isDue(it) }
                Row(
                    Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Accent.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Flashcards", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (due.isNotEmpty()) "${due.size} of ${list.size} due now" else "All caught up. Practise anyway?",
                            color = Color(0xFFBBBBC2), fontSize = 12.sp,
                        )
                    }
                    Button(
                        onClick = { deck = due.ifEmpty { list } },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    ) {
                        Icon(Icons.Filled.Style, null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(if (due.isNotEmpty()) "Study ${due.size}" else "Study all", color = Color.White)
                    }
                }
            }
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (words) "Tap a word in a passage, then the bookmark button, to save it here. Use + next word to save a phrase."
                        else "Tap a word in a passage, then the bookmark next to the sentence, to save the whole sentence.",
                        color = Color(0xFF999999),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.key }) { s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF17171B))
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(s.text, color = Color.White, fontSize = 18.sp)
                                if (s.reading != null) Text(s.reading, color = Color(0xFF8A8A90), fontSize = 12.sp)
                                Text(s.english, color = Highlight, fontSize = 14.sp)
                                if (s.context != null) {
                                    Text(s.context, color = Color(0xFFBBBBC2), fontSize = 12.sp, maxLines = 2)
                                }
                                Text(
                                    "${LearnLanguage.fromCode(s.language).flag} ${s.passageTitle} · ${cardStatus(s)}",
                                    color = Color(0xFF777777), fontSize = 11.sp, maxLines = 1,
                                )
                            }
                            IconButton(onClick = { Prefs.removeSentence(s) }) {
                                Icon(Icons.Filled.Delete, "Delete", tint = Color(0xFFAAAAAA))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "New", "Due now" or "Next in 3 days" for the saved list. */
private fun cardStatus(s: SavedSentence): String {
    val c = Prefs.cards[s.key] ?: return "New"
    val left = c.due - System.currentTimeMillis()
    if (left <= 0) return "Due now"
    val days = (left + 86_399_999) / 86_400_000
    return if (days == 1L) "Next tomorrow" else "Next in $days days"
}
