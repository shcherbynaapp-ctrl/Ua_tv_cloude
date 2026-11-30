package ua.efir.tv.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import ua.efir.tv.EfirApp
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(EfirColors.Card.toArgb()),
        )
        super.onCreate(savedInstanceState)
        // При кожному запуску оновлюємо список і перевіряємо, які канали працюють.
        if (savedInstanceState == null) EfirApp.repo.start()
        setContent { EfirTheme { EfirRoot() } }
    }
}

/** Дії з каналом, спільні для всіх екранів. */
class ChannelActions(val play: (id: String, playlist: List<String>) -> Unit)

@Composable
private fun EfirRoot() {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openRegion by rememberSaveable { mutableStateOf<String?>(null) }
    var focusSearch by remember { mutableStateOf(false) }
    val actions = remember { ChannelActions(play = { id, list -> PlayerActivity.start(context, id, list) }) }

    BackHandler(enabled = openRegion != null) { openRegion = null }
    BackHandler(enabled = openRegion == null && tab != 0) { tab = 0 }

    Scaffold(
        containerColor = EfirColors.Background,
        bottomBar = {
            Box {
                NavigationBar(containerColor = EfirColors.Background, tonalElevation = 0.dp) {
                    tabs.forEachIndexed { index, t ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index; openRegion = null },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.title, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = EfirColors.Yellow,
                                selectedTextColor = EfirColors.Yellow,
                                unselectedIconColor = EfirColors.Muted,
                                unselectedTextColor = EfirColors.Muted,
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
                HorizontalDivider(color = EfirColors.Stroke)
            }
        },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        val region = openRegion
        when {
            region != null -> RegionScreen(region, actions, modifier, onBack = { openRegion = null })
            tab == 0 -> HomeScreen(actions, modifier, onSearch = { focusSearch = true; tab = 1 })
            tab == 1 -> ChannelsScreen(actions, modifier, focusSearch = focusSearch, onSearchFocused = { focusSearch = false })
            tab == 2 -> RegionsScreen(modifier, openRegion = { openRegion = it })
            tab == 3 -> FavoritesScreen(actions, modifier, openChannels = { tab = 1 })
            else -> MoreScreen(modifier)
        }
    }
}
