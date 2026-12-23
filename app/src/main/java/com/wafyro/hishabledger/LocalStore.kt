package com.wafyro.hishabledger

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

const val CURRENT_SCHEMA_VERSION = 2
const val MIN_SUPPORTED_SCHEMA_VERSION = 1

/** Explicit result of reading the local ledger database so corruption can never look like an empty ledger. */
sealed class StorageReadResult {
    data object Empty : StorageReadResult()
    data class Success(val shops: List<Shop>, val txs: List<Tx>, val schemaVersion: Int) : StorageReadResult()
    data class Corrupted(val reason: String, val preservedCopyPath: String? = null) : StorageReadResult()
    data class UnsupportedVersion(val version: Int, val reason: String) : StorageReadResult()
    data class IoError(val reason: String) : StorageReadResult()
}

/** Explicit result of validating an incoming JSON backup before mutating any live data. */
sealed class BackupValidationResult {
    data class Valid(
        val shops: List<Shop>,
        val txs: List<Tx>,
        val backupCreatedAt: Long,
        val schemaVersion: Int,
        val warnings: List<String> = emptyList()
    ) : BackupValidationResult()

    data class Invalid(val errors: List<String>) : BackupValidationResult() {
        val summary: String get() = errors.joinToString("\n")
    }
}

/** Pure result of merging or replacing a ledger with a validated backup. */
data class MergeResult(
    val shops: List<Shop>,
    val txs: List<Tx>,
    val addedShops: Int,
    val addedTxs: Int,
    val skippedDuplicateShops: Int,
    val skippedDuplicateTxs: Int
)

/** Outcome of legacy storage migration; safe to test directly on JVM files. */
sealed class MigrationOutcome {
    data object NotNeeded : MigrationOutcome()
    data object Migrated : MigrationOutcome()
    data object AlreadyMigrated : MigrationOutcome()
    data class Failed(val reason: String) : MigrationOutcome()
}

