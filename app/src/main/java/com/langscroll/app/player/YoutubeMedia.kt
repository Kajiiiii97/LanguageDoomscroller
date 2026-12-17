package com.langscroll.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.DefaultDashChunkSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.langscroll.app.data.FeedItem
import com.langscroll.app.data.PlayableStream
import com.langscroll.app.net.YtDownloader
import java.io.ByteArrayInputStream

/**
 * Talks to googlevideo.com the way YouTube's own web player does: the byte range goes into a
 * `range` query parameter and the request is a small POST. Plain Range headers on large
 * unbounded requests tend to get throttled or rejected.
 */
@OptIn(UnstableApi::class)
class YoutubeDataSource(private val upstream: DataSource) : DataSource {
    private var requestNumber = 0

    override fun addTransferListener(transferListener: TransferListener) =
        upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri.toString()
        if (!uri.contains("googlevideo.com")) return upstream.open(dataSpec)

        val sb = StringBuilder(uri)
        val unbounded = dataSpec.length == C.LENGTH_UNSET.toLong()
        if (!(dataSpec.position == 0L && unbounded)) {
            sb.append("&range=").append(dataSpec.position).append('-')
            if (!unbounded) sb.append(dataSpec.position + dataSpec.length - 1)
        }
        sb.append("&rn=").append(requestNumber++)

        val headers = HashMap(dataSpec.httpRequestHeaders)
        if (uri.contains("c=WEB")) {
            headers["Origin"] = "https://www.youtube.com"
            headers["Referer"] = "https://www.youtube.com/"
        }
        val spec = dataSpec.buildUpon()
            .setUri(Uri.parse(sb.toString()))
            .setPosition(0)
            .setLength(C.LENGTH_UNSET.toLong())
            .setHttpMethod(DataSpec.HTTP_METHOD_POST)
            .setHttpBody(byteArrayOf(0x78, 0))
            .setHttpRequestHeaders(headers)
            .build()
        return upstream.open(spec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        upstream.read(buffer, offset, length)

    override fun getUri(): Uri? = upstream.uri
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders
    override fun close() = upstream.close()

    class Factory : DataSource.Factory {
        private val http = DefaultHttpDataSource.Factory()
            .setUserAgent(YtDownloader.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

        override fun createDataSource(): DataSource = YoutubeDataSource(http.createDataSource())
    }
}

@OptIn(UnstableApi::class)
object PlayerFactory {
    private val dataSourceFactory by lazy { YoutubeDataSource.Factory() }

    fun create(context: Context): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            // Short buffers: the feed preloads the next video, so keep memory use low.
            .setBufferDurationsMs(8_000, 30_000, 1_000, 2_000)
            .build()
        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
    }

    fun mediaSourceFor(item: FeedItem): MediaSource {
        val video = sourceFor(item.video, item.id + "-v")
        val audio = item.audio?.let { sourceFor(it, item.id + "-a") } ?: return video
        return MergingMediaSource(true, video, audio)
    }

    private fun sourceFor(stream: PlayableStream, key: String): MediaSource {
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(stream.url))
            .setCustomCacheKey(key)
            .build()
        val manifest = stream.dashManifest
        if (manifest != null) {
            try {
                val parsed = DashManifestParser().parse(
                    Uri.parse(stream.url),
                    ByteArrayInputStream(manifest.toByteArray()),
                )
                return DashMediaSource.Factory(
                    DefaultDashChunkSource.Factory(dataSourceFactory),
                    dataSourceFactory,
                ).createMediaSource(parsed, mediaItem)
            } catch (_: Exception) {
                // fall through to progressive
            }
        }
        return ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)
    }
}
