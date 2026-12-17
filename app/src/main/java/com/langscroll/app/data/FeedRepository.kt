package com.langscroll.app.data

import android.util.Log
import com.langscroll.app.net.Translator
import com.langscroll.app.net.YtDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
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
    /** A place videos come from: a channel's uploads or a search. Paged lazily. */
    private class Source(val channelUrl: String?, val query: String?) {
        var started = false
        var exhausted = false
        var nextPage: Page? = null
        var searchExtractor: SearchExtractor? = null
        var tabHandler: ListLinkHandler? = null
        val backlog = ArrayList<StreamInfoItem>()
        val isChannel get() = channelUrl != null
        override fun toString() = channelUrl ?: "search: $query"
    }

    private val service = ServiceList.YouTube

    init {
        // Titles and metadata in the language being learned, not YouTube's English auto-translation.
        synchronized(NewPipe::class.java) {
            NewPipe.setupLocalization(
                Localization(language.code, language.region),
                ContentCountry(language.region),
            )
        }
    }
    private val sources: MutableList<Source> = (
        category.channels.map { Source("https://www.youtube.com/$it", null) } +
            category.queries.map { Source(null, it) }
        ).toMutableList()
    private val fromSearch = HashSet<String>()
    private val queued = HashSet<String>()
    private val knownChannels = HashSet<String>()
    private val mutex = Mutex()

    /**
     * Pulls up to [n] unseen candidate videos. Each one comes from a freshly picked source, so
     * a batch mixes channels and searches instead of being one search page in a row.
     */
    suspend fun takeCandidates(n: Int): List<StreamInfoItem> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val out = ArrayList<StreamInfoItem>()
            var failures = 0
            while (out.size < n && failures < 6) {
                val src = pickSource() ?: break
                if (src.backlog.isEmpty()) {
                    runCatching { fetchMore(src) }.onFailure {
                        Log.w(TAG, "source failed: $src", it)
                        src.exhausted = true
                        stats.lastError = "$src: ${it.javaClass.simpleName} ${it.message?.take(80)}"
                    }
                }
                if (src.backlog.isEmpty()) {
                    failures++
                    continue
                }
                out.add(src.backlog.removeAt(Random.nextInt(src.backlog.size)))
            }
            out
        }
    }

    val isExhausted: Boolean get() = sources.all { it.exhausted && it.backlog.isEmpty() }

    /** Channels are far more reliable than search, so they get picked most of the time. */
    private fun pickSource(): Source? {
        val open = sources.filter { !it.exhausted || it.backlog.isNotEmpty() }
        if (open.isEmpty()) return null
        val channels = open.filter { it.isChannel }
        val searches = open.filter { !it.isChannel }
        val pool = when {
            channels.isEmpty() -> searches
            searches.isEmpty() -> channels
            Random.nextFloat() < 0.7f -> channels
            else -> searches
        }
        return pool[Random.nextInt(pool.size)]
    }

    private fun fetchMore(src: Source) {
        val items: List<StreamInfoItem> = if (src.isChannel) fetchChannel(src) else fetchSearch(src)
        if (src.started && (src.nextPage == null || !Page.isValid(src.nextPage))) src.exhausted = true
        if (src.exhausted && items.isEmpty()) return

        val fresh = items.filter { item ->
            val id = idOf(item.url)
            val d = item.duration
            id != null && id !in queued && !Prefs.isSeen(id) &&
                item.streamType == StreamType.VIDEO_STREAM &&
                (d <= 0 || d in 20..3 * 3600) &&
                (src.isChannel || titleLooksRight(item.name))
        }
        fresh.forEach {
            val id = idOf(it.url)!!
            queued.add(id)
            if (!src.isChannel) fromSearch.add(id)
        }
        src.backlog.addAll(fresh)
    }

    private fun fetchChannel(src: Source): List<StreamInfoItem> {
        if (!src.started) {
            src.started = true
            val channel = ChannelInfo.getInfo(service, src.channelUrl!!)
            knownChannels.add(channel.url)
            val tab = channel.tabs.firstOrNull { ChannelTabs.VIDEOS in it.contentFilters }
                ?: run { src.exhausted = true; return emptyList() }
            src.tabHandler = tab
            val info = ChannelTabInfo.getInfo(service, tab)
            src.nextPage = info.nextPage
            return info.relatedItems.filterIsInstance<StreamInfoItem>()
        }
        val next = src.nextPage ?: return emptyList()
        val page = ChannelTabInfo.getMoreItems(service, src.tabHandler!!, next)
        src.nextPage = page.nextPage
        return page.items.filterIsInstance<StreamInfoItem>()
    }

    private fun fetchSearch(src: Source): List<StreamInfoItem> = synchronized(NewPipe::class.java) {
        val ex = src.searchExtractor
        if (ex == null) {
            src.started = true
            NewPipe.setupLocalization(
                Localization(language.code, language.region),
                ContentCountry(language.region),
            )
            val created = service.getSearchExtractor(src.query!!, listOf("videos"), "")
            created.fetchPage()
            src.searchExtractor = created
            val page = created.initialPage
            src.nextPage = page.nextPage
            page.items.filterIsInstance<StreamInfoItem>()
        } else {
            val next = src.nextPage ?: return@synchronized emptyList()
            val page = ex.getPage(next)
            src.nextPage = page.nextPage
            page.items.filterIsInstance<StreamInfoItem>()
        }
    }

    /**
     * Cheap check on search results before loading anything. YouTube search mixes in plenty of
     * Chinese and English videos, so Japanese titles must contain kana and German titles some
     * German.
     */
    private fun titleLooksRight(title: String): Boolean = when (language.code) {
        "ja" -> KANA.containsMatchIn(title)
        "de" -> GERMAN_HINT.containsMatchIn(title)
        else -> true
    }

    /** When a search result turns out good, follow its channel too. */
    private fun discoverChannel(channelUrl: String?) {
        if (channelUrl.isNullOrBlank() || channelUrl in knownChannels) return
        if (sources.count { it.isChannel } >= 40) return
        knownChannels.add(channelUrl)
        sources.add(Source(channelUrl, null))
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
        @Volatile var translateFailed = 0
        @Volatile var lastError: String? = null

        override fun toString() =
            "checked $checked · wrong language $wrongLanguage · no subs $noSubs · " +
                "subs blocked $subDownloadFailed · no streams $noStreams · errors $errors · " +
                "no English $translateFailed" +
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
        // The original audio track's locale, when YouTube gives one, says what is spoken.
        val originalAudioLang = info.audioStreams
            .firstOrNull { it.audioTrackType == AudioTrackType.ORIGINAL && it.audioLocale != null }
            ?.audioLocale?.language?.lowercase()
        val wrongLanguage = when {
            originalAudioLang != null -> originalAudioLang != lang
            // Lots of auto tracks means AI dubbing; we can't tell the real language.
            autos.size > 3 -> true
            // Otherwise the auto-generated track tells us what language is spoken.
            else -> autos.isNotEmpty() && autos.none { it.isLang(lang) }
        }
        if (wrongLanguage) {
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
        val target = Subtitles.mergeSentences(fetchCues(chosen.content, null, joinNoSpace), joinNoSpace)
        if (target.size < 4) {
            stats.subDownloadFailed++
            return null
        }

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

        if (info.id in fromSearch) {
            runBlocking { mutex.withLock { discoverChannel(info.uploaderUrl) } }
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

        // ---- English for the lines in the clip ----
        val inClip = target.filter { it.endMs > start && it.startMs < end }.take(600)
        var cues = target
        var hasEnglish = false
        val translated = Translator.translateLines(inClip.map { it.text }, lang)
        if (translated != null) {
            val byStart = inClip.indices.associate { inClip[it].startMs to translated[it] }
            cues = target.map { c -> byStart[c.startMs]?.let { c.copy(english = it) } ?: c }
            hasEnglish = true
        } else {
            // Fall back to a human-made English track, matched by time.
            subs.firstOrNull { it.isLang("en") && !it.isAutoGenerated }?.let {
                val english = fetchCues(it.content, null, false)
                if (english.isNotEmpty()) {
                    cues = Subtitles.pair(target, english)
                    hasEnglish = true
                }
            }
            if (!hasEnglish) stats.translateFailed++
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
            hasEnglish = hasEnglish,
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
        private val KANA = Regex("[\\u3040-\\u30ff]")
        private val GERMAN_HINT = Regex(
            "[äöüßÄÖÜ]|\\b(der|die|das|und|ist|ich|wir|mit|für|nicht|ein|eine|auf|zu|im|mein|meine|wie|was|so|auch|deutsch|deutschland)\\b",
            RegexOption.IGNORE_CASE,
        )
        private val ID_RE = Regex("[?&]v=([\\w-]{11})|shorts/([\\w-]{11})|youtu\\.be/([\\w-]{11})")
        fun idOf(url: String): String? =
            ID_RE.find(url)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }
    }
}
