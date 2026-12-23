package com.wafyro.hishabledger

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Optional local-only automatic backup using Android Storage Access Framework (SAF).
 * - Never accesses the internet.
 * - Writes rolling timestamped JSON files so the user's previous backup is never overwritten.
 * - Reads back and validates the written JSON before marking the backup as successful.
 * - Reports failures honestly if storage access was revoked or writing failed.
 */
object AutoBackupManager {
    private const val FILE_PREFIX = "HishabLedger_Auto_"
    private const val FILE_EXT = ".json"
    private const val MAX_ROLLING_BACKUPS = 5

    sealed class Result {
        data class Success(val fileName: String) : Result()
        data object Disabled : Result()
        data object NoFolder : Result()
        data object PermissionLost : Result()
        data class Failure(val reason: String) : Result()
    }

    fun hasValidFolderAccess(context: Context): Boolean {
        val uriString = NotificationPreferences.autoBackupTreeUri(context) ?: return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        val hasPersistedPerm = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission && it.isReadPermission
        }
        if (!hasPersistedPerm) return false
        val doc = DocumentFile.fromTreeUri(context, uri)
        return doc != null && doc.exists() && doc.canWrite()
    }

    fun performBackup(context: Context, force: Boolean = false): Result {
        if (!force && !NotificationPreferences.isAutoBackupEnabled(context)) return Result.Disabled
        val uriString = NotificationPreferences.autoBackupTreeUri(context) ?: return Result.NoFolder
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return Result.NoFolder

        if (!hasValidFolderAccess(context)) {
            NotificationPreferences.recordAutoBackupResult(context, "permission_lost")
            return Result.PermissionLost
        }

        val folder = DocumentFile.fromTreeUri(context, uri)
        if (folder == null || !folder.exists() || !folder.canWrite()) {
            NotificationPreferences.recordAutoBackupResult(context, "permission_lost")
            return Result.PermissionLost
        }

        val store = LocalStore(context)
        val (shops, txs) = store.readOrNull() ?: return Result.Failure("Ledger could not be read safely; automatic backup skipped.")
        if (shops.isEmpty() && txs.isEmpty() && !force) return Result.Disabled

        val json = store.encode(shops, txs)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "$FILE_PREFIX$stamp$FILE_EXT"

        NotificationPreferences.markBackupStarted(context)
        return try {
            val target = folder.createFile("application/json", fileName)
                ?: error("Could not create backup file in selected folder.")
            val bytes = json.toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(target.uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Could not open backup output stream.")

            // Verify integrity by reading back and validating through the exact restore decoder.
            val written = context.contentResolver.openInputStream(target.uri)?.use { inp ->
                inp.readBytes().toString(Charsets.UTF_8)
            } ?: error("Could not verify backup file.")
            val validation = LocalStore.validateBackupJson(written)
            if (validation is BackupValidationResult.Invalid) {
                runCatching { target.delete() }
                error("Written backup failed validation: ${validation.summary}")
            }

            // Prune only old rolling auto-backups created by this app, keeping the newest 5 (and never deleting the new copy).
            val savedName = target.name ?: fileName
            pruneOldAutoBackups(folder, keepFileName = savedName)

            store.markBackup()
            NotificationPreferences.markBackupCompleted(context)
            NotificationPreferences.recordAutoBackupResult(context, "ok")
            Result.Success(savedName)
        } catch (e: Exception) {
            NotificationPreferences.clearInterruptedBackup(context)
            NotificationPreferences.recordAutoBackupResult(context, "failed")
            Result.Failure(e.message ?: "Write failed")
        }
    }

    private fun pruneOldAutoBackups(folder: DocumentFile, keepFileName: String) {
        runCatching {
            val autoFiles = folder.listFiles()
                .filter { it.isFile && (it.name?.startsWith(FILE_PREFIX) == true) && (it.name?.endsWith(FILE_EXT) == true) }
                .sortedByDescending { it.name ?: "" }
            if (autoFiles.size > MAX_ROLLING_BACKUPS && autoFiles.any { it.name == keepFileName }) {
                autoFiles.drop(MAX_ROLLING_BACKUPS)
                    .filter { it.name != keepFileName }
                    .forEach { runCatching { it.delete() } }
            }
        }
    }
}
