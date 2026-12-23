package com.returnvault.offline.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.returnvault.offline.data.local.dao.FamilyMemberDao
import com.returnvault.offline.data.local.dao.ReceiptDao
import com.returnvault.offline.data.local.dao.RetailerRuleDao
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReceiptFtsEntity
import com.returnvault.offline.data.local.entity.ReceiptItemEntity
import com.returnvault.offline.data.local.entity.RetailerRuleEntity

@Database(
    entities = [
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        RetailerRuleEntity::class,
        FamilyMemberEntity::class,
        ReceiptFtsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ReturnVaultDatabase : RoomDatabase() {
    abstract fun receiptDao(): ReceiptDao
    abstract fun retailerRuleDao(): RetailerRuleDao
    abstract fun familyMemberDao(): FamilyMemberDao

    companion object {
        const val DATABASE_NAME = "returnvault.db"
    }
}
