package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4

/**
 * Virtual FTS4 table for instant full-text search across OCR text extracted from receipt photos,
 * titles, retailer names, order numbers, and notes.
 */
@Fts4(contentEntity = ReceiptEntity::class)
@Entity(tableName = "receipts_fts")
data class ReceiptFtsEntity(
    val title: String,
    val retailerName: String,
    val orderNumber: String,
    val ocrRawText: String,
    val notes: String
)
