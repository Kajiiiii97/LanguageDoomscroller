package com.langscroll.app.ui

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.langscroll.app.data.FeedItem
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SavedPhrase
import com.langscroll.app.player.PlayerFactory
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPage(item: FeedItem, active: Boolean, onBroken: () -> Unit) {
    val context = LocalContext.current
    val player = remember(item.id) { PlayerFactory.create(context) }

    var position by remember { mutableLongStateOf(item.clipStartMs) }
    var buffering by remember { mutableStateOf(true) }
    var userPaused by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
                if (state == Player.STATE_ENDED) {
                    player.seekTo(item.clipStartMs)
                    player.play()
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                error = "Couldn't play this one (${e.errorCodeName}). Swipe for the next."
                onBroken()
            }
        }
        player.addListener(listener)
        player.setMediaSource(PlayerFactory.mediaSourceFor(item), item.clipStartMs)
        player.prepare()
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(active, userPaused) {
        player.playWhenReady = active && !userPaused
    }

    // Poll the position for subtitles and loop the clip.
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            val p = player.currentPosition
            if (item.clipEndMs > item.clipStartMs && p >= item.clipEndMs) {
                player.seekTo(item.clipStartMs)
            }
            position = p
            delay(80)
        }
    }

    LaunchedEffect(speed) {
        player.playbackParameters = PlaybackParameters(speed)
    }

    Column(Modifier.fillMaxSize()) {
        // ---------- top half: the video ----------
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { userPaused = !userPaused })
                },
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )

            if (buffering && error == null) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.align(Alignment.Center).size(36.dp),
                    strokeWidth = 3.dp,
                )
            }
            if (userPaused) {
                Icon(
                    Icons.Filled.PlayArrow, "Paused",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(12.dp),
                )
            }
            error?.let {
                Text(
                    it, color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(12.dp),
                )
            }

            // title strip
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .padding(start = 12.dp, end = 48.dp, top = 16.dp, bottom = 6.dp),
            ) {
                Column {
                    Text(
                        item.title, color = Color.White, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${item.uploader} · ${item.categoryLabel}" +
                            if (item.autoSubs) " · auto subs" else "",
                        color = Color(0xFFBBBBBB), fontSize = 11.sp, maxLines = 1,
                    )
                }
            }
            IconButton(
                onClick = {
                    val t = position / 1000
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${item.id}&t=${t}s"))
                    )
                },
                modifier = Modifier.align(Alignment.BottomEnd),
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open on YouTube", tint = Color.White)
            }
        }

        // ---------- bottom half: the subtitles ----------
        SubtitlePanel(
            item = item,
            positionMs = position,
            playing = !userPaused,
            speed = speed,
            onSeek = { ms ->
                player.seekTo(ms)
                position = ms
            },
            onTogglePlay = { userPaused = !userPaused },
            onToggleSlow = { speed = if (speed == 1f) 0.75f else 1f },
            onSave = { cue ->
                Prefs.savePhrase(
                    SavedPhrase(
                        cue.text, cue.english, item.url, item.title, cue.startMs, Prefs.language.code,
                    )
                )
                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.weight(1f),
        )
    }
}
