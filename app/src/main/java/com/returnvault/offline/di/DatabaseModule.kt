package com.returnvault.offline.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.returnvault.offline.data.local.ReturnVaultDatabase
import com.returnvault.offline.data.local.dao.CustomCategoryDao
import com.returnvault.offline.data.local.dao.FamilyMemberDao
import com.returnvault.offline.data.local.dao.ReceiptCustomFieldDao
import com.returnvault.offline.data.local.dao.ReceiptDao
import com.returnvault.offline.data.local.dao.RetailerRuleDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `custom_categories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `isHsaEligible` INTEGER NOT NULL,
                    `defaultReturnDays` INTEGER
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `receipt_custom_fields` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `receiptId` INTEGER NOT NULL,
                    `fieldLabel` TEXT NOT NULL,
                    `fieldValue` TEXT NOT NULL,
                    FOREIGN KEY(`receiptId`) REFERENCES `receipts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_receipt_custom_fields_receiptId` ON `receipt_custom_fields` (`receiptId`)"
            )
        }
    }

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = false
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReturnVaultDatabase {
        return Room.databaseBuilder(
            context,
            ReturnVaultDatabase::class.java,
            ReturnVaultDatabase.DATABASE_NAME
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()
    }

    @Provides
    fun provideReceiptDao(db: ReturnVaultDatabase): ReceiptDao = db.receiptDao()

    @Provides
    fun provideRetailerRuleDao(db: ReturnVaultDatabase): RetailerRuleDao = db.retailerRuleDao()

    @Provides
    fun provideFamilyMemberDao(db: ReturnVaultDatabase): FamilyMemberDao = db.familyMemberDao()

    @Provides
    fun provideCustomCategoryDao(db: ReturnVaultDatabase): CustomCategoryDao = db.customCategoryDao()

    @Provides
    fun provideReceiptCustomFieldDao(db: ReturnVaultDatabase): ReceiptCustomFieldDao = db.receiptCustomFieldDao()
}
