package com.wafyro.hishabledger

import android.content.Context
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Pre-computed numbers for one account, so list screens never have to rescan every entry. */
data class ShopStats(
    val balance: Long = 0L,
    val dueAdded: Long = 0L,
    val paid: Long = 0L,
    /** Entry time (not the chosen transaction date) of the newest active entry; 0 when there is none. */
    val lastActivity: Long = 0L
)

class HishabViewModel(context: Context) : ViewModel() {
    private val appContext = context.applicationContext
    private val store = LocalStore(appContext)

    var shops by mutableStateOf<List<Shop>>(emptyList())
        private set
    var txs by mutableStateOf<List<Tx>>(emptyList())
        private set

    /** Non-null when the stored ledger could not be safely loaded (corrupted, unsupported version, or I/O error). */
    var storageIssue by mutableStateOf<StorageReadResult?>(null)
        private set

    /** Non-null when a financial calculation overflows safe integer range. */
    var calculationError by mutableStateOf<String?>(null)
        private set

    /** Set when a background save failed; keeps pendingSave intact so the user can retry. */
    var saveFailed by mutableStateOf(false)
    var saveErrorMessage by mutableStateOf<String?>(null)
        private set

    private var stats by mutableStateOf<Map<String, ShopStats>>(emptyMap())
    private var payableCache by mutableLongStateOf(0L)
    private var creditCache by mutableLongStateOf(0L)
    private var totalDueAllCache by mutableLongStateOf(0L)
    private var totalPaidAllCache by mutableLongStateOf(0L)
    var backupUpdatedTick by mutableIntStateOf(0)
        private set

    // Saving happens off the main thread. Only the newest snapshot is written, serialized by saveLock.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveLock = Any()
    @Volatile private var pendingSave: Pair<List<Shop>, List<Tx>>? = null

    init { reload() }

    fun reload() {
        when (val result = store.readState()) {
            is StorageReadResult.Empty -> {
                storageIssue = null
                shops = emptyList()
                txs = emptyList()
                recompute()
            }
            is StorageReadResult.Success -> {
                storageIssue = null
                val cutoff = System.currentTimeMillis() - SOFT_DELETE_RETENTION_MS
                val keptShops = result.shops.filter { it.deletedAt == 0L || it.deletedAt > cutoff }
                val keptTxs = result.txs.filter { it.deletedAt == 0L || it.deletedAt > cutoff }
                shops = keptShops
                txs = keptTxs
                recompute()
                if (keptShops.size != result.shops.size || keptTxs.size != result.txs.size) {
                    scheduleBackgroundSave(keptShops, keptTxs)
                }
            }
            is StorageReadResult.Corrupted,
            is StorageReadResult.UnsupportedVersion,
            is StorageReadResult.IoError -> {
                // NEVER replace an unreadable file with an empty ledger or overwrite it automatically.
                storageIssue = result
                shops = emptyList()
                txs = emptyList()
                stats = emptyMap()
                payableCache = 0L
                creditCache = 0L
                totalDueAllCache = 0L
                totalPaidAllCache = 0L
            }
        }
    }

    /** Attempts to recover from the local rolling last-known-good snapshot (.bak.json). */
    fun recoverFromLastKnownGood(): Boolean {
        val good = store.readLastKnownGood() ?: return false
        return try {
            synchronized(saveLock) {
                pendingSave = null
                store.save(good.shops, good.txs, allowRecoveryOverwrite = true)
            }
            shops = good.shops
            txs = good.txs
            storageIssue = null
            saveFailed = false
            saveErrorMessage = null
            recompute()
            true
        } catch (e: Exception) {
            saveFailed = true
            saveErrorMessage = e.message
            false
        }
    }

    /** One pass over the entries using checked overflow-safe integer math. */
    private fun recompute() {
        try {
            val map = HashMap<String, ShopStats>()
            val activeShopIds = shops.asSequence().filter { it.deletedAt == 0L }.map { it.id }.toHashSet()
            var dueAll = 0L
            var paidAll = 0L
            for (t in txs) {
                if (t.deletedAt != 0L) continue
                val cur = map[t.shopId] ?: ShopStats()
                val isPayment = t.type == TxType.PAYMENT
                val nextBal = SafeMoney.applyTx(cur.balance, t)
                val nextDue = if (isPayment) cur.dueAdded else SafeMoney.add(cur.dueAdded, t.amount)
                val nextPaid = if (isPayment) SafeMoney.add(cur.paid, t.amount) else cur.paid
                map[t.shopId] = ShopStats(
                    balance = nextBal,
                    dueAdded = nextDue,
                    paid = nextPaid,
                    lastActivity = maxOf(cur.lastActivity, t.timestamp)
                )
                if (t.shopId in activeShopIds) {
                    if (isPayment) paidAll = SafeMoney.add(paidAll, t.amount)
                    else dueAll = SafeMoney.add(dueAll, t.amount)
                }
            }
            var payable = 0L
            var credit = 0L
            for (s in shops) {
                if (s.deletedAt != 0L) continue
                val bal = map[s.id]?.balance ?: 0L
                if (bal > 0L) payable = SafeMoney.add(payable, bal)
                else if (bal < 0L) credit = SafeMoney.add(credit, SafeMoney.negate(bal))
            }
            stats = map
            payableCache = payable
            creditCache = credit
            totalDueAllCache = dueAll
            totalPaidAllCache = paidAll
            calculationError = null
        } catch (_: ArithmeticException) {
            calculationError = "Balance calculation exceeded the safe integer limit."
        }
    }

