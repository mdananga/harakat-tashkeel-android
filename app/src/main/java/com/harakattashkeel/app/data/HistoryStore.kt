package com.harakattashkeel.app.data

import android.content.Context
import com.harakattashkeel.app.model.HistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class HistoryStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File get() = File(context.filesDir, "history.json")
    private val maxItems = 100

    private val _items = MutableStateFlow<List<HistoryItem>>(emptyList())
    val items: StateFlow<List<HistoryItem>> = _items.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            _items.value = emptyList()
            return@withContext
        }
        val decoded = runCatching {
            json.decodeFromString<List<HistoryItem>>(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
        _items.value = decoded
    }

    suspend fun add(item: HistoryItem) = withContext(Dispatchers.IO) {
        val deduped = _items.value.filterNot {
            it.inputText.trim() == item.inputText.trim() &&
                it.mode == item.mode &&
                it.lastMark == item.lastMark
        }
        val updated = (listOf(item) + deduped).take(maxItems)
        _items.value = updated
        persist(updated)
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val updated = _items.value.filterNot { it.id == id }
        _items.value = updated
        persist(updated)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        _items.value = emptyList()
        runCatching { file.delete() }
    }

    private fun persist(list: List<HistoryItem>) {
        runCatching {
            file.writeText(json.encodeToString(list), Charsets.UTF_8)
        }
    }
}
