package ua.efir.tv.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Channel
import ua.efir.tv.data.Programme
import ua.efir.tv.data.Reminder
import ua.efir.tv.player.PlayerActivity
import ua.efir.tv.ui.MainActivity
import ua.efir.tv.work.Reminders
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ спільне

internal object W {
    val bg = Color(0xF20E0F16)
    val text = ColorProvider(Color(0xFFF4F5F7))
    val muted = ColorProvider(Color(0xFF9A9FB0))
    val accent = ColorProvider(Color(0xFFFFCD38))
    val live = Color(0xFFFF4757)
    val track = ColorProvider(Color(0x33FFFFFF))
    private val hm = SimpleDateFormat("HH:mm", Locale.forLanguageTag("uk"))
    fun time(ms: Long): String = hm.format(Date(ms))

    fun left(p: Programme, now: Long): String {
        val m = ((p.stop - now) / 60_000).toInt().coerceAtLeast(1)
        return if (m >= 60) "ще ${m / 60} год ${m % 60} хв" else "ще $m хв"
    }

    fun until(start: Long, now: Long): String {
        val m = ((start - now) / 60_000).toInt().coerceAtLeast(0)
        return when {
            m == 0 -> "вже починається"
            m < 60 -> "через $m хв"
            else -> "через ${m / 60} год ${m % 60} хв"
        }
    }
}

/** Дані для віджетів: канали з кешу і телепрограма. */
internal object WidgetData {
    suspend fun load(): Pair<List<Channel>, Map<String, List<Programme>>> {
        val repo = EfirApp.repo
        repo.ensureLoadedFromCache()
        repo.ensureEpg()
        return repo.channels.value to repo.epg.value.programmes
    }

    /** Канали за важливістю: улюблені, потім українські загальнонаціональні. */
    fun ranked(channels: List<Channel>): List<Channel> {
        val favs = EfirApp.repo.prefs.favorites.value
        val byId = channels.associateBy { it.id }
        val fav = favs.mapNotNull { byId[it] }
        val rest = channels.filter { it.id !in favs && it.isUkrainian && !it.isRegional && !russian.containsMatchIn(it.name) }
        return fav + rest
    }

    /** Літери, яких немає в українській: так відсіюємо російськомовні канали з порад. */
    val russian = Regex("[ыэъёЫЭЪЁ]|(ое|ые|ый|ая)(?![а-яіїєґ])", RegexOption.IGNORE_CASE)
    private val ukrainian = Regex("[іїєґІЇЄҐ]")

    suspend fun logo(context: Context, ch: Channel): Bitmap? = runCatching {
        val url = ch.logo ?: return null
        val req = ImageRequest.Builder(context).data(url).size(128).allowHardware(false).build()
        (context.imageLoader.execute(req) as? SuccessResult)?.drawable?.toBitmap(128, 128)
    }.getOrNull()

    fun isFilm(p: Programme): Boolean {
        val t = p.title.lowercase()
        val c = p.category.orEmpty().lowercase()
        return t.startsWith("х/ф") || t.startsWith("т/с") || "фільм" in t || "film" in c || "movie" in c || "фільм" in c
    }

    /** Вечірні передачі сьогодні: спершу фільми і довгі передачі на головних каналах. */
    fun evening(channels: List<Channel>, epg: Map<String, List<Programme>>, now: Long): List<Pair<Channel, Programme>> {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val from = (cal.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 18); set(Calendar.MINUTE, 0) }.timeInMillis
        val to = (cal.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59) }.timeInMillis
        val start = maxOf(now, from)
        val ranked = ranked(channels).take(40)
        val list = ranked.flatMapIndexed { rank, ch ->
            epg[ch.id].orEmpty().filter { it.start in start..to }.map { Triple(ch, it, rank) }
        }
        return list.sortedWith(
            compareByDescending<Triple<Channel, Programme, Int>> { !russian.containsMatchIn(it.second.title) }
                .thenByDescending { isFilm(it.second) }
                .thenByDescending { ukrainian.containsMatchIn(it.second.title) }
                .thenByDescending { it.second.stop - it.second.start >= 80 * 60_000L }
                .thenBy { it.third }
                .thenBy { it.second.start },
        ).distinctBy { it.first.id }.map { it.first to it.second }
    }

    fun nowOnAir(channels: List<Channel>, epg: Map<String, List<Programme>>, now: Long): List<Pair<Channel, Programme>> =
        ranked(channels).mapNotNull { ch -> epg[ch.id]?.firstOrNull { it.isLive(now) }?.let { ch to it } }
}

@Composable
internal fun Card(modifier: GlanceModifier = GlanceModifier, content: @Composable ColumnScope.() -> Unit) {
    Column(GlanceModifier.fillMaxSize().background(W.bg).cornerRadius(24.dp).padding(14.dp).then(modifier), content = content)
}

