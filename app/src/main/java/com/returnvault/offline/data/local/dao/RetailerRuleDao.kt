package com.returnvault.offline.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.returnvault.offline.data.local.entity.RetailerRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RetailerRuleDao {
    @Query("SELECT * FROM retailer_rules ORDER BY displayName ASC")
    fun observeAllRules(): Flow<List<RetailerRuleEntity>>

    @Query("SELECT * FROM retailer_rules ORDER BY displayName ASC")
    suspend fun getAllRules(): List<RetailerRuleEntity>

    @Query("SELECT COUNT(*) FROM retailer_rules")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<RetailerRuleEntity>)
}
