package com.returnvault.offline.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptCustomFieldDao {
    @Query("SELECT * FROM receipt_custom_fields WHERE receiptId = :receiptId ORDER BY id ASC")
    fun observeForReceipt(receiptId: Long): Flow<List<ReceiptCustomFieldEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(field: ReceiptCustomFieldEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(fields: List<ReceiptCustomFieldEntity>)

    @Delete
    suspend fun delete(field: ReceiptCustomFieldEntity)
}
