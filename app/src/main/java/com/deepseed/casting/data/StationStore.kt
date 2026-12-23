package com.deepseed.casting.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

interface StationStore {
    fun load(): List<Station>
    fun save(stations: List<Station>)
}

class SharedPrefsStationStore(context: Context) : StationStore {
    private val prefs = context.applicationContext
        .getSharedPreferences("casting_stations", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<Station>>() {}.type

    override fun load(): List<Station> {
        val raw = prefs.getString(KEY_STATIONS, null) ?: return emptyList()
        return try {
            val parsed: List<Station>? = gson.fromJson(raw, listType)
            parsed ?: emptyList()
        } catch (e: Exception) {
            // 数据损坏时不让应用崩溃；把原文留在另一个键里，方便排查。
            prefs.edit().putString(KEY_BROKEN_BACKUP, raw).apply()
            emptyList()
        }
    }

    override fun save(stations: List<Station>) {
        prefs.edit().putString(KEY_STATIONS, gson.toJson(stations)).apply()
    }

    private companion object {
        const val KEY_STATIONS = "stations_v1"
        const val KEY_BROKEN_BACKUP = "stations_v1_broken_backup"
    }
}
