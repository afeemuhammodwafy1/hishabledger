package com.wafyro.hishabledger

import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerLogicTest {

    @Test
    fun moneyFormatsLakhAndCroreGrouping() {
        assertEquals("৳0", money(0L))
        assertEquals("৳500", money(500L))
        assertEquals("৳1,250", money(1250L))
        assertEquals("৳12,34,567", money(1234567L))
        assertEquals("৳-4,500", money(-4500L))
    }

    @Test
    fun localizedNumberConvertsBanglaDigits() {
        AppLanguage.isBangla = false
        assertEquals("2026", localizedNumber(2026))
        AppLanguage.isBangla = true
        assertEquals("২০২৬", localizedNumber(2026))
        AppLanguage.isBangla = false
    }

    @Test
    fun backupPolicySkipsWhenNoMeaningfulData() {
        val reason = BackupReminderPolicy.evaluate(
            BackupReminderPolicy.Input(
                nowMs = 10_000_000_000L,
                activeAccountCount = 1,
                activeTxCount = 0,
                lastBackupAt = 0L,
                changesSinceBackup = 0,
                frequencyDays = 7,
                changeThreshold = 10,
                lastNotifiedAt = 0L,
                snoozeUntil = 0L
            )
        )
        assertEquals(BackupReminderPolicy.Reason.NONE, reason)
    }

    @Test
    fun backupPolicyTriggersFirstBackupWhenDataExists() {
        val reason = BackupReminderPolicy.evaluate(
            BackupReminderPolicy.Input(
                nowMs = 10_000_000_000L,
                activeAccountCount = 1,
                activeTxCount = 1,
                lastBackupAt = 0L,
                changesSinceBackup = 1,
                frequencyDays = 7,
                changeThreshold = 10,
                lastNotifiedAt = 0L,
                snoozeUntil = 0L
            )
        )
        assertEquals(BackupReminderPolicy.Reason.NO_BACKUP_YET, reason)
    }

    @Test
    fun backupPolicyRespectsSnoozeAndCooldown() {
        val day = 24L * 60 * 60 * 1000
        val now = 20L * day
        assertEquals(
            BackupReminderPolicy.Reason.NONE,
            BackupReminderPolicy.evaluate(
                BackupReminderPolicy.Input(
                    nowMs = now,
                    activeAccountCount = 3,
                    activeTxCount = 15,
                    lastBackupAt = now - 10 * day,
                    changesSinceBackup = 20,
                    frequencyDays = 7,
                    changeThreshold = 10,
                    lastNotifiedAt = 0L,
                    snoozeUntil = now + day
                )
            )
        )
        assertEquals(
            BackupReminderPolicy.Reason.NONE,
            BackupReminderPolicy.evaluate(
                BackupReminderPolicy.Input(
                    nowMs = now,
                    activeAccountCount = 3,
                    activeTxCount = 15,
                    lastBackupAt = now - 10 * day,
                    changesSinceBackup = 20,
                    frequencyDays = 7,
                    changeThreshold = 10,
                    lastNotifiedAt = now - 12 * 60 * 60 * 1000,
                    snoozeUntil = 0L
                )
            )
        )
    }

    @Test
    fun backupPolicyDetectsOutdatedAndSignificantChanges() {
        val day = 24L * 60 * 60 * 1000
        val now = 30L * day
        assertEquals(
            BackupReminderPolicy.Reason.OUTDATED,
            BackupReminderPolicy.evaluate(
                BackupReminderPolicy.Input(
                    nowMs = now,
                    activeAccountCount = 2,
                    activeTxCount = 5,
                    lastBackupAt = now - 8 * day,
                    changesSinceBackup = 2,
                    frequencyDays = 7,
                    changeThreshold = 10,
                    lastNotifiedAt = 0L,
                    snoozeUntil = 0L
                )
            )
        )
        assertEquals(
            BackupReminderPolicy.Reason.SIGNIFICANT_CHANGES,
            BackupReminderPolicy.evaluate(
                BackupReminderPolicy.Input(
                    nowMs = now,
                    activeAccountCount = 2,
                    activeTxCount = 25,
                    lastBackupAt = now - 2 * day,
                    changesSinceBackup = 12,
                    frequencyDays = 7,
                    changeThreshold = 10,
                    lastNotifiedAt = 0L,
                    snoozeUntil = 0L
                )
            )
        )
    }

    @Test
    fun themeDefaultIsLightAndPreservesSavedPreference() {
        assertEquals("light", AppThemePreference.resolveStoredMode(null))
        assertEquals("light", AppThemePreference.resolveStoredMode(""))
        assertEquals("light", AppThemePreference.resolveStoredMode("unknown"))
        assertEquals("light", AppThemePreference.resolveStoredMode("light"))
        assertEquals("dark", AppThemePreference.resolveStoredMode("dark"))
        assertEquals("system", AppThemePreference.resolveStoredMode("system"))
    }
}
