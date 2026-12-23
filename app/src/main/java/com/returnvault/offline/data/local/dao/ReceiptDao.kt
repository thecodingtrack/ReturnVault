package com.returnvault.offline.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReceiptItemEntity
import com.returnvault.offline.data.local.entity.ReturnStatus
import kotlinx.coroutines.flow.Flow

data class ReceiptWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "receiptId"
    )
    val items: List<ReceiptItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "receiptId"
    )
    val customFields: List<ReceiptCustomFieldEntity> = emptyList()
)

@Dao
interface ReceiptDao {

    @Query("SELECT * FROM receipts ORDER BY CASE WHEN returnDeadlineEpochDay IS NULL THEN 1 ELSE 0 END, returnDeadlineEpochDay ASC, createdAtEpochMillis DESC")
    fun observeAllReceipts(): Flow<List<ReceiptEntity>>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :id LIMIT 1")
    fun observeReceiptWithItems(id: Long): Flow<ReceiptWithItems?>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :id LIMIT 1")
    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems?

    @Query("SELECT * FROM receipts WHERE id = :id LIMIT 1")
    suspend fun getReceiptById(id: Long): ReceiptEntity?

    /**
     * Instant FTS4 full-text search across OCR text, title, retailer name, order number, and notes.
     */
    @Query(
        """
        SELECT receipts.* FROM receipts
        JOIN receipts_fts ON receipts.id = receipts_fts.rowid
        WHERE receipts_fts MATCH :ftsQuery
        ORDER BY CASE WHEN receipts.returnDeadlineEpochDay IS NULL THEN 1 ELSE 0 END,
                 receipts.returnDeadlineEpochDay ASC
        """
    )
    fun searchReceiptsFts(ftsQuery: String): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE isHsaEligible = 1 ORDER BY purchaseDateEpochDay DESC")
    fun observeHsaReceipts(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE isHsaEligible = 1 AND taxYear = :taxYear ORDER BY purchaseDateEpochDay ASC")
    suspend fun getHsaReceiptsForTaxYear(taxYear: Int): List<ReceiptEntity>

    @Query("SELECT COUNT(*) FROM receipts WHERE returnStatus = :status")
    fun observeActiveCount(status: ReturnStatus = ReturnStatus.ACTIVE): Flow<Int>

    @Query("SELECT COUNT(*) FROM receipts WHERE returnStatus = :status")
    suspend fun getActiveCount(status: ReturnStatus = ReturnStatus.ACTIVE): Int

    @Query(
        """
        SELECT COUNT(*) FROM receipts
        WHERE returnStatus = 'ACTIVE'
          AND returnDeadlineEpochDay IS NOT NULL
          AND returnDeadlineEpochDay BETWEEN :todayEpochDay AND :weekEndEpochDay
        """
    )
    suspend fun countReturnsDueThisWeek(todayEpochDay: Long, weekEndEpochDay: Long): Int

    @Query("SELECT * FROM receipts WHERE returnStatus = 'ACTIVE' AND (returnDeadlineEpochDay IS NOT NULL OR warrantyEndEpochDay IS NOT NULL)")
    suspend fun getAllActiveWithDeadlines(): List<ReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Delete
    suspend fun deleteReceipt(receipt: ReceiptEntity)

    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteReceiptById(id: Long)

    @Query("INSERT INTO receipts_fts(receipts_fts) VALUES ('rebuild')")
    suspend fun rebuildFtsIndex()

    // Itemized receipt splitting
    @Query("SELECT * FROM receipt_items WHERE receiptId = :receiptId ORDER BY id ASC")
    fun observeItemsForReceipt(receiptId: Long): Flow<List<ReceiptItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ReceiptItemEntity>)

    @Query("DELETE FROM receipt_items WHERE receiptId = :receiptId")
    suspend fun deleteItemsForReceipt(receiptId: Long)

    @Transaction
    suspend fun replaceItemsForReceipt(receiptId: Long, items: List<ReceiptItemEntity>) {
        deleteItemsForReceipt(receiptId)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(receiptId = receiptId) })
        }
    }
}
