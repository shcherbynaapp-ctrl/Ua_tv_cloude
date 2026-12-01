package ua.efir.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Channel
import ua.efir.tv.data.ChannelUi
import ua.efir.tv.data.EpgState
import ua.efir.tv.data.LoadState
import ua.efir.tv.data.Programme
import ua.efir.tv.data.Regions
import ua.efir.tv.data.ScanState
import ua.efir.tv.widget.WidgetData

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
fun HomeScreen(
    actions: ChannelActions,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit,
    onGuide: () -> Unit,
    onRegions: () -> Unit = {},
    openRegion: (String) -> Unit = {},
) {
    val repo = EfirApp.repo
    val load by repo.load.collectAsStateWithLifecycle()
    val visible by repo.visible.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val recents by repo.prefs.recents.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val settings by repo.prefs.settings.collectAsStateWithLifecycle()
    val reminders by repo.prefs.reminders.collectAsStateWithLifecycle()
    val now = rememberNow()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val toggleReminder = rememberReminderToggle()

    val byId = remember(visible) { visible.associateBy { it.channel.id } }
    // Передача, що йде зараз, для кожного каналу: рахуємо один раз на екран.
    val live = remember(epg, now) {
        val m = HashMap<String, Programme>()
        for ((id, list) in epg.programmes) list.firstOrNull { it.isLive(now) }?.let { m[id] = it }
        m
    }
    val recentItems = remember(byId, recents) { recents.mapNotNull { byId[it] } }
    val onAir = remember(visible, live, favorites) {
        visible.filter { it.channel.id in live }
            .sortedWith(compareBy<ChannelUi>({ it.channel.id !in favorites }, { !it.channel.isUkrainian }))
    }
    // Герой: що зараз іде (спершу останній канал, потім улюблені й головні), до 5 слайдів.
    val hero = remember(onAir, recentItems, visible) {
        val first = recentItems.firstOrNull()
        (listOfNotNull(first) + onAir + visible.take(3)).distinctBy { it.channel.id }.take(5)
    }
    val visibleChannels = remember(visible) { visible.map { it.channel } }
    val evening = remember(visibleChannels, epg, now / (10 * 60_000)) {
        WidgetData.evening(visibleChannels, epg.programmes, now).take(4)
    }
    val film = remember(evening) { evening.firstOrNull { WidgetData.isFilm(it.second) } ?: evening.firstOrNull() }
    val news = remember(onAir, live) {
        val ru = Regex("[ыэъёЫЭЪЁ]")
        onAir.filter { v ->
            v.channel.categories.any { it == "news" } && v.channel.isUkrainian && !ru.containsMatchIn(v.channel.name) &&
                !ru.containsMatchIn(live[v.channel.id]?.title.orEmpty())
        }.take(3)
    }
    val region = Regions.byCode(settings.myRegion)
    val regionCount = remember(visible, region) { region?.let { r -> visible.count { r.code in it.channel.regions } } ?: 0 }
    val filters = remember(visible) {
        homeFilters.filter { (_, cats) -> visible.any { v -> v.channel.categories.any { it in cats } } }
    }
    val grid = remember(visible, filter) {
        val cats = homeFilters.firstOrNull { it.first == filter }?.second
        if (cats == null) visible else visible.filter { v -> v.channel.categories.any { it in cats } }
    }
    val gridIds = remember(grid) { grid.map { it.channel.id } }
    val allIds = remember(visible) { visible.map { it.channel.id } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        full("hero") {
            Box(Modifier.bleed()) {
            if (hero.isEmpty()) {
                HeroSkeleton(onSearch, onGuide, load is LoadState.Error)
            } else {
                HeroPager(hero, live, now, favorites, onSearch, onGuide, onPlay = { id -> actions.play(id, allIds) })
            }
            }
        }
        val loadState = load
        if (loadState is LoadState.Error && visible.isEmpty()) {
            full("error") {
                EmptyState("Немає з'єднання", loadState.message) {
                    Button(onClick = { repo.start(forceNetwork = true) }) { Text("Спробувати ще") }
                }
            }
        }
        if (scan.running) full("scan") { ScanBanner(scan, visible.size) }

        if (recentItems.size > 1) {
            full("recents_t") { SectionTitle("Нещодавно") }
            full("recents") {
                val ids = recentItems.map { it.channel.id }
                LazyRow(Modifier.bleed(), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recentItems, key = { it.channel.id }) { item ->
                        Column(
                            Modifier.width(64.dp).clip(RoundedCornerShape(16.dp)).focusRing(RoundedCornerShape(16.dp))
                                .clickable { actions.play(item.channel.id, ids) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LogoTile(item.channel, size = 64.dp, corner = 20.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(item.channel.name, style = MaterialTheme.typography.labelSmall, color = EfirColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (onAir.isNotEmpty()) {
            full("onair_t") { SectionTitle("Зараз в ефірі", "Програма", onGuide) }
            full("onair") {
                val state = rememberLazyListState()
                val items = onAir.take(15)
                val ids = items.map { it.channel.id }
                LazyRow(
                    Modifier.bleed(),
                    state = state,
                    flingBehavior = rememberSnapFlingBehavior(state),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items.size) { i ->
                        val item = items[i]
                        val p = live[item.channel.id] ?: return@items
                        StripCard(item, p, now, onClick = { actions.play(item.channel.id, ids) }, onLongClick = { actions.menu(item.channel) })
                    }
                }
            }
        }

        // ---------------------------------------------- віджети
        if (film != null || region != null || news.isNotEmpty()) {
            full("widgets_t") { SectionTitle("Для вас") }
            full("widgets") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (film != null) {
                            PrimeCard(film.first, film.second, now, Modifier.weight(1f)) { actions.play(film.first.id, listOf(film.first.id)) }
                        }
                        RegionCard(region?.name, regionCount, Modifier.weight(1f)) {
                            if (region != null) openRegion(region.code) else onRegions()
                        }
                    }
                    if (news.isNotEmpty()) {
                        NewsCard(news, live) { id -> actions.play(id, news.map { it.channel.id }) }
                    }
                }
            }
        }
        if (evening.isNotEmpty()) {
            full("tonight_t") { SectionTitle("Сьогодні ввечері", "Сітка", onGuide) }
            full("tonight") {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(EfirColors.Card).padding(vertical = 6.dp),
                ) {
                    for ((ch, p) in evening.sortedBy { it.second.start }) {
                        TonightRow(ch, p, "${ch.id}|${p.start}" in reminders, onOpen = { actions.play(ch.id, listOf(ch.id)) }) { toggleReminder(ch, p) }
                    }
                }
            }
        }

        if (visible.isNotEmpty()) full("all_t") { SectionTitle("Усі канали", "${visible.size}") }
        if (filters.isNotEmpty()) {
            full("filters") {
                LazyRow(Modifier.bleed(), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterPill("Усі", filter == null) { filter = null } }
                    items(filters, key = { it.first }) { (title, _) ->
                        FilterPill(title, filter == title) { filter = if (filter == title) null else title }
                    }
                }
            }
        }
        if (visible.isEmpty() && load !is LoadState.Error) {
            items(6, contentType = { "sk" }) {
                Box(Modifier.fillMaxWidth().height(128.dp).shimmer(RoundedCornerShape(20.dp)))
            }
        }
        if (grid.isEmpty() && scan.running) {
            full("searching") { EmptyState("Шукаємо робочі канали", "Вони з'являтимуться тут одразу після перевірки.") }
        }
        items(grid, key = { it.channel.id }, contentType = { "channel" }) { item ->
            ChannelCard(
                item, live[item.channel.id], now,
                onClick = { actions.play(item.channel.id, gridIds) },
                onLongClick = { actions.menu(item.channel) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/** Розтягує елемент на всю ширину екрана, ігноруючи бічні відступи сітки. */
private fun Modifier.bleed(h: Dp = 16.dp): Modifier = layout { m, c ->
    val extra = h.roundToPx() * 2
    val p = m.measure(c.copy(minWidth = c.minWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

private fun LazyGridScope.full(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

private fun minutesLeft(p: Programme, now: Long): String {
    val m = ((p.stop - now) / 60_000).toInt().coerceAtLeast(1)
    return if (m >= 60) "ще ${m / 60} год ${m % 60} хв" else "ще $m хв"
}

private fun untilText(start: Long, now: Long): String {
    val m = ((start - now) / 60_000).toInt().coerceAtLeast(0)
    return when {
        m == 0 -> "вже починається"
        m < 60 -> "через $m хв"
        else -> "через ${m / 60} год ${m % 60} хв"
    }
}

// ---------------------------------------------------------------- герой

/** Кольорове «сяйво» за героєм: тон каналу, рожевий і жовтий відблиски. */
private fun Modifier.aurora(tint: Color): Modifier = drawBehind {
    drawRect(EfirColors.Background)
    drawRect(Brush.radialGradient(listOf(tint.copy(alpha = 0.95f), Color.Transparent), center = Offset(size.width * 0.15f, size.height * 0.05f), radius = size.width * 1.0f))
    drawRect(Brush.radialGradient(listOf(EfirColors.Pink.copy(alpha = 0.75f), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.3f), radius = size.width * 0.75f))
    drawRect(Brush.radialGradient(listOf(EfirColors.Yellow.copy(alpha = 0.28f), Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.95f), radius = size.width * 0.7f))
    drawRect(Brush.verticalGradient(0.35f to Color.Transparent, 1f to EfirColors.Background))
}

@Composable
private fun HeroTopBar(onSearch: () -> Unit, onGuide: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            buildAnnotated(),
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, letterSpacing = (-0.5).sp),
            modifier = Modifier.weight(1f),
        )
        GlassIcon(Icons.Outlined.CalendarMonth, "Телепрограма", onGuide)
        Spacer(Modifier.width(8.dp))
        GlassIcon(Icons.Filled.Search, "Пошук", onSearch)
    }
}

private fun buildAnnotated() = androidx.compose.ui.text.buildAnnotatedString {
    append("Ефір")
    pushStyle(androidx.compose.ui.text.SpanStyle(color = EfirColors.Yellow))
    append(".")
    pop()
}

@Composable
private fun GlassIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(EfirColors.Glass).focusRing(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(21.dp)) }
}

@Composable
private fun HeroSkeleton(onSearch: () -> Unit, onGuide: () -> Unit, error: Boolean) {
    Column(Modifier.fillMaxWidth().height(420.dp).aurora(EfirColors.Blue)) {
        HeroTopBar(onSearch, onGuide)
        Spacer(Modifier.weight(1f))
        if (!error) {
            Column(Modifier.padding(20.dp)) {
                Box(Modifier.width(120.dp).height(28.dp).shimmer(RoundedCornerShape(14.dp)))
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth(0.85f).height(36.dp).shimmer(RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(36.dp).shimmer(RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth().height(52.dp).shimmer(CircleShape))
            }
        }
    }
}

@Composable
private fun HeroPager(
    items: List<ChannelUi>,
    live: Map<String, Programme>,
    now: Long,
    favorites: List<String>,
    onSearch: () -> Unit,
    onGuide: () -> Unit,
    onPlay: (String) -> Unit,
) {
    val pager = rememberPagerState { items.size }
    // Слайди гортаються самі, поки користувач їх не чіпає.
    LaunchedEffect(pager, items.size) {
        while (items.size > 1) {
            delay(12_000)
            if (!pager.isScrollInProgress) pager.animateScrollToPage((pager.currentPage + 1) % items.size)
        }
    }
    Box(Modifier.fillMaxWidth().height(420.dp)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val item = items[page]
            val ch = item.channel
            val p = live[ch.id]
            Box(Modifier.fillMaxSize().aurora(EfirColors.tint(ch.name)).clickable { onPlay(ch.id) }) {
                // Мікропрев'ю: живий кадр з трансляції замість порожнього фону.
                val previewMod = Modifier.fillMaxWidth().fillMaxHeight(0.78f).align(Alignment.TopCenter)
                if (page == pager.settledPage) {
                    HeroLivePreview(ch, previewMod)
                } else {
                    PreviewFrames.frames[ch.id]?.let { Image(it, null, previewMod, contentScale = ContentScale.Crop) }
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.22f to Color.Transparent,
                            0.4f to EfirColors.Background.copy(alpha = 0.25f),
                            0.62f to EfirColors.Background.copy(alpha = 0.82f),
                            0.8f to EfirColors.Background.copy(alpha = 0.96f),
                            1f to EfirColors.Background,
                        ),
                    ),
                )
                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 600.dp).padding(start = 20.dp, end = 20.dp, bottom = 30.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LogoTile(ch, size = 40.dp, corner = 12.dp)
                        Spacer(Modifier.width(10.dp))
                        Row(
                            Modifier.clip(CircleShape).background(EfirColors.Glass).padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(EfirColors.Live))
                            Spacer(Modifier.width(6.dp))
                            Text("НАЖИВО", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        qualityBadge(ch)?.let { Spacer(Modifier.width(8.dp)); HdBadge(text = it) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        p?.title ?: ch.name,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 27.sp, lineHeight = 31.sp, letterSpacing = (-0.6).sp),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (p != null) "${ch.name} · ${formatTime(p.start)}–${formatTime(p.stop)} · ${minutesLeft(p, now)}" else categoryText(ch),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (p != null) {
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0x2EFFFFFF))) {
                            Box(Modifier.fillMaxWidth(p.progress(now)).height(4.dp).clip(CircleShape).background(EfirColors.Yellow))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).height(48.dp).clip(CircleShape).background(Color.White).focusRing(CircleShape).clickable { onPlay(ch.id) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, tint = EfirColors.Background)
                            Spacer(Modifier.width(6.dp))
                            Text("Дивитися", color = EfirColors.Background, fontFamily = Montserrat, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        val fav = ch.id in favorites
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(EfirColors.Glass).focusRing(CircleShape)
                                .clickable { EfirApp.repo.prefs.toggleFavorite(ch.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                "Улюблені",
                                tint = if (fav) EfirColors.Yellow else Color.White,
                            )
                        }
                    }
                }
            }
        }
        HeroTopBar(onSearch, onGuide)
        if (items.size > 1) {
            Row(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(items.size) { i ->
                    val on = i == pager.currentPage
                    val w by animateFloatAsState(if (on) 20f else 6f, label = "dot")
                    Box(Modifier.width(w.dp).height(6.dp).clip(CircleShape).background(if (on) Color.White else Color(0x59FFFFFF)))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- секції

@Composable
private fun SectionTitle(text: String, trailing: String? = null, onTrailing: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (onTrailing != null) EfirColors.Yellow else EfirColors.Muted,
                modifier = if (onTrailing != null) Modifier.clip(CircleShape).clickable(onClick = onTrailing).padding(horizontal = 8.dp, vertical = 4.dp)
                else Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StripCard(item: ChannelUi, p: Programme, now: Long, onClick: () -> Unit, onLongClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .width(164.dp)
            .clip(shape)
            .background(EfirColors.Card)
            .border(1.dp, Color(0x0FFFFFFF), shape)
            .focusRing(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
    ) {
        LogoTile(item.channel, modifier = Modifier.fillMaxWidth().height(80.dp), size = null, corner = 14.dp)
        Spacer(Modifier.height(10.dp))
        Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${item.channel.name} · до ${formatTime(p.stop)}",
            style = MaterialTheme.typography.bodySmall,
            color = EfirColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        ProgressLine(p.progress(now))
    }
}

@Composable
private fun WidgetBox(modifier: Modifier, tint: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .height(168.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.35f), EfirColors.Card, EfirColors.Card)))
            .border(1.dp, Color(0x10FFFFFF), shape)
            .focusRing(shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) { content() }
}

@Composable
private fun WidgetLabel(text: String, icon: ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = EfirColors.Yellow, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = EfirColors.Yellow, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PrimeCard(ch: Channel, p: Programme, now: Long, modifier: Modifier, onClick: () -> Unit) {
    WidgetBox(modifier, EfirColors.Pink, onClick) {
        Column(Modifier.fillMaxSize()) {
            WidgetLabel(if (WidgetData.isFilm(p)) "ФІЛЬМ ВЕЧОРА" else "ПРАЙМ-ТАЙМ", Icons.Filled.Movie)
            Spacer(Modifier.weight(1f))
            Text(formatTime(p.start), style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp))
            Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${ch.name} · ${untilText(p.start, now)}", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RegionCard(name: String?, count: Int, modifier: Modifier, onClick: () -> Unit) {
    WidgetBox(modifier, EfirColors.Blue, onClick) {
        Column(Modifier.fillMaxSize()) {
            WidgetLabel("МІЙ РЕГІОН", Icons.Outlined.Place)
            Spacer(Modifier.weight(1f))
            if (name != null) {
                Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (count > 0) "$count ${plural(count, "місцевий канал", "місцеві канали", "місцевих каналів")}" else "Загальнонаціональні канали",
                    style = MaterialTheme.typography.bodySmall,
                    color = EfirColors.Muted,
                )
            } else {
                Text("Оберіть свою область", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Місцеві новини і канали поруч", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
            }
        }
    }
}

@Composable
private fun NewsCard(news: List<ChannelUi>, live: Map<String, Programme>, onOpen: (String) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(EfirColors.Card).border(1.dp, Color(0x10FFFFFF), shape).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "НОВИНИ ЗАРАЗ",
                Modifier.clip(RoundedCornerShape(6.dp)).background(EfirColors.Live).padding(horizontal = 7.dp, vertical = 3.dp),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        for (item in news) {
            val p = live[item.channel.id] ?: continue
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable { onOpen(item.channel.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LogoTile(item.channel, size = 34.dp, corner = 10.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.channel.name, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TonightRow(ch: Channel, p: Programme, reminded: Boolean, onOpen: () -> Unit, onBell: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatTime(p.start), color = EfirColors.Yellow, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(52.dp))
        LogoTile(ch, size = 38.dp, corner = 11.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ch.name, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted, maxLines = 1)
        }
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(if (reminded) EfirColors.Yellow else EfirColors.Glass).clickable(onClick = onBell),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (reminded) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationsNone,
                "Нагадати",
                tint = if (reminded) EfirColors.OnYellow else Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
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
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EfirColors.Card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.CircularProgressIndicator(
            progress = { scan.progress },
            modifier = Modifier.size(22.dp),
            color = EfirColors.Yellow,
            trackColor = EfirColors.Stroke,
            strokeWidth = 3.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Перевіряємо канали", style = MaterialTheme.typography.titleSmall)
            Text("${scan.checked} з ${scan.total} · працює $count", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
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
            .background(if (selected) EfirColors.Yellow else EfirColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        color = if (selected) EfirColors.OnYellow else EfirColors.Text.copy(alpha = 0.85f),
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )
}

/** Картка каналу для сіток (улюблені тощо). */
@Composable
fun GridCard(item: ChannelUi, epg: EpgState, now: Long, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val (live, _) = nowAndNext(epg.programmes[item.channel.id], now)
    ChannelCard(item, live, now, onClick, onLongClick, modifier)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelCard(item: ChannelUi, live: Programme?, now: Long, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    val tint = EfirColors.tint(item.channel.name)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.14f), EfirColors.Card), endY = 220f))
            .focusRing(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            LogoTile(item.channel, size = 52.dp, corner = 14.dp)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                if (item.isNew) NewBadge()
                else qualityBadge(item.channel)?.let { HdBadge(text = it) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            item.channel.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            live?.title ?: categoryText(item.channel),
            style = MaterialTheme.typography.bodySmall,
            color = EfirColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        if (live != null) ProgressLine(live.progress(now)) else Spacer(Modifier.height(3.dp))
    }
}
