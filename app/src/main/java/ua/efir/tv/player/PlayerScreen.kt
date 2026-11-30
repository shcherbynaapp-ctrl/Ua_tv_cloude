package ua.efir.tv.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import ua.efir.tv.EfirApp
import ua.efir.tv.ui.ChannelLogo
import ua.efir.tv.ui.Chip
import ua.efir.tv.ui.EfirColors
import ua.efir.tv.ui.LiveBadge
import ua.efir.tv.ui.NowPlaying
import ua.efir.tv.ui.formatTime
import ua.efir.tv.ui.rememberNow
import kotlin.math.abs

private val resizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Вписати",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Заповнити",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Розтягнути",
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    controller: PlayerController,
    inPip: Boolean,
    overlay: MutableState<Boolean>,
    onBack: () -> Unit,
    onPip: () -> Unit,
) {
    val repo = EfirApp.repo
    val epg by repo.epg.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val now = rememberNow()

    var resizeIndex by remember { mutableIntStateOf(0) }
    var showList by remember { mutableStateOf(false) }
    var interaction by remember { mutableIntStateOf(0) }
    var resizeHint by remember { mutableStateOf<String?>(null) }

    val channel = controller.channel
    val programmes = epg.programmes[controller.channelId].orEmpty()
    val live = programmes.firstOrNull { it.isLive(now) }
    val next = programmes.firstOrNull { it.start >= now }

    fun poke() { interaction++ }

    // Панель ховається через 4 секунди без дій.
    LaunchedEffect(overlay.value, interaction, showList, controller.error) {
        if (overlay.value && !showList && controller.error == null) {
            delay(4_000)
            overlay.value = false
        }
    }
    // При зміні каналу коротко показуємо панель з назвою.
    LaunchedEffect(controller.index) { overlay.value = true; poke() }
    LaunchedEffect(resizeHint) { if (resizeHint != null) { delay(1_200); resizeHint = null } }

    BackHandler(enabled = showList) { showList = false }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { overlay.value = !overlay.value; poke() },
                    onDoubleTap = {
                        resizeIndex = (resizeIndex + 1) % resizeModes.size
                        resizeHint = resizeModes[resizeIndex].second
                    },
                )
            }
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (abs(total) > 120f) { if (total < 0) controller.next() else controller.previous() }
                    },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                    player = controller.player
                }
            },
            update = { view ->
                if (view.player !== controller.player) view.player = controller.player
                view.resizeMode = resizeModes[resizeIndex].first
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (controller.buffering && controller.error == null) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(if (inPip) 24.dp else 48.dp), color = EfirColors.Yellow)
        }

        if (inPip) return@Box

        resizeHint?.let {
            Text(
                it,
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(12.dp)).background(Color(0xAA000000)).padding(horizontal = 16.dp, vertical = 8.dp),
                color = Color.White,
            )
        }

        controller.error?.let { message ->
            Column(
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(20.dp)).background(Color(0xE6131A2B)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(message, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "Можливо, мовник тимчасово вимкнув потік.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EfirColors.Muted,
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { controller.retry() }) { Text("Повторити") }
                    Button(
                        onClick = { controller.next() },
                        colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = Color(0xFF1A1400)),
                    ) { Text("Наступний канал") }
                }
            }
        }

        AnimatedVisibility(overlay.value, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                // Верхня панель: канал і що зараз в ефірі.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color.White) }
                    if (channel != null) {
                        ChannelLogo(channel, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${controller.index + 1}. ${channel.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(8.dp))
                                LiveBadge()
                                if (controller.resolution.isNotEmpty()) { Spacer(Modifier.width(6.dp)); Chip(controller.resolution) }
                                if (channel.streams.size > 1) {
                                    Spacer(Modifier.width(6.dp))
                                    Chip("Джерело ${controller.streamIndex + 1}/${channel.streams.size}")
                                }
                            }
                            if (live != null) {
                                NowPlaying(live, now, Modifier.padding(top = 6.dp).widthIn(max = 420.dp), next = next)
                            }
                        }
                        val fav = channel.id in favorites
                        IconButton(onClick = { repo.prefs.toggleFavorite(channel.id); poke() }) {
                            Icon(
                                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                "Улюблені",
                                tint = if (fav) EfirColors.Yellow else Color.White,
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }

                // Нижня панель керування.
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatTime(now), color = Color.White.copy(alpha = 0.8f))
                    Spacer(Modifier.weight(1f))
                    RoundButton({ controller.previous(); poke() }) { Icon(Icons.Filled.SkipPrevious, "Попередній", tint = Color.White) }
                    Spacer(Modifier.width(16.dp))
                    RoundButton({ controller.togglePlay(); poke() }, big = true) {
                        Icon(
                            if (controller.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            "Пауза",
                            tint = Color(0xFF1A1400),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    RoundButton({ controller.next(); poke() }) { Icon(Icons.Filled.SkipNext, "Наступний", tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        resizeIndex = (resizeIndex + 1) % resizeModes.size
                        resizeHint = resizeModes[resizeIndex].second
                        poke()
                    }) { Icon(Icons.Filled.AspectRatio, "Формат", tint = Color.White) }
                    IconButton(onClick = onPip) { Icon(Icons.Filled.PictureInPictureAlt, "Картинка в картинці", tint = Color.White) }
                    IconButton(onClick = { showList = true; poke() }) { Icon(Icons.AutoMirrored.Filled.List, "Список каналів", tint = Color.White) }
                }
            }
        }

        // Бічний список каналів.
        AnimatedVisibility(
            showList,
            enter = slideInHorizontally { it },
            exit = slideOutHorizontally { it },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = (controller.index - 2).coerceAtLeast(0))
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxHeight().width(340.dp).background(Color(0xF00A0E1A)),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                item {
                    Text("Канали", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                }
                itemsIndexed(controller.playlist, key = { _, id -> id }) { i, id ->
                    val ch = repo.channel(id) ?: return@itemsIndexed
                    val current = i == controller.index
                    val nowProg = epg.programmes[id]?.firstOrNull { it.isLive(now) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (current) EfirColors.SurfaceHigh else Color.Transparent)
                            .clickable { controller.switchTo(i); showList = false }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${i + 1}", Modifier.width(32.dp), color = EfirColors.Muted)
                        ChannelLogo(ch, size = 40.dp, corner = 10.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                ch.name,
                                color = if (current) EfirColors.Yellow else Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            nowProg?.let {
                                Text(it.title, style = MaterialTheme.typography.labelSmall, color = EfirColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundButton(onClick: () -> Unit, big: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(if (big) 64.dp else 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (big) EfirColors.Yellow else Color(0x33FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}
