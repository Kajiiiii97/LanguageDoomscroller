package com.langscroll.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langscroll.app.data.ClipLength
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs
import com.langscroll.app.data.SubtitleMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit, onFeedChanged: () -> Unit) {
    val context = LocalContext.current
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = Accent,
        selectedLabelColor = Color.White,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF151518),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Section("I'm learning")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnLanguage.entries.forEach { l ->
                    FilterChip(
                        selected = Prefs.language == l,
                        onClick = {
                            if (Prefs.language != l) {
                                Prefs.changeLanguage(l)
                                onFeedChanged()
                            }
                        },
                        label = { Text("${l.flag} ${l.label}") },
                        colors = chipColors,
                    )
                }
            }

            Section("Subtitles")
            SubtitleMode.entries.forEach { m ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { Prefs.changeSubtitleMode(m) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = Prefs.subtitleMode == m,
                        onClick = { Prefs.changeSubtitleMode(m) },
                        colors = RadioButtonDefaults.colors(selectedColor = Accent),
                    )
                    Column {
                        Text(
                            m.label.replace("Target", Prefs.language.label),
                            color = Color.White,
                        )
                        Text(m.description, color = Color(0xFF999999), fontSize = 12.sp)
                    }
                }
            }

            Section("Clip length")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClipLength.entries.forEach { c ->
                    FilterChip(
                        selected = Prefs.clipLength == c,
                        onClick = {
                            if (Prefs.clipLength != c) {
                                Prefs.changeClipLength(c)
                                onFeedChanged()
                            }
                        },
                        label = { Text(c.label) },
                        colors = chipColors,
                    )
                }
            }
            Text(
                "Long videos are cut to a random clip that loops. Swipe for the next one.",
                color = Color(0xFF999999), fontSize = 12.sp,
            )

            Section("Subtitle text size")
            Slider(
                value = Prefs.textScale,
                onValueChange = { Prefs.changeTextScale(it) },
                valueRange = 0.8f..1.6f,
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
            )

            Section("Sources")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Allow auto-generated subtitles", color = Color.White)
                    Text(
                        "Many more videos, but YouTube's speech recognition makes mistakes",
                        color = Color(0xFF999999), fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = Prefs.allowAutoSubs,
                    onCheckedChange = {
                        Prefs.changeAllowAutoSubs(it)
                        onFeedChanged()
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = {
                Prefs.clearSeen()
                Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
            }) { Text("Clear watched history") }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = Color(0xFF2A2A30))
            Spacer(Modifier.height(12.dp))
            Text(
                "Videos and subtitles come from public YouTube videos via the open source " +
                    "NewPipe Extractor. English lines use YouTube's own subtitle translation.",
                color = Color(0xFF777777), fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    Spacer(Modifier.height(6.dp))
}