    private fun scheduleBackgroundSave(newShops: List<Shop>, newTxs: List<Tx>) {
        pendingSave = newShops to newTxs
        ioScope.launch { flushPendingSave() }
    }

    private fun flushPendingSave() {
        synchronized(saveLock) {
            val snapshot = pendingSave ?: return
            try {
                store.save(snapshot.first, snapshot.second)
                // Only clear pendingSave when the snapshot we wrote is still the newest one.
                if (pendingSave === snapshot) pendingSave = null
                saveFailed = false
                saveErrorMessage = null
            } catch (e: Exception) {
                // Keep pendingSave so retrySave() can persist the user's changes safely.
                saveFailed = true
                saveErrorMessage = e.message ?: "Could not save ledger data."
            }
        }
    }

    /** Retries writing any unsaved snapshot after a previous storage error. */
    fun retrySave() {
        if (storageIssue != null) return
        ioScope.launch { flushPendingSave() }
    }

    /** Updates the screen immediately and writes the file in the background. Blocks mutations in recovery mode. */
    private fun commit(newShops: List<Shop>, newTxs: List<Tx>, trackChange: Boolean = true) {
        if (storageIssue != null || store.isWriteBlocked) {
            saveFailed = true
            saveErrorMessage = "Storage is in recovery mode. Restore a valid backup before making changes."
            return
        }
        val overflowError = LocalStore.checkLedgerOverflow(newShops, newTxs)
        if (overflowError != null) {
            calculationError = overflowError
            saveFailed = true
            saveErrorMessage = overflowError
            return
        }
        shops = newShops
        txs = newTxs
        recompute()
        if (trackChange) NotificationPreferences.recordDataChange(appContext)
        scheduleBackgroundSave(newShops, newTxs)
    }

    val activeShops: List<Shop> get() = shops.filter { it.deletedAt == 0L }
    val deletedShops: List<Shop> get() = shops.filter { it.deletedAt != 0L }
    fun activeTxs(shopId: String): List<Tx> = txs.filter { it.deletedAt == 0L && it.shopId == shopId }
    fun allActiveTxs(): List<Tx> {
        val activeIds = activeShops.asSequence().map { it.id }.toHashSet()
        return txs.filter { it.deletedAt == 0L && it.shopId in activeIds }
    }
    fun deletedTxs(): List<Tx> = txs.filter { it.deletedAt != 0L }

    fun balance(shopId: String): Long = stats[shopId]?.balance ?: 0L
    fun totalPayable(): Long = payableCache
    fun totalCredit(): Long = creditCache
    fun totalDueAddedAll(): Long = totalDueAllCache
    fun totalPaidAll(): Long = totalPaidAllCache
    fun totalDueAdded(shopId: String): Long = stats[shopId]?.dueAdded ?: 0L
    fun totalPaid(shopId: String): Long = stats[shopId]?.paid ?: 0L
    fun lastActivity(shopId: String): Long = stats[shopId]?.lastActivity ?: 0L

    /** Active accounts that look like the one being saved: same name, or the same phone number. */
    fun findSimilar(name: String, phone: String, excludeId: String? = null): List<Shop> {
        val n = name.trim()
        val p = phone.filter(Char::isDigit).takeLast(10)
        return activeShops.filter { s ->
            s.id != excludeId && n.isNotEmpty() && (
                s.name.trim().equals(n, ignoreCase = true) ||
                    (p.length >= 7 && s.phone.filter(Char::isDigit).takeLast(10) == p)
                )
        }
    }

    fun addShop(name: String, phone: String, address: String, opening: Long, type: PartyType) {
        require(name.isNotBlank()) { "Account name cannot be empty." }
        require(opening >= 0L) { "Opening balance cannot be negative." }
        val shop = Shop(UUID.randomUUID().toString(), name.trim(), phone.trim(), address.trim(), type = type)
        val openingTx = if (opening > 0) Tx(UUID.randomUUID().toString(), shop.id, opening, TxType.OPENING_BALANCE, "Previous Due") else null
        commit(shops + shop, if (openingTx == null) txs else txs + openingTx)
    }

    fun addTx(shopId: String, amount: Long, type: TxType, note: String, transactionDate: Long) {
        require(amount > 0L) { "Amount must be greater than zero." }
        require(transactionDate >= 0L) { "Invalid transaction date." }
        val tx = Tx(UUID.randomUUID().toString(), shopId, amount, type, note.trim(), timestamp = System.currentTimeMillis(), transactionDate = transactionDate)
        commit(shops, txs + tx)
    }

