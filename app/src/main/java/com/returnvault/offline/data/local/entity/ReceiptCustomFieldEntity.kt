package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-defined custom key-value fields attached to any receipt
 * (e.g., "Serial Number", "Store Location", "Warranty Plan #", "Card Last 4", "Provider Name").
 */
@Entity(
    tableName = "receipt_custom_fields",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receiptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["receiptId"])]
)
data class ReceiptCustomFieldEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val receiptId: Long,
    val fieldLabel: String,
    val fieldValue: String
)
