package ua.efir.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import ua.efir.tv.data.Channel
import ua.efir.tv.data.Programme
import ua.efir.tv.data.StreamStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFormat = SimpleDateFormat("HH:mm", Locale.forLanguageTag("uk"))
fun formatTime(ms: Long): String = timeFormat.format(Date(ms))

/** Поточний час, що оновлюється раз на 30 секунд, для прогресу передач. */
@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
fun ChannelLogo(channel: Channel, modifier: Modifier = Modifier, size: Dp = 52.dp, corner: Dp = 14.dp) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF1E2740))
            .border(1.dp, Color(0x14FFFFFF), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logo != null) {
            SubcomposeAsyncImage(
                model = channel.logo,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(size / 9),
                loading = { Initials(channel, size) },
                error = { Initials(channel, size) },
            )
        } else {
            Initials(channel, size)
        }
    }
}

@Composable
private fun Initials(channel: Channel, size: Dp) {
    Box(
        Modifier.fillMaxSize().background(EfirColors.forName(channel.name)),
        contentAlignment = Alignment.Center,
    ) {
        val letters = channel.name.split(' ', '-').filter { it.isNotEmpty() }.take(2)
            .joinToString("") { it.take(1) }.uppercase()
        Text(letters, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value / 3).sp)
    }
}

@Composable
fun StatusDot(status: StreamStatus, modifier: Modifier = Modifier) {
    val color = when (status) {
        StreamStatus.ONLINE -> EfirColors.Online
        StreamStatus.OFFLINE -> EfirColors.Live
        StreamStatus.CHECKING -> EfirColors.Yellow
        StreamStatus.UNKNOWN -> EfirColors.Muted
    }
    Box(modifier.size(8.dp).clip(CircleShape).background(color))
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(EfirColors.Live)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
        Spacer(Modifier.width(4.dp))
        Text("НАЖИВО", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Chip(text: String, modifier: Modifier = Modifier, color: Color = Color(0x22FFFFFF)) {
    Text(
        text,
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
    )
}

/** Рядок "зараз в ефірі" з прогресом. */
@Composable
fun NowPlaying(programme: Programme?, now: Long, modifier: Modifier = Modifier, next: Programme? = null) {
    if (programme == null) return
    Column(modifier) {
        Text(
            "${formatTime(programme.start)}  ${programme.title}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { programme.progress(now) },
            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
            color = EfirColors.Yellow,
            trackColor = Color(0x22FFFFFF),
            drawStopIndicator = {},
        )
        if (next != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Далі ${formatTime(next.start)}  ${next.title}",
                style = MaterialTheme.typography.labelSmall,
                color = EfirColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        trailing?.invoke()
    }
}

@Composable
fun EmptyState(title: String, subtitle: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = EfirColors.Muted)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun LoadingState(text: String) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = EfirColors.Yellow)
        Spacer(Modifier.height(16.dp))
        Text(text, color = EfirColors.Muted)
    }
}

fun labelUk(label: String): String = when (label) {
    "Geo-blocked" -> "Гео-обмеження"
    "Not 24/7" -> "Не цілодобово"
    else -> label
}
