package com.langscroll.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SavedSentence

private val CardGood = Color(0xFF3DDC84)
private val CardBad = Color(0xFFFF5370)
private val CardMuted = Color(0xFF8A8A90)

/**
 * Flashcards from saved words or sentences. Tap the card to flip it, then say whether you knew it.
 * Cards you missed come back at the end of the session; the ones you knew are scheduled further out.
 */
@Composable
fun FlashcardScreen(deck: List<SavedSentence>, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FlashcardContent(deck, onClose)
    }
}

@Composable
internal fun FlashcardContent(deck: List<SavedSentence>, onClose: () -> Unit, startFlipped: Boolean = false) {
    val queue = remember(deck) { mutableStateListOf<SavedSentence>().apply { addAll(deck.shuffled()) } }
    var done by remember(deck) { mutableIntStateOf(0) }
    var knewFirstTry by remember(deck) { mutableIntStateOf(0) }
    val missed = remember(deck) { mutableStateListOf<String>() }
    var flipped by remember { mutableStateOf(startFlipped) }
    var reverse by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
            Text("Flashcards", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (reverse) Accent else Color(0xFF1C1C21))
                    .clickable { reverse = !reverse; flipped = false }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.SwapHoriz, null, tint = Color.White)
                Spacer(Modifier.width(4.dp))
                Text(if (reverse) "English first" else "Word first", color = Color.White, fontSize = 13.sp)
            }
        }
        val total = deck.size
        LinearProgressIndicator(
            progress = { if (total == 0) 1f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            color = Accent,
            trackColor = Color(0xFF26262C),
        )
        Text(
            "$done of $total done" + if (queue.isNotEmpty()) " · ${queue.size} left" else "",
            color = CardMuted, fontSize = 12.sp,
        )

        val card = queue.firstOrNull()
        if (card == null) {
            Finished(total, knewFirstTry, onClose)
            return@Column
        }

        Spacer(Modifier.height(16.dp))
        val rotation by animateFloatAsState(if (flipped) 180f else 0f, tween(300), label = "flip")
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer { rotationY = rotation; cameraDistance = 12 * density }
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF17161C))
                .border(1.dp, Accent.copy(alpha = if (flipped) 0.6f else 0.25f), RoundedCornerShape(22.dp))
                .clickable { flipped = !flipped }
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Past halfway through the turn, draw the back (mirrored back so it reads the right way).
            Column(
                Modifier.graphicsLayer { rotationY = if (rotation > 90f) 180f else 0f },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (rotation <= 90f) CardFront(card, reverse) else CardBack(card, reverse)
            }
        }
        Spacer(Modifier.height(16.dp))

        if (!flipped) {
            Button(
                onClick = { flipped = true },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26262C)),
            ) { Text("Show answer", color = Color.White, fontSize = 16.sp) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        Prefs.gradeCard(card, knew = false)
                        if (card.key !in missed) missed.add(card.key)
                        queue.removeAt(0)
                        queue.add(card)
                        flipped = false
                    },
                    modifier = Modifier.weight(1f).height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CardBad.copy(alpha = 0.85f)),
                ) { Text("Again", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = {
                        // A card missed earlier in this session still counts as learned now, but not as "first try".
                        if (card.key !in missed) {
                            Prefs.gradeCard(card, knew = true)
                            knewFirstTry++
                        }
                        queue.removeAt(0)
                        done++
                        flipped = false
                    },
                    modifier = Modifier.weight(1f).height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CardGood.copy(alpha = 0.85f)),
                ) { Text("Got it", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CardFront(card: SavedSentence, reverse: Boolean) {
    Text(
        "${LearnLanguage.fromCode(card.language).flag}  ${if (card.isWord) "word" else "sentence"}",
        color = CardMuted, fontSize = 12.sp,
    )
    Spacer(Modifier.height(18.dp))
    if (reverse) {
        Text(card.english, color = Highlight, fontSize = if (card.isWord) 28.sp else 20.sp, textAlign = TextAlign.Center)
    } else {
        Text(
            card.text, color = Color.White, fontSize = if (card.isWord) 40.sp else 22.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = if (card.isWord) 48.sp else 32.sp,
        )
    }
    Spacer(Modifier.height(28.dp))
    Text("Tap to flip", color = Color(0xFF55555C), fontSize = 12.sp)
}

@Composable
private fun CardBack(card: SavedSentence, reverse: Boolean) {
    Text(
        card.text, color = Color.White, fontSize = if (card.isWord) 34.sp else 20.sp,
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = if (card.isWord) 42.sp else 30.sp,
    )
    if (card.reading != null) {
        Spacer(Modifier.height(4.dp))
        Text(card.reading, color = CardMuted, fontSize = if (card.isWord) 18.sp else 13.sp, textAlign = TextAlign.Center)
    }
    if (!reverse) {
        Spacer(Modifier.height(16.dp))
        Text(card.english, color = Highlight, fontSize = if (card.isWord) 22.sp else 17.sp, textAlign = TextAlign.Center)
    }
    if (card.context != null) {
        Spacer(Modifier.height(22.dp))
        Text(card.context, color = Color(0xFFBBBBC2), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
    }
    Spacer(Modifier.height(12.dp))
    Text(card.passageTitle, color = Color(0xFF66666D), fontSize = 11.sp, textAlign = TextAlign.Center)
}

@Composable
private fun Finished(total: Int, knewFirstTry: Int, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🎉", fontSize = 48.sp)
        Spacer(Modifier.height(12.dp))
        Text("All done", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "You knew $knewFirstTry of $total on the first try.\nThe ones you knew come back in a few days.\nThe ones you missed stay due for next time.",
            color = CardMuted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
            Text("Back to saved", color = Color.White)
        }
    }
}
