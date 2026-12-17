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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.langscroll.app.data.LearnLanguage
import com.langscroll.app.data.Prefs

@Composable
fun FeedScreen(vm: FeedViewModel = viewModel()) {
    var showSettings by remember { mutableStateOf(false) }
    var showSaved by remember { mutableStateOf(false) }

    // Pause everything while the app is in the background.
    var resumed by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        TopBar(
            onLanguage = {
                val next = if (Prefs.language == LearnLanguage.JAPANESE) LearnLanguage.GERMAN else LearnLanguage.JAPANESE
                Prefs.changeLanguage(next)
                vm.reload()
            },
            onCategory = {
                if (it != Prefs.categoryId) {
                    Prefs.changeCategory(it)
                    vm.reload()
                }
            },
            onSettings = { showSettings = true },
            onSaved = { showSaved = true },
        )

        val pagerState = rememberPagerState(pageCount = { vm.items.size + 1 })

        LaunchedEffect(vm.generation) {
            if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }.collect { vm.onPageShown(it) }
        }

        VerticalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
            key = { if (it < vm.items.size) vm.items[it].id else "loading-${vm.generation}" },
        ) { page ->
            val item = vm.items.getOrNull(page)
            if (item == null) {
                LoadingPage(vm.loading, vm.message, onRetry = { vm.reload() })
            } else {
                VideoPage(
                    item = item,
                    active = page == pagerState.settledPage && resumed && !showSaved,
                    onBroken = { vm.skipBroken(page) },
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            onDismiss = { showSettings = false },
            onFeedChanged = { vm.reload() },
        )
    }
    if (showSaved) {
        SavedScreen(onClose = { showSaved = false })
    }
}

@Composable
internal fun TopBar(
    onLanguage: () -> Unit,
    onCategory: (String) -> Unit,
    onSettings: () -> Unit,
    onSaved: () -> Unit,
) {
    val lang = Prefs.language
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1E1E22))
            ) {
                TextButton(onClick = onLanguage, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text("${lang.flag}  ${lang.label}", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSaved) {
                Icon(Icons.Filled.Bookmarks, "Saved phrases", tint = Color.White)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, "Settings", tint = Color.White)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(lang.allCategories, key = { it.id }) { cat ->
                FilterChip(
                    selected = cat.id == Prefs.categoryId,
                    onClick = { onCategory(cat.id) },
                    label = { Text(cat.label, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Accent,
                        selectedLabelColor = Color.White,
                        labelColor = Color(0xFFBBBBBB),
                    ),
                )
            }
        }
    }
}

@Composable
private fun LoadingPage(loading: Boolean, message: String?, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            if (message != null) {
                Text(message, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onRetry) { Text("Try again") }
            } else {
                CircularProgressIndicator(color = Accent, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    if (loading) "Finding videos with ${Prefs.language.label} subtitles…" else "Swipe for more",
                    color = Color(0xFFAAAAAA),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
