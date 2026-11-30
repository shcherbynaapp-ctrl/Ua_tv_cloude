package ua.efir.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.efir.tv.EfirApp
import kotlinx.coroutines.launch
import ua.efir.tv.data.Sources

@Composable
fun MoreScreen(modifier: Modifier = Modifier, onGuide: () -> Unit = {}) {
    val repo = EfirApp.repo
    val settings by repo.prefs.settings.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    val epg by repo.epg.collectAsStateWithLifecycle()
    var sourcesChanged by remember { mutableStateOf(false) }
    val hiddenIds by repo.prefs.hidden.collectAsStateWithLifecycle()
    var showHidden by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<String?>(null) }
    var update by remember { mutableStateOf<ua.efir.tv.data.UpdateInfo?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandMark(36)
            Spacer(Modifier.width(12.dp))
            Text("Більше", style = MaterialTheme.typography.headlineMedium)
        }

        Group("Канали") {
            SwitchRow("Лише робочі канали", "Канали, що не відповідають, приховуються", settings.onlyWorking) { v ->
                repo.prefs.updateSettings { it.copy(onlyWorking = v) }
            }
            Divider()
            SwitchRow("Приховати гео-обмежені", "Можуть не працювати в Україні", settings.hideGeoBlocked) { v ->
                repo.prefs.updateSettings { it.copy(hideGeoBlocked = v) }
            }
            Divider()
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Перевірка каналів")
                    Text(
                        when {
                            scan.running -> "Перевірено ${scan.checked} з ${scan.total}"
                            scan.lastScan > 0 -> "Остання о ${formatTime(scan.lastScan)}, працює ${scan.online}"
                            else -> "Ще не перевірялися"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EfirColors.Muted,
                    )
                }
                Button(
                    onClick = { repo.rescan() },
                    enabled = !scan.running,
                    colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = EfirColors.OnYellow),
                ) { Text("Перевірити") }
            }
        }

        Group("Перегляд") {
            SwitchRow("Відкривати на весь екран", "Плеєр одразу в альбомній орієнтації", settings.fullscreenOnOpen) { v ->
                repo.prefs.updateSettings { it.copy(fullscreenOnOpen = v) }
            }
            Divider()
            SwitchRow("Вмикати останній канал", "Після запуску одразу відкривати те, що дивились", settings.autoplayLast) { v ->
                repo.prefs.updateSettings { it.copy(autoplayLast = v) }
            }
            Divider()
            SwitchRow("Перевіряти канали у фоні", "Кожні 4 години через Wi-Fi, щоб список був свіжим", settings.backgroundCheck) { v ->
                repo.prefs.updateSettings { it.copy(backgroundCheck = v) }
                ua.efir.tv.work.ScanWorker.schedule(context, v)
            }
            Divider()
            Row(Modifier.fillMaxWidth().focusRing(RoundedCornerShape(20.dp)).clickable { showHidden = !showHidden }.padding(16.dp)) {
                Column {
                    Text("Приховані канали")
                    Text(
                        if (hiddenIds.isEmpty()) "Немає. Приховати можна в меню каналу (утримуйте його)" else "${hiddenIds.size}: натисніть, щоб повернути",
                        style = MaterialTheme.typography.bodySmall,
                        color = EfirColors.Muted,
                    )
                }
            }
            if (showHidden) {
                for (id in hiddenIds) {
                    val ch = repo.channel(id)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (ch != null) LogoTile(ch, size = 40.dp, corner = 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(ch?.name ?: id, Modifier.weight(1f))
                        androidx.compose.material3.TextButton(onClick = { repo.prefs.setHidden(id, false) }) {
                            Text("Повернути", color = EfirColors.Yellow)
                        }
                    }
                }
            }
        }

        Group("Телепрограма") {
            Row(Modifier.fillMaxWidth().focusRing(RoundedCornerShape(20.dp)).clickable { onGuide() }.padding(16.dp)) {
                Column {
                    Text("Відкрити сітку програми")
                    Text("Усі канали за часом, нагадування про передачі", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
                }
            }
            Divider()
            SwitchRow("Показувати програму", "Розклад передач, де він є", settings.epgEnabled) { v ->
                repo.prefs.updateSettings { it.copy(epgEnabled = v) }
                if (v) repo.loadEpg(force = true)
            }
            Divider()
            Row(Modifier.fillMaxWidth().clickable { repo.loadEpg(force = true) }.padding(16.dp)) {
                Column {
                    Text("Оновити програму")
                    Text(
                        when {
                            epg.loading -> "Завантаження…"
                            epg.programmes.isNotEmpty() -> "Є розклад для ${epg.programmes.size} каналів"
                            epg.error != null -> epg.error!!
                            else -> "Розклад ще не завантажено"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EfirColors.Muted,
                    )
                }
            }
        }

        Group("Інші країни") {
            for ((i, src) in Sources.all.withIndex()) {
                if (i > 0) Divider()
                val checked = src.id in settings.sourceIds
                Row(
                    Modifier.fillMaxWidth().clickable {
                        repo.prefs.updateSettings { s ->
                            val ids = if (checked) s.sourceIds - src.id else s.sourceIds + src.id
                            s.copy(sourceIds = ids.ifEmpty { Sources.defaults.map { it.id }.toSet() })
                        }
                        sourcesChanged = true
                    }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        modifier = Modifier.padding(12.dp),
                        colors = CheckboxDefaults.colors(checkedColor = EfirColors.Yellow, checkmarkColor = EfirColors.OnYellow),
                    )
                    Text(src.title)
                }
            }
            if (sourcesChanged) {
                Button(
                    onClick = { sourcesChanged = false; repo.start(forceNetwork = true) },
                    modifier = Modifier.padding(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EfirColors.Yellow, contentColor = EfirColors.OnYellow),
                ) { Text("Застосувати") }
            }
        }

        Group("Інше") {
            Row(Modifier.fillMaxWidth().focusRing(RoundedCornerShape(20.dp)).clickable { repo.prefs.clearRecents() }.padding(16.dp)) {
                Text("Очистити історію переглядів")
            }
            Divider()
            Row(
                Modifier.fillMaxWidth().focusRing(RoundedCornerShape(20.dp)).clickable {
                    val u = update
                    if (u != null) {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u.apkUrl)))
                        return@clickable
                    }
                    updateState = "Перевіряємо…"
                    scope.launch {
                        val found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ua.efir.tv.data.UpdateChecker.check() }
                        update = found
                        updateState = if (found != null) "Доступна версія ${found.versionName}. Натисніть, щоб завантажити" else "У вас найновіша версія"
                    }
                }.padding(16.dp),
            ) {
                Column {
                    Text("Версія ${ua.efir.tv.BuildConfig.VERSION_NAME}")
                    Text(updateState ?: "Натисніть, щоб перевірити оновлення", style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
                }
            }
        }

        Text(
            "Ефір показує публічні потоки з відкритого каталогу iptv-org. Додаток не зберігає відео " +
                "і не відповідає за вміст каналів. Права на трансляції належать їхнім власникам.",
            Modifier.padding(20.dp),
            style = MaterialTheme.typography.bodySmall,
            color = EfirColors.Muted,
        )
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = EfirColors.Stroke, modifier = Modifier.padding(start = 16.dp))

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionLabel(title, Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(EfirColors.Card)) {
        content()
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().focusRing(RoundedCornerShape(20.dp)).clickable { onChange(!checked) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = EfirColors.Yellow, checkedThumbColor = EfirColors.OnYellow),
        )
    }
}
