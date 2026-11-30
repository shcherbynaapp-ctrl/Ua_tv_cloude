package ua.efir.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

/** Групи для фільтра на головній: id -> категорії iptv-org. */
private val homeFilters = listOf(
    "Новини" to setOf("news", "business", "legislative"),
    "Кіно та серіали" to setOf("movies", "series", "classic", "comedy"),
    "Музика" to setOf("music"),
    "Дитячі" to setOf("kids", "animation", "family"),
    "Спорт" to setOf("sports", "outdoor", "auto"),
    "Пізнавальні" to setOf("documentary", "science", "education", "travel", "culture"),
    "Розваги" to setOf("entertainment", "lifestyle", "cooking", "relax"),
)

@Composable
fun HomeScreen(actions: ChannelActions, modifier: Modifier = Modifier, onSearch: () -> Unit, onGuide: () -> Unit) {
    val repo = EfirApp.repo
    val load by repo.load.collectAsStateWithLifecycle()
    val visible by repo.visible.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val recents by repo.prefs.recents.collectAsStateWithLifecycle()
    val now = rememberNow()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }

    val byId = remember(visible) { visible.associateBy { it.channel.id } }
    val recentItems = remember(byId, recents) { recents.mapNotNull { byId[it] } }
    val filters = remember(visible) {
        homeFilters.filter { (_, cats) -> visible.any { v -> v.channel.categories.any { it in cats } } }
    }
    val grid = remember(visible, filter) {
        val cats = homeFilters.firstOrNull { it.first == filter }?.second
        if (cats == null) visible else visible.filter { v -> v.channel.categories.any { it in cats } }
    }
    val gridIds = remember(grid) { grid.map { it.channel.id } }
    val hero = remember(visible, epg, now) {
        // Канал з програмою, що зараз іде, інакше перший український.
        visible.firstOrNull { it.channel.isUkrainian && epg.programmes[it.channel.id]?.any { p -> p.isLive(now) } == true }
            ?: visible.firstOrNull { it.channel.isUkrainian } ?: visible.firstOrNull()
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(108.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        full { Header(onSearch, onGuide) }
        full { ScanBanner(scan, visible.size) }

        // Заглушки, поки йде перше завантаження.
        if (visible.isEmpty() && load !is LoadState.Error) {
            full { Box(Modifier.fillMaxWidth().height(200.dp).shimmer(RoundedCornerShape(28.dp))) }
            items(9) { Box(Modifier.fillMaxWidth().aspectRatio(0.72f).shimmer(RoundedCornerShape(20.dp))) }
        }

        val loadState = load
        if (loadState is LoadState.Error && visible.isEmpty()) {
            full {
                EmptyState("Немає з'єднання", loadState.message) {
                    Button(onClick = { repo.start(forceNetwork = true) }) { Text("Спробувати ще") }
                }
            }
        }

        if (recentItems.isNotEmpty()) {
            full { Text("Нещодавно дивились", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp)) }
            full {
                val ids = recentItems.map { it.channel.id }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(recentItems, key = { it.channel.id }) { item ->
                        Column(
                            Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).focusRing().clickable { actions.play(item.channel.id, ids) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LogoTile(item.channel, size = 76.dp, corner = 20.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                item.channel.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = EfirColors.Text.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (hero != null) full { Hero(hero, epg, now) { actions.play(hero.channel.id, visible.map { it.channel.id }) } }

        if (filters.isNotEmpty()) {
            full {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { FilterPill("Усі", filter == null) { filter = null } }
                    items(filters, key = { it.first }) { (title, _) ->
                        FilterPill(title, filter == title) { filter = if (filter == title) null else title }
                    }
                }
            }
        }

        if (grid.isEmpty() && scan.running) {
            full { EmptyState("Шукаємо робочі канали", "Вони з'являтимуться тут одразу після перевірки.") }
        }

        items(grid, key = { it.channel.id }) { item ->
            GridCard(
                item, epg, now,
                onClick = { actions.play(item.channel.id, gridIds) },
                onLongClick = { actions.menu(item.channel) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

private fun LazyGridScope.full(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun Header(onSearch: () -> Unit, onGuide: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandMark()
        Spacer(Modifier.width(12.dp))
        Text("Ефір", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        IconButton(
            onClick = onGuide,
            modifier = Modifier.size(48.dp).focusRing(CircleShape),
            colors = IconButtonDefaults.iconButtonColors(containerColor = EfirColors.Card),
        ) { Icon(Icons.Outlined.CalendarMonth, "Телепрограма", tint = EfirColors.Text) }
        Spacer(Modifier.width(10.dp))
        IconButton(
            onClick = onSearch,
            modifier = Modifier.size(48.dp).focusRing(CircleShape),
            colors = IconButtonDefaults.iconButtonColors(containerColor = EfirColors.Card),
        ) { Icon(Icons.Filled.Search, "Пошук", tint = EfirColors.Text) }
    }
}

/** Знак додатка: синьо-жовтий квадрат. */
@Composable
fun BrandMark(size: Int = 40) {
    Column(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3.5).dp))) {
        Box(Modifier.fillMaxWidth().weight(1f).background(EfirColors.Blue))
        Box(Modifier.fillMaxWidth().weight(1f).background(EfirColors.Yellow))
    }
}

@Composable
private fun ScanBanner(scan: ScanState, count: Int) {
    if (!scan.running) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EfirColors.Card).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Перевіряємо канали", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${scan.checked} / ${scan.total}", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(scan.progress)
        Spacer(Modifier.height(8.dp))
        Text("Працює: $count", style = MaterialTheme.typography.bodySmall, color = EfirColors.Online)
    }
}

@Composable
private fun Hero(item: ChannelUi, epg: EpgState, now: Long, onPlay: () -> Unit) {
    val (live, _) = nowAndNext(epg.programmes[item.channel.id], now)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(EfirColors.hero)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(28.dp))
            .focusRing(RoundedCornerShape(28.dp))
            .clickable(onClick = onPlay)
            .padding(22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge()
                qualityBadge(item.channel)?.let { Spacer(Modifier.width(10.dp)); HdBadge(text = it) }
            }
            Spacer(Modifier.height(36.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (live != null) "Зараз: ${live.title}" else "Наживо",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EfirColors.Text.copy(alpha = 0.75f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.channel.name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (live != null) {
                        Spacer(Modifier.height(10.dp))
                        ProgressLine(live.progress(now), Modifier.padding(end = 12.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    LogoTile(item.channel, size = 72.dp, corner = 20.dp)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onPlay,
                        colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = EfirColors.OnYellow),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Дивитися", fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        Modifier
            .clip(CircleShape)
            .focusRing(CircleShape)
            .then(
                if (selected) Modifier.background(EfirColors.Yellow)
                else Modifier.border(1.dp, EfirColors.Stroke, CircleShape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        color = if (selected) EfirColors.OnYellow else EfirColors.Text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCard(item: ChannelUi, epg: EpgState, now: Long, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val (live, _) = nowAndNext(epg.programmes[item.channel.id], now)
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .focusRing(RoundedCornerShape(20.dp))
            .background(EfirColors.Card)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
    ) {
        Box {
            LogoTile(item.channel, modifier = Modifier.fillMaxWidth().aspectRatio(1f), size = null, corner = 14.dp)
            if (item.isNew) NewBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.channel.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            qualityBadge(item.channel)?.let { Spacer(Modifier.width(4.dp)); HdBadge(text = it) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            live?.title ?: categoryText(item.channel),
            style = MaterialTheme.typography.bodySmall,
            color = EfirColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        ProgressLine(live?.progress(now) ?: 0f)
    }
}

