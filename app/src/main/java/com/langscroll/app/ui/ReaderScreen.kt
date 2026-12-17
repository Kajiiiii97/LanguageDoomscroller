package com.langscroll.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Level
import com.langscroll.app.data.Passage
import com.langscroll.app.data.PassageLibrary
import com.langscroll.app.data.Prefs

@Composable
fun ReaderScreen() {
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }

    val lang = Prefs.language
    val level = Prefs.level
    val all = remember(lang) { PassageLibrary.get(context, lang) }

    // Unread passages first (shuffled), already-read ones after. Fixed while you scroll.
    val feed = remember(lang, level) {
        val pool = all.filter { level == null || it.level == level }
        val (done, fresh) = pool.partition { Prefs.results.containsKey(it.id) }
        val order = compareBy<Passage> { if (level == null) it.level.ordinal else 0 }
        fresh.shuffled().sortedWith(order) + done.shuffled().sortedWith(order)
    }
    // Answers survive swiping back and forth.
    val answers = remember(lang) { mutableStateMapOf<String, List<Int?>>() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        TopBar(
            all = all,
            onLanguage = {
                Prefs.changeLanguage(
                    if (lang == LearnLanguage.JAPANESE) LearnLanguage.GERMAN else LearnLanguage.JAPANESE
                )
            },
            onLevel = { Prefs.changeLevel(it) },
            onSettings = { showSettings = true },
            onSaved = { showSaved = true },
        )

        val pagerState = rememberPagerState(pageCount = { feed.size + 1 })
        LaunchedEffect(feed) { pagerState.scrollToPage(0) }

        VerticalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
            key = { feed.getOrNull(it)?.id ?: "end" },
        ) { page ->
            val passage = feed.getOrNull(page)
            if (passage == null) {
                EndPage(level, onNextLevel = { next -> Prefs.changeLevel(next) })
            } else {
                PassagePage(
                    passage = passage,
                    answers = answers[passage.id] ?: List(passage.questions.size) { null },
                    onAnswers = { answers[passage.id] = it },
                )
            }
        }
    }

    if (showSettings) SettingsSheet(onDismiss = { showSettings = false })
    if (showSaved) SavedScreen(onClose = { showSaved = false })
}

@Composable
internal fun TopBar(
    all: List<Passage>,
    onLanguage: () -> Unit,
    onLevel: (Level?) -> Unit,
    onSettings: () -> Unit,
    onSaved: () -> Unit,
) {
    val lang = Prefs.language
    val level = Prefs.level
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF1E1E22))) {
                TextButton(onClick = onLanguage, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text("${lang.flag}  ${lang.label}", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSaved) {
                Icon(Icons.Filled.Bookmarks, "Saved sentences", tint = Color.White)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, "Settings", tint = Color.White)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                LevelChip("All", level == null) { onLevel(null) }
            }
            items(Level.entries) { l ->
                LevelChip(l.label(lang), level == l) { onLevel(l) }
            }
        }
        // progress line
        val pool = all.filter { level == null || it.level == level }
        val read = pool.mapNotNull { Prefs.results[it.id] }
        val pct = if (read.isEmpty()) null else 100 * read.sumOf { it.correct } / read.sumOf { it.total }.coerceAtLeast(1)
        Text(
            "${read.size} of ${pool.size} read" + (pct?.let { " · $it% correct" } ?: ""),
            color = Color(0xFF8A8A90), fontSize = 12.sp,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp),
        )
    }
}

@Composable
private fun LevelChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Accent,
            selectedLabelColor = Color.White,
            labelColor = Color(0xFFBBBBBB),
        ),
    )
}

@Composable
private fun EndPage(level: Level?, onNextLevel: (Level) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text("🎉", fontSize = 48.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                if (level != null) "That's every ${level.name} passage." else "That's every passage.",
                color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Scroll back up to retry the ones you missed.",
                color = Color(0xFF999999), textAlign = TextAlign.Center,
            )
            val next = level?.let { Level.entries.getOrNull(it.ordinal + 1) }
            if (next != null) {
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { onNextLevel(next) },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                ) { Text("Try ${next.label(Prefs.language)}") }
            }
        }
    }
}
