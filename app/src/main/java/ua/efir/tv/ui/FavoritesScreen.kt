package ua.efir.tv.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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

    val byId = remember(visible) { visible.associateBy { it.channel.id } }
    val items = remember(byId, favorites) { favorites.mapNotNull { byId[it] } }
    val hidden = favorites.size - items.size
    val ids = remember(items) { items.map { it.channel.id } }

    Column(modifier.fillMaxSize()) {
        Text("Улюблені", Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
        if (hidden > 0) {
            Text(
                "Ще $hidden зараз не працюють і приховані",
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = EfirColors.Muted,
            )
        }
        if (items.isEmpty()) {
            EmptyState(
                "Тут поки порожньо",
                "Натисніть ♡ біля каналу, щоб додати його в улюблені.",
            ) { Button(onClick = openChannels) { Text("До каналів") } }
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items, key = { it.channel.id }) { item ->
                    ChannelListItem(
                        item, epg, now,
                        isFavorite = true,
                        onClick = { actions.play(item.channel.id, ids) },
                        onLongClick = { actions.details(item.channel.id) },
                        onFavorite = { actions.toggleFavorite(item.channel.id) },
                    )
                }
            }
        }
    }
}
