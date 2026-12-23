package com.wafyro.hishabledger

import android.content.Context
import java.util.Calendar

/**
 * Local-only preferences for smart backup reminders, opt-in summaries, quiet hours,
 * notification deduplication, and optional SAF automatic local backup.
 */
object NotificationPreferences {
    private const val PREFS_NAME = "hishab_notifications"

    private const val KEY_ENABLED = "notifications_enabled"
    private const val KEY_BACKUP_REMINDERS = "backup_reminders_enabled"
    private const val KEY_BACKUP_FREQ_DAYS = "backup_freq_days"
    private const val KEY_BACKUP_CHANGE_THRESHOLD = "backup_change_threshold"
    private const val KEY_WEEKLY_SUMMARY = "weekly_summary_enabled"
    private const val KEY_MONTHLY_SUMMARY = "monthly_summary_enabled"
    private const val KEY_QUIET_HOURS = "quiet_hours_enabled"
    private const val KEY_QUIET_START = "quiet_start_hour"
    private const val KEY_QUIET_END = "quiet_end_hour"

    private const val KEY_LAST_BACKUP_NOTIFIED = "last_backup_notified_at"
    private const val KEY_LAST_WEEKLY_NOTIFIED = "last_weekly_notified_at"
    private const val KEY_LAST_MONTHLY_NOTIFIED = "last_monthly_notified_at"
    private const val KEY_SNOOZE_UNTIL = "backup_snooze_until"

    private const val KEY_CHANGES_SINCE_BACKUP = "changes_since_backup"
    private const val KEY_LAST_CHANGE_AT = "last_data_change_at"
    private const val KEY_INTERRUPTED_BACKUP = "interrupted_backup_flag"

    private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
    private const val KEY_AUTO_BACKUP_TREE_URI = "auto_backup_tree_uri"
    private const val KEY_LAST_AUTO_BACKUP_AT = "last_auto_backup_at"
    private const val KEY_LAST_AUTO_BACKUP_STATUS = "last_auto_backup_status"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Master & feature toggles
    fun isNotificationsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)
    fun setNotificationsEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun isBackupRemindersEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_BACKUP_REMINDERS, true)
    fun setBackupRemindersEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_BACKUP_REMINDERS, value).apply()
    }

    fun backupFrequencyDays(context: Context): Int = prefs(context).getInt(KEY_BACKUP_FREQ_DAYS, 7).coerceIn(1, 90)
    fun setBackupFrequencyDays(context: Context, days: Int) {
        prefs(context).edit().putInt(KEY_BACKUP_FREQ_DAYS, days.coerceIn(1, 90)).apply()
    }

    fun backupChangeThreshold(context: Context): Int = prefs(context).getInt(KEY_BACKUP_CHANGE_THRESHOLD, 10).coerceIn(3, 100)

    fun isWeeklySummaryEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_WEEKLY_SUMMARY, false)
    fun setWeeklySummaryEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_WEEKLY_SUMMARY, value).apply()
    }

    fun isMonthlySummaryEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_MONTHLY_SUMMARY, false)
    fun setMonthlySummaryEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_MONTHLY_SUMMARY, value).apply()
    }

    fun isQuietHoursEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_QUIET_HOURS, true)
    fun setQuietHoursEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_QUIET_HOURS, value).apply()
    }

    fun quietStartHour(context: Context): Int = prefs(context).getInt(KEY_QUIET_START, 22).coerceIn(0, 23)
    fun quietEndHour(context: Context): Int = prefs(context).getInt(KEY_QUIET_END, 8).coerceIn(0, 23)
    fun setQuietHours(context: Context, startHour: Int, endHour: Int) {
        prefs(context).edit()
            .putInt(KEY_QUIET_START, startHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END, endHour.coerceIn(0, 23))
            .apply()
    }

    fun isCurrentlyQuietHours(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isQuietHoursEnabled(context)) return false
        val start = quietStartHour(context)
        val end = quietEndHour(context)
        if (start == end) return false
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return if (start < end) hour in start until end else (hour >= start || hour < end)
    }

    // Deduplication & snooze
    fun lastBackupNotifiedAt(context: Context): Long = prefs(context).getLong(KEY_LAST_BACKUP_NOTIFIED, 0L)
    fun markBackupNotified(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_BACKUP_NOTIFIED, nowMs).apply()
    }

    fun lastWeeklyNotifiedAt(context: Context): Long = prefs(context).getLong(KEY_LAST_WEEKLY_NOTIFIED, 0L)
    fun markWeeklyNotified(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_WEEKLY_NOTIFIED, nowMs).apply()
    }

    fun lastMonthlyNotifiedAt(context: Context): Long = prefs(context).getLong(KEY_LAST_MONTHLY_NOTIFIED, 0L)
    fun markMonthlyNotified(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_MONTHLY_NOTIFIED, nowMs).apply()
    }

    fun snoozeUntil(context: Context): Long = prefs(context).getLong(KEY_SNOOZE_UNTIL, 0L)
    fun snoozeBackupReminder(context: Context, durationMs: Long = 24L * 60 * 60 * 1000) {
        prefs(context).edit().putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + durationMs).apply()
    }

    // Change tracking & interrupted backup recovery
    fun changesSinceBackup(context: Context): Int = prefs(context).getInt(KEY_CHANGES_SINCE_BACKUP, 0)
    fun lastDataChangeAt(context: Context): Long = prefs(context).getLong(KEY_LAST_CHANGE_AT, 0L)

    fun recordDataChange(context: Context) {
        val p = prefs(context)
        val count = p.getInt(KEY_CHANGES_SINCE_BACKUP, 0) + 1
        p.edit()
            .putInt(KEY_CHANGES_SINCE_BACKUP, count)
            .putLong(KEY_LAST_CHANGE_AT, System.currentTimeMillis())
            .apply()
    }

    fun markBackupStarted(context: Context) {
        prefs(context).edit().putBoolean(KEY_INTERRUPTED_BACKUP, true).apply()
    }

    fun markBackupCompleted(context: Context) {
        prefs(context).edit()
            .putInt(KEY_CHANGES_SINCE_BACKUP, 0)
            .putBoolean(KEY_INTERRUPTED_BACKUP, false)
            .putLong(KEY_SNOOZE_UNTIL, 0L)
            .apply()
    }

    fun hasInterruptedBackup(context: Context): Boolean = prefs(context).getBoolean(KEY_INTERRUPTED_BACKUP, false)
    fun clearInterruptedBackup(context: Context) {
        prefs(context).edit().putBoolean(KEY_INTERRUPTED_BACKUP, false).apply()
    }

    // Optional automatic local SAF backup
    fun isAutoBackupEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_BACKUP_ENABLED, false)
    fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, enabled).apply()
    }

    fun autoBackupTreeUri(context: Context): String? = prefs(context).getString(KEY_AUTO_BACKUP_TREE_URI, null)
    fun setAutoBackupTreeUri(context: Context, uri: String?) {
        prefs(context).edit().apply {
            if (uri == null) remove(KEY_AUTO_BACKUP_TREE_URI) else putString(KEY_AUTO_BACKUP_TREE_URI, uri)
            if (uri != null) putString(KEY_LAST_AUTO_BACKUP_STATUS, "")
        }.apply()
    }

    fun lastAutoBackupAt(context: Context): Long = prefs(context).getLong(KEY_LAST_AUTO_BACKUP_AT, 0L)
    fun lastAutoBackupStatus(context: Context): String = prefs(context).getString(KEY_LAST_AUTO_BACKUP_STATUS, "") ?: ""
    fun recordAutoBackupResult(context: Context, status: String, timestampMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().apply {
            putString(KEY_LAST_AUTO_BACKUP_STATUS, status)
            if (status == "ok") putLong(KEY_LAST_AUTO_BACKUP_AT, timestampMs)
        }.apply()
    }

    /** Clears change/backup state when the user explicitly wipes all local data. */
    fun resetAfterWipe(context: Context) {
        prefs(context).edit()
            .putInt(KEY_CHANGES_SINCE_BACKUP, 0)
            .putLong(KEY_LAST_CHANGE_AT, 0L)
            .putLong(KEY_LAST_BACKUP_NOTIFIED, 0L)
            .putLong(KEY_SNOOZE_UNTIL, 0L)
            .putBoolean(KEY_INTERRUPTED_BACKUP, false)
            .apply()
    }
}

