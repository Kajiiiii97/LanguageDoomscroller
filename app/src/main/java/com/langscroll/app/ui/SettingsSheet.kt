package com.langscroll.app.ui

import android.widget.Toast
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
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
                        onClick = { Prefs.changeLanguage(l) },
                        label = { Text("${l.flag} ${l.label}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }

            Section("Reading")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Always show English", color = Color.White)
                    Text(
                        "Otherwise tap a sentence, or the translate button, to see it",
                        color = Color(0xFF999999), fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = Prefs.showEnglish,
                    onCheckedChange = { Prefs.changeShowEnglish(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                )
            }

            Section("Text size")
            Slider(
                value = Prefs.textScale,
                onValueChange = { Prefs.changeTextScale(it) },
                valueRange = 0.8f..1.5f,
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent),
            )

            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = {
                Prefs.resetProgress()
                Toast.makeText(context, "Progress reset", Toast.LENGTH_SHORT).show()
            }) { Text("Reset progress") }

            Spacer(Modifier.height(16.dp))
            Text(
                "Levels follow the CEFR scale. For Japanese the matching JLPT level is shown too " +
                    "(A1 ≈ N5 up to C1 ≈ N1).",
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
