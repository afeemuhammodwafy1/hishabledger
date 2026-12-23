package com.wafyro.hishabledger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Schedules deferrable, battery-friendly local background work via WorkManager.
 * NOTE: Periodic WorkManager execution is intentionally inexact — Android runs it
 * opportunistically within a flexible window with zero internet requirement.
 */
object LedgerWorkScheduler {
    private const val UNIQUE_WORK_NAME = "hishab_smart_offline_worker"

    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<SmartReminderWorker>(12, TimeUnit.HOURS, 2, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(false).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun runImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<SmartReminderWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }
}

class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        AppLanguage.load(ctx)

        // Attempt optional automatic local backup first (if enabled and SAF folder access is valid).
        if (NotificationPreferences.isAutoBackupEnabled(ctx)) {
            val lastBackup = LocalStore(ctx).lastBackup()
            val changes = NotificationPreferences.changesSinceBackup(ctx)
            val freqMs = NotificationPreferences.backupFrequencyDays(ctx) * 24L * 60 * 60 * 1000
            val dueForAuto = changes > 0 || lastBackup == 0L || (System.currentTimeMillis() - lastBackup >= freqMs)
            if (dueForAuto) {
                when (AutoBackupManager.performBackup(ctx)) {
                    is AutoBackupManager.Result.PermissionLost -> {
                        if (NotificationPreferences.isNotificationsEnabled(ctx) && !NotificationPreferences.isCurrentlyQuietHours(ctx)) {
                            NotificationCenter.showAutoBackupStatus(
                                ctx,
                                tr("Automatic backup paused", "স্বয়ংক্রিয় ব্যাকআপ বন্ধ"),
                                tr("Folder access expired. Open Backup settings to re-select your backup folder.", "ফোল্ডারের অনুমতি শেষ হয়েছে। আবার ফোল্ডার বাছাই করুন।"),
                                openBackup = true
                            )
                        }
                    }
                    is AutoBackupManager.Result.Success -> NotificationCenter.cancelBackupReminder(ctx)
                    else -> Unit
                }
            }
        }

        // Stop before posting any notifications if disabled, no permission, or inside quiet hours.
        if (!NotificationPreferences.isNotificationsEnabled(ctx)) return Result.success()
        if (!NotificationCenter.hasNotificationPermission(ctx)) return Result.success()
        if (NotificationPreferences.isCurrentlyQuietHours(ctx)) return Result.success()

        val now = System.currentTimeMillis()
        val store = LocalStore(ctx)
        val data = store.readOrNull() ?: return Result.success()
        val (shops, txs) = data
        val activeShops = shops.filter { it.deletedAt == 0L }
        val activeTxs = txs.filter { it.deletedAt == 0L }

        // 1. Interrupted backup recovery alert
        if (NotificationPreferences.hasInterruptedBackup(ctx)) {
            NotificationCenter.showInterruptedBackupReminder(ctx)
            NotificationPreferences.clearInterruptedBackup(ctx)
            return Result.success()
        }

        // 2. Smart backup reminder (with deduplication & snooze)
        if (NotificationPreferences.isBackupRemindersEnabled(ctx)) {
            val lastBackup = store.lastBackup()
            val changes = NotificationPreferences.changesSinceBackup(ctx)
            val reason = BackupReminderPolicy.evaluate(
                BackupReminderPolicy.Input(
                    nowMs = now,
                    activeAccountCount = activeShops.size,
                    activeTxCount = activeTxs.size,
                    lastBackupAt = lastBackup,
                    changesSinceBackup = changes,
                    frequencyDays = NotificationPreferences.backupFrequencyDays(ctx),
                    changeThreshold = NotificationPreferences.backupChangeThreshold(ctx),
                    lastNotifiedAt = NotificationPreferences.lastBackupNotifiedAt(ctx),
                    snoozeUntil = NotificationPreferences.snoozeUntil(ctx)
                )
            )
            if (reason != BackupReminderPolicy.Reason.NONE) {
                NotificationCenter.showBackupReminder(ctx, reason, lastBackup, changes)
                NotificationPreferences.markBackupNotified(ctx, now)
            }
        }

        // Real payable computation using overflow-safe integer math (never invents figures)
        val balances = HashMap<String, Long>()
        var overflowed = false
        try {
            for (t in activeTxs) {
                balances[t.shopId] = SafeMoney.applyTx(balances[t.shopId] ?: 0L, t)
            }
        } catch (_: ArithmeticException) {
            overflowed = true
        }
        val totalPayable = if (overflowed) return Result.success() else try {
            SafeMoney.sum(activeShops.map { (balances[it.id] ?: 0L).coerceAtLeast(0L) })
        } catch (_: ArithmeticException) {
            return Result.success()
        }

        // 3. Opt-in weekly summary (only when real activity happened in the past 7 days)
        val weekMs = 7L * 24 * 60 * 60 * 1000
        if (NotificationPreferences.isWeeklySummaryEnabled(ctx) &&
            now - NotificationPreferences.lastWeeklyNotifiedAt(ctx) >= weekMs - 3_600_000L
        ) {
            val recent = activeTxs.filter { it.transactionDate >= now - weekMs }
            if (recent.isNotEmpty()) {
                val dueAdded = runCatching { SafeMoney.sum(recent.filter { it.type != TxType.PAYMENT }.map { it.amount }) }.getOrNull()
                val paid = runCatching { SafeMoney.sum(recent.filter { it.type == TxType.PAYMENT }.map { it.amount }) }.getOrNull()
                if (dueAdded != null && paid != null) {
                    NotificationCenter.showSummary(ctx, weekly = true, dueAdded = dueAdded, paid = paid, totalPayable = totalPayable)
                    NotificationPreferences.markWeeklyNotified(ctx, now)
                }
            }
        }

        // 4. Opt-in monthly summary (only when real activity happened in the past 30 days)
        val monthMs = 30L * 24 * 60 * 60 * 1000
        if (NotificationPreferences.isMonthlySummaryEnabled(ctx) &&
            now - NotificationPreferences.lastMonthlyNotifiedAt(ctx) >= 28L * 24 * 60 * 60 * 1000
        ) {
            val recent = activeTxs.filter { it.transactionDate >= now - monthMs }
            if (recent.isNotEmpty()) {
                val dueAdded = runCatching { SafeMoney.sum(recent.filter { it.type != TxType.PAYMENT }.map { it.amount }) }.getOrNull()
                val paid = runCatching { SafeMoney.sum(recent.filter { it.type == TxType.PAYMENT }.map { it.amount }) }.getOrNull()
                if (dueAdded != null && paid != null) {
                    NotificationCenter.showSummary(ctx, weekly = false, dueAdded = dueAdded, paid = paid, totalPayable = totalPayable)
                    NotificationPreferences.markMonthlyNotified(ctx, now)
                }
            }
        }

        return Result.success()
    }
}

