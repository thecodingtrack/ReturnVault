package com.returnvault.offline.data.repository

import android.content.Context
import com.returnvault.offline.R
import com.returnvault.offline.data.local.dao.CustomCategoryDao
import com.returnvault.offline.data.local.dao.FamilyMemberDao
import com.returnvault.offline.data.local.dao.ReceiptCustomFieldDao
import com.returnvault.offline.data.local.dao.ReceiptDao
import com.returnvault.offline.data.local.dao.ReceiptWithItems
import com.returnvault.offline.data.local.dao.RetailerRuleDao
import com.returnvault.offline.data.local.entity.CustomCategoryEntity
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.ReceiptCustomFieldEntity
import com.returnvault.offline.data.local.entity.HsaCategory
import com.returnvault.offline.data.local.entity.HsaPaymentSource
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.data.local.entity.ReceiptItemEntity
import com.returnvault.offline.data.local.entity.RetailerRuleEntity
import com.returnvault.offline.domain.rules.RetailerRuleDto
import com.returnvault.offline.domain.rules.RetailerRulesConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiptRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val receiptDao: ReceiptDao,
    private val retailerRuleDao: RetailerRuleDao,
    private val familyMemberDao: FamilyMemberDao,
    private val customCategoryDao: CustomCategoryDao,
    private val receiptCustomFieldDao: ReceiptCustomFieldDao,
    private val json: Json
) {
    fun observeAllReceipts(): Flow<List<ReceiptEntity>> = receiptDao.observeAllReceipts()

    fun observeHsaReceipts(): Flow<List<ReceiptEntity>> = receiptDao.observeHsaReceipts()

    fun observeReceiptWithItems(id: Long): Flow<ReceiptWithItems?> = receiptDao.observeReceiptWithItems(id)

    fun observeFamilyMembers(): Flow<List<FamilyMemberEntity>> = familyMemberDao.observeAll()

    fun observeCustomCategories(): Flow<List<CustomCategoryEntity>> = customCategoryDao.observeAll()

    suspend fun addCustomCategory(
        name: String,
        isHsaEligible: Boolean = false,
        defaultReturnDays: Int? = null
    ): Long = customCategoryDao.insert(
        CustomCategoryEntity(
            name = name.trim(),
            isHsaEligible = isHsaEligible,
            defaultReturnDays = defaultReturnDays
        )
    )

    suspend fun deleteCustomCategory(category: CustomCategoryEntity) {
        customCategoryDao.delete(category)
    }

    suspend fun addCustomField(receiptId: Long, label: String, value: String): Long =
        receiptCustomFieldDao.insert(
            ReceiptCustomFieldEntity(
                receiptId = receiptId,
                fieldLabel = label.trim(),
                fieldValue = value.trim()
            )
        )

    suspend fun deleteCustomField(field: ReceiptCustomFieldEntity) {
        receiptCustomFieldDao.delete(field)
    }

    fun observeActiveCount(): Flow<Int> = receiptDao.observeActiveCount()

    fun searchReceipts(query: String): Flow<List<ReceiptEntity>> {
        val sanitized = query.trim()
            .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { "$it*" }
        return if (sanitized.isBlank()) {
            receiptDao.observeAllReceipts()
        } else {
            receiptDao.searchReceiptsFts(sanitized)
        }
    }

    suspend fun getReceiptById(id: Long): ReceiptEntity? = receiptDao.getReceiptById(id)

    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems? = receiptDao.getReceiptWithItems(id)

    suspend fun getHsaReceiptsForTaxYear(taxYear: Int): List<ReceiptEntity> =
        receiptDao.getHsaReceiptsForTaxYear(taxYear)

    suspend fun getActiveCount(): Int = receiptDao.getActiveCount()

    suspend fun countReturnsDueThisWeek(today: LocalDate = LocalDate.now()): Int =
        receiptDao.countReturnsDueThisWeek(
            todayEpochDay = today.toEpochDay(),
            weekEndEpochDay = today.plusDays(7).toEpochDay()
        )

    suspend fun saveReceipt(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity> = emptyList(),
        customFields: List<ReceiptCustomFieldEntity> = emptyList()
    ): Long {
        val id = receiptDao.insertReceipt(receipt.copy(updatedAtEpochMillis = System.currentTimeMillis()))
        if (items.isNotEmpty()) {
            receiptDao.replaceItemsForReceipt(id, items)
        }
        if (customFields.isNotEmpty()) {
            receiptCustomFieldDao.insertAll(customFields.map { it.copy(receiptId = id) })
        }
        return id
    }

    suspend fun updateReceipt(receipt: ReceiptEntity) {
        receiptDao.updateReceipt(receipt.copy(updatedAtEpochMillis = System.currentTimeMillis()))
    }

    suspend fun updateReceiptItems(receiptId: Long, items: List<ReceiptItemEntity>) {
        receiptDao.replaceItemsForReceipt(receiptId, items)
    }

    suspend fun deleteReceipt(receipt: ReceiptEntity) {
        receiptDao.deleteReceipt(receipt)
    }

    suspend fun updateOcrResult(
        receiptId: Long,
        rawText: String,
        detectedRetailerId: String? = null,
        detectedRetailerName: String? = null,
        detectedOrderNumber: String? = null,
        detectedTotalCents: Long? = null
    ) {
        val existing = receiptDao.getReceiptById(receiptId) ?: return
        val updated = existing.copy(
            ocrRawText = rawText,
            ocrCompleted = true,
            retailerId = detectedRetailerId?.takeIf { existing.retailerId == "custom" } ?: existing.retailerId,
            retailerName = detectedRetailerName?.takeIf { existing.retailerName.isBlank() || existing.retailerName == "Custom Retailer" }
                ?: existing.retailerName,
            orderNumber = detectedOrderNumber?.takeIf { existing.orderNumber.isBlank() } ?: existing.orderNumber,
            totalAmountCents = if (existing.totalAmountCents == 0L && detectedTotalCents != null) {
                detectedTotalCents
            } else {
                existing.totalAmountCents
            },
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        receiptDao.updateReceipt(updated)
    }

    suspend fun addFamilyMember(name: String, relationship: String, colorHex: Long = 0xFF006B5E): Long {
        return familyMemberDao.insert(FamilyMemberEntity(name = name, relationship = relationship, colorHex = colorHex))
    }

    suspend fun deleteFamilyMember(member: FamilyMemberEntity) {
        familyMemberDao.delete(member)
    }

    suspend fun getBundledRetailerRules(): List<RetailerRuleDto> = withContext(Dispatchers.IO) {
        val entities = retailerRuleDao.getAllRules()
        if (entities.isNotEmpty()) {
            return@withContext entities.mapNotNull {
                runCatching { json.decodeFromString<RetailerRuleDto>(it.ruleJson) }.getOrNull()
            }
        }
        val config = loadRawRulesConfig()
        config.rules
    }

    suspend fun seedDatabaseIfNeeded() = withContext(Dispatchers.IO) {
        if (retailerRuleDao.count() == 0) {
            val config = loadRawRulesConfig()
            val entities = config.rules.map { dto ->
                RetailerRuleEntity(
                    id = dto.id,
                    displayName = dto.displayName,
                    standardReturnDays = dto.standardReturnDays,
                    openEndedReturn = dto.openEndedReturn,
                    defaultWarrantyMonths = dto.defaultWarrantyMonths,
                    ruleJson = json.encodeToString(dto),
                    effectiveSeason = config.effectiveSeason
                )
            }
            retailerRuleDao.upsertAll(entities)
        }

        if (familyMemberDao.getAll().isEmpty()) {
            val primaryId = familyMemberDao.insert(
                FamilyMemberEntity(name = "Me", relationship = "Self", colorHex = 0xFF006B5E)
            )
            // Seed a few realistic, non-sensitive sample records so first launch looks alive
            if (receiptDao.getActiveCount() == 0) {
                val today = LocalDate.now()
                seedDemoReceipts(today, primaryId)
            }
        }
    }

    private fun loadRawRulesConfig(): RetailerRulesConfig {
        return context.resources.openRawResource(R.raw.us_retailer_rules).bufferedReader().use { reader ->
            json.decodeFromString<RetailerRulesConfig>(reader.readText())
        }
    }

    private suspend fun seedDemoReceipts(today: LocalDate, primaryMemberId: Long) {
        val samples = listOf(
            ReceiptEntity(
                title = "Sony WH-1000XM5 Headphones",
                retailerId = "best_buy",
                retailerName = "Best Buy",
                orderNumber = "BBY01-806944210",
                purchaseDateEpochDay = today.minusDays(10).toEpochDay(),
                returnDeadlineEpochDay = today.plusDays(5).toEpochDay(),
                warrantyEndEpochDay = today.plusMonths(12).toEpochDay(),
                totalAmountCents = 32999,
                itemCategory = "ELECTRONICS",
                ocrRawText = "BEST BUY STORE #0412 Sony WH-1000XM5 Wireless Headphones Total $329.99 BBY01-806944210",
                ocrCompleted = true,
                ruleExplanation = "Best Buy standard 15-day return window."
            ),
            ReceiptEntity(
                title = "Apple AirPods Pro (Holiday Gift)",
                retailerId = "target",
                retailerName = "Target",
                orderNumber = "TGT-994201884",
                purchaseDateEpochDay = LocalDate.of(2026, 12, 10).toEpochDay(),
                returnDeadlineEpochDay = LocalDate.of(2027, 1, 8).toEpochDay(),
                warrantyEndEpochDay = LocalDate.of(2027, 12, 10).toEpochDay(),
                totalAmountCents = 18999,
                itemCategory = "APPLE",
                ocrRawText = "TARGET Apple AirPods Pro 2nd Gen Total $189.99 Circle Card TGT-994201884",
                ocrCompleted = true,
                ruleExplanation = "Apple, Beats, and mobile phones bought Nov 1–Dec 24, 2026 returnable through Jan 8, 2027."
            ),
            ReceiptEntity(
                title = "Kirkland Vitamin D + Dental Flossers",
                retailerId = "costco",
                retailerName = "Costco",
                orderNumber = "CST-71029384",
                purchaseDateEpochDay = today.minusDays(4).toEpochDay(),
                returnDeadlineEpochDay = null,
                warrantyEndEpochDay = today.plusMonths(24).toEpochDay(),
                isOpenEndedReturn = true,
                totalAmountCents = 4250,
                itemCategory = "HSA_OTC",
                isHsaEligible = true,
                hsaPaymentSource = HsaPaymentSource.REIMBURSE_LATER,
                hsaReimbursementStatus = HsaReimbursementStatus.UNCLAIMED,
                hsaCategory = HsaCategory.OTC_MEDS,
                taxYear = today.year,
                familyMemberId = primaryMemberId,
                ocrRawText = "COSTCO WHOLESALE Kirkland Signature Vitamin D3 $14.99 Oral-B Glide Floss $12.50 Total $42.50",
                ocrCompleted = true,
                ruleExplanation = "Costco open-ended satisfaction guarantee. Warranty tracked for 24 months."
            ),
            ReceiptEntity(
                title = "Samsung 65\" OLED TV",
                retailerId = "costco",
                retailerName = "Costco",
                orderNumber = "CST-99811234",
                purchaseDateEpochDay = today.minusDays(18).toEpochDay(),
                returnDeadlineEpochDay = today.plusDays(72).toEpochDay(),
                warrantyEndEpochDay = today.plusMonths(24).toEpochDay(),
                totalAmountCents = 149999,
                itemCategory = "ELECTRONICS",
                ocrRawText = "COSTCO WHOLESALE Samsung 65 OLED TV 90 Day Electronics Return Policy Total $1499.99",
                ocrCompleted = true,
                ruleExplanation = "Electronics & Major Appliances: 90-day window."
            )
        )
        samples.forEach { receiptDao.insertReceipt(it) }
    }
}
