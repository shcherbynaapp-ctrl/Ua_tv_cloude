package ua.efir.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Categories
import ua.efir.tv.data.StreamStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelDetailsSheet(id: String, actions: ChannelActions, onDismiss: () -> Unit) {
    val repo = EfirApp.repo
    val visible by repo.visible.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    val favorites by repo.prefs.favorites.collectAsStateWithLifecycle()
    val now = rememberNow()
    val channel = repo.channel(id)
    if (channel == null) {
        LaunchedEffect(id) { onDismiss() }
        return
    }
    val status = visible.firstOrNull { it.channel.id == id }?.status ?: StreamStatus.OFFLINE
    val schedule = epg.programmes[id].orEmpty().filter { it.stop > now }
    val isFavorite = id in favorites

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = EfirColors.Surface,
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(channel, size = 72.dp, corner = 20.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(channel.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        channel.categories.joinToString(" · ") { Categories.title(it) },
                        style = MaterialTheme.typography.bodySmall,
                        color = EfirColors.Muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusDot(status)
                        Text(
                            when (status) {
                                StreamStatus.ONLINE -> "Працює"
                                StreamStatus.OFFLINE -> "Не відповідає"
                                StreamStatus.CHECKING -> "Перевіряється"
                                StreamStatus.UNKNOWN -> "Не перевірено"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (channel.streams.size > 1) Chip("${channel.streams.size} джерела")
                        channel.streams.flatMap { it.labels }.distinct().forEach { Chip(labelUk(it)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onDismiss(); actions.play(id, listOf(id)) },
                    colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = Color(0xFF1A1400)),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Дивитися", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { actions.toggleFavorite(id) }, shape = RoundedCornerShape(14.dp)) {
                    Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null, tint = EfirColors.Yellow)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFavorite) "В улюблених" else "В улюблені")
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Розклад", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (schedule.isEmpty()) {
                Text(
                    if (epg.loading) "Завантажуємо…" else "Для цього каналу розкладу немає.",
                    color = EfirColors.Muted,
                    modifier = Modifier.padding(bottom = 32.dp),
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                    items(schedule, key = { it.start }) { p ->
                        val live = p.isLive(now)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (live) EfirColors.SurfaceHigh else Color.Transparent)
                                .padding(10.dp),
                        ) {
                            Text(
                                formatTime(p.start),
                                fontWeight = FontWeight.SemiBold,
                                color = if (live) EfirColors.Yellow else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(56.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(p.title, fontWeight = if (live) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f, fill = false))
                                    if (live) { Spacer(Modifier.width(8.dp)); LiveBadge() }
                                }
                                p.description?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
