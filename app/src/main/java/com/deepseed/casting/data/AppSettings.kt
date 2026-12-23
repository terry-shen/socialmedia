package com.deepseed.casting.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val famelackUrl: String = DEFAULT_FAMELACK_URL,
    val radioInfoUrl: String = DEFAULT_RADIOINFO_URL
) {
    companion object {
        const val DEFAULT_FAMELACK_URL = "https://famelack.com/"
        const val DEFAULT_RADIOINFO_URL = "https://radioinfo.duckdns.org"
    }
}

class AppSettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("casting_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(famelackUrl: String, radioInfoUrl: String) {
        val clean = _settings.value.copy(
            famelackUrl = famelackUrl.trim(),
            radioInfoUrl = radioInfoUrl.trim().trimEnd('/')
        )
        prefs.edit()
            .putString(KEY_FAMELACK, clean.famelackUrl)
            .putString(KEY_RADIOINFO, clean.radioInfoUrl)
            .apply()
        _settings.value = clean
    }

    fun reset() {
        prefs.edit()
            .remove(KEY_FAMELACK)
            .remove(KEY_RADIOINFO)
            .remove(KEY_PROXY_ENABLED)
            .remove(KEY_PROXY_HOST)
            .remove(KEY_PROXY_PORT)
            .apply()
        _settings.value = AppSettings()
    }

    private fun load(): AppSettings {
        // 1.1.4 起不再使用 App 内 WebView 代理，顺手清理旧版本留下的配置。
        prefs.edit()
            .remove(KEY_PROXY_ENABLED)
            .remove(KEY_PROXY_HOST)
            .remove(KEY_PROXY_PORT)
            .apply()
        return AppSettings(
            famelackUrl = prefs.getString(KEY_FAMELACK, null)
                ?.takeIf { StationRepository.isHttpUrl(it) }
                ?: AppSettings.DEFAULT_FAMELACK_URL,
            radioInfoUrl = prefs.getString(KEY_RADIOINFO, null)
                ?.takeIf { StationRepository.isHttpUrl(it) }
                ?: AppSettings.DEFAULT_RADIOINFO_URL
        )
    }

    private companion object {
        const val KEY_FAMELACK = "famelack_url"
        const val KEY_RADIOINFO = "radioinfo_url"
        // 以下为 1.1.2 及之前使用过的代理 key，仅用于清理。
        const val KEY_PROXY_ENABLED = "webview_proxy_enabled"
        const val KEY_PROXY_HOST = "webview_proxy_host"
        const val KEY_PROXY_PORT = "webview_proxy_port"
    }
}
