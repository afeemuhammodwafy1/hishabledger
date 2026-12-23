package com.wafyro.hishabledger

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter

/**
 * Grouped, Apple-inspired Settings hub with:
 * - Language & Appearance
 * - Backup & Data (Drive, JSON, CSV, Restore Merge/Replace, optional SAF Auto Local Backup)
 * - Smart Offline Notifications (Android 13+ permission, frequency, opt-in summaries, quiet hours)
 * - App Lock (PIN, Biometrics, lock grace period)
 * - Recently Deleted, Guide, Feedback & About Wafyro Software (v2.0.0)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: HishabViewModel,
    toast: (String) -> Unit,
    openRecentlyDeleted: () -> Unit,
    openGuide: () -> Unit,
    initialPage: String = "main",
    onPageChanged: (String) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues()
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()

    var page by remember(initialPage) { mutableStateOf(initialPage) }
    fun navigateTo(next: String) {
        page = next
        onPageChanged(next)
    }

    var importPreview by remember { mutableStateOf<String?>(null) }
    var importJson by remember { mutableStateOf<String?>(null) }
    var lastBackup by remember(vm.backupUpdatedTick) { mutableLongStateOf(vm.lastBackup()) }
    var lockEnabled by remember { mutableStateOf(SecurityStore.isLockEnabled(context)) }
    var showSetPin by remember { mutableStateOf(false) }
    var showDisableConfirm by remember { mutableStateOf(false) }

    // Notification preferences state
    var hasNotifPerm by remember { mutableStateOf(NotificationCenter.hasNotificationPermission(context)) }
    var notifMaster by remember { mutableStateOf(NotificationPreferences.isNotificationsEnabled(context)) }
    var backupReminders by remember { mutableStateOf(NotificationPreferences.isBackupRemindersEnabled(context)) }
    var backupFreqDays by remember { mutableIntStateOf(NotificationPreferences.backupFrequencyDays(context)) }
    var weeklySummary by remember { mutableStateOf(NotificationPreferences.isWeeklySummaryEnabled(context)) }
    var monthlySummary by remember { mutableStateOf(NotificationPreferences.isMonthlySummaryEnabled(context)) }
    var quietHours by remember { mutableStateOf(NotificationPreferences.isQuietHoursEnabled(context)) }

    // Automatic local backup state (SAF)
    var autoBackupEnabled by remember { mutableStateOf(NotificationPreferences.isAutoBackupEnabled(context)) }
    var autoBackupStatus by remember { mutableStateOf(NotificationPreferences.lastAutoBackupStatus(context)) }
    var lastAutoBackupAt by remember { mutableLongStateOf(NotificationPreferences.lastAutoBackupAt(context)) }
    var hasFolderAccess by remember { mutableStateOf(AutoBackupManager.hasValidFolderAccess(context)) }
    var autoBackupRunning by remember { mutableStateOf(false) }

    BackHandler(enabled = page != "main") { navigateTo("main") }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted || NotificationCenter.hasNotificationPermission(context)
        if (granted) {
            notifMaster = true
            NotificationPreferences.setNotificationsEnabled(context, true)
            NotificationCenter.ensureChannels(context)
            LedgerWorkScheduler.ensureScheduled(context)
            toast(if (bn) "নোটিফিকেশন চালু হয়েছে" else "Local reminders enabled")
        } else {
            toast(if (bn) "অনুমতি না দেওয়ায় রিমাইন্ডার বন্ধ থাকবে। অ্যাপ পুরোপুরি কাজ করবে।" else "Reminders stay off without permission. Ledger works normally.")
        }
    }

    val pickAutoBackupFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            NotificationPreferences.setAutoBackupTreeUri(context, uri.toString())
            NotificationPreferences.setAutoBackupEnabled(context, true)
            hasFolderAccess = true
            autoBackupEnabled = true
            autoBackupStatus = ""
            LedgerWorkScheduler.ensureScheduled(context)
            toast(if (bn) "স্বয়ংক্রিয় ব্যাকআপ ফোল্ডার সেট হয়েছে" else "Auto-backup folder connected")
        }.onFailure {
            toast(if (bn) "এই ফোল্ডারে অনুমতি দেওয়া যায়নি" else "Could not get permission for this folder")
        }
    }

    val createJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        NotificationPreferences.markBackupStarted(context)
        runCatching {
            val output = context.contentResolver.openOutputStream(uri) ?: error("Could not open backup destination")
            val json = vm.backup()
            output.use { it.write(json.toByteArray(Charsets.UTF_8)); it.flush() }
            // Verify the written file can be decoded before marking backup successful
            val check = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            if (check != null) LocalStore(context).validateAndDecode(check)
            vm.markBackup()
            lastBackup = vm.lastBackup()
            toast(if (bn) "ব্যাকআপ এক্সপোর্ট হয়েছে" else "Verified backup saved")
        }.onFailure {
            NotificationPreferences.clearInterruptedBackup(context)
            toast(if (bn) "ব্যাকআপ এক্সপোর্ট করা যায়নি" else "Could not save backup")
        }
    }

    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                OutputStreamWriter(it, Charsets.UTF_8).use { w -> w.write(vm.csv()) }
            } ?: error("Could not open CSV destination")
            toast(if (bn) "CSV এক্সপোর্ট হয়েছে" else "CSV exported")
        }.onFailure { toast(if (bn) "CSV এক্সপোর্ট করা যায়নি" else "Could not export CSV") }
    }

    val openJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            val json = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            when (val res = LocalStore.validateBackupJson(json)) {
                is BackupValidationResult.Valid -> {
                    importJson = json
                    importPreview = if (bn) {
                        "হিসাব: ${localizedNumber(res.shops.size)}\nলেনদেন: ${localizedNumber(res.txs.size)}\nব্যাকআপ তারিখ: ${if (res.backupCreatedAt > 0) formatFull(res.backupCreatedAt) else "অজানা"}"
                    } else {
                        "Accounts: ${res.shops.size}\nTransactions: ${res.txs.size}\nBackup date: ${if (res.backupCreatedAt > 0) formatFull(res.backupCreatedAt) else "Unknown"}"
                    }
                }
                is BackupValidationResult.Invalid -> {
                    toast(res.errors.firstOrNull() ?: if (bn) "সঠিক Hishab Ledger ব্যাকআপ নয়" else "Invalid Hishab Ledger backup")
                }
            }
        }.onFailure { toast(if (bn) "ব্যাকআপ ফাইল পড়া যায়নি" else "Could not read backup file") }
    }

    val title = when (page) {
        "language" -> if (bn) "ভাষা" else "Language"
        "appearance" -> if (bn) "থিম ও চেহারা" else "Appearance"
        "backup" -> if (bn) "ব্যাকআপ ও ডেটা" else "Backup & Data"
        "notifications" -> if (bn) "নোটিফিকেশন ও রিমাইন্ডার" else "Notifications"
        "lock" -> if (bn) "অ্যাপ লক" else "App Lock"
        "faq" -> appString(R.string.faq_title)
        "about" -> appString(R.string.about_title)
        else -> if (bn) "সেটিংস" else "Settings"
    }

    val bottomPad = contentPadding.calculateBottomPadding() + 24.dp

    Column(modifier = Modifier.fillMaxSize().background(c.background)) {
        // Header Bar
        if (page == "main") {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = c.textPrimary)
                Text(
                    if (bn) "পছন্দ, ব্যাকআপ ও নিরাপত্তা ব্যবস্থা" else "Preferences, protection & app info",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted
                )
            }
        } else {
            TopAppBar(
                colors = hishabTopBarColors(),
                title = { Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = { navigateTo("main") }) {
                        Icon(HishabIcons.ArrowBack, contentDescription = tr("Back", "ফিরে যান"))
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState != "main"
                if (forward) {
                    (slideInHorizontally(HishabMotion.tweenFluid(260)) { it / 6 } + fadeIn(HishabMotion.tweenFluid(220))) togetherWith
                        (fadeOut(HishabMotion.tweenFluid(160)))
                } else {
                    (slideInHorizontally(HishabMotion.tweenFluid(260)) { -it / 6 } + fadeIn(HishabMotion.tweenFluid(220))) togetherWith
                        (fadeOut(HishabMotion.tweenFluid(160)))
                }
            },
            label = "settings_subpage",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { target ->
            when (target) {
                "main" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SettingsGroup(if (bn) "সাধারণ" else "PREFERENCES") {
                        SettingsRow(
                            icon = HishabIcons.Globe,
                            title = if (bn) "ভাষা" else "Language",
                            subtitle = if (bn) "বাংলা" else "English",
                            onClick = { haptic(); navigateTo("language") }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = if (c.isDark) HishabIcons.Moon else HishabIcons.Sun,
                            title = if (bn) "থিম ও চেহারা" else "Appearance",
                            subtitle = when (AppThemePreference.mode) {
                                "light" -> if (bn) "হালকা (Warm Ivory)" else "Light (Warm Ivory)"
                                "dark" -> if (bn) "ডার্ক (Charcoal)" else "Dark (Charcoal)"
                                else -> if (bn) "ফোনের থিম অনুসরণ" else "System default"
                            },
                            onClick = { haptic(); navigateTo("appearance") }
                        )
                    }

                    SettingsGroup(if (bn) "ডেটা ও সুরক্ষা" else "DATA & PROTECTION") {
                        SettingsRow(
                            icon = HishabIcons.Backup,
                            title = if (bn) "ব্যাকআপ ও ডেটা" else "Backup & Data",
                            subtitle = if (lastBackup > 0L) (if (bn) "সর্বশেষ: " else "Last: ") + relativeDate(lastBackup)
                            else (if (bn) "JSON, Drive ও স্বয়ংক্রিয় ব্যাকআপ" else "JSON, Drive & auto local backup"),
                            onClick = { haptic(); navigateTo("backup") }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.Bell,
                            title = if (bn) "নোটিফিকেশন ও রিমাইন্ডার" else "Notifications",
                            subtitle = if (notifMaster && hasNotifPerm && backupReminders) {
                                if (bn) "প্রতি ${localizedNumber(backupFreqDays)} দিনে ব্যাকআপ রিমাইন্ডার" else "Every $backupFreqDays days • Local only"
                            } else if (!hasNotifPerm) {
                                if (bn) "অনুমতি বন্ধ আছে" else "Permission off"
                            } else {
                                if (bn) "বন্ধ আছে" else "Off"
                            },
                            onClick = {
                                haptic()
                                hasNotifPerm = NotificationCenter.hasNotificationPermission(context)
                                navigateTo("notifications")
                            }
                        )
                        SettingsDivider()
                        val delCount = vm.deletedShops.size + vm.deletedTxs().size
                        SettingsRow(
                            icon = HishabIcons.Restore,
                            title = if (bn) "সম্প্রতি মুছে ফেলা" else "Recently Deleted",
                            subtitle = if (bn) "৩০ দিনের মধ্যে ফিরিয়ে আনুন" else "Recover items within 30 days",
                            trailingBadge = if (delCount > 0) localizedNumber(delCount) else null,
                            onClick = { haptic(); openRecentlyDeleted() }
                        )
                    }

                    SettingsGroup(if (bn) "নিরাপত্তা" else "SECURITY") {
                        SettingsRow(
                            icon = HishabIcons.Lock,
                            title = if (bn) "অ্যাপ লক" else "App Lock",
                            subtitle = if (lockEnabled) (if (bn) "PIN চালু আছে" else "PIN protection enabled") else (if (bn) "বন্ধ আছে" else "Off"),
                            onClick = { haptic(); navigateTo("lock") }
                        )
                    }

                    SettingsGroup(if (bn) "সহায়তা ও তথ্য" else "SUPPORT & INFO") {
                        SettingsRow(
                            icon = HishabIcons.Guide,
                            title = if (bn) "ব্যবহার নির্দেশিকা" else "Quick Start Guide",
                            subtitle = if (bn) "শুরুর গাইড আবার দেখুন" else "Replay the onboarding walkthrough",
                            onClick = { haptic(); openGuide() }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.Info,
                            title = appString(R.string.faq_title),
                            subtitle = appString(R.string.faq_row_subtitle),
                            onClick = { haptic(); navigateTo("faq") }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.Feedback,
                            title = appString(R.string.about_feedback),
                            subtitle = if (bn) "ব্রাউজারে ফিডব্যাক পেজ খুলুন" else "Opens feedback form in your browser",
                            onClick = {
                                haptic()
                                if (!openFeedbackPage(context)) toast(if (bn) "ব্রাউজার খোলা যায়নি" else "Could not open the browser")
                            }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.Shield,
                            title = appString(R.string.about_title),
                            subtitle = "$APP_VERSION ($APP_VERSION_CODE) • $CREATOR",
                            onClick = { haptic(); navigateTo("about") }
                        )
                    }
                }

                "language" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsChoiceCard("English", "Use English across the app", !AppLanguage.isBangla) {
                        haptic(); AppLanguage.set(context, false)
                    }
                    SettingsChoiceCard("বাংলা", "অ্যাপে বাংলা ভাষা ব্যবহার করুন", AppLanguage.isBangla) {
                        haptic(); AppLanguage.set(context, true)
                    }
                }

                "appearance" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsChoiceCard(
                        if (bn) "হালকা থিম (ডিফল্ট)" else "Light (Default)",
                        if (bn) "Warm Ivory, Pure White ও Deep Forest Green" else "Warm Ivory, Pure White & Deep Forest Green",
                        AppThemePreference.mode == "light"
                    ) { haptic(); AppThemePreference.set(context, "light") }
                    SettingsChoiceCard(
                        if (bn) "ডার্ক থিম" else "Dark",
                        if (bn) "গাঢ় চারকোল ও Muted Sage Green" else "Deep Charcoal graphite & Muted Sage Green",
                        AppThemePreference.mode == "dark"
                    ) { haptic(); AppThemePreference.set(context, "dark") }
                    SettingsChoiceCard(
                        if (bn) "ফোনের থিম" else "System default",
                        if (bn) "ডিভাইসের Light/Dark সেটিং অনুসরণ করবে" else "Automatically matches your device setting",
                        AppThemePreference.mode == "system"
                    ) { haptic(); AppThemePreference.set(context, "system") }
                }

                "backup" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Backup status summary card
                    LayeredCard(
                        containerColor = if (lastBackup > 0L) c.paymentContainer else c.warningContainer,
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlossIconTile(
                                icon = if (lastBackup > 0L) HishabIcons.Shield else HishabIcons.Warning,
                                containerColor = c.surface.copy(alpha = if (c.isDark) 0.45f else 0.9f),
                                tint = if (lastBackup > 0L) c.payment else c.warning
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (lastBackup > 0L) (if (bn) "সর্বশেষ ব্যাকআপ সংরক্ষিত" else "Last backup saved")
                                    else (if (bn) "এখনও ব্যাকআপ নেওয়া হয়নি" else "No backup yet"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = if (lastBackup > 0L) formatFull(lastBackup)
                                    else (if (bn) "তথ্য নিরাপদ রাখতে একটি JSON কপি সংরক্ষণ করুন।" else "Export a local JSON copy to protect your records."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                        }
                    }

                    // Google Drive Share Card
                    LayeredCard(
                        onClick = {
                            haptic()
                            NotificationPreferences.markBackupStarted(context)
                            runCatching {
                                val openedDrive = shareBackupToDrive(context, vm.backup())
                                vm.markBackup()
                                lastBackup = vm.lastBackup()
                                if (!openedDrive) toast(if (bn) "Google Drive পাওয়া যায়নি। অন্য অ্যাপ বেছে নিন।" else "Google Drive app not found. Choose another app.")
                            }.onFailure {
                                NotificationPreferences.clearInterruptedBackup(context)
                                toast(if (bn) "ব্যাকআপ তৈরি করা যায়নি" else "Could not create backup")
                            }
                        },
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlossIconTile(icon = HishabIcons.Upload, containerColor = c.brandSoft, tint = c.brand)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (bn) "Google Drive-এ ব্যাকআপ" else "Backup to Google Drive", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    SemanticPill(if (bn) "প্রস্তাবিত" else "Best", c.brandSoft, c.brand)
                                }
                                Text(if (bn) "Drive-এ ফোল্ডার বেছে Save করুন।" else "Opens Google Drive to save your JSON copy.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            Icon(HishabIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Manual Backup & Export Group
                    SettingsGroup(if (bn) "ফাইল অপারেশন" else "MANUAL FILES") {
                        SettingsRow(
                            icon = HishabIcons.Download,
                            title = if (bn) "JSON ব্যাকআপ এক্সপোর্ট" else "Export Backup (JSON)",
                            subtitle = if (bn) "যাচাইকৃত কপি ফোনে সংরক্ষণ করুন" else "Save a verified local backup file",
                            onClick = { haptic(); createJson.launch("HishabLedger_Backup.json") }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.Upload,
                            title = if (bn) "ব্যাকআপ রিস্টোর (ইমপোর্ট)" else "Import / Restore Backup",
                            subtitle = if (bn) "Merge অথবা Replace মোডে ফিরিয়ে আনুন" else "Supports Merge & Replace modes",
                            onClick = { haptic(); openJson.launch(arrayOf("application/json", "text/plain")) }
                        )
                        SettingsDivider()
                        SettingsRow(
                            icon = HishabIcons.TableCsv,
                            title = if (bn) "CSV এক্সপোর্ট" else "Export All as CSV",
                            subtitle = if (bn) "স্প্রেডশিটের জন্য সব লেনদেন" else "Spreadsheet-ready transaction export",
                            onClick = { haptic(); createCsv.launch("HishabLedger_Transactions.csv") }
                        )
                    }

                    // Optional Automatic Local Backup (SAF)
                    SettingsGroup(if (bn) "স্বয়ংক্রিয় লোকাল ব্যাকআপ (ঐচ্ছিক)" else "AUTOMATIC LOCAL BACKUP (OPTIONAL)") {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlossIconTile(icon = HishabIcons.FolderBackup, containerColor = c.champagneSoft, tint = c.champagne)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(if (bn) "স্বয়ংক্রিয় লোকাল ব্যাকআপ" else "Auto local backup", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Text(
                                        if (bn) "আপনার বাছাই করা ফোল্ডারে সর্বশেষ ৫টি যাচাইকৃত JSON কপি রাখবে (ইন্টারনেট লাগে না)।"
                                        else "Keeps the newest 5 verified JSON backups in a folder you pick. Never leaves your phone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary
                                    )
                                }
                                Switch(
                                    checked = autoBackupEnabled && hasFolderAccess,
                                    onCheckedChange = { want ->
                                        haptic()
                                        if (want && !hasFolderAccess) {
                                            pickAutoBackupFolder.launch(null)
                                        } else {
                                            autoBackupEnabled = want
                                            NotificationPreferences.setAutoBackupEnabled(context, want)
                                            if (want) LedgerWorkScheduler.ensureScheduled(context)
                                        }
                                    }
                                )
                            }

                            if (autoBackupStatus == "permission_lost") {
                                SemanticPill(if (bn) "ফোল্ডারের অনুমতি পুনরায় দিন" else "Folder access expired — re-select folder", c.errorContainer, c.error, icon = HishabIcons.Warning)
                            } else if (lastAutoBackupAt > 0L) {
                                Text(
                                    text = (if (bn) "সর্বশেষ অটো ব্যাকআপ: " else "Last auto-backup: ") + formatFull(lastAutoBackupAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HishabSecondaryButton(
                                    text = if (hasFolderAccess) (if (bn) "ফোল্ডার বদলান" else "Change folder") else (if (bn) "ফোল্ডার বাছাই" else "Choose folder"),
                                    onClick = { pickAutoBackupFolder.launch(null) },
                                    height = 44.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasFolderAccess) {
                                    HishabPrimaryButton(
                                        text = if (autoBackupRunning) "..." else (if (bn) "এখনই সেভ" else "Run now"),
                                        enabled = !autoBackupRunning,
                                        height = 44.dp,
                                        onClick = {
                                            autoBackupRunning = true
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) { AutoBackupManager.performBackup(context, force = true) }
                                                autoBackupRunning = false
                                                hasFolderAccess = AutoBackupManager.hasValidFolderAccess(context)
                                                autoBackupStatus = NotificationPreferences.lastAutoBackupStatus(context)
                                                lastAutoBackupAt = NotificationPreferences.lastAutoBackupAt(context)
                                                lastBackup = vm.lastBackup()
                                                when (res) {
                                                    is AutoBackupManager.Result.Success -> toast(if (bn) "ব্যাকআপ সংরক্ষিত: ${res.fileName}" else "Saved ${res.fileName}")
                                                    is AutoBackupManager.Result.PermissionLost -> toast(if (bn) "ফোল্ডারের অনুমতি শেষ হয়েছে।" else "Folder permission lost. Choose again.")
                                                    else -> toast(if (bn) "অটো ব্যাকআপ ব্যর্থ হয়েছে।" else "Auto-backup could not write file.")
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                            }
                        }
                    }
                }

                "notifications" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!hasNotifPerm) {
                        LayeredCard(
                            containerColor = c.warningContainer,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(15.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlossIconTile(icon = HishabIcons.Bell, containerColor = c.surface.copy(alpha = 0.85f), tint = c.warning)
                                    Column(Modifier.weight(1f)) {
                                        Text(if (bn) "নোটিফিকেশন অনুমতি বন্ধ" else "Notification permission off", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                        Text(
                                            if (bn) "রিমাইন্ডার পেতে অনুমতি দিন। অনুমতি না দিলেও অ্যাপ স্বাভাবিক চলবে।"
                                            else "Allow local notifications for backup reminders. The app works completely without them.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary
                                        )
                                    }
                                }
                                HishabPrimaryButton(
                                    text = if (bn) "অনুমতি দিন" else "Allow notifications",
                                    height = 44.dp,
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    SettingsGroup(if (bn) "স্থানীয় রিমাইন্ডার" else "LOCAL REMINDERS") {
                        SettingsSwitchRow(
                            icon = HishabIcons.Bell,
                            title = if (bn) "সব নোটিফিকেশন" else "Enable local notifications",
                            subtitle = if (bn) "ইন্টারনেট ছাড়াই ডিভাইসে কাজ করে" else "Runs offline on your device only",
                            checked = notifMaster,
                            onCheckedChange = { on ->
                                haptic()
                                if (on && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notifMaster = on
                                    NotificationPreferences.setNotificationsEnabled(context, on)
                                    if (on) LedgerWorkScheduler.ensureScheduled(context)
                                }
                            }
                        )
                        if (notifMaster) {
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = HishabIcons.Backup,
                                title = if (bn) "স্মার্ট ব্যাকআপ রিমাইন্ডার" else "Smart backup reminders",
                                subtitle = if (bn) "ডেটা পুরোনো হলে বা নতুন পরিবর্তন জমলে জানাবে" else "Gently nudges when your backup is outdated",
                                checked = backupReminders,
                                onCheckedChange = {
                                    haptic()
                                    backupReminders = it
                                    NotificationPreferences.setBackupRemindersEnabled(context, it)
                                }
                            )
                        }
                    }

                    if (notifMaster && backupReminders) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (bn) "রিমাইন্ডার বিরতি" else "REMINDER FREQUENCY",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textMuted,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 7, 14, 30).forEach { d ->
                                    val selected = backupFreqDays == d
                                    val shape = RoundedCornerShape(14.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .background(if (selected) (if (c.isDark) c.brandStrong else c.brand) else c.surface)
                                            .border(0.75.dp, if (selected) Color.Transparent else c.hairline, shape)
                                            .clickable {
                                                haptic()
                                                backupFreqDays = d
                                                NotificationPreferences.setBackupFrequencyDays(context, d)
                                            }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (bn) "${localizedNumber(d)} দিন" else "${d}d",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) c.onBrandSolid else c.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (notifMaster) {
                        SettingsGroup(if (bn) "ঐচ্ছিক সারাংশ ও নীরব সময়" else "SUMMARIES & QUIET HOURS") {
                            SettingsSwitchRow(
                                icon = HishabIcons.Reports,
                                title = if (bn) "সাপ্তাহিক সারাংশ" else "Weekly summary",
                                subtitle = if (bn) "সপ্তাহে লেনদেন থাকলে মোট হিসাব জানাবে" else "Opt-in digest when weekly activity exists",
                                checked = weeklySummary,
                                onCheckedChange = {
                                    haptic()
                                    weeklySummary = it
                                    NotificationPreferences.setWeeklySummaryEnabled(context, it)
                                }
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = HishabIcons.Calendar,
                                title = if (bn) "মাসিক সারাংশ" else "Monthly summary",
                                subtitle = if (bn) "মাসে লেনদেন থাকলে মোট বাকি ও পেমেন্ট জানাবে" else "Opt-in monthly overview of real activity",
                                checked = monthlySummary,
                                onCheckedChange = {
                                    haptic()
                                    monthlySummary = it
                                    NotificationPreferences.setMonthlySummaryEnabled(context, it)
                                }
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = HishabIcons.Moon,
                                title = if (bn) "নীরব সময় (রাত ১০টা – সকাল ৮টা)" else "Quiet hours (10 PM – 8 AM)",
                                subtitle = if (bn) "রাতের বেলায় কোনো রিমাইন্ডার দেখাবে না" else "Suppresses local reminders overnight",
                                checked = quietHours,
                                onCheckedChange = {
                                    haptic()
                                    quietHours = it
                                    NotificationPreferences.setQuietHoursEnabled(context, it)
                                }
                            )
                        }
                    }

                    Text(
                        text = if (bn) "অ্যান্ড্রয়েড ব্যাটারি সেভিংয়ের কারণে ব্যাকগ্রাউন্ড রিমাইন্ডার আনুমানিক সময়ে আসে। অ্যাপ Force Stop করলে পুনরায় না খোলা পর্যন্ত রিমাইন্ডার স্থগিত থাকে।"
                        else "Periodic local checks run opportunistically via Android WorkManager to save battery, so timing is approximate. If the app is force-stopped, checks resume next time you open it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                "lock" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsGroup(if (bn) "নিরাপত্তা" else "PROTECTION") {
                        SettingsSwitchRow(
                            icon = HishabIcons.Lock,
                            title = if (bn) "PIN দিয়ে অ্যাপ লক" else "Require PIN to open",
                            subtitle = if (lockEnabled) (if (bn) "অ্যাপ লক চালু আছে" else "Enabled on this device") else (if (bn) "চালু করলে আপনার হিসাব সুরক্ষিত থাকবে" else "Off by default"),
                            checked = lockEnabled,
                            onCheckedChange = { checked ->
                                haptic()
                                if (checked) showSetPin = true else showDisableConfirm = true
                            }
                        )
                        if (lockEnabled && SecurityStore.canUseBiometric(context)) {
                            var bioEnabled by remember { mutableStateOf(SecurityStore.isBiometricEnabled(context)) }
                            SettingsDivider()
                            SettingsSwitchRow(
                                icon = HishabIcons.Fingerprint,
                                title = if (bn) "ফিঙ্গারপ্রিন্ট / ফেস আনলক" else "Biometric unlock",
                                subtitle = if (bn) "দ্রুত আনলক করতে ব্যবহার করুন" else "Use device fingerprint or face",
                                checked = bioEnabled,
                                onCheckedChange = {
                                    haptic()
                                    bioEnabled = it
                                    SecurityStore.setBiometricEnabled(context, it)
                                }
                            )
                        }
                    }

                    if (lockEnabled) {
                        var timeoutMs by remember { mutableLongStateOf(SecurityStore.lockTimeoutMs(context)) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr("LOCK AFTER BACKGROUND", "কতক্ষণ পরে আবার PIN চাইবে"),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textMuted,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                            listOf(
                                0L to tr("Immediately", "সাথে সাথে"),
                                30_000L to tr("30 seconds", "৩০ সেকেন্ড"),
                                60_000L to tr("1 minute", "১ মিনিট"),
                                300_000L to tr("5 minutes", "৫ মিনিট")
                            ).forEach { (ms, label) ->
                                SettingsChoiceCard(label, "", timeoutMs == ms) {
                                    haptic(); timeoutMs = ms; SecurityStore.setLockTimeoutMs(context, ms)
                                }
                            }
                        }
                        HishabSecondaryButton(
                            text = if (bn) "PIN পরিবর্তন করুন" else "Change PIN",
                            icon = HishabIcons.Lock,
                            onClick = { showSetPin = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                "faq" -> {
                    val faqItems = listOf(
                        R.string.faq_q1 to R.string.faq_a1,
                        R.string.faq_q2 to R.string.faq_a2,
                        R.string.faq_q3 to R.string.faq_a3,
                        R.string.faq_q4 to R.string.faq_a4,
                        R.string.faq_q5 to R.string.faq_a5,
                        R.string.faq_q6 to R.string.faq_a6,
                        R.string.faq_q7 to R.string.faq_a7,
                        R.string.faq_q8 to R.string.faq_a8,
                        R.string.faq_q9 to R.string.faq_a9,
                        R.string.faq_q10 to R.string.faq_a10,
                        R.string.faq_q11 to R.string.faq_a11,
                        R.string.faq_q12 to R.string.faq_a12,
                        R.string.faq_q13 to R.string.faq_a13,
                        R.string.faq_q14 to R.string.faq_a14
                    )
                    var expandedIndex by remember { mutableStateOf<Int?>(0) }
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = appString(R.string.faq_header_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        faqItems.forEachIndexed { idx, (qRes, aRes) ->
                            FaqAccordionCard(
                                question = appString(qRes),
                                answer = appString(aRes),
                                expanded = expandedIndex == idx,
                                onToggle = {
                                    haptic()
                                    expandedIndex = if (expandedIndex == idx) null else idx
                                }
                            )
                        }
                    }
                }

                "about" -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = bottomPad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HishabBrandMark(size = 92.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(appString(R.string.about_app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = c.textPrimary)
                        Text(appString(R.string.about_subtitle), style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                    }
                    SemanticPill(text = "$APP_VERSION ($APP_VERSION_CODE)", containerColor = c.brandSoft, contentColor = c.brand)

                    LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Text(
                            text = appString(R.string.about_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary
                        )
                    }

                    LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlossIconTile(icon = HishabIcons.Shield, size = 36.dp, iconSize = 18.dp, cornerRadius = 11.dp)
                                Text(appString(R.string.about_privacy_title), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            }
                            Text(
                                text = appString(R.string.about_privacy_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }

                    LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(appString(R.string.about_from_label), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text(appString(R.string.about_company_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(appString(R.string.about_copyright), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                    }

                    HishabPrimaryButton(
                        text = appString(R.string.about_feedback),
                        icon = HishabIcons.Feedback,
                        onClick = {
                            if (!openFeedbackPage(context)) toast(if (bn) "ব্রাউজার খোলা যায়নি" else "Could not open the browser")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (importPreview != null && importJson != null) {
        AlertDialog(
            onDismissRequest = { importPreview = null; importJson = null },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (bn) "ব্যাকআপ রিস্টোর" else "Restore Backup", color = c.textPrimary) },
            text = { Text("$importPreview\n\n${if (bn) "কীভাবে রিস্টোর করবেন বেছে নিন।" else "Merge keeps existing accounts and adds missing ones. Replace overwrites current data."}", color = c.textSecondary) },
            confirmButton = {
                TextButton({
                    runCatching { vm.restore(importJson!!, true); toast(if (bn) "ব্যাকআপ রিস্টোর হয়েছে" else "Backup replaced") }
                        .onFailure { toast(if (bn) "রিস্টোর ব্যর্থ হয়েছে" else "Restore failed") }
                    importPreview = null; importJson = null
                }) { Text(if (bn) "Replace" else "Replace", color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Row {
                    TextButton({
                        runCatching { vm.restore(importJson!!, false); toast(if (bn) "ব্যাকআপ মার্জ হয়েছে" else "Backup merged") }
                            .onFailure { toast(if (bn) "মার্জ ব্যর্থ হয়েছে" else "Merge failed") }
                        importPreview = null; importJson = null
                    }) { Text("Merge", color = c.brand, fontWeight = FontWeight.SemiBold) }
                    TextButton({ importPreview = null; importJson = null }) { Text(if (bn) "বাতিল" else "Cancel", color = c.textSecondary) }
                }
            }
        )
    }

    if (showSetPin) {
        SetPinDialog(
            onDismiss = { showSetPin = false },
            onConfirm = { newPin ->
                SecurityStore.setPin(context, newPin)
                lockEnabled = true
                showSetPin = false
                toast(if (bn) "অ্যাপ লক চালু হয়েছে" else "App lock enabled")
            }
        )
    }

    if (showDisableConfirm) {
        AlertDialog(
            onDismissRequest = { showDisableConfirm = false },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (bn) "অ্যাপ লক বন্ধ করবেন?" else "Turn off app lock?", color = c.textPrimary) },
            text = { Text(if (bn) "PIN ছাড়াই যে কেউ আপনার হিসাব দেখতে পারবে।" else "Anyone opening Hishab Ledger will be able to view your records without a PIN.", color = c.textSecondary) },
            confirmButton = {
                TextButton({
                    SecurityStore.disableLock(context)
                    lockEnabled = false
                    showDisableConfirm = false
                    toast(if (bn) "অ্যাপ লক বন্ধ হয়েছে" else "App lock disabled")
                }) { Text(if (bn) "বন্ধ করুন" else "Turn off", color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton({ showDisableConfirm = false }) { Text(if (bn) "বাতিল" else "Cancel", color = c.textSecondary) } }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = HishabThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(vertical = 4.dp), content = content)
    }
}

@Composable
private fun SettingsDivider() {
    val c = HishabThemeTokens.colors
    HorizontalDivider(modifier = Modifier.padding(start = 68.dp, end = 16.dp), thickness = 0.6.dp, color = c.hairline)
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailingBadge: String? = null
) {
    val c = HishabThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlossIconTile(icon = icon, size = 40.dp, iconSize = 19.dp, cornerRadius = 13.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingBadge != null) {
            SemanticPill(trailingBadge, c.champagneSoft, c.champagneText)
        }
        Icon(HishabIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = HishabThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlossIconTile(icon = icon, size = 40.dp, iconSize = 19.dp, cornerRadius = 13.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsChoiceCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val c = HishabThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) c.brandSoft else c.surface,
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.dp else 0.75.dp, if (selected) c.brand else c.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            if (selected) Icon(HishabIcons.CheckCircle, null, tint = c.brand, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun FaqAccordionCard(
    question: String,
    answer: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val c = HishabThemeTokens.colors
    val rotation by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (rememberReducedMotion()) androidx.compose.animation.core.snap() else HishabMotion.tweenFluid(200),
        label = "faq_chevron"
    )
    LayeredCard(
        onClick = onToggle,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = question,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (expanded) c.brand else c.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = HishabIcons.ChevronRight,
                contentDescription = if (expanded) tr("Collapse", "বন্ধ করুন") else tr("Expand", "খুলুন"),
                tint = if (expanded) c.brand else c.textMuted,
                modifier = Modifier.size(18.dp).graphicsLayer(rotationZ = rotation)
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandVertically(HishabMotion.tweenFluid(220)) + fadeIn(HishabMotion.tweenFluid(180)),
            exit = androidx.compose.animation.shrinkVertically(HishabMotion.tweenFluid(180)) + fadeOut(HishabMotion.tweenFluid(140))
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = c.hairline, thickness = 0.6.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            }
        }
    }
}

