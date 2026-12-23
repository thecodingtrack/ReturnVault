package com.returnvault.offline.di

import android.content.Context
import androidx.room.Room
import com.returnvault.offline.data.local.ReturnVaultDatabase
import com.returnvault.offline.data.local.dao.FamilyMemberDao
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
        ).fallbackToDestructiveMigration(dropAllTables = false)
            .build()
    }

    @Provides
    fun provideReceiptDao(db: ReturnVaultDatabase): ReceiptDao = db.receiptDao()

    @Provides
    fun provideRetailerRuleDao(db: ReturnVaultDatabase): RetailerRuleDao = db.retailerRuleDao()

    @Provides
    fun provideFamilyMemberDao(db: ReturnVaultDatabase): FamilyMemberDao = db.familyMemberDao()
}
