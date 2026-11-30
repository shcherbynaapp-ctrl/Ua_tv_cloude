package ua.efir.tv.data

import org.json.JSONObject
import ua.efir.tv.BuildConfig

data class UpdateInfo(val versionCode: Int, val versionName: String, val apkUrl: String, val notes: String)

/** Перевіряє, чи є новіша версія додатка (файл version.json у публічному репозиторії tvtime). */
object UpdateChecker {
    const val URL = "https://raw.githubusercontent.com/shcherbynaapp-ctrl/tvtime/main/app/version.json"

    fun check(): UpdateInfo? = try {
        val o = JSONObject(Http.getText(URL))
        val info = UpdateInfo(
            versionCode = o.getInt("versionCode"),
            versionName = o.optString("versionName"),
            apkUrl = o.getString("apkUrl"),
            notes = o.optString("notes"),
        )
        if (info.versionCode > BuildConfig.VERSION_CODE) info else null
    } catch (e: Exception) {
        null
    }
}
