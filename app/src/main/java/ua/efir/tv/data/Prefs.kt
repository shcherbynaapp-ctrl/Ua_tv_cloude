package ua.efir.tv.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Settings(
    val sourceIds: Set<String> = Sources.defaults.map { it.id }.toSet(),
    val onlyWorking: Boolean = true,
    val hideGeoBlocked: Boolean = false,
    val epgUrls: List<String> = DEFAULT_EPG,
    val epgEnabled: Boolean = true,
    val myRegion: String? = null,
) {
    companion object {
        /** Публічні джерела телепрограми у форматі XMLTV. Можна змінити в налаштуваннях. */
        val DEFAULT_EPG = listOf(
            // Збирається щодня GitHub Actions у публічному репозиторії tvtime.
            "https://raw.githubusercontent.com/shcherbynaapp-ctrl/tvtime/main/guide.xml.gz",
        )
    }
}

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("efir", Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(readList(KEY_FAV))
    val favorites: StateFlow<List<String>> = _favorites.asStateFlow()

    private val _recents = MutableStateFlow(readList(KEY_RECENT))
    val recents: StateFlow<List<String>> = _recents.asStateFlow()

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun toggleFavorite(id: String) {
        val list = _favorites.value.toMutableList()
        if (!list.remove(id)) list.add(0, id)
        _favorites.value = list
        writeList(KEY_FAV, list)
    }

    fun moveFavorite(from: Int, to: Int) {
        val list = _favorites.value.toMutableList()
        if (from !in list.indices || to !in list.indices) return
        list.add(to, list.removeAt(from))
        _favorites.value = list
        writeList(KEY_FAV, list)
    }

    fun addRecent(id: String) {
        val list = _recents.value.toMutableList()
        list.remove(id)
        list.add(0, id)
        val trimmed = list.take(20)
        _recents.value = trimmed
        writeList(KEY_RECENT, trimmed)
    }

    fun clearRecents() {
        _recents.value = emptyList()
        writeList(KEY_RECENT, emptyList())
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(_settings.value)
        _settings.value = s
        sp.edit()
            .putString(KEY_SOURCES, JSONArray(s.sourceIds.toList()).toString())
            .putBoolean(KEY_ONLY_WORKING, s.onlyWorking)
            .putBoolean(KEY_HIDE_GEO, s.hideGeoBlocked)
            .putString(KEY_EPG_URLS, JSONArray(s.epgUrls).toString())
            .putBoolean(KEY_EPG_ENABLED, s.epgEnabled)
            .putString(KEY_REGION, s.myRegion)
            .apply()
    }

    /** Результати останньої перевірки: id каналу -> індекс робочого потоку (-1 = не працює). */
    fun readScan(): Pair<Long, Map<String, Int>> {
        val raw = sp.getString(KEY_SCAN, null) ?: return 0L to emptyMap()
        return try {
            val o = JSONObject(raw)
            val map = o.getJSONObject("r")
            val result = HashMap<String, Int>()
            for (k in map.keys()) result[k] = map.getInt(k)
            o.getLong("t") to result
        } catch (e: Exception) {
            0L to emptyMap()
        }
    }

    fun writeScan(time: Long, results: Map<String, Int>) {
        val o = JSONObject().put("t", time).put("r", JSONObject(results as Map<*, *>))
        sp.edit().putString(KEY_SCAN, o.toString()).apply()
    }

    private fun readSettings(): Settings {
        val d = Settings()
        return Settings(
            sourceIds = sp.getString(KEY_SOURCES, null)?.let { parseArray(it).toSet() } ?: d.sourceIds,
            onlyWorking = sp.getBoolean(KEY_ONLY_WORKING, d.onlyWorking),
            hideGeoBlocked = sp.getBoolean(KEY_HIDE_GEO, d.hideGeoBlocked),
            epgUrls = sp.getString(KEY_EPG_URLS, null)?.let { parseArray(it) } ?: d.epgUrls,
            epgEnabled = sp.getBoolean(KEY_EPG_ENABLED, d.epgEnabled),
            myRegion = sp.getString(KEY_REGION, null),
        )
    }

    private fun readList(key: String): List<String> = sp.getString(key, null)?.let { parseArray(it) } ?: emptyList()

    private fun writeList(key: String, list: List<String>) {
        sp.edit().putString(key, JSONArray(list).toString()).apply()
    }

    private fun parseArray(raw: String): List<String> = try {
        val a = JSONArray(raw)
        List(a.length()) { a.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    private companion object {
        const val KEY_FAV = "favorites"
        const val KEY_RECENT = "recents"
        const val KEY_SOURCES = "sources"
        const val KEY_ONLY_WORKING = "only_working"
        const val KEY_HIDE_GEO = "hide_geo"
        const val KEY_EPG_URLS = "epg_urls_v2"
        const val KEY_REGION = "my_region"
        const val KEY_EPG_ENABLED = "epg_enabled"
        const val KEY_SCAN = "scan"
    }
}
