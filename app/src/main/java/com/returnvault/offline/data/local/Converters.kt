package com.returnvault.offline.data.local

import androidx.room.TypeConverter
import com.returnvault.offline.data.local.entity.HsaCategory
import com.returnvault.offline.data.local.entity.HsaPaymentSource
import com.returnvault.offline.data.local.entity.HsaReimbursementStatus
import com.returnvault.offline.data.local.entity.ReturnStatus

class Converters {
    @TypeConverter fun fromReturnStatus(v: ReturnStatus): String = v.name
    @TypeConverter fun toReturnStatus(v: String): ReturnStatus = ReturnStatus.valueOf(v)

    @TypeConverter fun fromHsaPaymentSource(v: HsaPaymentSource): String = v.name
    @TypeConverter fun toHsaPaymentSource(v: String): HsaPaymentSource = HsaPaymentSource.valueOf(v)

    @TypeConverter fun fromHsaReimbursementStatus(v: HsaReimbursementStatus): String = v.name
    @TypeConverter fun toHsaReimbursementStatus(v: String): HsaReimbursementStatus = HsaReimbursementStatus.valueOf(v)

    @TypeConverter fun fromHsaCategory(v: HsaCategory): String = v.name
    @TypeConverter fun toHsaCategory(v: String): HsaCategory = HsaCategory.valueOf(v)
}
