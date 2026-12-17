package com.langscroll.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs

@Composable
fun SavedScreen(onClose: () -> Unit) {
    val context = LocalContext.current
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
                Text("Saved phrases", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            if (Prefs.saved.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Hold a subtitle line, or tap the bookmark button, to save it here.",
                        color = Color(0xFF999999),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(Prefs.saved, key = { it.videoUrl + it.timeMs + it.target }) { p ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF17171B))
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.target, color = Color.White, fontSize = 18.sp)
                                if (p.english.isNotEmpty()) {
                                    Text(p.english, color = Highlight, fontSize = 14.sp)
                                }
                                Text(
                                    "${LearnLanguage.fromCode(p.language).flag} ${p.videoTitle}",
                                    color = Color(0xFF777777), fontSize = 11.sp, maxLines = 1,
                                )
                            }
                            IconButton(onClick = {
                                val id = com.langscroll.app.data.FeedRepository.idOf(p.videoUrl)
                                val url = if (id != null) "https://www.youtube.com/watch?v=$id&t=${p.timeMs / 1000}s" else p.videoUrl
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open video", tint = Color(0xFFAAAAAA))
                            }
                            IconButton(onClick = { Prefs.removePhrase(p) }) {
                                Icon(Icons.Filled.Delete, "Delete", tint = Color(0xFFAAAAAA))
                            }
                        }
                    }
                }
            }
        }
    }
}
