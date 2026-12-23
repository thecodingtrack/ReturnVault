package com.returnvault.offline.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.returnvault.offline.data.local.dao.CustomCategoryDao
import com.returnvault.offline.data.local.dao.FamilyMemberDao
import com.returnvault.offline.data.local.dao.ReceiptCustomFieldDao
import com.returnvault.offline.data.local.dao.ReceiptDao
import com.returnvault.offline.data.local.dao.RetailerRuleDao
import com.returnvault.offline.data.local.entity.CustomCategoryEntity
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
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
        ReceiptFtsEntity::class,
        CustomCategoryEntity::class,
        ReceiptCustomFieldEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ReturnVaultDatabase : RoomDatabase() {
    abstract fun receiptDao(): ReceiptDao
    abstract fun retailerRuleDao(): RetailerRuleDao
    abstract fun familyMemberDao(): FamilyMemberDao
    abstract fun customCategoryDao(): CustomCategoryDao
    abstract fun receiptCustomFieldDao(): ReceiptCustomFieldDao

    companion object {
        const val DATABASE_NAME = "returnvault.db"
    }
}
