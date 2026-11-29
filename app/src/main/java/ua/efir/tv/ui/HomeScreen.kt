package ua.efir.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Categories
import ua.efir.tv.data.ChannelUi
import ua.efir.tv.data.EpgState
import ua.efir.tv.data.LoadState
import ua.efir.tv.data.ScanState

@Composable
fun HomeScreen(actions: ChannelActions, modifier: Modifier = Modifier, openCategory: (String) -> Unit) {
    val repo = EfirApp.repo
    val load by repo.load.collectAsStateWithLifecycle()
    val visible by repo.visible.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val recents by repo.prefs.recents.collectAsStateWithLifecycle()
    val now = rememberNow()

    val byId = remember(visible) { visible.associateBy { it.channel.id } }
    val recentItems = remember(byId, recents) { recents.mapNotNull { byId[it] } }
    val favoriteItems = remember(byId, favorites) { favorites.mapNotNull { byId[it] } }
    val rows = remember(visible) {
        val grouped = LinkedHashMap<String, MutableList<ChannelUi>>()
        for (c in visible) for (cat in c.channel.categories) grouped.getOrPut(cat) { ArrayList() } += c
        val order = Categories.homeOrder
        grouped.entries.sortedBy { order.indexOf(it.key).let { i -> if (i < 0) order.size else i } }
    }
    val hero = recentItems.firstOrNull() ?: visible.firstOrNull { it.channel.isUkrainian } ?: visible.firstOrNull()

    when {
        load is LoadState.Loading && visible.isEmpty() -> LoadingState("Завантажуємо канали…")
        load is LoadState.Error && visible.isEmpty() -> EmptyState(
            "Немає з'єднання",
            (load as LoadState.Error).message,
            modifier,
        ) { Button(onClick = { repo.start(forceNetwork = true) }) { Text("Спробувати ще") } }
        else -> LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(scan) }
            item { ScanCard(scan, visible.size) }
            if (hero != null) item { Hero(hero, epg, now, actions, visible) }
            if (visible.isEmpty() && scan.running) {
                item {
                    Text(
                        "Шукаємо робочі канали. Вони з'являтимуться тут одразу після перевірки.",
                        Modifier.padding(20.dp),
                        color = EfirColors.Muted,
                    )
                }
            }
            if (recentItems.isNotEmpty()) {
                item { SectionTitle("Продовжити перегляд") }
                item { ChannelRow(recentItems, epg, now, actions) }
            }
            if (favoriteItems.isNotEmpty()) {
                item { SectionTitle("Улюблені") }
                item { ChannelRow(favoriteItems, epg, now, actions) }
            }
            for ((cat, list) in rows) {
                item(key = "title_$cat") {
                    SectionTitle(Categories.title(cat)) {
                        TextButton(onClick = { openCategory(cat) }) { Text("Усі ${list.size}", color = EfirColors.Yellow) }
                    }
                }
                item(key = "row_$cat") { ChannelRow(list.take(20), epg, now, actions) }
            }
        }
    }
}

@Composable
private fun Header(scan: ScanState) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(EfirColors.heroGradient),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.PlayArrow, null, tint = EfirColors.Yellow) }
        Spacer(Modifier.width(10.dp))
        Text("Ефір", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { EfirApp.repo.start(forceNetwork = true) }, enabled = !scan.running) {
            Icon(Icons.Filled.Refresh, "Оновити")
        }
    }
}

@Composable
private fun ScanCard(scan: ScanState, visibleCount: Int) {
    if (!scan.running) {
        if (scan.lastScan > 0) {
            Text(
                "Працює $visibleCount каналів · перевірено о ${formatTime(scan.lastScan)}",
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = EfirColors.Muted,
            )
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(EfirColors.Surface)
            .padding(14.dp),
    ) {
        Text("Перевіряємо канали: ${scan.checked} з ${scan.total}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { scan.progress },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = EfirColors.Yellow,
            trackColor = Color(0x22FFFFFF),
            drawStopIndicator = {},
        )
        Spacer(Modifier.height(6.dp))
        Text("Знайдено робочих: ${scan.online}", style = MaterialTheme.typography.labelSmall, color = EfirColors.Online)
    }
}

@Composable
private fun Hero(item: ChannelUi, epg: EpgState, now: Long, actions: ChannelActions, all: List<ChannelUi>) {
    val programmes = epg.programmes[item.channel.id].orEmpty()
    val live = programmes.firstOrNull { it.isLive(now) }
    val next = programmes.firstOrNull { it.start >= now }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(EfirColors.heroGradient)
            .padding(20.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(item.channel, size = 64.dp, corner = 18.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    LiveBadge()
                    Spacer(Modifier.height(6.dp))
                    Text(
                        item.channel.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        item.channel.categories.joinToString(" · ") { Categories.title(it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                    )
                }
            }
            if (live != null) {
                Spacer(Modifier.height(16.dp))
                NowPlaying(live, now, next = next)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { actions.play(item.channel.id, all.map { it.channel.id }) },
                colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = Color(0xFF1A1400)),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text("Дивитися", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ChannelRow(items: List<ChannelUi>, epg: EpgState, now: Long, actions: ChannelActions) {
    val ids = remember(items) { items.map { it.channel.id } }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.channel.id }) { item ->
            ChannelCard(item, epg, now, onClick = { actions.play(item.channel.id, ids) }, onLongClick = { actions.details(item.channel.id) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelCard(item: ChannelUi, epg: EpgState, now: Long, onClick: () -> Unit, onLongClick: () -> Unit) {
    val live = epg.programmes[item.channel.id]?.firstOrNull { it.isLive(now) }
    Column(
        Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(18.dp))
                .background(EfirColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            ChannelLogo(item.channel, size = 64.dp)
            Row(Modifier.align(Alignment.TopStart).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusDot(item.status)
                val q = item.channel.streams.getOrNull(item.preferredStream)?.quality
                if (q != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(q, fontSize = 10.sp, color = EfirColors.Muted)
                }
            }
            if (live != null) {
                LinearProgressIndicator(
                    progress = { live.progress(now) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    color = EfirColors.Yellow,
                    trackColor = Color.Transparent,
                    drawStopIndicator = {},
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            item.channel.name,
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            live?.title ?: item.channel.categories.firstOrNull()?.let { Categories.title(it) }.orEmpty(),
            Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = EfirColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
