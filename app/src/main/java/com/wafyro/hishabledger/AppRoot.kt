package com.wafyro.hishabledger

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

/**
 * Branded opening splash screen in the active Warm Ivory / Deep Charcoal theme.
 * Displays the Hishab Ledger geometric mark, app name, and exact wording:
 * From
 * Wafyro Software
 */
@Composable
fun SplashContent() {
    val c = HishabThemeTokens.colors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .systemBarsPadding()
    ) {
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(420, easing = HishabMotion.EaseFluid)) +
                scaleIn(initialScale = 0.90f, animationSpec = tween(500, easing = HishabMotion.EaseFluid))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HishabBrandMark(size = 96.dp)
                Text(
                    text = "Hishab Ledger",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
            }
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp),
            enter = fadeIn(tween(450, delayMillis = 120, easing = HishabMotion.EaseFluid)) +
                slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(450, delayMillis = 120, easing = HishabMotion.EaseFluid))
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "From",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "Wafyro Software",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textSecondary,
                    letterSpacing = 0.3.sp
                )
            }
        }
    }
}

@Composable
fun HishabApp() {
    val context = LocalContext.current
    val c = HishabThemeTokens.colors
    LaunchedEffect(Unit) { AppLanguage.load(context) }

    // Concise, elegant splash (~850ms total — no artificial long delay)
    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(850)
            showSplash = false
        }
    }
    if (showSplash) {
        SplashContent()
        return
    }

    val vm: HishabViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : ViewModel> create(c: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return HishabViewModel(context.applicationContext) as T
        }
    })

    if (LockGate.locked) {
        LockScreen(
            onUnlocked = { LockGate.unlock() },
            onResetData = {
                vm.wipeAllData()
                SecurityStore.disableLock(context)
                LockGate.unlock()
            }
        )
        return
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var settingsSubPage by rememberSaveable { mutableStateOf("main") }
    var shop by remember { mutableStateOf<Shop?>(null) }
    var recentlyDeleted by remember { mutableStateOf(false) }
    var addShop by remember { mutableStateOf(false) }
    var editShop by remember { mutableStateOf<Shop?>(null) }
    var quickTxPicker by remember { mutableStateOf<TxType?>(null) }
    var quickAddInShop by remember { mutableStateOf<TxType?>(null) }
    var undoTx by remember { mutableStateOf<Tx?>(null) }
    var showGuide by remember { mutableStateOf(!OnboardingStore.isSeen(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackState = remember { SnackbarHostState() }
    val recoveryImportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Could not open backup file.")
            val (sCount, tCount) = vm.restore(json, replace = true)
            message = tr("Recovered $sCount accounts and $tCount entries.", "${localizedNumber(sCount)}টি হিসাব ও ${localizedNumber(tCount)}টি এন্ট্রি পুনরুদ্ধার হয়েছে।")
        }.onFailure { err ->
            message = err.message ?: tr("Backup validation failed. Original file was kept untouched.", "ব্যাকআপ যাচাই ব্যর্থ হয়েছে। মূল ফাইল অক্ষত আছে।")
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackState.showSnackbar(it)
            message = null
        }
    }
    LaunchedEffect(vm.saveFailed) {
        if (vm.saveFailed) {
            val label = vm.saveErrorMessage ?: tr("Could not save your data. Free up storage and retry.", "ডেটা সংরক্ষণ করা যায়নি। জায়গা খালি করে আবার চেষ্টা করুন।")
            val result = snackState.showSnackbar(
                message = label,
                actionLabel = if (vm.storageIssue == null) tr("Retry", "পুনরায় চেষ্টা") else null,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed && vm.storageIssue == null) {
                vm.retrySave()
            } else {
                vm.saveFailed = false
            }
        }
    }

    val storageIssue = vm.storageIssue
    if (storageIssue != null) {
        StorageRecoveryScreen(
            issue = storageIssue,
            onRetryRead = { vm.reload() },
            onRecoverLastGood = {
                if (vm.recoverFromLastKnownGood()) {
                    message = tr("Recovered from last valid local copy.", "সর্বশেষ নিরাপদ কপি থেকে পুনরুদ্ধার হয়েছে।")
                } else {
                    message = tr("No valid local recovery snapshot found.", "কোনো নিরাপদ লোকাল কপি পাওয়া যায়নি।")
                }
            },
            onRestoreBackup = { recoveryImportLauncher.launch(arrayOf("application/json", "text/plain")) }
        )
        return
    }

    // Handle local notification "Open Backup" deep link
    val pendingOpenBackup = ShortcutRouter.pendingOpenBackup
    LaunchedEffect(pendingOpenBackup) {
        if (pendingOpenBackup) {
            ShortcutRouter.pendingOpenBackup = false
            shop = null
            recentlyDeleted = false
            currentTab = MainTab.SETTINGS
            settingsSubPage = "backup"
        }
    }

    // Handle launcher shortcut ("Add Due" / "Add Payment")
    val pendingQuick = ShortcutRouter.pending
    LaunchedEffect(pendingQuick) {
        if (pendingQuick != null) {
            if (vm.activeShops.isEmpty()) {
                message = tr("Create an account first", "আগে একটি হিসাব খুলুন")
                addShop = true
            } else {
                quickTxPicker = pendingQuick
            }
            ShortcutRouter.pending = null
        }
    }

    BackHandler(enabled = editShop != null || addShop || recentlyDeleted || shop != null || currentTab != MainTab.HOME) {
        when {
            editShop != null -> editShop = null
            addShop -> addShop = false
            recentlyDeleted -> recentlyDeleted = false
            shop != null -> shop = null
            currentTab == MainTab.SETTINGS && settingsSubPage != "main" -> settingsSubPage = "main"
            else -> currentTab = MainTab.HOME
        }
    }

    if (showGuide) {
        OnboardingScreen(onFinish = {
            OnboardingStore.markSeen(context)
            showGuide = false
        })
        return
    }

    val showBottomBar = shop == null && !recentlyDeleted && !addShop && editShop == null

    Box(modifier = Modifier.fillMaxSize().background(c.background)) {
        Scaffold(
            containerColor = c.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackState,
                    modifier = Modifier.padding(bottom = if (showBottomBar) 88.dp else 12.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = if (c.isDark) c.surfaceElevated else c.textPrimary,
                        contentColor = if (c.isDark) c.textPrimary else c.background,
                        actionColor = if (c.isDark) c.brand else c.champagneSoft
                    )
                }
            }
        ) { outer ->
            val destination = when {
                recentlyDeleted -> "recently_deleted"
                shop != null -> "shop:${shop!!.id}"
                else -> "tab:${currentTab.route}"
            }

            Box(
                modifier = if (addShop || editShop != null) Modifier.fillMaxSize()
                else Modifier.fillMaxSize().padding(outer)
            ) {
                val navBottomPad = PaddingValues(bottom = if (showBottomBar) 92.dp else 0.dp)
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        fadeIn(HishabMotion.tweenFluid(220)) togetherWith fadeOut(HishabMotion.tweenFluid(160))
                    },
                    label = "root_nav"
                ) { target ->
                    when {
                        target == "recently_deleted" -> RecentlyDeletedScreen(
                            vm = vm,
                            back = { recentlyDeleted = false },
                            toast = { message = it }
                        )
                        target.startsWith("shop:") && shop != null -> ShopScreen(
                            vm = vm,
                            shop = vm.shops.firstOrNull { it.id == shop!!.id } ?: shop!!,
                            back = { shop = null },
                            onDeleted = { deleted -> undoTx = deleted },
                            toast = { message = it },
                            onEdit = { editShop = vm.shops.firstOrNull { it.id == shop!!.id } ?: shop },
                            quickAdd = quickAddInShop,
                            onQuickAddHandled = { quickAddInShop = null }
                        )
                        else -> when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                vm = vm,
                                openShop = { shop = it },
                                onAddAccount = { addShop = true },
                                onQuickTx = { type ->
                                    if (vm.activeShops.isEmpty()) {
                                        message = tr("Create an account first", "আগে একটি হিসাব খুলুন")
                                        addShop = true
                                    } else {
                                        quickTxPicker = type
                                    }
                                },
                                onOpenAccounts = { currentTab = MainTab.ACCOUNTS },
                                onOpenReports = { currentTab = MainTab.REPORTS },
                                onOpenBackup = {
                                    currentTab = MainTab.SETTINGS
                                    settingsSubPage = "backup"
                                },
                                contentPadding = navBottomPad
                            )
                            MainTab.ACCOUNTS -> AccountsScreen(
                                vm = vm,
                                openShop = { shop = it },
                                onAddAccount = { addShop = true },
                                contentPadding = navBottomPad
                            )
                            MainTab.REPORTS -> ReportsScreen(
                                vm = vm,
                                openShop = { shop = it },
                                contentPadding = navBottomPad
                            )
                            MainTab.SETTINGS -> SettingsScreen(
                                vm = vm,
                                toast = { message = it },
                                openRecentlyDeleted = { recentlyDeleted = true },
                                openGuide = { showGuide = true },
                                initialPage = settingsSubPage,
                                onPageChanged = { settingsSubPage = it },
                                contentPadding = navBottomPad
                            )
                        }
                    }
                }
            }
        }

        // Custom Floating Translucent Bottom Navigation Bar
        AnimatedVisibility(
            visible = showBottomBar,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(HishabMotion.tweenFluid(220)) + slideInVertically { it / 2 },
            exit = fadeOut(HishabMotion.tweenFluid(160)) + slideOutVertically { it / 2 }
        ) {
            FloatingGlassNavBar(
                current = currentTab,
                onSelect = { tab ->
                    if (tab == MainTab.SETTINGS && currentTab != MainTab.SETTINGS) {
                        settingsSubPage = "main"
                    }
                    currentTab = tab
                },
                onQuickAdd = { addShop = true }
            )
        }
    }

    // Undo deleted transaction snackbar
    if (undoTx != null) {
        LaunchedEffect(undoTx) {
            val deleted = undoTx
            if (deleted != null) {
                val result = snackState.showSnackbar(
                    tr("Transaction deleted", "লেনদেন মুছে ফেলা হয়েছে"),
                    tr("Undo", "ফিরিয়ে আনুন"),
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    vm.restoreTx(deleted.id)
                    snackState.showSnackbar(tr("Transaction restored", "লেনদেন ফিরে এসেছে"), duration = SnackbarDuration.Short)
                }
            }
            undoTx = null
        }
    }

    // Account Picker for Quick Add Due / Payment (from Dashboard or App Shortcut)
    quickTxPicker?.let { type ->
        if (vm.activeShops.isNotEmpty() && !addShop && editShop == null) {
            QuickAccountPicker(
                vm = vm,
                type = type,
                onDismiss = { quickTxPicker = null },
                onPick = { picked ->
                    quickTxPicker = null
                    recentlyDeleted = false
                    shop = picked
                    quickAddInShop = type
                }
            )
        }
    }

    // Edit Account sheet
    editShop?.let { target ->
        AddShopDialog(
            onDismiss = { editShop = null },
            editing = target,
            similar = { n, p -> vm.findSimilar(n, p, excludeId = target.id) },
            balanceOf = { vm.balance(it) },
            onOpenExisting = { picked -> editShop = null; shop = picked },
            onSave = { n, p, a, _, t ->
                vm.updateShop(target.id, n, p, a, t)
                editShop = null
                message = tr("Account updated", "হিসাব আপডেট হয়েছে")
            }
        )
    }

    // Add Account sheet
    if (addShop) {
        AddShopDialog(
            onDismiss = { addShop = false },
            similar = { n, p -> vm.findSimilar(n, p) },
            balanceOf = { vm.balance(it) },
            onOpenExisting = { picked -> addShop = false; shop = picked },
            onSave = { n, p, a, o, t ->
                vm.addShop(n, p, a, o, t)
                addShop = false
                message = tr("Account added", "হিসাব যোগ হয়েছে")
            }
        )
    }
}