    fun softDeleteTx(id: String): Tx? {
        if (storageIssue != null || store.isWriteBlocked) return null
        val target = txs.firstOrNull { it.id == id && it.deletedAt == 0L } ?: return null
        val updated = target.copy(deletedAt = System.currentTimeMillis())
        commit(shops, txs.map { if (it.id == id) updated else it })
        return updated
    }

    fun restoreTx(id: String) {
        val target = txs.firstOrNull { it.id == id } ?: return
        val restored = target.copy(deletedAt = 0L)
        commit(shops, txs.map { if (it.id == id) restored else it })
    }

    fun purgeTxForever(id: String) {
        commit(shops, txs.filterNot { it.id == id })
    }

    /** Edits the account details only. Previous Due lives in its own entry and is intentionally left alone. */
    fun updateShop(id: String, name: String, phone: String, address: String, type: PartyType) {
        require(name.isNotBlank()) { "Account name cannot be empty." }
        commit(shops.map { if (it.id == id) it.copy(name = name.trim(), phone = phone.trim(), address = address.trim(), type = type) else it }, txs)
    }

    fun purgeAllDeleted() {
        val goneShopIds = shops.filter { it.deletedAt != 0L }.map { it.id }.toSet()
        commit(shops.filter { it.deletedAt == 0L }, txs.filter { it.deletedAt == 0L && it.shopId !in goneShopIds })
    }

    fun softDeleteShop(id: String) {
        val target = shops.firstOrNull { it.id == id && it.deletedAt == 0L } ?: return
        val updated = target.copy(deletedAt = System.currentTimeMillis())
        commit(shops.map { if (it.id == id) updated else it }, txs)
    }

    fun restoreShop(id: String) {
        commit(shops.map { if (it.id == id) it.copy(deletedAt = 0L) else it }, txs)
    }

    fun purgeShopForever(id: String) {
        commit(shops.filterNot { it.id == id }, txs.filterNot { it.shopId == id })
    }

    /** Erases the whole ledger from this phone. Used only by the "forgot PIN, no screen lock" reset. */
    fun wipeAllData() {
        synchronized(saveLock) { pendingSave = null; store.deleteAll() }
        NotificationPreferences.resetAfterWipe(appContext)
        storageIssue = null
        calculationError = null
        saveFailed = false
        saveErrorMessage = null
        shops = emptyList(); txs = emptyList()
        recompute()
    }

    fun backup(): String = store.encode(shops, txs)
    fun markBackup() {
        store.markBackup()
        NotificationPreferences.markBackupCompleted(appContext)
        NotificationCenter.cancelBackupReminder(appContext)
        backupUpdatedTick++
    }
    fun lastBackup() = store.lastBackup()

    /**
     * Validates the entire backup before modifying state or writing synchronously.
     * Supports deterministic Merge and Replace modes and checks overflow before replacing.
     */
    fun restore(json: String, replace: Boolean): Pair<Int, Int> {
        val validation = LocalStore.validateBackupJson(json)
        if (validation is BackupValidationResult.Invalid) {
            throw IllegalArgumentException(validation.summary)
        }
        val valid = validation as BackupValidationResult.Valid
        val merged = LocalStore.applyRestore(
            existingShops = if (replace) emptyList() else shops,
            existingTxs = if (replace) emptyList() else txs,
            incomingShops = valid.shops,
            incomingTxs = valid.txs,
            replace = replace
        )
        val overflowError = LocalStore.checkLedgerOverflow(merged.shops, merged.txs)
        if (overflowError != null) {
            throw IllegalArgumentException(overflowError)
        }
        synchronized(saveLock) {
            pendingSave = null
            store.save(merged.shops, merged.txs, allowRecoveryOverwrite = replace || storageIssue != null)
        }
        shops = merged.shops
        txs = merged.txs
        storageIssue = null
        saveFailed = false
        saveErrorMessage = null
        recompute()
        NotificationPreferences.recordDataChange(appContext)
        return merged.shops.size to merged.txs.size
    }

    fun csv(shopId: String? = null): String {
        fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val selected = (if (shopId == null) txs else txs.filter { it.shopId == shopId }).filter { it.deletedAt == 0L }
        val sb = StringBuilder("Account,Entry Date,Entry Time,Type,Amount,Note\n")
        selected.sortedBy { it.transactionDate }.forEach { t ->
            val shop = shops.firstOrNull { it.id == t.shopId }?.name ?: ""
            val entryDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(t.transactionDate))
            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(t.timestamp))
            sb.append(esc(shop)).append(',').append(entryDate).append(',').append(time).append(',').append(t.type.name).append(',').append(t.amount).append(',').append(esc(t.note)).append('\n')
        }
        return sb.toString()
    }
}
