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
        val clean = AppSettings(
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
        prefs.edit().remove(KEY_FAMELACK).remove(KEY_RADIOINFO).apply()
        _settings.value = AppSettings()
    }

    private fun load(): AppSettings = AppSettings(
        famelackUrl = prefs.getString(KEY_FAMELACK, null)
            ?.takeIf { StationRepository.isHttpUrl(it) }
            ?: AppSettings.DEFAULT_FAMELACK_URL,
        radioInfoUrl = prefs.getString(KEY_RADIOINFO, null)
            ?.takeIf { StationRepository.isHttpUrl(it) }
            ?: AppSettings.DEFAULT_RADIOINFO_URL
    )

    private companion object {
        const val KEY_FAMELACK = "famelack_url"
        const val KEY_RADIOINFO = "radioinfo_url"
    }
}
