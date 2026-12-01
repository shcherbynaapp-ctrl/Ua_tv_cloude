package ua.efir.tv.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import ua.efir.tv.ui.EfirColors
import ua.efir.tv.ui.focusRing

/** Відкрити вибір телевізора з будь-якого місця плеєра. */
val LocalOpenCast = staticCompositionLocalOf<() -> Unit> { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastSheet(controller: PlayerController, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = EfirColors.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Text("Показати на телевізорі", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            val device = controller.castDevice
            when {
                device != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CastConnected, null, tint = EfirColors.Yellow)
                        Spacer(Modifier.width(12.dp))
                        Text("Зараз транслюється на «$device»", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { controller.stopCasting(); onDismiss() },
                        colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = EfirColors.OnYellow),
                    ) { Text("Зупинити трансляцію") }
                }
                !controller.castAvailable -> Text(
                    "На цьому телефоні немає сервісів Google, тому Chromecast недоступний. Спробуйте дублювання екрана нижче.",
                    color = EfirColors.Muted,
                )
                else -> DeviceList(onPicked = onDismiss)
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = EfirColors.Stroke)
            Spacer(Modifier.height(8.dp))
            SheetRow(
                Icons.Filled.ScreenShare,
                "Дублювати екран",
                "Для телевізорів без Chromecast: Smart View, Miracast",
            ) { CastSupport.openScreenMirroring(context); onDismiss() }
        }
    }
}

@Composable
private fun DeviceList(onPicked: () -> Unit) {
    val context = LocalContext.current
    val router = remember { MediaRouter.getInstance(context) }
    val selector = remember { MediaRouteSelector.Builder().addControlCategory(CastSupport.selectorCategory).build() }
    var routes by remember { mutableStateOf(emptyList<MediaRouter.RouteInfo>()) }
    DisposableEffect(router) {
        fun refresh() {
            routes = router.routes.filter { !it.isDefaultOrBluetooth && it.isEnabled && it.matchesSelector(selector) }
        }
        val callback = object : MediaRouter.Callback() {
            override fun onRouteAdded(r: MediaRouter, route: MediaRouter.RouteInfo) { refresh() }
            override fun onRouteRemoved(r: MediaRouter, route: MediaRouter.RouteInfo) { refresh() }
            override fun onRouteChanged(r: MediaRouter, route: MediaRouter.RouteInfo) { refresh() }
        }
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refresh()
        onDispose { router.removeCallback(callback) }
    }
    if (routes.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            CircularProgressIndicator(Modifier.size(22.dp), color = EfirColors.Yellow, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Шукаємо телевізори…")
                Text(
                    "Телефон і телевізор мають бути в одній мережі Wi-Fi",
                    style = MaterialTheme.typography.bodySmall,
                    color = EfirColors.Muted,
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (route in routes) {
                SheetRow(Icons.Filled.Tv, route.name, route.description) {
                    route.select()
                    onPicked()
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .focusRing(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = EfirColors.Text)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
        }
    }
}
