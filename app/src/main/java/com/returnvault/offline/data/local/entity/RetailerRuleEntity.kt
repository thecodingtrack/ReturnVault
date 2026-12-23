package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "retailer_rules")
data class RetailerRuleEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val standardReturnDays: Int,
    val openEndedReturn: Boolean,
    val defaultWarrantyMonths: Int,
    val ruleJson: String,
    val effectiveSeason: String = "2026-2027",
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)
