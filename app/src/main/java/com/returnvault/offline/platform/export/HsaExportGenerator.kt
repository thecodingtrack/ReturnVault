package com.returnvault.offline.platform.export

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.ReceiptEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ExportSummary(
    val receiptCount: Int,
    val totalCents: Long,
    val taxYear: Int
)

/**
 * Generates IRS-ready CSV ledgers and merged PDF receipt packets locally via PdfDocument and SAF.
 */
@Singleton
class HsaExportGenerator @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val currency = NumberFormat.getCurrencyInstance(Locale.US)
    private val dateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    suspend fun exportCsvLedger(
        destinationUri: Uri,
        receipts: List<ReceiptEntity>,
        members: Map<Long, FamilyMemberEntity>,
        taxYear: Int
    ): Result<ExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildString {
                appendLine("# ReturnVault HSA/FSA Ledger - Tax Year $taxYear (Organizational record only, not tax advice)")
                appendLine("Date,Retailer,Item/Title,Order Number,Family Member,Category,Payment Source,Reimbursement Status,Total Amount,Reimbursed Amount,Notes")
                receipts.forEach { r ->
                    val date = LocalDate.ofEpochDay(r.purchaseDateEpochDay).format(dateFmt)
                    val member = r.familyMemberId?.let { members[it]?.name } ?: "Unassigned"
                    appendLine(
                        listOf(
                            date,
                            r.retailerName,
                            r.title,
                            r.orderNumber,
                            member,
                            r.hsaCategory.label,
                            r.hsaPaymentSource.name,
                            r.hsaReimbursementStatus.name,
                            currency.format(r.totalAmountCents / 100.0),
                            currency.format(r.reimbursedAmountCents / 100.0),
                            r.notes
                        ).joinToString(",") { escapeCsv(it) }
                    )
                }
            }

            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(csv.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to write CSV ledger.")

            ExportSummary(
                receiptCount = receipts.size,
                totalCents = receipts.sumOf { it.totalAmountCents },
                taxYear = taxYear
            )
        }
    }

    suspend fun exportMergedPdfPacket(
        destinationUri: Uri,
        receipts: List<ReceiptEntity>,
        members: Map<Long, FamilyMemberEntity>,
        taxYear: Int
    ): Result<ExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val pdf = PdfDocument()
            val pageWidth = 612  // US Letter width in pt
            val pageHeight = 792 // US Letter height in pt

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#006B5E")
                textSize = 20f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 11f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 12f
                isFakeBoldText = true
            }
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.GRAY
                textSize = 9f
            }

            // Cover Summary Page
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            var page = pdf.startPage(pageInfo)
            var canvas: Canvas = page.canvas

            var y = 56f
            canvas.drawText("ReturnVault HSA / FSA Receipt Packet", 40f, y, titlePaint)
            y += 22f
            canvas.drawText("Tax Year: $taxYear  ·  Total Receipts: ${receipts.size}", 40f, y, boldPaint)
            y += 18f
            val totalSum = receipts.sumOf { it.totalAmountCents }
            val reimbursedSum = receipts.sumOf { it.reimbursedAmountCents }
            canvas.drawText(
                "Total Eligible: ${currency.format(totalSum / 100.0)}  ·  Reimbursed: ${currency.format(reimbursedSum / 100.0)}",
                40f,
                y,
                bodyPaint
            )
            y += 28f
            canvas.drawText("Ledger Summary", 40f, y, boldPaint)
            y += 16f

            receipts.forEach { r ->
                if (y > pageHeight - 72f) {
                    pdf.finishPage(page)
                    pageNum++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 56f
                }
                val date = LocalDate.ofEpochDay(r.purchaseDateEpochDay).format(dateFmt)
                val member = r.familyMemberId?.let { members[it]?.name } ?: "Self"
                val line = "$date  |  ${r.retailerName}  |  ${r.title.take(28)}  |  $member  |  ${currency.format(r.totalAmountCents / 100.0)}"
                canvas.drawText(line, 40f, y, bodyPaint)
                y += 16f
            }

            canvas.drawText(
                "Disclaimer: ReturnVault is an organizational record-keeping tool and does not constitute tax advice.",
                40f,
                pageHeight - 36f,
                notePaint
            )
            pdf.finishPage(page)

            // Individual Receipt Pages (organized by family member & date)
            val sortedReceipts = receipts.sortedWith(
                compareBy({ it.familyMemberId?.let { id -> members[id]?.name } ?: "" }, { it.purchaseDateEpochDay })
            )

            sortedReceipts.forEach { r ->
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                var ry = 48f

                val member = r.familyMemberId?.let { members[it]?.name } ?: "Unassigned"
                val date = LocalDate.ofEpochDay(r.purchaseDateEpochDay).format(dateFmt)

                canvas.drawText("${r.retailerName} — ${r.title}", 40f, ry, titlePaint.apply { textSize = 16f })
                ry += 20f
                canvas.drawText("Purchase Date: $date  |  Order #: ${r.orderNumber.ifBlank { "N/A" }}", 40f, ry, bodyPaint)
                ry += 16f
                canvas.drawText("Family Member: $member  |  Category: ${r.hsaCategory.label}  |  Status: ${r.hsaReimbursementStatus.name}", 40f, ry, bodyPaint)
                ry += 16f
                canvas.drawText("Amount: ${currency.format(r.totalAmountCents / 100.0)}  |  Source: ${r.hsaPaymentSource.name}", 40f, ry, boldPaint)
                ry += 24f

                val imageFile = r.imagePath?.let { File(it) }
                if (imageFile != null && imageFile.exists()) {
                    val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
                    if (bitmap != null) {
                        val maxW = pageWidth - 80
                        val maxH = (pageHeight - ry - 60).toInt()
                        val scale = minOf(maxW.toFloat() / bitmap.width, maxH.toFloat() / bitmap.height, 1f)
                        val drawW = (bitmap.width * scale).toInt()
                        val drawH = (bitmap.height * scale).toInt()
                        val dest = Rect(40, ry.toInt(), 40 + drawW, ry.toInt() + drawH)
                        canvas.drawBitmap(bitmap, null, dest, null)
                        bitmap.recycle()
                    }
                } else if (r.ocrRawText.isNotBlank()) {
                    canvas.drawText("Captured OCR Text:", 40f, ry, boldPaint)
                    ry += 16f
                    r.ocrRawText.chunked(78).take(28).forEach { chunk ->
                        canvas.drawText(chunk, 40f, ry, bodyPaint)
                        ry += 14f
                    }
                }

                pdf.finishPage(page)
            }

            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Unable to write PDF packet.")
            pdf.close()

            ExportSummary(
                receiptCount = receipts.size,
                totalCents = totalSum,
                taxYear = taxYear
            )
        }
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$escaped\""
    }
}