@Composable
internal fun Label(text: String, dot: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dot) {
            Box(GlanceModifier.size(7.dp).background(W.live).cornerRadius(4.dp)) {}
            Spacer(GlanceModifier.width(6.dp))
        }
        Text(text, style = TextStyle(color = W.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp))
    }
}

@Composable
internal fun Logo(ch: Channel, bmp: Bitmap?, size: Int) {
    Box(
        GlanceModifier.size(size.dp).background(Color(0xFFF2F3F6)).cornerRadius((size / 3.5).dp).padding((size / 9).dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) Image(ImageProvider(bmp), ch.name, GlanceModifier.fillMaxSize())
        else Text(ch.name.take(2).uppercase(), style = TextStyle(color = ColorProvider(Color(0xFF15306B)), fontWeight = FontWeight.Bold))
    }
}

@Composable
internal fun Empty(text: String) {
    Text(text, style = TextStyle(color = W.muted, fontSize = 13.sp), modifier = GlanceModifier.padding(top = 8.dp))
}

private fun openMain() = actionStartActivity<MainActivity>()
private fun openChannel(context: Context, id: String, ids: List<String>) =
    androidx.glance.appwidget.action.actionStartActivity(PlayerActivity.intent(context, id, ids))

// ------------------------------------------------------------------ Зараз в ефірі (4×2)

class NowWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val (channels, epg) = WidgetData.load()
        val items = WidgetData.nowOnAir(channels, epg, now).take(3)
        val logos = items.associate { it.first.id to WidgetData.logo(context, it.first) }
        val ids = items.map { it.first.id }
        provideContent {
            Card(GlanceModifier.clickable(openMain())) {
                Label("ЗАРАЗ В ЕФІРІ", dot = true)
                if (items.isEmpty()) Empty("Відкрийте Ефір, щоб завантажити програму")
                for ((ch, p) in items) {
                    Spacer(GlanceModifier.height(8.dp))
                    Row(
                        GlanceModifier.fillMaxWidth().clickable(openChannel(context, ch.id, ids)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Logo(ch, logos[ch.id], 34)
                        Spacer(GlanceModifier.width(10.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            Text(p.title, maxLines = 1, style = TextStyle(color = W.text, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                            Text("${ch.name} · до ${W.time(p.stop)}", maxLines = 1, style = TextStyle(color = W.muted, fontSize = 11.sp))
                            Spacer(GlanceModifier.height(3.dp))
                            LinearProgressIndicator(p.progress(now), GlanceModifier.fillMaxWidth().height(3.dp), color = W.accent, backgroundColor = W.track)
                        }
                    }
                }
            }
        }
    }
}

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()
}

// ------------------------------------------------------------------ Продовжити (2×2)

class ContinueWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val (channels, epg) = WidgetData.load()
        val byId = channels.associateBy { it.id }
        val recents = EfirApp.repo.prefs.recents.value.mapNotNull { byId[it] }
        val ch = recents.firstOrNull()
        val live = ch?.let { c -> epg[c.id]?.firstOrNull { it.isLive(now) } }
        val bmp = ch?.let { WidgetData.logo(context, it) }
        provideContent {
            if (ch == null) {
                Card(GlanceModifier.clickable(openMain())) {
                    Label("ПРОДОВЖИТИ")
                    Empty("Тут буде останній канал, який ви дивились")
                }
            } else {
                Card(GlanceModifier.clickable(openChannel(context, ch.id, recents.map { it.id }))) {
                    Label("ПРОДОВЖИТИ")
                    Spacer(GlanceModifier.height(8.dp))
                    Logo(ch, bmp, 42)
                    Spacer(GlanceModifier.height(8.dp))
                    Text(live?.title ?: ch.name, maxLines = 2, style = TextStyle(color = W.text, fontWeight = FontWeight.Bold, fontSize = 14.sp))
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            live?.let { W.left(it, now) } ?: ch.name,
                            maxLines = 1,
                            style = TextStyle(color = W.muted, fontSize = 11.sp),
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        Box(GlanceModifier.size(36.dp).background(Color(0xFFFFCD38)).cornerRadius(18.dp), contentAlignment = Alignment.Center) {
                            Text("▶", style = TextStyle(color = ColorProvider(Color(0xFF1A1300)), fontWeight = FontWeight.Bold, fontSize = 14.sp))
                        }
                    }
                }
            }
        }
    }
}

class ContinueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ContinueWidget()
}

// ------------------------------------------------------------------ Прайм-тайм (2×2)

class PrimeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val (channels, epg) = WidgetData.load()
        val pick = WidgetData.evening(channels, epg, now).firstOrNull()
        provideContent {
            if (pick == null) {
                Card(GlanceModifier.clickable(openMain())) {
                    Label("ПРАЙМ-ТАЙМ")
                    Empty("Програма на вечір з'явиться пізніше")
                }
            } else {
                val (ch, p) = pick
                Card(GlanceModifier.clickable(openChannel(context, ch.id, listOf(ch.id)))) {
                    Label("ПРАЙМ-ТАЙМ")
                    Spacer(GlanceModifier.defaultWeight())
                    Text(W.time(p.start), style = TextStyle(color = W.text, fontWeight = FontWeight.Bold, fontSize = 30.sp))
                    Text(p.title, maxLines = 2, style = TextStyle(color = W.text, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                    Text("${ch.name} · ${W.until(p.start, now)}", maxLines = 1, style = TextStyle(color = W.muted, fontSize = 11.sp))
                }
            }
        }
    }
}

class PrimeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrimeWidget()
}

// ------------------------------------------------------------------ Сьогодні ввечері (4×2)

private val KEY_CH = ActionParameters.Key<String>("ch")
private val KEY_NAME = ActionParameters.Key<String>("name")
private val KEY_START = ActionParameters.Key<Long>("start")
private val KEY_TITLE = ActionParameters.Key<String>("title")

/** Натиск на дзвіночок у віджеті: додати або прибрати нагадування. */
class ToggleReminderAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val r = Reminder(
            parameters[KEY_CH] ?: return,
            parameters[KEY_NAME].orEmpty(),
            parameters[KEY_START] ?: return,
            parameters[KEY_TITLE].orEmpty(),
        )
        Reminders.toggle(context, r)
        TonightWidget().update(context, glanceId)
    }
}

class TonightWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val (channels, epg) = WidgetData.load()
        val items = WidgetData.evening(channels, epg, now).take(3).sortedBy { it.second.start }
        val logos = items.associate { it.first.id to WidgetData.logo(context, it.first) }
        val reminders = EfirApp.repo.prefs.reminders.value
        provideContent {
            Card(GlanceModifier.clickable(openMain())) {
                Label("СЬОГОДНІ ВВЕЧЕРІ")
                if (items.isEmpty()) Empty("На сьогодні вечірньої програми вже немає")
                for ((ch, p) in items) {
                    val on = "${ch.id}|${p.start}" in reminders
                    Spacer(GlanceModifier.height(8.dp))
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(W.time(p.start), style = TextStyle(color = W.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp), modifier = GlanceModifier.width(42.dp))
                        Logo(ch, logos[ch.id], 30)
                        Spacer(GlanceModifier.width(10.dp))
                        Column(GlanceModifier.defaultWeight().clickable(openChannel(context, ch.id, listOf(ch.id)))) {
                            Text(p.title, maxLines = 1, style = TextStyle(color = W.text, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                            Text(ch.name, maxLines = 1, style = TextStyle(color = W.muted, fontSize = 11.sp))
                        }
                        Box(
                            GlanceModifier.size(34.dp).cornerRadius(17.dp)
                                .background(if (on) Color(0xFFFFCD38) else Color(0x22FFFFFF))
                                .clickable(
                                    actionRunCallback<ToggleReminderAction>(
                                        actionParametersOf(KEY_CH to ch.id, KEY_NAME to ch.name, KEY_START to p.start, KEY_TITLE to p.title),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) { Text(if (on) "✓" else "🔔", style = TextStyle(fontSize = 13.sp, color = ColorProvider(Color(0xFF1A1300)))) }
                    }
                }
            }
        }
    }
}

class TonightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TonightWidget()
}

// ------------------------------------------------------------------ Новини (4×1)

class NewsWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val (channels, epg) = WidgetData.load()
        val news = WidgetData.nowOnAir(channels.filter { c -> c.categories.any { it == "news" } }, epg, now).take(3)
        provideContent {
            Row(
                GlanceModifier.fillMaxSize().background(W.bg).cornerRadius(20.dp).padding(horizontal = 12.dp).clickable(
                    if (news.isNotEmpty()) openChannel(context, news.first().first.id, news.map { it.first.id }) else openMain(),
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(GlanceModifier.background(W.live).cornerRadius(6.dp).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text("НОВИНИ", style = TextStyle(color = ColorProvider(Color.White), fontWeight = FontWeight.Bold, fontSize = 10.sp))
                }
                Spacer(GlanceModifier.width(10.dp))
                Text(
                    if (news.isEmpty()) "Новинні канали зараз без програми"
                    else news.joinToString("  •  ") { "${it.second.title} · ${it.first.name}" },
                    maxLines = 1,
                    style = TextStyle(color = W.text, fontWeight = FontWeight.Medium, fontSize = 13.sp),
                )
            }
        }
    }
}

class NewsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NewsWidget()
}

// ------------------------------------------------------------------ оновлення

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val all = listOf(FavoritesWidget(), NowWidget(), ContinueWidget(), PrimeWidget(), TonightWidget(), NewsWidget())
        for (w in all) runCatching {
            if (manager.getGlanceIds(w.javaClass).isNotEmpty()) w.updateAll(context)
        }
    }
}
