package com.langscroll.app.data

import android.util.Log
import com.langscroll.app.net.YtDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeProgressiveDashManifestCreator
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import org.schabi.newpipe.extractor.stream.VideoStream
import kotlin.random.Random

/** Something the player can play: either a generated DASH manifest or a plain progressive URL. */
data class PlayableStream(val url: String, val dashManifest: String?)

/** A video that is ready to show: streams picked, subtitles downloaded and paired. */
data class FeedItem(
    val id: String,
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val video: PlayableStream,
    val audio: PlayableStream?,
    val cues: List<Cue>,
    val autoSubs: Boolean,
    val hasEnglish: Boolean,
    val clipStartMs: Long,
    val clipEndMs: Long,
    val categoryLabel: String,
)

/**
 * Finds videos for a language and category by searching YouTube, then keeps the ones that have
 * subtitles in the target language.
 */
class FeedRepository(
    private val language: LearnLanguage,
    private val category: Category,
) {
    private class QueryState(val query: String) {
        var extractor: SearchExtractor? = null
        var nextPage: Page? = null
        var exhausted = false
    }

    private val service = ServiceList.YouTube
    private val queries = category.queries.map { QueryState(it) }.shuffled().toMutableList()
    private val candidates = ArrayDeque<StreamInfoItem>()
    private val queued = HashSet<String>()
    private val mutex = Mutex()

    /** Pulls up to [n] unseen candidate videos, searching for more if needed. */
    suspend fun takeCandidates(n: Int): List<StreamInfoItem> = mutex.withLock {
        withContext(Dispatchers.IO) {
            var attempts = 0
            while (candidates.size < n && attempts < 4 && queries.any { !it.exhausted }) {
                attempts++
                runCatching { searchMore() }.onFailure { Log.w(TAG, "search failed", it) }
            }
            List(minOf(n, candidates.size)) { candidates.removeFirst() }
        }
    }

    val isExhausted: Boolean get() = candidates.isEmpty() && queries.all { it.exhausted }

    private fun searchMore() {
        val open = queries.filter { !it.exhausted }
        if (open.isEmpty()) return
        val q = open[Random.nextInt(open.size)]

        val items: List<StreamInfoItem> = synchronized(NewPipe::class.java) {
            val ex = q.extractor
            if (ex == null) {
                NewPipe.setupLocalization(
                    Localization(language.code, language.region),
                    ContentCountry(language.region),
                )
                val created = service.getSearchExtractor(q.query, listOf("videos"), "")
                created.fetchPage()
                q.extractor = created
                val page = created.initialPage
                q.nextPage = page.nextPage
                page.items.filterIsInstance<StreamInfoItem>()
            } else {
                val next = q.nextPage
                if (next == null || !Page.isValid(next)) {
                    q.exhausted = true
                    emptyList()
                } else {
                    val page = ex.getPage(next)
                    q.nextPage = page.nextPage
                    page.items.filterIsInstance<StreamInfoItem>()
                }
            }
        }
        if (q.nextPage == null) q.exhausted = true

        val fresh = items.filter { item ->
            val id = idOf(item.url)
            val d = item.duration
            id != null && id !in queued && !Prefs.isSeen(id) &&
                item.streamType == StreamType.VIDEO_STREAM &&
                (d <= 0 || d in 20..3 * 3600)
        }.shuffled()
        fresh.forEach { queued.add(idOf(it.url)!!) }
        candidates.addAll(fresh)
    }

    /** Loads a candidate fully. Returns null if it has no usable subtitles or streams. */
    suspend fun resolve(item: StreamInfoItem): FeedItem? = withContext(Dispatchers.IO) {
        try {
            resolveBlocking(item)
        } catch (e: Exception) {
            Log.w(TAG, "skip ${item.url}: ${e.message}")
            stats.errors++
            stats.lastError = "${e.javaClass.simpleName}: ${e.message?.take(120)}"
            null
        }
    }

    /** Why candidates were dropped. Shown to the user when the feed comes up empty. */
    class Stats {
        @Volatile var checked = 0
        @Volatile var wrongLanguage = 0
        @Volatile var noSubs = 0
        @Volatile var subDownloadFailed = 0
        @Volatile var noStreams = 0
        @Volatile var errors = 0
        @Volatile var lastError: String? = null

        override fun toString() =
            "checked $checked · wrong language $wrongLanguage · no subs $noSubs · " +
                "subs blocked $subDownloadFailed · no streams $noStreams · errors $errors" +
                (lastError?.let { "\n$it" } ?: "")
    }

    val stats = Stats()

    private fun resolveBlocking(item: StreamInfoItem): FeedItem? {
        stats.checked++
        val info = StreamInfo.getInfo(service, item.url)
        val lang = language.code

        // ---- pick a subtitle track in the target language ----
        val subs = info.subtitles
        fun SubtitlesStream.isLang(code: String) =
            languageTag.lowercase().let { it == code || it.startsWith("$code-") }

        val autos = subs.filter { it.isAutoGenerated }
        // An auto-generated track tells us what language is actually spoken.
        if (autos.isNotEmpty() && autos.none { it.isLang(lang) }) {
            stats.wrongLanguage++
            return null
        }
        val manual = subs.firstOrNull { !it.isAutoGenerated && it.isLang(lang) }
        val chosen = manual ?: (if (Prefs.allowAutoSubs) autos.firstOrNull { it.isLang(lang) } else null)
        if (chosen == null) {
            stats.noSubs++
            return null
        }

        val joinNoSpace = lang == "ja"
        val target = fetchCues(chosen.content, null, joinNoSpace)
        if (target.size < 4) {
            stats.subDownloadFailed++
            return null
        }

        var english = fetchCues(chosen.content, "en", false)
        if (english.isEmpty()) {
            subs.firstOrNull { it.isLang("en") && !it.isAutoGenerated }?.let {
                english = fetchCues(it.content, null, false)
            }
        }
        val cues = Subtitles.pair(target, english)

        // ---- pick streams ----
        val durationSec = info.duration
        val video = pickVideo(info.videoOnlyStreams)
        val audio = pickAudio(info.audioStreams)
        val playableVideo: PlayableStream
        val playableAudio: PlayableStream?
        if (video != null && audio != null) {
            playableVideo = toPlayable(video.content, video.itagItem, video.deliveryMethod, durationSec)
            playableAudio = toPlayable(audio.content, audio.itagItem, audio.deliveryMethod, durationSec)
        } else {
            val muxed = info.videoStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .maxByOrNull { it.height.coerceAtMost(720) }
            if (muxed == null) {
                stats.noStreams++
                return null
            }
            playableVideo = PlayableStream(muxed.content, null)
            playableAudio = null
        }

        // ---- choose a clip, doomscroll style ----
        val totalMs = if (durationSec > 0) durationSec * 1000 else target.last().endMs
        val clipMs = Prefs.clipLength.seconds * 1000L
        var start = 0L
        var end = totalMs
        if (clipMs > 0 && totalMs > clipMs + 15_000) {
            val lo = (totalMs * 0.05).toLong()
            val hi = (totalMs * 0.7).toLong().coerceAtMost(totalMs - clipMs)
            val inRange = target.filter { it.startMs in lo..hi }
            start = if (inRange.isNotEmpty()) inRange[Random.nextInt(inRange.size)].startMs
            else Random.nextLong(lo, maxOf(lo + 1, hi))
            end = start + clipMs
            // finish the line that is playing when the clip runs out
            target.firstOrNull { end in it.startMs..it.endMs }?.let { end = it.endMs }
            end = end.coerceAtMost(totalMs)
        }

        return FeedItem(
            id = info.id,
            url = info.url,
            title = info.name,
            uploader = info.uploaderName.orEmpty(),
            durationSec = durationSec,
            video = playableVideo,
            audio = playableAudio,
            cues = cues,
            autoSubs = chosen.isAutoGenerated,
            hasEnglish = english.isNotEmpty(),
            clipStartMs = start,
            clipEndMs = end,
            categoryLabel = category.label,
        )
    }

    /** Downloads a caption track, trying json3 first and WebVTT second. */
    private fun fetchCues(content: String, translateTo: String?, joinNoSpace: Boolean): List<Cue> {
        val base = content.replace(Regex("&fmt=[^&]*"), "").replace(Regex("&tlang=[^&]*"), "") +
            (if (translateTo != null) "&tlang=$translateTo" else "")
        val json = Subtitles.parseJson3(YtDownloader.instance.getText("$base&fmt=json3"), joinNoSpace)
        if (json.isNotEmpty()) return json
        return Subtitles.parseVtt(YtDownloader.instance.getText("$base&fmt=vtt"), joinNoSpace)
    }

    private fun pickVideo(streams: List<VideoStream>): VideoStream? {
        val usable = streams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.itagItem != null && it.height in 144..720
        }
        if (usable.isEmpty()) return null
        // Prefer H.264 for hardware decoding everywhere, then the highest resolution up to 720p.
        return usable.maxWithOrNull(
            compareBy<VideoStream>(
                { it.height.coerceAtMost(720) >= 480 },
                { it.codec?.startsWith("avc1") == true },
                { it.height },
            )
        )
    }

    private fun pickAudio(streams: List<AudioStream>): AudioStream? {
        val usable = streams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.itagItem != null
        }
        val original = usable.filter {
            it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
        }.ifEmpty { usable }
        return original.maxWithOrNull(
            compareBy<AudioStream>(
                { it.codec?.startsWith("mp4a") == true },
                { it.averageBitrate.coerceAtMost(160) },
            )
        )
    }

    private fun toPlayable(
        url: String,
        itag: org.schabi.newpipe.extractor.services.youtube.ItagItem?,
        method: DeliveryMethod,
        durationSec: Long,
    ): PlayableStream {
        if (itag != null && method == DeliveryMethod.PROGRESSIVE_HTTP) {
            try {
                val manifest = YoutubeProgressiveDashManifestCreator
                    .fromProgressiveStreamingUrl(url, itag, durationSec)
                return PlayableStream(url, manifest)
            } catch (e: Exception) {
                Log.w(TAG, "DASH manifest failed, falling back to progressive", e)
            }
        }
        return PlayableStream(url, null)
    }

    companion object {
        private const val TAG = "FeedRepository"
        private val ID_RE = Regex("[?&]v=([\\w-]{11})|shorts/([\\w-]{11})|youtu\\.be/([\\w-]{11})")
        fun idOf(url: String): String? =
            ID_RE.find(url)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
    }
}
