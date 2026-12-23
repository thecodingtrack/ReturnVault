package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Supports itemized line-item splitting on a single big-box receipt
 * (e.g., Best Buy electronics return window on item A, HSA/FSA OTC meds on item B).
 */
@Entity(
    tableName = "receipt_items",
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
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val receiptId: Long,
    val description: String,
    val amountCents: Long,
    val category: String = "GENERAL",
    val returnDeadlineEpochDay: Long? = null,
    val warrantyEndEpochDay: Long? = null,
    val isHsaEligible: Boolean = false,
    val hsaCategory: HsaCategory = HsaCategory.NONE,
    val isReturned: Boolean = false
)
