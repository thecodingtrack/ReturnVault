package com.returnvault.offline.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * User-defined receipt or HSA/FSA categories (e.g., "Baby Gear", "Pet Meds", "Chiropractic", "Power Tools").
 */
@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val isHsaEligible: Boolean = false,
    val defaultReturnDays: Int? = null
)
