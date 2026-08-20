package com.qualopreco.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Armazenamento em memória (process-only). Substituir por Room/DataStore
 * quando a persistência entre sessões for necessária.
 */
object PriceRepository {

    private val _entries = MutableStateFlow<List<PriceEntry>>(emptyList())
    val entries: StateFlow<List<PriceEntry>> = _entries.asStateFlow()

    fun add(entry: PriceEntry) {
        _entries.value = _entries.value + entry
    }

    fun remove(id: String) {
        _entries.value = _entries.value.filterNot { it.id == id }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    /** Popula com os preços pesquisados online (OnlineSeedData), uma vez por processo. */
    fun seedOnlineDataIfEmpty() {
        if (_entries.value.isEmpty()) {
            _entries.value = OnlineSeedData.entries
        }
    }
}
