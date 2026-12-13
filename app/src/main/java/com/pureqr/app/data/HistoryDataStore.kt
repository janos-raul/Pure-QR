package com.pureqr.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pureqr.app.model.HistoryItem
import com.pureqr.app.model.QrType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(name = "history_prefs")

class HistoryDataStore(private val context: Context) {

    private companion object {
        const val MAX_HISTORY = 100
    }

    private val HISTORY_KEY = stringPreferencesKey("qr_history")

    val historyFlow: Flow<List<HistoryItem>> = context.historyDataStore.data
        .map { preferences ->
            val historyJson = preferences[HISTORY_KEY] ?: "[]"
            parseHistoryJson(historyJson)
        }

    suspend fun addHistoryItem(item: HistoryItem) {
        context.historyDataStore.edit { preferences ->
            val currentHistoryJson = preferences[HISTORY_KEY] ?: "[]"
            val currentHistory = parseHistoryJson(currentHistoryJson).toMutableList()
            
            // The entry this one updates (same id: the code still being edited) and any copy of
            // the same code go away; the newest takes the top, keeping a star either one had
            val replaced = currentHistory.filter {
                it.id == item.id || (it.content == item.content && it.type == item.type && it.format == item.format)
            }
            val newItem = item.copy(isFavorite = item.isFavorite || replaced.any { it.isFavorite })
            currentHistory.removeAll(replaced)
            
            currentHistory.add(0, newItem) // Add to the top
            
            // Limit history to 100 items; favorites are never dropped
            val favorites = currentHistory.count { it.isFavorite }
            var room = (MAX_HISTORY - favorites).coerceAtLeast(0)
            val limitedHistory = currentHistory.filter { item ->
                item.isFavorite || (room > 0).also { if (it) room-- }
            }
            preferences[HISTORY_KEY] = serializeHistory(limitedHistory)
        }
    }

    suspend fun deleteHistoryItem(id: String) {
        context.historyDataStore.edit { preferences ->
            val currentHistoryJson = preferences[HISTORY_KEY] ?: "[]"
            val currentHistory = parseHistoryJson(currentHistoryJson).toMutableList()
            currentHistory.removeAll { it.id == id }
            preferences[HISTORY_KEY] = serializeHistory(currentHistory)
        }
    }

    suspend fun toggleFavorite(id: String) {
        context.historyDataStore.edit { preferences ->
            val current = parseHistoryJson(preferences[HISTORY_KEY] ?: "[]")
            preferences[HISTORY_KEY] = serializeHistory(
                current.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
            )
        }
    }

    /** Clears the history. Favorites survive unless [keepFavorites] is false. */
    suspend fun clearHistory(keepFavorites: Boolean = true) {
        context.historyDataStore.edit { preferences ->
            val current = parseHistoryJson(preferences[HISTORY_KEY] ?: "[]")
            preferences[HISTORY_KEY] = serializeHistory(if (keepFavorites) current.filter { it.isFavorite } else emptyList())
        }
    }

    private fun parseHistoryJson(json: String): List<HistoryItem> {
        val list = mutableListOf<HistoryItem>()
        try {
            val jsonArray = JSONArray(json)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    HistoryItem(
                        id = obj.getString("id"),
                        content = obj.getString("content"),
                        type = QrType.valueOf(obj.getString("type")),
                        timestamp = obj.getLong("timestamp"),
                        isGenerated = obj.optBoolean("isGenerated", true),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        format = obj.optString("format").takeIf { it.isNotEmpty() }
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private fun serializeHistory(history: List<HistoryItem>): String {
        val jsonArray = JSONArray()
        for (item in history) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("content", item.content)
            obj.put("type", item.type.name)
            obj.put("timestamp", item.timestamp)
            obj.put("isGenerated", item.isGenerated)
            obj.put("isFavorite", item.isFavorite)
            item.format?.let { obj.put("format", it) }
            jsonArray.put(obj)
        }
        return jsonArray.toString()
    }
}
