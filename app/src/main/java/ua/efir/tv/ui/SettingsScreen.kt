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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import ua.efir.tv.data.Sources

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val repo = EfirApp.repo
    val settings by repo.prefs.settings.collectAsStateWithLifecycle()
    val scan by repo.scan.collectAsStateWithLifecycle()
    var epgText by remember(settings.epgUrls) { mutableStateOf(settings.epgUrls.joinToString("\n")) }
    var sourcesChanged by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Text("Налаштування", Modifier.padding(20.dp), style = MaterialTheme.typography.headlineMedium)

        Group("Канали") {
            SwitchRow("Показувати лише робочі", "Канали, що не відповідають, буде приховано", settings.onlyWorking) { v ->
                repo.prefs.updateSettings { it.copy(onlyWorking = v) }
            }
            SwitchRow("Приховати гео-обмежені", "Канали, що можуть не працювати в Україні", settings.hideGeoBlocked) { v ->
                repo.prefs.updateSettings { it.copy(hideGeoBlocked = v) }
            }
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Перевірити канали зараз")
                    Text(
                        if (scan.running) "Перевірено ${scan.checked} з ${scan.total}"
                        else if (scan.lastScan > 0) "Остання перевірка о ${formatTime(scan.lastScan)}, працює ${scan.online}"
                        else "Ще не перевірялися",
                        style = MaterialTheme.typography.bodySmall,
                        color = EfirColors.Muted,
                    )
                }
                Button(onClick = { repo.rescan() }, enabled = !scan.running) { Text("Перевірити") }
            }
        }

        Group("Джерела каналів") {
            for (src in Sources.all) {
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
                    Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Text(src.title)
                }
            }
            if (sourcesChanged) {
                Button(
                    onClick = { sourcesChanged = false; repo.start(forceNetwork = true) },
                    modifier = Modifier.padding(16.dp),
                ) { Text("Застосувати і перевірити") }
            }
        }

        Group("Телепрограма") {
            SwitchRow("Показувати телепрограму", "Розклад передач там, де він є", settings.epgEnabled) { v ->
                repo.prefs.updateSettings { it.copy(epgEnabled = v) }
                if (v) repo.loadEpg(force = true)
            }
            OutlinedTextField(
                value = epgText,
                onValueChange = { epgText = it },
                label = { Text("Адреси XMLTV (по одній у рядку)") },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                minLines = 2,
            )
            OutlinedButton(
                onClick = {
                    val urls = epgText.lines().map { it.trim() }.filter { it.startsWith("http") }
                    repo.prefs.updateSettings { it.copy(epgUrls = urls) }
                    repo.loadEpg(force = true)
                },
                modifier = Modifier.padding(start = 16.dp, bottom = 16.dp),
            ) { Text("Зберегти й оновити") }
        }

        Group("Інше") {
            Row(Modifier.fillMaxWidth().clickable { repo.prefs.clearRecents() }.padding(16.dp)) {
                Text("Очистити історію переглядів")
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
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, color = EfirColors.Yellow)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(EfirColors.Surface),
    ) { content() }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EfirColors.Muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = EfirColors.Blue, checkedThumbColor = EfirColors.Yellow),
        )
    }
}
