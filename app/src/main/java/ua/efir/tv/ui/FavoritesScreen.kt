package ua.efir.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp

@Composable
fun FavoritesScreen(actions: ChannelActions, modifier: Modifier = Modifier, openChannels: () -> Unit) {
    val repo = EfirApp.repo
    val visible by repo.visible.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val now = rememberNow()
    val toggleFavorite = rememberFavoriteToggle()

    val byId = remember(visible) { visible.associateBy { it.channel.id } }
    val items = remember(byId, favorites) { favorites.mapNotNull { byId[it] } }
    val hidden = favorites.size - items.size
    val ids = remember(items) { items.map { it.channel.id } }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 16.dp, start = 4.dp)) {
                Text("Улюблені", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (hidden > 0) "Ще $hidden зараз не працюють і приховані" else "Утримуйте канал, щоб прибрати його",
                    color = EfirColors.Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState("Тут поки порожньо", "Натисніть ♡ біля каналу або утримуйте його картку, щоб додати сюди.") {
                    Button(
                        onClick = openChannels,
                        colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = EfirColors.OnYellow),
                    ) { Text("До каналів") }
                }
            }
        }
        items(items, key = { it.channel.id }) { item ->
            GridCard(item, epg, now, onClick = { actions.play(item.channel.id, ids) }, onLongClick = { toggleFavorite(item.channel) })
        }
    }
}