/**
 * Pure decision helper (unit-testable) for whether a smart backup reminder should fire.
 */
object BackupReminderPolicy {
    private const val HOUR_MS = 60L * 60 * 1000
    private const val DAY_MS = 24L * HOUR_MS
    const val MIN_COOLDOWN_MS = 20L * HOUR_MS

    data class Input(
        val nowMs: Long,
        val activeAccountCount: Int,
        val activeTxCount: Int,
        val lastBackupAt: Long,
        val changesSinceBackup: Int,
        val frequencyDays: Int,
        val changeThreshold: Int,
        val lastNotifiedAt: Long,
        val snoozeUntil: Long
    )

    enum class Reason { NONE, NO_BACKUP_YET, OUTDATED, SIGNIFICANT_CHANGES }

    fun evaluate(input: Input): Reason {
        val hasMeaningfulData = input.activeTxCount >= 1 || input.activeAccountCount >= 2
        if (!hasMeaningfulData) return Reason.NONE
        if (input.snoozeUntil > input.nowMs) return Reason.NONE
        val cooldown = maxOf(MIN_COOLDOWN_MS, (input.frequencyDays * DAY_MS) / 2L).coerceAtMost(7L * DAY_MS)
        if (input.lastNotifiedAt > 0L && input.nowMs - input.lastNotifiedAt < cooldown) return Reason.NONE

        return when {
            input.lastBackupAt == 0L -> Reason.NO_BACKUP_YET
            input.nowMs - input.lastBackupAt >= input.frequencyDays * DAY_MS -> Reason.OUTDATED
            input.changesSinceBackup >= input.changeThreshold && input.nowMs - input.lastBackupAt >= DAY_MS -> Reason.SIGNIFICANT_CHANGES
            else -> Reason.NONE
        }
    }
}
