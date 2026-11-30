package ua.efir.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Channel
import ua.efir.tv.data.Http
import ua.efir.tv.data.Stream

/**
 * Керує ExoPlayer: вмикає канал, при помилці перемикається на резервний потік,
 * а якщо жоден не працює, повідомляє про це.
 */
@OptIn(UnstableApi::class)
class PlayerController(private val context: Context, val playlist: List<String>, startId: String) {

    var index by mutableIntStateOf(playlist.indexOf(startId).coerceAtLeast(0))
        private set
    var buffering by mutableStateOf(true)
        private set
    var playing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var streamIndex by mutableIntStateOf(0)
        private set
    var resolution by mutableStateOf("")
        private set

    val channelId: String get() = playlist.getOrElse(index) { playlist.first() }
    val channel: Channel? get() = EfirApp.repo.channel(channelId)

    private var triedAsHls = false

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(8_000, 30_000, 1_500, 3_000)
                .build(),
        )
        .build()
        .apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    buffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) {
                        error = null
                        EfirApp.repo.reportPlayback(channelId, streamIndex)
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) {
                    this@PlayerController.resolution = if (size.height > 0) "${size.height}p" else ""
                }

                override fun onPlayerError(e: PlaybackException) = handleError(e)
            })
        }

    init {
        playCurrent()
    }

    fun playCurrent(startStream: Int? = null) {
        val ch = channel
        if (ch == null || ch.streams.isEmpty()) {
            error = "Канал недоступний"
            return
        }
        error = null
        triedAsHls = false
        val preferred = startStream
            ?: EfirApp.repo.visible.value.firstOrNull { it.channel.id == ch.id }?.preferredStream
            ?: 0
        streamIndex = preferred.coerceIn(0, ch.streams.lastIndex)
        EfirApp.repo.prefs.addRecent(ch.id)
        load(ch.streams[streamIndex], forceHls = false)
    }

    private fun load(stream: Stream, forceHls: Boolean) {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(stream.userAgent ?: Http.DEFAULT_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        stream.referrer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }

        val url = stream.url
        val mime = when {
            forceHls || url.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
            url.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val item = MediaItem.Builder().setUri(url).apply { if (mime != null) setMimeType(mime) }.build()
        val source = DefaultMediaSourceFactory(http).createMediaSource(item)
        buffering = true
        player.setMediaSource(source)
        player.prepare()
        player.play()
    }

    private fun handleError(e: PlaybackException) {
        val ch = channel ?: return
        val stream = ch.streams.getOrNull(streamIndex)
        // Багато потоків без розширення .m3u8 насправді HLS: пробуємо ще раз як HLS.
        if (stream != null && !triedAsHls && !stream.url.contains(".m3u8", true) && !stream.url.contains(".mpd", true)) {
            triedAsHls = true
            load(stream, forceHls = true)
            return
        }
        if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            player.seekToDefaultPosition()
            player.prepare()
            return
        }
        // Пробуємо наступний резервний потік.
        if (streamIndex < ch.streams.lastIndex) {
            streamIndex++
            triedAsHls = false
            load(ch.streams[streamIndex], forceHls = false)
            return
        }
        EfirApp.repo.reportPlayback(ch.id, -1)
        buffering = false
        error = "Канал зараз не транслюється"
    }

    fun retry() = playCurrent(0)

    fun next() = switchTo(index + 1)
    fun previous() = switchTo(index - 1)

    fun switchTo(newIndex: Int) {
        if (playlist.isEmpty()) return
        index = ((newIndex % playlist.size) + playlist.size) % playlist.size
        playCurrent()
    }

    fun switchToId(id: String) {
        val i = playlist.indexOf(id)
        if (i >= 0) switchTo(i)
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else {
            // Для прямого ефіру після паузи повертаємось до "живої" точки.
            if (player.isCurrentMediaItemLive) player.seekToDefaultPosition()
            player.play()
        }
    }

    fun release() = player.release()
}
