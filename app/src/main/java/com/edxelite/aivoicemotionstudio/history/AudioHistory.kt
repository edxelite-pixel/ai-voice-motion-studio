package com.edxelite.aivoicemotionstudio.history

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class AudioHistoryEntry(
    val id: Long,
    val title: String,
    val uri: String?,
    val filePath: String?,
    val createdAt: Long,
    val language: String,
    val wordCount: Int
)

class AudioHistory(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "audio_history", Context.MODE_PRIVATE
    )

    @Synchronized
    fun load(): List<AudioHistoryEntry> {
        val raw = preferences.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val entry = AudioHistoryEntry(
                        id = item.optLong("id"),
                        title = item.optString("title"),
                        uri = item.optString("uri").takeIf { it.isNotBlank() },
                        filePath = item.optString("filePath").takeIf { it.isNotBlank() },
                        createdAt = item.optLong("createdAt"),
                        language = item.optString("language", "Unknown"),
                        wordCount = item.optInt("wordCount")
                    )
                    if (entry.title.isNotBlank() && (entry.uri != null || entry.filePath != null)) {
                        add(entry)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(entry: AudioHistoryEntry): List<AudioHistoryEntry> {
        val updated = (listOf(entry) + load().filterNot { it.id == entry.id }).take(MAX_ENTRIES)
        save(updated)
        return updated
    }

    @Synchronized
    fun remove(id: Long): List<AudioHistoryEntry> {
        val updated = load().filterNot { it.id == id }
        save(updated)
        return updated
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(KEY_ENTRIES).apply()
    }

    private fun save(entries: List<AudioHistoryEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(JSONObject().apply {
                put("id", entry.id)
                put("title", entry.title)
                put("uri", entry.uri ?: "")
                put("filePath", entry.filePath ?: "")
                put("createdAt", entry.createdAt)
                put("language", entry.language)
                put("wordCount", entry.wordCount)
            })
        }
        preferences.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    companion object {
        private const val KEY_ENTRIES = "entries"
        private const val MAX_ENTRIES = 25
    }
}