/** Handles real actions tapped directly on local notifications. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        AppLanguage.load(app)
        when (intent.action) {
            NotificationCenter.ACTION_REMIND_LATER -> {
                NotificationPreferences.snoozeBackupReminder(app, 24L * 60 * 60 * 1000)
                NotificationCenter.cancelBackupReminder(app)
            }
            NotificationCenter.ACTION_BACKUP_NOW -> {
                NotificationCenter.cancelBackupReminder(app)
                if (AutoBackupManager.hasValidFolderAccess(app)) {
                    val pendingResult = goAsync()
                    Thread {
                        try {
                            when (val result = AutoBackupManager.performBackup(app, force = true)) {
                                is AutoBackupManager.Result.Success -> NotificationCenter.showAutoBackupStatus(
                                    app,
                                    tr("Backup saved locally", "ব্যাকআপ সংরক্ষিত হয়েছে"),
                                    tr("Saved ${result.fileName}", "সংরক্ষিত: ${result.fileName}"),
                                    openBackup = false
                                )
                                else -> NotificationCenter.showAutoBackupStatus(
                                    app,
                                    tr("Could not complete backup", "ব্যাকআপ সম্পন্ন হয়নি"),
                                    tr("Open Backup settings to save your ledger manually.", "ম্যানুয়ালি ব্যাকআপ নিতে Backup সেটিংস খুলুন।"),
                                    openBackup = true
                                )
                            }
                        } finally {
                            pendingResult.finish()
                        }
                    }.start()
                } else {
                    // No SAF folder granted: open Backup settings so the user chooses safely.
                    val open = Intent(app, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(NotificationCenter.EXTRA_OPEN_BACKUP, true)
                    }
                    runCatching { app.startActivity(open) }
                }
            }
        }
    }
}

/** Reschedules WorkManager cleanly after reboot, app upgrade, or timezone change. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED -> LedgerWorkScheduler.ensureScheduled(context.applicationContext)
        }
    }
}