class LocalStore internal constructor(
    private val filesDir: File,
    private val context: Context?
) {
    constructor(context: Context) : this(context.filesDir, context.applicationContext)

    companion object {
        private const val TAG = "HishabLocalStore"
        internal const val DATA_FILE_NAME = "hishab_data.json"
        internal const val TEMP_FILE_NAME = "hishab_data.tmp"
        internal const val LAST_GOOD_FILE_NAME = "hishab_data.bak.json"
        private const val CORRUPT_PREFIX = "hishab_data.corrupt."

        private val SUPPORTED_FORMATS = setOf(BACKUP_FORMAT, LEGACY_BACKUP_FORMAT)
        private val KNOWN_ROOT_KEYS = setOf("format", "version", "backupCreatedAt", "shops", "transactions")
        private val KNOWN_SHOP_KEYS = setOf("id", "name", "phone", "address", "createdAt", "type", "deletedAt")
        private val KNOWN_TX_KEYS = setOf("id", "shopId", "amount", "type", "note", "timestamp", "transactionDate", "deletedAt", "reminderAt")

        /**
         * Validates an entire JSON backup string without touching disk or memory state.
         * Checks format, schema version, duplicate IDs, blank IDs/names, enum types,
         * exact integer amounts (> 0), timestamps (>= 0), and account references.
         */
        fun validateBackupJson(json: String): BackupValidationResult {
            val errors = mutableListOf<String>()
            val warnings = mutableListOf<String>()

            if (json.isBlank()) {
                return BackupValidationResult.Invalid(listOf("Backup file is empty."))
            }

            val root = try {
                JSONObject(json)
            } catch (e: Exception) {
                return BackupValidationResult.Invalid(listOf("Malformed JSON: ${e.message ?: "unable to parse"}"))
            }

            val format = root.optString("format", "")
            if (format !in SUPPORTED_FORMATS) {
                errors.add("Unsupported backup format: '${format.ifBlank { "missing" }}'.")
            }

            val schemaVersion = if (!root.has("version") || root.isNull("version")) {
                1 // Legacy v1 backups may omit version
            } else {
                val parsed = readStrictLong(root, "version")
                if (parsed == null || parsed < MIN_SUPPORTED_SCHEMA_VERSION) {
                    errors.add("Invalid schema version.")
                    -1
                } else if (parsed > CURRENT_SCHEMA_VERSION) {
                    errors.add("Unsupported schema version ($parsed). Please update Hishab Ledger to open this file.")
                    parsed.toInt()
                } else {
                    parsed.toInt()
                }
            }

            val backupCreatedAt = if (!root.has("backupCreatedAt") || root.isNull("backupCreatedAt")) {
                0L
            } else {
                val parsed = readStrictLong(root, "backupCreatedAt")
                if (parsed == null || parsed < 0L) {
                    errors.add("Invalid backupCreatedAt timestamp.")
                    0L
                } else parsed
            }

            // Record unknown top-level keys as warnings (preserving compatibility with newer minor fields)
            val rootKeys = root.keys()
            while (rootKeys.hasNext()) {
                val key = rootKeys.next()
                if (key !in KNOWN_ROOT_KEYS) warnings.add("Ignored unknown top-level field '$key'.")
            }

            if (!root.has("shops") || root.isNull("shops")) {
                errors.add("Missing 'shops' array.")
            }
            if (!root.has("transactions") || root.isNull("transactions")) {
                errors.add("Missing 'transactions' array.")
            }

            val shopsArray = root.optJSONArray("shops")
            if (root.has("shops") && shopsArray == null) {
                errors.add("'shops' must be a JSON array.")
            }
            val txsArray = root.optJSONArray("transactions")
            if (root.has("transactions") && txsArray == null) {
                errors.add("'transactions' must be a JSON array.")
            }

            val shops = mutableListOf<Shop>()
            val shopIds = mutableSetOf<String>()
            if (shopsArray != null) {
                for (i in 0 until shopsArray.length()) {
                    val o = shopsArray.optJSONObject(i)
                    if (o == null) {
                        errors.add("Account entry #$i is not a valid JSON object.")
                        continue
                    }
                    val id = readStrictString(o, "id")?.trim().orEmpty()
                    if (id.isEmpty()) {
                        errors.add("Account entry #$i has an empty or invalid ID.")
                        continue
                    }
                    if (!shopIds.add(id)) {
                        errors.add("Duplicate account ID detected: '$id'.")
                        continue
                    }
                    val name = readStrictString(o, "name")?.trim().orEmpty()
                    if (name.isEmpty()) {
                        errors.add("Account '$id' has an empty or invalid name.")
                        continue
                    }
                    val phone = if (o.has("phone") && !o.isNull("phone")) readStrictString(o, "phone").orEmpty() else ""
                    val address = if (o.has("address") && !o.isNull("address")) readStrictString(o, "address").orEmpty() else ""
                    val createdAt = if (!o.has("createdAt") || o.isNull("createdAt")) 0L else {
                        val v = readStrictLong(o, "createdAt")
                        if (v == null || v < 0L) {
                            errors.add("Account '$id' has an invalid createdAt timestamp.")
                            continue
                        }
                        v
                    }
                    val deletedAt = if (!o.has("deletedAt") || o.isNull("deletedAt")) 0L else {
                        val v = readStrictLong(o, "deletedAt")
                        if (v == null || v < 0L) {
                            errors.add("Account '$id' has an invalid deletedAt timestamp.")
                            continue
                        }
                        v
                    }
                    val type = if (!o.has("type") || o.isNull("type")) {
                        PartyType.SHOP
                    } else {
                        val rawType = readStrictString(o, "type")
                        val parsedType = rawType?.let { runCatching { PartyType.valueOf(it) }.getOrNull() }
                        if (parsedType == null) {
                            errors.add("Account '$id' has an invalid type '$rawType'.")
                            continue
                        }
                        parsedType
                    }
                    val sKeys = o.keys()
                    while (sKeys.hasNext()) {
                        val k = sKeys.next()
                        if (k !in KNOWN_SHOP_KEYS) warnings.add("Account '$id': unknown field '$k'.")
                    }
                    shops.add(Shop(id, name, phone, address, createdAt, type, deletedAt))
                }
            }

            val txs = mutableListOf<Tx>()
            val txIds = mutableSetOf<String>()
            if (txsArray != null) {
                for (i in 0 until txsArray.length()) {
                    val o = txsArray.optJSONObject(i)
                    if (o == null) {
                        errors.add("Transaction entry #$i is not a valid JSON object.")
                        continue
                    }
                    val id = readStrictString(o, "id")?.trim().orEmpty()
                    if (id.isEmpty()) {
                        errors.add("Transaction entry #$i has an empty or invalid ID.")
                        continue
                    }
                    if (!txIds.add(id)) {
                        errors.add("Duplicate transaction ID detected: '$id'.")
                        continue
                    }
                    val shopId = readStrictString(o, "shopId")?.trim().orEmpty()
                    if (shopId.isEmpty() || shopId !in shopIds) {
                        errors.add("Transaction '$id' references an unknown account ID '$shopId'.")
                        continue
                    }
                    val amount = readStrictLong(o, "amount")
                    if (amount == null || amount <= 0L) {
                        errors.add("Transaction '$id' has an invalid amount (must be a positive whole number).")
                        continue
                    }
                    val rawType = readStrictString(o, "type")
                    val type = rawType?.let { runCatching { TxType.valueOf(it) }.getOrNull() }
                    if (type == null) {
                        errors.add("Transaction '$id' has an invalid transaction type '$rawType'.")
                        continue
                    }
                    val note = if (o.has("note") && !o.isNull("note")) readStrictString(o, "note").orEmpty() else ""
                    val timestamp = if (!o.has("timestamp") || o.isNull("timestamp")) 0L else {
                        val v = readStrictLong(o, "timestamp")
                        if (v == null || v < 0L) {
                            errors.add("Transaction '$id' has an invalid timestamp.")
                            continue
                        }
                        v
                    }
                    val transactionDate = if (!o.has("transactionDate") || o.isNull("transactionDate")) timestamp else {
                        val v = readStrictLong(o, "transactionDate")
                        if (v == null || v < 0L) {
                            errors.add("Transaction '$id' has an invalid transactionDate.")
                            continue
                        }
                        v
                    }
                    val deletedAt = if (!o.has("deletedAt") || o.isNull("deletedAt")) 0L else {
                        val v = readStrictLong(o, "deletedAt")
                        if (v == null || v < 0L) {
                            errors.add("Transaction '$id' has an invalid deletedAt timestamp.")
                            continue
                        }
                        v
                    }
                    val tKeys = o.keys()
                    while (tKeys.hasNext()) {
                        val k = tKeys.next()
                        if (k !in KNOWN_TX_KEYS) warnings.add("Transaction '$id': unknown field '$k'.")
                    }
                    txs.add(Tx(id, shopId, amount, type, note, timestamp, deletedAt, transactionDate))
                }
            }

            if (errors.isNotEmpty()) {
                return BackupValidationResult.Invalid(errors)
            }

            // Ensure restoring this backup will not overflow account balances or totals.
            val overflowError = checkLedgerOverflow(shops, txs)
            if (overflowError != null) {
                return BackupValidationResult.Invalid(listOf(overflowError))
            }

            return BackupValidationResult.Valid(shops, txs, backupCreatedAt, schemaVersion, warnings)
        }

        /** Checks whether summing balances and totals for the given dataset would overflow Long. */
        fun checkLedgerOverflow(shops: List<Shop>, txs: List<Tx>): String? {
            return try {
                val activeShopIds = shops.asSequence().filter { it.deletedAt == 0L }.map { it.id }.toHashSet()
                val balances = HashMap<String, Long>()
                val dues = HashMap<String, Long>()
                val paids = HashMap<String, Long>()
                var dueAll = 0L
                var paidAll = 0L
                for (t in txs) {
                    if (t.deletedAt != 0L) continue
                    if (t.amount <= 0L) return "Transaction '${t.id}' has a non-positive amount."
                    val bal = balances[t.shopId] ?: 0L
                    balances[t.shopId] = SafeMoney.applyTx(bal, t)
                    if (t.type == TxType.PAYMENT) {
                        paids[t.shopId] = SafeMoney.add(paids[t.shopId] ?: 0L, t.amount)
                        if (t.shopId in activeShopIds) paidAll = SafeMoney.add(paidAll, t.amount)
                    } else {
                        dues[t.shopId] = SafeMoney.add(dues[t.shopId] ?: 0L, t.amount)
                        if (t.shopId in activeShopIds) dueAll = SafeMoney.add(dueAll, t.amount)
                    }
                }
                var payable = 0L
                var credit = 0L
                for (s in shops) {
                    if (s.deletedAt != 0L) continue
                    val bal = balances[s.id] ?: 0L
                    if (bal > 0L) payable = SafeMoney.add(payable, bal)
                    else if (bal < 0L) credit = SafeMoney.add(credit, SafeMoney.negate(bal))
                }
                null
            } catch (_: ArithmeticException) {
                "Financial totals exceed the supported safe integer range."
            }
        }

        /** Deterministic Merge / Replace helper used by restore and unit tests. */
        fun applyRestore(
            existingShops: List<Shop>,
            existingTxs: List<Tx>,
            incomingShops: List<Shop>,
            incomingTxs: List<Tx>,
            replace: Boolean
        ): MergeResult {
            if (replace) {
                return MergeResult(
                    shops = incomingShops,
                    txs = incomingTxs,
                    addedShops = incomingShops.size,
                    addedTxs = incomingTxs.size,
                    skippedDuplicateShops = 0,
                    skippedDuplicateTxs = 0
                )
            }
            val existingShopIds = existingShops.map { it.id }.toMutableSet()
            val addedShops = mutableListOf<Shop>()
            var skippedShops = 0
            for (s in incomingShops) {
                if (existingShopIds.add(s.id)) addedShops.add(s) else skippedShops++
            }
            val existingTxIds = existingTxs.map { it.id }.toMutableSet()
            val addedTxs = mutableListOf<Tx>()
            var skippedTxs = 0
            for (t in incomingTxs) {
                // Only add if ID is new AND its referenced account exists after merging shops.
                if (t.shopId in existingShopIds && existingTxIds.add(t.id)) addedTxs.add(t) else skippedTxs++
            }
            return MergeResult(
                shops = existingShops + addedShops,
                txs = existingTxs + addedTxs,
                addedShops = addedShops.size,
                addedTxs = addedTxs.size,
                skippedDuplicateShops = skippedShops,
                skippedDuplicateTxs = skippedTxs
            )
        }

        private fun readStrictString(obj: JSONObject, key: String): String? {
            if (!obj.has(key) || obj.isNull(key)) return null
            val raw = obj.opt(key)
            return if (raw is String) raw else null
        }

        /** Reads an exact integer Long without accepting floats, booleans, or strings. */
        private fun readStrictLong(obj: JSONObject, key: String): Long? {
            if (!obj.has(key) || obj.isNull(key)) return null
            return when (val raw = obj.opt(key)) {
                is Long -> raw
                is Int -> raw.toLong()
                is Short -> raw.toLong()
                is Byte -> raw.toLong()
                is java.math.BigInteger -> runCatching { raw.longValueExact() }.getOrNull()
                else -> null
            }
        }
    }

    private val dataFile get() = filesDir.resolve(DATA_FILE_NAME)
    private val tempFile get() = filesDir.resolve(TEMP_FILE_NAME)
    private val lastGoodFile get() = filesDir.resolve(LAST_GOOD_FILE_NAME)
    private val prefs get() = context?.getSharedPreferences("hishab_settings", Context.MODE_PRIVATE)

    /** When true, normal saves are blocked to prevent overwriting a corrupted or unreadable file. */
    @Volatile var isWriteBlocked: Boolean = false
        private set

    /**
     * Reads the local database safely and NEVER silently treats corruption as an empty ledger.
     * On corruption, preserves a copy of the original file without altering or deleting it.
     */
    fun readState(): StorageReadResult {
        val file = dataFile
        if (!file.exists()) {
            isWriteBlocked = false
            return StorageReadResult.Empty
        }

        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (e: IOException) {
            isWriteBlocked = true
            logWarn("Unable to read database file due to I/O error: ${e.message}")
            return StorageReadResult.IoError("Could not read saved ledger file: ${e.message ?: "I/O error"}")
        } catch (e: SecurityException) {
            isWriteBlocked = true
            logWarn("Permission denied reading database file: ${e.message}")
            return StorageReadResult.IoError("Storage permission error while reading ledger file.")
        }

        if (text.isBlank()) {
            isWriteBlocked = true
            val preserved = preserveCorruptCopy(file)
            logWarn("Database file is empty; write-locked and preserved.")
            return StorageReadResult.Corrupted("Saved ledger file is empty.", preserved)
        }

        // Check unsupported schema version explicitly before general validation.
        val parsedVersion = runCatching {
            val root = JSONObject(text)
            if (root.has("version") && !root.isNull("version")) readStrictLong(root, "version") else 1L
        }.getOrNull()
        if (parsedVersion != null && parsedVersion > CURRENT_SCHEMA_VERSION) {
            isWriteBlocked = true
            logWarn("Unsupported schema version $parsedVersion; write-locked.")
            return StorageReadResult.UnsupportedVersion(
                parsedVersion.toInt(),
                "Database version $parsedVersion is newer than this app supports ($CURRENT_SCHEMA_VERSION)."
            )
        }

        return when (val result = validateBackupJson(text)) {
            is BackupValidationResult.Valid -> {
                isWriteBlocked = false
                StorageReadResult.Success(result.shops, result.txs, result.schemaVersion)
            }
            is BackupValidationResult.Invalid -> {
                isWriteBlocked = true
                val preserved = preserveCorruptCopy(file)
                logWarn("Database validation failed (${result.errors.size} issue(s)); write-locked and preserved.")
                StorageReadResult.Corrupted(result.summary, preserved)
            }
        }
    }

    /** Backwards-compatible helper used by background workers; returns null if storage is unreadable/corrupted. */
    fun readOrNull(): Pair<List<Shop>, List<Tx>>? = when (val state = readState()) {
        is StorageReadResult.Empty -> emptyList<Shop>() to emptyList()
        is StorageReadResult.Success -> state.shops to state.txs
        else -> null
    }

    /** Preserves an untouched copy of a corrupted database file before any recovery attempt. */
    private fun preserveCorruptCopy(source: File): String? {
        return try {
            val copy = filesDir.resolve("${CORRUPT_PREFIX}${System.currentTimeMillis()}.json")
            source.copyTo(copy, overwrite = false)
            copy.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun encode(shops: List<Shop>, txs: List<Tx>): String {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", CURRENT_SCHEMA_VERSION)
            .put("backupCreatedAt", System.currentTimeMillis())
        root.put("shops", JSONArray().apply {
            shops.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("phone", s.phone); put("address", s.address)
                    put("createdAt", s.createdAt); put("type", s.type.name); put("deletedAt", s.deletedAt)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            txs.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("shopId", t.shopId); put("amount", t.amount); put("type", t.type.name)
                    put("note", t.note); put("timestamp", t.timestamp); put("transactionDate", t.transactionDate); put("deletedAt", t.deletedAt)
                })
            }
        })
        return root.toString(2)
    }

    /**
     * Atomically writes and verifies the ledger file.
     * Refuses normal writes when storage is locked due to corruption unless [allowRecoveryOverwrite] is true
     * (used only after an explicit user-initiated restore or reset).
     */
    fun save(shops: List<Shop>, txs: List<Tx>, allowRecoveryOverwrite: Boolean = false) {
        if (isWriteBlocked && !allowRecoveryOverwrite) {
            throw IOException("Storage is in recovery mode. Original file was preserved and cannot be overwritten.")
        }
        val payload = encode(shops, txs)
        // Confirm our own outgoing JSON is valid before touching disk.
        val selfCheck = validateBackupJson(payload)
        if (selfCheck is BackupValidationResult.Invalid) {
            throw IOException("Refusing to write invalid ledger data: ${selfCheck.summary}")
        }

        val tmp = tempFile
        val live = dataFile
        val bytes = payload.toByteArray(Charsets.UTF_8)

        if (filesDir.exists().not() && filesDir.mkdirs().not()) {
            throw IOException("Could not create storage directory.")
        }

        // 1. Write & fsync complete temporary file
        FileOutputStream(tmp).use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }

        // 2. Verify temporary file integrity before replacing the live file
        val verified = try {
            val readBack = tmp.readText(Charsets.UTF_8)
            readBack.toByteArray(Charsets.UTF_8).size == bytes.size &&
                validateBackupJson(readBack) is BackupValidationResult.Valid
        } catch (_: Exception) {
            false
        }
        if (!verified) {
            tmp.delete()
            throw IOException("Write verification failed; previous ledger data preserved.")
        }

        // 3. Keep a backup of the current live file when it is valid before replacing it.
        if (live.exists() && !isWriteBlocked) {
            runCatching {
                val bakTmp = filesDir.resolve("${LAST_GOOD_FILE_NAME}.tmp")
                live.copyTo(bakTmp, overwrite = true)
                Files.move(
                    bakTmp.toPath(),
                    lastGoodFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            }
        }

        // 4. Atomically replace live data file
        try {
            try {
                Files.move(tmp.toPath(), live.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), live.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            isWriteBlocked = false
        } catch (e: Exception) {
            tmp.delete()
            throw IOException("Could not safely save ledger data: ${e.message ?: "move failed"}", e)
        }
    }

    /** Attempts to recover from the local last-known-good rolling snapshot (.bak.json) if valid. */
    fun readLastKnownGood(): StorageReadResult.Success? {
        val bak = lastGoodFile
        if (!bak.exists()) return null
        return try {
            when (val res = validateBackupJson(bak.readText(Charsets.UTF_8))) {
                is BackupValidationResult.Valid -> StorageReadResult.Success(res.shops, res.txs, res.schemaVersion)
                is BackupValidationResult.Invalid -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun validateAndDecode(json: String): Pair<List<Shop>, List<Tx>> {
        return when (val result = validateBackupJson(json)) {
            is BackupValidationResult.Valid -> result.shops to result.txs
            is BackupValidationResult.Invalid -> throw IllegalArgumentException(result.summary)
        }
    }

    fun lastBackup(): Long = prefs?.getLong("last_backup", 0L) ?: 0L
    fun markBackup() { prefs?.edit()?.putLong("last_backup", System.currentTimeMillis())?.apply() }

    /** Deletes the ledger file and backup timestamp (explicit user-confirmed reset only). */
    fun deleteAll() {
        dataFile.delete()
        tempFile.delete()
        lastGoodFile.delete()
        prefs?.edit()?.clear()?.apply()
        isWriteBlocked = false
    }

    private fun logWarn(msg: String) {
        runCatching { Log.w(TAG, msg) }
    }
}

/**
 * Safe, verified, idempotent file migration from legacy `baki_data.json` to `hishab_data.json`.
 * Never deletes or alters the source file until the destination copy is written, fsynced, and validated.
 */
fun migrateLegacyFiles(
    oldData: File,
    newData: File,
    tempFile: File,
    allowRename: Boolean = true
): MigrationOutcome {
    if (!oldData.exists()) return if (newData.exists()) MigrationOutcome.AlreadyMigrated else MigrationOutcome.NotNeeded
    if (newData.exists()) {
        // Destination already exists; validate it and never overwrite user data.
        return when (LocalStore.validateBackupJson(runCatching { newData.readText(Charsets.UTF_8) }.getOrDefault(""))) {
            is BackupValidationResult.Valid -> MigrationOutcome.AlreadyMigrated
            is BackupValidationResult.Invalid -> MigrationOutcome.Failed("Destination file exists and is invalid; legacy file preserved.")
        }
    }

    // Validate legacy source before attempting migration.
    val sourceText = try {
        oldData.readText(Charsets.UTF_8)
    } catch (e: Exception) {
        return MigrationOutcome.Failed("Could not read legacy data: ${e.message ?: "I/O error"}")
    }
    if (LocalStore.validateBackupJson(sourceText) is BackupValidationResult.Invalid) {
        return MigrationOutcome.Failed("Legacy data failed validation; source file preserved untouched.")
    }

    // Prefer verified copy-via-temp so the source file remains intact until destination is verified.
    return try {
        val parent = newData.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return MigrationOutcome.Failed("Could not create destination directory.")
        }

        val bytes = sourceText.toByteArray(Charsets.UTF_8)
        FileOutputStream(tempFile).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        val tempText = tempFile.readText(Charsets.UTF_8)
        if (LocalStore.validateBackupJson(tempText) is BackupValidationResult.Invalid) {
            tempFile.delete()
            return MigrationOutcome.Failed("Migrated temp file failed validation; legacy file preserved.")
        }

        val moved = if (allowRename) {
            tempFile.renameTo(newData)
        } else false

        if (!moved) {
            try {
                Files.move(tempFile.toPath(), newData.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: Exception) {
                tempFile.delete()
                return MigrationOutcome.Failed("Could not finalize migration: ${e.message ?: "move failed"}")
            }
        }

        // Verify the final destination file before removing the legacy source.
        val finalValid = runCatching {
            LocalStore.validateBackupJson(newData.readText(Charsets.UTF_8)) is BackupValidationResult.Valid
        }.getOrDefault(false)
        if (!finalValid) {
            return MigrationOutcome.Failed("Destination verification failed; legacy file preserved.")
        }

        // Remove legacy source only after verified success (if deletion fails, migration still succeeded safely).
        runCatching { oldData.delete() }
        MigrationOutcome.Migrated
    } catch (e: Exception) {
        runCatching { tempFile.delete() }
        MigrationOutcome.Failed("Migration failed: ${e.message ?: "unexpected error"}")
    }
}

/**
 * One-time safe migration of data saved under the app's earlier internal names (`baki_*`).
 * Idempotent: running repeatedly never overwrites or duplicates existing Hishab Ledger data.
 */
fun migrateLegacyStorage(context: Context): MigrationOutcome {
    val fileOutcome = migrateLegacyFiles(
        oldData = context.filesDir.resolve("baki_data.json"),
        newData = context.filesDir.resolve(LocalStore.DATA_FILE_NAME),
        tempFile = context.filesDir.resolve("hishab_migrate.tmp")
    )

    listOf("baki_security" to "hishab_security", "baki_settings" to "hishab_settings").forEach { (old, new) ->
        val o = context.getSharedPreferences(old, Context.MODE_PRIVATE)
        val snapshot = o.all
        if (snapshot.isEmpty()) return@forEach
        val n = context.getSharedPreferences(new, Context.MODE_PRIVATE)
        if (n.all.isEmpty()) {
            val e = n.edit()
            snapshot.forEach { (k, v) ->
                when (v) {
                    is Boolean -> e.putBoolean(k, v)
                    is Int -> e.putInt(k, v)
                    is Long -> e.putLong(k, v)
                    is Float -> e.putFloat(k, v)
                    is String -> e.putString(k, v)
                }
            }
            val committed = e.commit()
            // Clear legacy prefs ONLY when commit succeeded AND all keys are confirmed present.
            if (committed && snapshot.keys.all { n.contains(it) }) {
                o.edit().clear().commit()
            }
        }
    }
    return fileOutcome
}
