package ua.efir.tv.ui

import android.content.Context
import android.graphics.Matrix
import android.net.ConnectivityManager
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Channel
import ua.efir.tv.data.Http

/**
 * Мікропрев'ю для героя на головній: беззвучний живий кадр каналу в низькій якості.
 * Один плеєр на весь карусель. На мобільному інтернеті відео грає кілька секунд
 * і завмирає на останньому кадрі, щоб не витрачати трафік.
 */
object PreviewFrames {
    /** Останні кадри каналів: показуємо одразу, поки потік ще завантажується. */
    val frames = mutableStateMapOf<String, ImageBitmap>()
}

@OptIn(UnstableApi::class)
@Composable
fun HeroLivePreview(channel: Channel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) started = true
            if (e == Lifecycle.Event.ON_STOP) started = false
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val player = remember {
        ExoPlayer.Builder(context)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(2_500, 8_000, 1_000, 1_500).build())
            .build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_OFF
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setMaxVideoSize(854, 480)
                    .setMaxVideoBitrate(1_200_000)
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
    }
    val textureView = remember { TextureView(context) }
    var shownId by remember { mutableStateOf<String?>(null) }
    var videoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }

    DisposableEffect(player) {
        player.setVideoTextureView(textureView)
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { shownId = player.currentMediaItem?.mediaId }
            override fun onVideoSizeChanged(size: VideoSize) { videoSize = size }
            override fun onPlayerError(error: PlaybackException) { player.stop() }
        }
        player.addListener(listener)
        onDispose {
            grab(textureView, shownId)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(channel.id, started) {
        if (!started) { grab(textureView, shownId); player.stop(); return@LaunchedEffect }
        // Не вмикаємо потік, якщо користувач лише пролистує карусель.
        delay(600)
        if (shownId != channel.id) shownId = null
        val stream = channel.streams.getOrNull(
            EfirApp.repo.visible.value.firstOrNull { it.channel.id == channel.id }?.preferredStream ?: 0,
        ) ?: channel.streams.firstOrNull() ?: return@LaunchedEffect
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(stream.userAgent ?: Http.DEFAULT_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(12_000)
        stream.referrer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }
        val mime = when {
            stream.url.contains(".mpd", true) -> MimeTypes.APPLICATION_MPD
            else -> MimeTypes.APPLICATION_M3U8
        }
        val item = MediaItem.Builder().setMediaId(channel.id).setUri(stream.url).setMimeType(mime).build()
        player.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(item))
        player.prepare()
        player.play()
        try {
            if (metered(context)) {
                // Мобільний інтернет: кілька секунд руху, потім застиглий кадр.
                while (shownId != channel.id) delay(300)
                delay(6_000)
                grab(textureView, channel.id)
                player.stop()
            } else {
                // Wi-Fi: живе відео, кадр оновлюємо час від часу.
                while (true) {
                    delay(4_000)
                    if (shownId == channel.id) grab(textureView, channel.id)
                }
            }
        } finally {
            grab(textureView, shownId)
        }
    }

    val frame = PreviewFrames.frames[channel.id]
    val live = shownId == channel.id
    val videoAlpha by animateFloatAsState(if (live) 1f else 0f, tween(500), label = "preview")
    Box(modifier.clipToBounds()) {
        if (frame != null) {
            Image(frame, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        AndroidView(
            factory = { textureView },
            modifier = Modifier.fillMaxSize().alpha(videoAlpha),
            update = { tv -> centerCrop(tv, videoSize) },
        )
    }
}

private fun grab(tv: TextureView, id: String?) {
    if (id == null || !tv.isAvailable) return
    val w = 480
    val h = (w * tv.height.toFloat() / tv.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
    runCatching { tv.getBitmap(w, h) }.getOrNull()?.let { PreviewFrames.frames[id] = it.asImageBitmap() }
}

private fun centerCrop(tv: TextureView, size: VideoSize) {
    fun apply() {
        val vw = size.width * size.pixelWidthHeightRatio
        val vh = size.height.toFloat()
        val w = tv.width.toFloat()
        val h = tv.height.toFloat()
        if (vw <= 0f || vh <= 0f || w <= 0f || h <= 0f) return
        val scale = maxOf(w / vw, h / vh)
        tv.setTransform(Matrix().apply { setScale(vw * scale / w, vh * scale / h, w / 2, h / 2) })
    }
    if (tv.width > 0) apply() else tv.post { apply() }
}

private fun metered(context: Context): Boolean =
    (context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).isActiveNetworkMetered
