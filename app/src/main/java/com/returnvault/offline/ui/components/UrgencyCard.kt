package com.returnvault.offline.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.returnvault.offline.data.local.entity.ReceiptEntity
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.domain.rules.ReturnWindowCalculator.UrgencyLevel
import com.returnvault.offline.ui.theme.UrgencyAmber
import com.returnvault.offline.ui.theme.UrgencyAmberContainer
import com.returnvault.offline.ui.theme.UrgencyRed
import com.returnvault.offline.ui.theme.UrgencyRedContainer
import com.returnvault.offline.ui.theme.UrgencySafeGreen
import com.returnvault.offline.ui.theme.UrgencySafeGreenContainer
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val currencyFmt = NumberFormat.getCurrencyInstance(Locale.US)
private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@Composable
fun ReceiptUrgencyCard(
    receipt: ReceiptEntity,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val deadline = receipt.returnDeadlineEpochDay?.let { LocalDate.ofEpochDay(it) }
    val daysLeft = ReturnWindowCalculator.daysRemaining(deadline, today)
    val urgency = ReturnWindowCalculator.urgencyFor(deadline, receipt.isOpenEndedReturn, today)

    val (badgeBg, badgeFg, badgeText) = when {
        receipt.isOpenEndedReturn -> Triple(
            UrgencySafeGreenContainer,
            UrgencySafeGreen,
            "Open-ended"
        )
        urgency == UrgencyLevel.EXPIRED -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Expired"
        )
        urgency == UrgencyLevel.DUE_URGENT -> Triple(
            UrgencyRedContainer,
            UrgencyRed,
            when (daysLeft) {
                0L -> "Due today"
                1L -> "1 day left"
                else -> "$daysLeft days left"
            }
        )
        urgency == UrgencyLevel.DUE_SOON -> Triple(
            UrgencyAmberContainer,
            UrgencyAmber,
            "$daysLeft days left"
        )
        else -> Triple(
            UrgencySafeGreenContainer,
            UrgencySafeGreen,
            if (daysLeft != null) "$daysLeft days left" else "Warranty safe"
        )
    }

    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else null

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Surface(
            color = Color.Transparent,
            border = border,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (receipt.isHsaEligible) Icons.Outlined.MedicalServices else Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = if (receipt.isHsaEligible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = receipt.retailerName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = badgeBg,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = receipt.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val subtitle = when {
                        receipt.isOpenEndedReturn -> "Purchased ${LocalDate.ofEpochDay(receipt.purchaseDateEpochDay).format(shortDateFmt)}"
                        deadline != null -> "Return by ${deadline.format(shortDateFmt)}"
                        else -> "Purchased ${LocalDate.ofEpochDay(receipt.purchaseDateEpochDay).format(shortDateFmt)}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = currencyFmt.format(receipt.totalAmountCents / 100.0),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