@Composable
private fun QuickAccountPicker(vm: HishabViewModel, type: TxType, onDismiss: () -> Unit, onPick: (Shop) -> Unit) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    var query by remember { mutableStateOf("") }
    val list = vm.activeShops
        .filter { it.name.contains(query, true) || it.phone.contains(query, true) }
        .sortedBy { it.name.lowercase() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (type == TxType.PAYMENT) (if (bn) "পেমেন্ট যোগ করুন" else "Add Payment")
                else (if (bn) "বাকি যোগ করুন" else "Add Due"),
                color = c.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (bn) "কোন হিসাবে যোগ করবেন?" else "Select an account",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                if (vm.activeShops.size > 4) {
                    OutlinedTextField(
                        query, { query = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text(if (bn) "খুঁজুন..." else "Search...") },
                        leadingIcon = { Icon(HishabIcons.Search, null, tint = c.textMuted, modifier = Modifier.size(18.dp)) }
                    )
                }
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    list.forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(s) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlossIconTile(
                                icon = if (s.type == PartyType.PERSON) HishabIcons.Person else HishabIcons.Shop,
                                size = 38.dp,
                                iconSize = 18.dp,
                                cornerRadius = 12.dp
                            )
                            Column(Modifier.weight(1f)) {
                                Text(s.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = c.textPrimary)
                                Text(money(vm.balance(s.id)), style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = c.textSecondary)
                            }
                            Icon(HishabIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(if (bn) "বাতিল" else "Cancel", color = c.textSecondary) } }
    )
}

