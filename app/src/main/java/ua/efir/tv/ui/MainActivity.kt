package ua.efir.tv.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.efir.tv.EfirApp
import ua.efir.tv.data.Channel
import ua.efir.tv.data.CrashReporter
import ua.efir.tv.data.UpdateChecker
import ua.efir.tv.data.UpdateInfo
import ua.efir.tv.player.PlayerActivity

private data class Tab(val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Головна", Icons.Outlined.Home),
    Tab("Канали", Icons.Outlined.LiveTv),
    Tab("Регіони", Icons.Outlined.Place),
    Tab("Улюблені", Icons.Outlined.FavoriteBorder),
    Tab("Більше", Icons.Outlined.Tune),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(EfirColors.Background.toArgb()),
        )
        super.onCreate(savedInstanceState)
        val repo = EfirApp.repo
        // Заставка тримається, поки не з'являться перші дані (не довше кількох секунд).
        val started = System.currentTimeMillis()
        splash.setKeepOnScreenCondition {
            repo.channels.value.isEmpty() && System.currentTimeMillis() - started < 2_500
        }
        // При кожному запуску оновлюємо список і перевіряємо, які канали працюють.
        if (savedInstanceState == null) repo.start()
        setContent { EfirTheme { EfirRoot(firstLaunch = savedInstanceState == null) } }
    }
}

/** Дії з каналом, спільні для всіх екранів. */
class ChannelActions(
    val play: (id: String, playlist: List<String>) -> Unit,
    val menu: (Channel) -> Unit,
)

