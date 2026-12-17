package com.langscroll.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langscroll.app.data.Cue
import com.langscroll.app.data.FeedItem
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SubtitleMode
import com.langscroll.app.data.Subtitles

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SubtitlePanel(
    item: FeedItem,
    positionMs: Long,
    playing: Boolean,
    speed: Float,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleSlow: () -> Unit,
    onSave: (Cue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mode = Prefs.subtitleMode
    val scale = Prefs.textScale

    // Only the lines inside the clip.
    val cues = remember(item.id) {
        if (item.clipEndMs > item.clipStartMs) {
            item.cues.filter { it.endMs > item.clipStartMs && it.startMs < item.clipEndMs }
        } else item.cues
    }
    val current = Subtitles.indexAt(cues, positionMs).let { i ->
        // between lines, keep the previous one lit only while it is still on screen
        if (i >= 0 && positionMs > cues[i].endMs + 1500) -1 else i
    }
    val revealed = remember(item.id) { mutableStateListOf<Int>() }
    val listState = rememberLazyListState()

    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem((current - 1).coerceAtLeast(0))
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(Color(0xFF0C0C0F)),
    ) {
        if (!item.hasEnglish && mode != SubtitleMode.TARGET_ONLY) {
            Text(
                "No English translation for this video",
                color = Color(0xFF888888), fontSize = 11.sp,
                modifier = Modifier.padding(start = 16.dp, top = 6.dp),
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(cues, key = { i, c -> "$i-${c.startMs}" }) { i, cue ->
                CueRow(
                    cue = cue,
                    isCurrent = i == current,
                    mode = mode,
                    scale = scale,
                    revealed = i in revealed,
                    onTap = {
                        if (mode == SubtitleMode.REVEAL && i !in revealed) revealed.add(i)
                        onSeek(cue.startMs)
                    },
                    onLongPress = { onSave(cue) },
                )
            }
            if (cues.isEmpty()) {
                item {
                    Text("No subtitles in this part of the video.", color = Color(0xFF888888))
                }
            }
        }

        // ---------- controls ----------
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF151518))
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlButton(Icons.Filled.Replay, "Replay line") {
                val c = cues.getOrNull(current) ?: cues.lastOrNull { it.startMs <= positionMs }
                onSeek(c?.startMs ?: item.clipStartMs)
            }
            ControlButton(
                Icons.Filled.SlowMotionVideo,
                if (speed == 1f) "Slow down" else "Normal speed",
                tint = if (speed != 1f) Accent else Color.White,
                onClick = onToggleSlow,
            )
            ControlButton(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/pause", onClick = onTogglePlay)
            ControlButton(Icons.Filled.BookmarkAdd, "Save line") {
                cues.getOrNull(current)?.let(onSave)
            }
            ControlButton(Icons.Filled.Subtitles, "Subtitle mode: ${mode.label}") {
                val all = SubtitleMode.entries
                Prefs.changeSubtitleMode(all[(mode.ordinal + 1) % all.size])
            }
        }
        Text(
            "${mode.label} · tap a line to jump, hold to save",
            color = Color(0xFF777777), fontSize = 10.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151518))
                .padding(bottom = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CueRow(
    cue: Cue,
    isCurrent: Boolean,
    mode: SubtitleMode,
    scale: Float,
    revealed: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val bg by animateColorAsState(if (isCurrent) Color(0xFF26222E) else Color.Transparent, label = "bg")
    val mainColor = if (isCurrent) Color.White else Color(0xFF8A8A90)
    val subColor = if (isCurrent) Highlight else Color(0xFF6A6A70)
    val mainSize = (if (isCurrent) 22f else 17f) * scale
    val subSize = (if (isCurrent) 16f else 13f) * scale

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        when (mode) {
            SubtitleMode.ENGLISH_ONLY -> {
                Text(
                    cue.english.ifEmpty { cue.text }, color = mainColor, fontSize = mainSize.sp,
                    lineHeight = (mainSize * 1.3f).sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            else -> {
                Text(
                    cue.text, color = mainColor, fontSize = mainSize.sp,
                    lineHeight = (mainSize * 1.35f).sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (cue.english.isNotEmpty()) {
                    when (mode) {
                        SubtitleMode.DUAL -> {
                            Spacer(Modifier.height(2.dp))
                            Text(cue.english, color = subColor, fontSize = subSize.sp, lineHeight = (subSize * 1.3f).sp)
                        }
                        SubtitleMode.REVEAL -> {
                            Spacer(Modifier.height(2.dp))
                            if (revealed) {
                                Text(cue.english, color = subColor, fontSize = subSize.sp, lineHeight = (subSize * 1.3f).sp)
                            } else if (isCurrent) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF33303B))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("tap to reveal English", color = Color(0xFF9A96A6), fontSize = 12.sp)
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(icon, label, tint = tint)
    }
}