/**
 * Non-destructive recovery view shown ONLY when the saved database file is corrupted,
 * unreadable, or uses an unsupported newer schema version. Never overwrites the original file.
 */
@Composable
private fun StorageRecoveryScreen(
    issue: StorageReadResult,
    onRetryRead: () -> Unit,
    onRecoverLastGood: () -> Unit,
    onRestoreBackup: () -> Unit
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val detail = when (issue) {
        is StorageReadResult.Corrupted -> issue.reason
        is StorageReadResult.UnsupportedVersion -> issue.reason
        is StorageReadResult.IoError -> issue.reason
        else -> ""
    }
    Box(
        modifier = Modifier.fillMaxSize().background(c.background).systemBarsPadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(22.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlossIconTile(icon = HishabIcons.Warning, size = 48.dp, iconSize = 24.dp, containerColor = c.warningContainer, tint = c.warning)
                Text(
                    text = if (bn) "ডেটাবেস পুনরুদ্ধার প্রয়োজন" else "Ledger recovery needed",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                Text(
                    text = if (bn) {
                        "নিরাপত্তার জন্য আপনার মূল ফাইলটি অক্ষত রাখা হয়েছে এবং স্বয়ংক্রিয়ভাবে ওভাররাইট করা হয়নি।"
                    } else {
                        "To protect your financial records, your original file has been preserved untouched and writes are paused."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                if (detail.isNotBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
                Spacer(Modifier.height(4.dp))
                HishabPrimaryButton(
                    text = if (bn) "ব্যাকআপ থেকে রিস্টোর করুন" else "Restore from backup",
                    icon = HishabIcons.Upload,
                    onClick = onRestoreBackup,
                    modifier = Modifier.fillMaxWidth()
                )
                HishabSecondaryButton(
                    text = if (bn) "সর্বশেষ নিরাপদ কপি চেষ্টা করুন" else "Try last valid snapshot",
                    icon = HishabIcons.Restore,
                    onClick = onRecoverLastGood,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = onRetryRead, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (bn) "আবার পড়ার চেষ্টা করুন" else "Retry reading file", color = c.brand)
                }
            }
        }
    }
}
