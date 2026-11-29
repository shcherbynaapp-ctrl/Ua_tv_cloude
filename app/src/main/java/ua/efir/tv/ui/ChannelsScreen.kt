package ua.efir.tv.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Categories
import ua.efir.tv.data.ChannelUi
import ua.efir.tv.data.EpgState
import ua.efir.tv.data.M3uParser

@Composable
fun ChannelsScreen(actions: ChannelActions, modifier: Modifier = Modifier, initialCategory: String? = null) {
    val repo = EfirApp.repo
    val visible by repo.visible.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    val now = rememberNow()

    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable(initialCategory) { mutableStateOf(initialCategory) }

    val categories = remember(visible) {
        val counts = visible.flatMap { it.channel.categories }.groupingBy { it }.eachCount()
        val order = Categories.homeOrder
        counts.keys.sortedBy { order.indexOf(it).let { i -> if (i < 0) order.size else i } }
    }
    val filtered = remember(visible, query, category) {
        val q = M3uParser.normalizeName(query)
        visible.filter { item ->
            (category == null || category in item.channel.categories) &&
                (q.isEmpty() || M3uParser.normalizeName(item.channel.name).contains(q) ||
                    item.channel.name.contains(query.trim(), ignoreCase = true))
        }
    }
    val ids = remember(filtered) { filtered.map { it.channel.id } }

    Column(modifier.fillMaxSize()) {
        Text(
            "Канали",
            Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp),
            style = MaterialTheme.typography.headlineMedium,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            placeholder = { Text("Пошук каналу") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Очистити") }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = EfirColors.Surface,
                focusedContainerColor = EfirColors.Surface,
                unfocusedBorderColor = EfirColors.Surface,
                focusedBorderColor = EfirColors.Blue,
            ),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                CategoryChip("Усі", category == null) { category = null }
            }
            items(categories) { c ->
                CategoryChip(Categories.title(c), category == c) { category = if (category == c) null else c }
            }
        }
        if (scan.running) {
            Text(
                "Перевірка: ${scan.checked}/${scan.total}, список оновлюється",
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = EfirColors.Muted,
            )
        }
        if (filtered.isEmpty()) {
            EmptyState(
                if (query.isNotEmpty()) "Нічого не знайдено" else "Поки немає каналів",
                if (scan.running) "Зачекайте, перевіряємо потоки." else "Спробуйте змінити фільтр або пошук.",
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(filtered, key = { it.channel.id }) { item ->
                    ChannelListItem(
                        item, epg, now,
                        isFavorite = item.channel.id in favorites,
                        onClick = { actions.play(item.channel.id, ids) },
                        onLongClick = { actions.details(item.channel.id) },
                        onFavorite = { actions.toggleFavorite(item.channel.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text) },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = EfirColors.Surface,
            selectedContainerColor = EfirColors.Yellow,
            selectedLabelColor = androidx.compose.ui.graphics.Color(0xFF1A1400),
        ),
        border = null,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChannelListItem(
    item: ChannelUi,
    epg: EpgState,
    now: Long,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    val programmes = epg.programmes[item.channel.id].orEmpty()
    val live = programmes.firstOrNull { it.isLive(now) }
    val next = programmes.firstOrNull { it.start >= now }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(item.channel)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(item.status)
                Spacer(Modifier.width(6.dp))
                Text(
                    item.channel.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                item.channel.streams.getOrNull(item.preferredStream)?.quality?.let {
                    Spacer(Modifier.width(6.dp))
                    Chip(it)
                }
            }
            Spacer(Modifier.height(4.dp))
            if (live != null) {
                NowPlaying(live, now, next = next)
            } else {
                Text(
                    item.channel.categories.joinToString(" · ") { Categories.title(it) },
                    style = MaterialTheme.typography.bodySmall,
                    color = EfirColors.Muted,
                    maxLines = 1,
                )
            }
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Улюблені",
                tint = if (isFavorite) EfirColors.Yellow else EfirColors.Muted,
            )
        }
    }
}