@Composable
private fun EfirRoot(firstLaunch: Boolean) {
    val context = LocalContext.current
    val repo = EfirApp.repo
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openRegion by rememberSaveable { mutableStateOf<String?>(null) }
    var guide by rememberSaveable { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Channel?>(null) }
    var crash by remember { mutableStateOf(CrashReporter.pending(context)) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    val actions = remember {
        ChannelActions(
            play = { id, list -> PlayerActivity.start(context, id, list) },
            menu = { ch -> menuFor = ch },
        )
    }

    // Перевірка оновлень і автозапуск останнього каналу.
    LaunchedEffect(Unit) {
        update = withContext(Dispatchers.IO) { UpdateChecker.check() }
    }
    if (firstLaunch) {
        LaunchedEffect(Unit) {
            val s = repo.prefs.settings.value
            val last = repo.prefs.recents.value.firstOrNull() ?: return@LaunchedEffect
            if (!s.autoplayLast) return@LaunchedEffect
            // Чекаємо, поки канал з'явиться у списку.
            repeat(40) {
                if (repo.channel(last) != null) {
                    PlayerActivity.start(context, last, repo.visible.value.map { it.channel.id }.ifEmpty { listOf(last) })
                    return@LaunchedEffect
                }
                kotlinx.coroutines.delay(250)
            }
        }
    }

    BackHandler(enabled = guide) { guide = false }
    BackHandler(enabled = !guide && openRegion != null) { openRegion = null }
    BackHandler(enabled = !guide && openRegion == null && tab != 0) { tab = 0 }

    val selectTab: (Int) -> Unit = { tab = it; openRegion = null; guide = false }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        Scaffold(
            containerColor = EfirColors.Background,
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxSize().then(
                    // Місце під плаваючою панеллю вкладок.
                    if (!wide) Modifier.navigationBarsPadding().padding(bottom = 84.dp) else Modifier,
                ),
            ) {
                if (wide) {
                    // Планшети і телевізори: бічна панель замість нижньої.
                    NavigationRail(containerColor = EfirColors.Background, modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        BrandMark(40)
                        Spacer(Modifier.height(20.dp))
                        tabs.forEachIndexed { index, t ->
                            NavigationRailItem(
                                selected = tab == index && !guide,
                                onClick = { selectTab(index) },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(t.title) },
                                modifier = Modifier.focusRing(),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EfirColors.Yellow,
                                    selectedTextColor = EfirColors.Yellow,
                                    unselectedIconColor = EfirColors.Muted,
                                    unselectedTextColor = EfirColors.Muted,
                                    indicatorColor = EfirColors.Card,
                                ),
                            )
                        }
                    }
                    VerticalDivider(color = EfirColors.Stroke)
                }
                val screen = when {
                    guide -> "guide"
                    openRegion != null -> "region:$openRegion"
                    else -> "tab:$tab"
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "screen",
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) { s ->
                    val m = if (s == "tab:0") Modifier.fillMaxSize() else Modifier.fillMaxSize().statusBarsPadding()
                    when {
                        s == "guide" -> GuideScreen(actions, m, onBack = { guide = false })
                        s.startsWith("region:") -> RegionScreen(s.removePrefix("region:"), actions, m, onBack = { openRegion = null })
                        s == "tab:0" -> HomeScreen(
                            actions, m,
                            onSearch = { focusSearch = true; selectTab(1) },
                            onGuide = { guide = true },
                            onRegions = { selectTab(2) },
                            openRegion = { code -> openRegion = code },
                        )
                        s == "tab:1" -> ChannelsScreen(actions, m, focusSearch = focusSearch, onSearchFocused = { focusSearch = false })
                        s == "tab:2" -> RegionsScreen(m, openRegion = { openRegion = it })
                        s == "tab:3" -> FavoritesScreen(actions, m, openChannels = { selectTab(1) })
                        else -> MoreScreen(m, onGuide = { guide = true })
                    }
                }
            }
            if (!guide && openRegion == null && tab == 0) {
                // Затемнення під рядком стану, щоб годинник не зливався з контентом при прокручуванні.
                Box(
                    Modifier.fillMaxWidth()
                        .windowInsetsTopHeight(androidx.compose.foundation.layout.WindowInsets.statusBars)
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xCC07070C), Color(0x6607070C)))),
                )
            }
            if (!wide) {
                FloatingTabs(
                    selected = if (guide) -1 else tab,
                    onSelect = selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                )
            }
            }
        }
    }

    menuFor?.let { ch ->
        ChannelMenuSheet(ch, onPlay = { actions.play(ch.id, repo.visible.value.map { it.channel.id }) }, onDismiss = { menuFor = null })
    }

    crash?.let { report ->
        AlertDialog(
            onDismissRequest = { CrashReporter.clear(context); crash = null },
            containerColor = EfirColors.Card,
            title = { Text("Минулого разу додаток закрився з помилкою") },
            text = { Text("Надішліть звіт розробнику, щоб ми швидше це виправили. У звіті лише технічні дані, без особистої інформації.") },
            confirmButton = {
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Звіт про помилку Ефір")
                        .putExtra(Intent.EXTRA_TEXT, report)
                    context.startActivity(Intent.createChooser(send, "Надіслати звіт").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    CrashReporter.clear(context)
                    crash = null
                }) { Text("Надіслати", color = EfirColors.Yellow) }
            },
            dismissButton = {
                TextButton(onClick = { CrashReporter.clear(context); crash = null }) { Text("Ні", color = EfirColors.Muted) }
            },
        )
    }

    if (crash == null) update?.let { u ->
        AlertDialog(
            onDismissRequest = { update = null },
            containerColor = EfirColors.Card,
            title = { Text("Доступна нова версія ${u.versionName}") },
            text = { Text(u.notes.ifBlank { "Оновіть додаток, щоб отримати виправлення і нові можливості." }) },
            confirmButton = {
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    update = null
                }) { Text("Завантажити", color = EfirColors.Yellow) }
            },
            dismissButton = { TextButton(onClick = { update = null }) { Text("Пізніше", color = EfirColors.Muted) } },
        )
    }
}



/** Плаваюча скляна панель вкладок. */
@Composable
private fun FloatingTabs(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(34.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(shape)
            .background(Color(0xF21A1A26))
            .border(1.dp, Color(0x14FFFFFF), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .focusRing(shape)
                    .clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(width = 44.dp, height = 28.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(if (on) EfirColors.Yellow.copy(alpha = 0.16f) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, null, tint = if (on) EfirColors.Yellow else EfirColors.Muted, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.height(2.dp))
                Text(
                    t.title,
                    fontSize = 10.sp,
                    fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                    color = if (on) Color.White else EfirColors.Muted,
                    maxLines = 1,
                )
            }
        }
    }
}
