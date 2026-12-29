package com.langscroll.app.ui

import androidx.compose.foundation.background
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
                listOf(true to "Words", false to "Sentences").forEach { (w, label) ->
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
            val list = Prefs.saved.filter { it.isWord == words }
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (words) "Tap a word in a passage, then the bookmark button, to save it here."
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
                                    "${LearnLanguage.fromCode(s.language).flag} ${s.passageTitle}",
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
