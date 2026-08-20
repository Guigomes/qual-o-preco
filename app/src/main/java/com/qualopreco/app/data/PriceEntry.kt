package com.qualopreco.app.data

import java.time.LocalDateTime
import java.util.UUID

enum class EntrySource {
    SCANNED,
    MANUAL,
    ONLINE
}

data class PriceEntry(
    val id: String = UUID.randomUUID().toString(),
    val productName: String,
    val price: Double,
    val store: String,
    val date: LocalDateTime = LocalDateTime.now(),
    val source: EntrySource,
    val rawOcrText: String? = null
)
