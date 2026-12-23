package com.wafyro.hishabledger

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Centralized local notification manager for Hishab Ledger 2.0.
 * Zero remote services, zero push tokens, respects Android 13+ permission and quiet hours.
 */
object NotificationCenter {
    const val CHANNEL_BACKUP = "hishab_backup_reminders"
    const val CHANNEL_SUMMARY = "hishab_ledger_summaries"
    const val CHANNEL_AUTO_BACKUP = "hishab_auto_backup_status"

    const val ID_BACKUP_REMINDER = 2001
    const val ID_INTERRUPTED_BACKUP = 2002
    const val ID_WEEKLY_SUMMARY = 2003
    const val ID_MONTHLY_SUMMARY = 2004
    const val ID_AUTO_BACKUP_STATUS = 2005

    const val ACTION_BACKUP_NOW = "com.wafyro.hishabledger.action.BACKUP_NOW"
    const val ACTION_REMIND_LATER = "com.wafyro.hishabledger.action.REMIND_LATER"
    const val EXTRA_OPEN_BACKUP = "com.wafyro.hishabledger.extra.OPEN_BACKUP"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val bn = AppLanguage.isBangla

        val backupChannel = NotificationChannel(
            CHANNEL_BACKUP,
            if (bn) "ব্যাকআপ রিমাইন্ডার" else "Backup Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = if (bn) "হিসাবের ব্যাকআপ নেওয়ার সময় হলে স্থানীয় রিমাইন্ডার।"
            else "Local reminders to keep your ledger safely backed up."
        }

        val summaryChannel = NotificationChannel(
            CHANNEL_SUMMARY,
            if (bn) "আর্থিক সারাংশ" else "Ledger Summaries",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = if (bn) "ঐচ্ছিক সাপ্তাহিক ও মাসিক হিসাবের সারাংশ।"
            else "Optional weekly and monthly activity summaries."
        }

        val autoBackupChannel = NotificationChannel(
            CHANNEL_AUTO_BACKUP,
            if (bn) "স্বয়ংক্রিয় ব্যাকআপ অবস্থা" else "Automatic Backup Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = if (bn) "ফোনের ফোল্ডারে ব্যাকআপ সফল বা ব্যর্থ হলে জানায়।"
            else "Alerts if an automatic local backup needs your attention."
        }

        nm.createNotificationChannels(listOf(backupChannel, summaryChannel, autoBackupChannel))
    }

    private fun openBackupPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_BACKUP, true)
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showBackupReminder(context: Context, reason: BackupReminderPolicy.Reason, lastBackupAt: Long, changes: Int) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val bn = AppLanguage.isBangla
        val daysSince = if (lastBackupAt > 0L) ((System.currentTimeMillis() - lastBackupAt) / (24L * 60 * 60 * 1000)).toInt() else 0

        val title = when (reason) {
            BackupReminderPolicy.Reason.NO_BACKUP_YET ->
                if (bn) "আপনার হিসাবের প্রথম ব্যাকআপ নিন" else "Create your first backup"
            BackupReminderPolicy.Reason.SIGNIFICANT_CHANGES ->
                if (bn) "নতুন পরিবর্তনের ব্যাকআপ নিন" else "Back up your recent entries"
            else ->
                if (bn) "ব্যাকআপ নেওয়ার সময় হয়েছে" else "Time to back up Hishab Ledger"
        }

        val body = when (reason) {
            BackupReminderPolicy.Reason.NO_BACKUP_YET ->
                if (bn) "তথ্য হারাতে না চাইলে একটি স্থানীয় ব্যাকআপ কপি সংরক্ষণ করুন।"
                else "Keep a local copy of your ledger so you never lose your records."
            BackupReminderPolicy.Reason.SIGNIFICANT_CHANGES ->
                if (bn) "সর্বশেষ ব্যাকআপের পর ${localizedNumber(changes)}টি নতুন পরিবর্তন হয়েছে।"
                else "$changes changes recorded since your last backup."
            else ->
                if (bn) "সর্বশেষ ব্যাকআপ নেওয়া হয়েছে ${localizedNumber(daysSince)} দিন আগে।"
                else "It has been $daysSince days since your last saved backup."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_stat_hishab)
            .setColor(NOTIFICATION_BRAND_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openBackupPendingIntent(context, 101))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(0, if (bn) "ব্যাকআপ খুলুন" else "Open Backup", openBackupPendingIntent(context, 102))
            .addAction(0, if (bn) "এখনই ব্যাকআপ" else "Backup Now", actionPendingIntent(context, ACTION_BACKUP_NOW, 103))
            .addAction(0, if (bn) "পরে জানান" else "Remind Later", actionPendingIntent(context, ACTION_REMIND_LATER, 104))
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(ID_BACKUP_REMINDER, notification) }
    }

    fun showInterruptedBackupReminder(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val bn = AppLanguage.isBangla
        val title = if (bn) "ব্যাকআপ অসম্পূর্ণ ছিল" else "Backup was interrupted"
        val body = if (bn) "আগের ব্যাকআপটি সম্পন্ন হয়নি। নিশ্চিত হতে আবার ব্যাকআপ নিন।"
        else "Your last local backup did not finish. Open Backup to save a verified copy."
        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_stat_hishab)
            .setColor(NOTIFICATION_WARNING_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openBackupPendingIntent(context, 111))
            .setAutoCancel(true)
            .addAction(0, if (bn) "ব্যাকআপ খুলুন" else "Open Backup", openBackupPendingIntent(context, 112))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID_INTERRUPTED_BACKUP, notification) }
    }

    fun showAutoBackupStatus(context: Context, title: String, message: String, openBackup: Boolean) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_AUTO_BACKUP)
            .setSmallIcon(R.drawable.ic_stat_hishab)
            .setColor(NOTIFICATION_BRAND_COLOR)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(if (openBackup) openBackupPendingIntent(context, 121) else openAppPendingIntent(context, 122))
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(context).notify(ID_AUTO_BACKUP_STATUS, builder.build()) }
    }

    fun showSummary(context: Context, weekly: Boolean, dueAdded: Long, paid: Long, totalPayable: Long) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val bn = AppLanguage.isBangla
        val title = if (weekly) {
            if (bn) "সাপ্তাহিক হিসাব সারাংশ" else "Weekly Ledger Summary"
        } else {
            if (bn) "মাসিক হিসাব সারাংশ" else "Monthly Ledger Summary"
        }
        val body = if (bn) {
            "বাকি যোগ: ${money(dueAdded)} • পরিশোধ: ${money(paid)} • বর্তমান মোট বাকি: ${money(totalPayable)}"
        } else {
            "Due added: ${money(dueAdded)} • Paid: ${money(paid)} • Total payable: ${money(totalPayable)}"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_stat_hishab)
            .setColor(NOTIFICATION_BRAND_COLOR)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppPendingIntent(context, if (weekly) 131 else 132))
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(if (weekly) ID_WEEKLY_SUMMARY else ID_MONTHLY_SUMMARY, notification)
        }
    }

    fun cancelBackupReminder(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID_BACKUP_REMINDER) }
    }
}
