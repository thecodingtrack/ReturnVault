package com.returnvault.offline.platform.backup

import android.content.Context
import android.net.Uri
import com.returnvault.offline.data.local.ReturnVaultDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Zero-cloud AES-256 encrypted local backup & restore manager.
 * Bundles the Room SQLite database and captured receipt images into a password-protected .zip via SAF.
 */
@Singleton
class EncryptedZipBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: ReturnVaultDatabase
) {
    suspend fun exportEncryptedBackup(destinationUri: Uri, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(password.length >= 6) { "Backup password must be at least 6 characters." }
                // Flush WAL to main DB file before zipping
                database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()

                val tempZip = File(context.cacheDir, "returnvault_backup_temp.zip")
                if (tempZip.exists()) tempZip.delete()

                val zipParams = ZipParameters().apply {
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }

                ZipFile(tempZip, password.toCharArray()).use { zip ->
                    val dbFile = context.getDatabasePath(ReturnVaultDatabase.DATABASE_NAME)
                    if (dbFile.exists()) {
                        zip.addFile(dbFile, zipParams)
                    }
                    val receiptsDir = File(context.filesDir, "receipts")
                    if (receiptsDir.exists() && receiptsDir.isDirectory) {
                        zip.addFolder(receiptsDir, zipParams)
                    }
                }

                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    tempZip.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to open destination file for writing.")

                tempZip.delete()
                Unit
            }
        }

    suspend fun importEncryptedBackup(sourceUri: Uri, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tempZip = File(context.cacheDir, "returnvault_restore_temp.zip")
                val extractDir = File(context.cacheDir, "returnvault_restore_dir")
                if (extractDir.exists()) extractDir.deleteRecursively()
                extractDir.mkdirs()

                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    tempZip.outputStream().use { out -> input.copyTo(out) }
                } ?: error("Unable to open backup file.")

                ZipFile(tempZip, password.toCharArray()).use { zip ->
                    require(zip.isValidZipFile) { "Invalid backup archive." }
                    zip.extractAll(extractDir.absolutePath)
                }

                val restoredDb = File(extractDir, ReturnVaultDatabase.DATABASE_NAME)
                if (restoredDb.exists()) {
                    database.close()
                    val targetDb = context.getDatabasePath(ReturnVaultDatabase.DATABASE_NAME)
                    targetDb.parentFile?.mkdirs()
                    restoredDb.copyTo(targetDb, overwrite = true)
                    // Clear stale WAL/SHM files
                    File("${targetDb.absolutePath}-wal").delete()
                    File("${targetDb.absolutePath}-shm").delete()
                }

                val restoredImages = File(extractDir, "receipts")
                if (restoredImages.exists()) {
                    val targetImages = File(context.filesDir, "receipts")
                    targetImages.mkdirs()
                    restoredImages.copyRecursively(targetImages, overwrite = true)
                }

                tempZip.delete()
                extractDir.deleteRecursively()
                Unit
            }
        }
}
