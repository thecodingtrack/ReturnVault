package com.returnvault.offline.ocr

import android.content.Context
import android.net.Uri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.returnvault.offline.data.repository.ReceiptRepository
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.platform.analytics.AnalyticsTracker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * Background WorkManager task running on-device ML Kit Text Recognition into Room FTS4.
 */
@HiltWorker
class OcrWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: ReceiptRepository,
    private val analyticsTracker: AnalyticsTracker
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val receiptId = inputData.getLong(KEY_RECEIPT_ID, -1L)
        val imagePath = inputData.getString(KEY_IMAGE_PATH) ?: return Result.failure()
        if (receiptId <= 0L) return Result.failure()

        return try {
            val file = File(imagePath)
            if (!file.exists()) return Result.failure()

            val image = InputImage.fromFilePath(applicationContext, Uri.fromFile(file))
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val visionText = recognizer.process(image).await()
            val rawText = visionText.text
            recognizer.close()

            val parsed = ReceiptRegexParser.parse(rawText)
            val rules = repository.getBundledRetailerRules()
            val matchedRule = parsed.retailerName?.let {
                ReturnWindowCalculator.matchRetailerRule(it, rules)
            }

            repository.updateOcrResult(
                receiptId = receiptId,
                rawText = rawText,
                detectedRetailerId = matchedRule?.id,
                detectedRetailerName = matchedRule?.displayName ?: parsed.retailerName,
                detectedOrderNumber = parsed.orderNumber,
                detectedTotalCents = parsed.totalAmountCents
            )

            // Privacy-safe analytics event (no OCR text, amounts, or order numbers)
            analyticsTracker.logOcrCompleted()
            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_RECEIPT_ID = "receipt_id"
        const val KEY_IMAGE_PATH = "image_path"

        fun enqueue(context: Context, receiptId: Long, imagePath: String) {
            val data = Data.Builder()
                .putLong(KEY_RECEIPT_ID, receiptId)
                .putString(KEY_IMAGE_PATH, imagePath)
                .build()
            val request = OneTimeWorkRequestBuilder<OcrWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
