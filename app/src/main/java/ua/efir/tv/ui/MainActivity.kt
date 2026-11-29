package ua.efir.tv.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import ua.efir.tv.EfirApp
import ua.efir.tv.player.PlayerActivity

private data class Tab(val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Головна", Icons.Filled.Home),
    Tab("Канали", Icons.Filled.LiveTv),
    Tab("Програма", Icons.Filled.CalendarMonth),
    Tab("Улюблені", Icons.Filled.Favorite),
    Tab("Налаштування", Icons.Filled.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // При кожному запуску оновлюємо список і перевіряємо, які канали працюють.
        if (savedInstanceState == null) EfirApp.repo.start()
        setContent { EfirTheme { EfirRoot() } }
    }
}

@Composable
private fun EfirRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailsId by remember { mutableStateOf<String?>(null) }
    var channelsCategory by rememberSaveable { mutableStateOf<String?>(null) }

    val actions = remember {
        ChannelActions(
            play = { id, playlist -> PlayerActivity.start(context, id, playlist) },
            details = { id -> detailsId = id },
            toggleFavorite = { id -> EfirApp.repo.prefs.toggleFavorite(id) },
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = EfirColors.Surface) {
                tabs.forEachIndexed { index, t ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(t.icon, contentDescription = t.title) },
                        label = { Text(t.title, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EfirColors.Yellow,
                            selectedTextColor = EfirColors.Yellow,
                            indicatorColor = EfirColors.SurfaceHigh,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            0 -> HomeScreen(actions, modifier, openCategory = { c -> channelsCategory = c; tab = 1 })
            1 -> ChannelsScreen(actions, modifier, initialCategory = channelsCategory)
            2 -> GuideScreen(actions, modifier)
            3 -> FavoritesScreen(actions, modifier, openChannels = { tab = 1 })
            else -> SettingsScreen(modifier)
        }
    }

    LaunchedEffect(tab) { if (tab != 1) channelsCategory = null }

    detailsId?.let { id -> ChannelDetailsSheet(id, actions, onDismiss = { detailsId = null }) }
}

class ChannelActions(
    val play: (id: String, playlist: List<String>) -> Unit,
    val details: (id: String) -> Unit,
    val toggleFavorite: (id: String) -> Unit,
)
