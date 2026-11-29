package ua.efir.tv.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp

/** Екран "Програма": що зараз і що далі на кожному каналі, для якого є телепрограма. */
@Composable
fun GuideScreen(actions: ChannelActions, modifier: Modifier = Modifier) {
    val repo = EfirApp.repo
    val visible by repo.visible.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val settings by repo.prefs.settings.collectAsStateWithLifecycle()
    val now = rememberNow()

    val withEpg = remember(visible, epg) { visible.filter { !epg.programmes[it.channel.id].isNullOrEmpty() } }
    val ids = remember(withEpg) { withEpg.map { it.channel.id } }

    Column(modifier.fillMaxSize()) {
        Text("Телепрограма", Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
        when {
            !settings.epgEnabled -> EmptyState("Телепрограму вимкнено", "Увімкніть її в налаштуваннях.")
            epg.loading && withEpg.isEmpty() -> LoadingState("Завантажуємо телепрограму…")
            withEpg.isEmpty() -> EmptyState(
                "Телепрограма недоступна",
                epg.error ?: "Для цих каналів поки немає розкладу. Програма є не в усіх каналів.",
            ) { Button(onClick = { repo.loadEpg(force = true) }) { Text("Оновити") } }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(withEpg, key = { it.channel.id }) { item ->
                    val list = epg.programmes[item.channel.id].orEmpty()
                    val live = list.firstOrNull { it.isLive(now) }
                    val upcoming = list.filter { it.start >= now }.take(3)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { actions.details(item.channel.id) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        ChannelLogo(item.channel, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.channel.name, fontWeight = FontWeight.SemiBold)
                            if (live != null) NowPlaying(live, now, Modifier.padding(top = 4.dp))
                            for (p in upcoming) {
                                Text(
                                    "${formatTime(p.start)}  ${p.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EfirColors.Muted,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        androidx.compose.material3.TextButton(onClick = { actions.play(item.channel.id, ids) }) {
                            Text("Дивитися", color = EfirColors.Yellow)
                        }
                    }
                }
            }
        }
    }
}
