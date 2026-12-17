package com.langscroll.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.langscroll.app.data.FeedItem
import com.langscroll.app.data.FeedRepository
import com.langscroll.app.data.Prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

class FeedViewModel : ViewModel() {

    val items = mutableStateListOf<FeedItem>()
    var loading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    /** Bumped every time the feed is rebuilt, so the pager can jump back to the top. */
    var generation by mutableIntStateOf(0)
        private set

    private var repo: FeedRepository = newRepo()
    private var fillJob: Job? = null
    private var currentIndex = 0

    init {
        ensureBuffer()
    }

    private fun newRepo() = FeedRepository(Prefs.language, Prefs.language.category(Prefs.categoryId))

    /** Throw the feed away and start again, e.g. after switching language or category. */
    fun reload() {
        fillJob?.cancel()
        items.clear()
        currentIndex = 0
        message = null
        generation++
        repo = newRepo()
        ensureBuffer()
    }

    fun onPageShown(index: Int) {
        currentIndex = index
        items.getOrNull(index)?.let { Prefs.markSeen(it.id) }
        ensureBuffer()
    }

    fun skipBroken(index: Int) {
        // Leave it in place (removing would shift the pager), just make sure more are coming.
        ensureBuffer()
    }

    private fun ensureBuffer() {
        if (fillJob?.isActive == true) return
        if (items.size - currentIndex > BUFFER_AHEAD) return
        val myRepo = repo
        fillJob = viewModelScope.launch {
            loading = true
            var emptyRounds = 0
            try {
                while (items.size - currentIndex <= BUFFER_AHEAD) {
                    val batch = myRepo.takeCandidates(PARALLEL)
                    if (batch.isEmpty()) {
                        if (myRepo.isExhausted || ++emptyRounds >= 3) {
                            if (items.isEmpty()) message = "Couldn't find videos right now. " +
                                "Check your connection, or try another category.\n\n" + myRepo.stats
                            break
                        }
                        continue
                    }
                    val resolved = batch.map { async { myRepo.resolve(it) } }.awaitAll()
                    if (myRepo !== repo) return@launch
                    resolved.filterNotNull().forEach { item ->
                        if (items.none { it.id == item.id }) items.add(item)
                    }
                    if (items.isNotEmpty()) message = null
                    // Give up after a long dry spell instead of hammering YouTube forever.
                    if (items.isEmpty() && myRepo.stats.checked >= 40) {
                        message = "No playable videos with ${Prefs.language.label} subtitles found yet.\n\n" + myRepo.stats
                        break
                    }
                }
            } finally {
                if (myRepo === repo) loading = false
            }
        }
    }

    companion object {
        private const val BUFFER_AHEAD = 3
        private const val PARALLEL = 4
    }
}
