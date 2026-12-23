package com.wafyro.hishabledger

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Account Details & Transaction Ledger timeline screen.
 * Supports viewing balance, adding due/payment, editing & deleting transactions,
 * sharing text statements, exporting CSV & PDF, and phone/copy actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    vm: HishabViewModel,
    shop: Shop,
    back: () -> Unit,
    onDeleted: (Tx) -> Unit,
    toast: (String) -> Unit,
    onEdit: () -> Unit = {},
    quickAdd: TxType? = null,
    onQuickAddHandled: () -> Unit = {}
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    val context = LocalContext.current

    var addDialog by remember { mutableStateOf<TxType?>(null) }
    var deleteTx by remember { mutableStateOf<Tx?>(null) }
    var deleteShop by remember { mutableStateOf(false) }
    var showSummary by remember { mutableStateOf(false) }
    var shareStatement by remember { mutableStateOf(false) }
    var showPhoneActions by remember { mutableStateOf(false) }

    LaunchedEffect(quickAdd) {
        if (quickAdd != null) {
            addDialog = quickAdd
            onQuickAddHandled()
        }
    }
    BackHandler(enabled = addDialog != null) {
        addDialog = null
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(vm.csv(shop.id).toByteArray(Charsets.UTF_8)) }
                ?: error("Could not open CSV destination")
            toast(if (bn) "CSV এক্সপোর্ট হয়েছে" else "Shop CSV exported")
        }.onFailure { toast(if (bn) "CSV এক্সপোর্ট করা যায়নি" else "Could not export CSV") }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(buildShopPdf(vm, shop)) }
                ?: error("Could not open PDF destination")
            toast(if (bn) "PDF স্টেটমেন্ট এক্সপোর্ট হয়েছে" else "PDF statement exported")
        }.onFailure { toast(if (bn) "PDF তৈরি করা যায়নি" else "Could not export PDF") }
    }

    val balance = vm.balance(shop.id)
    val totalDueAdded = vm.totalDueAdded(shop.id)
    val totalPaid = vm.totalPaid(shop.id)
    val history = remember(vm.txs, shop.id) {
        vm.activeTxs(shop.id).sortedWith(compareByDescending<Tx> { it.transactionDate }.thenByDescending { it.timestamp })
    }
    val latestDueId = remember(history) { history.filter { it.type == TxType.DUE }.maxByOrNull { it.transactionDate }?.id }

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopAppBar(
                colors = hishabTopBarColors(),
                title = {
                    Column {
                        Text(shop.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (shop.type == PartyType.PERSON) tr("Person", "ব্যক্তি") else tr("Shop", "দোকান"),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(back) {
                        Icon(HishabIcons.ArrowBack, contentDescription = tr("Back", "ফিরে যান"))
                    }
                },
                actions = {
                    if (shop.phone.isNotBlank()) {
                        IconButton({ haptic(); showPhoneActions = true }) {
                            Icon(HishabIcons.Phone, contentDescription = tr("Phone", "ফোন"), modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton({ haptic(); onEdit() }) {
                        Icon(HishabIcons.Edit, contentDescription = tr("Edit", "এডিট"), modifier = Modifier.size(20.dp))
                    }
                    IconButton({ haptic(); deleteShop = true }) {
                        Icon(HishabIcons.Delete, contentDescription = tr("Delete", "মুছুন"), tint = c.error, modifier = Modifier.size(20.dp))
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Glossy Account Hero Card
            item(key = "hero") {
                HeroLedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                balance < 0L -> if (bn) "অগ্রিম / পাওনা" else "ADVANCE CREDIT"
                                balance == 0L -> if (bn) "পরিশোধিত" else "SETTLED BALANCE"
                                else -> if (bn) "বর্তমান বাকি" else "CURRENT DUE"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = c.heroTextMuted
                        )
                        Surface(
                            onClick = { haptic(); showSummary = true },
                            color = c.heroBadge,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(HishabIcons.Clock, null, tint = c.heroText, modifier = Modifier.size(12.dp))
                                Text(if (bn) "আজকের সারাংশ" else "Today", style = MaterialTheme.typography.labelSmall, color = c.heroText)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedMoneyText(
                        value = kotlin.math.abs(balance),
                        style = MaterialTheme.typography.displaySmall,
                        color = c.heroText
                    )
                    if (shop.phone.isNotBlank() || shop.address.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        val meta = listOf(shop.phone, shop.address).filter { it.isNotBlank() }.joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.heroTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = shop.phone.isNotBlank()) { showPhoneActions = true }
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth().height(0.75.dp).background(Color.White.copy(alpha = 0.14f)))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (bn) "মোট বাকি যোগ" else "Total Due Added", style = MaterialTheme.typography.labelSmall, color = c.heroTextMuted)
                            Text(money(totalDueAdded), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = c.heroText, fontWeight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (bn) "মোট পরিশোধ" else "Total Paid", style = MaterialTheme.typography.labelSmall, color = c.heroTextMuted)
                            Text(money(totalPaid), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = c.heroText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Primary Action Buttons: Add Due / Add Payment
            item(key = "actions") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HishabPrimaryButton(
                        text = if (bn) "বাকি যোগ" else "Add Due",
                        icon = HishabIcons.DueArrow,
                        onClick = { haptic(); addDialog = TxType.DUE },
                        containerColor = if (c.isDark) c.dueContainer else c.due,
                        contentColor = if (c.isDark) c.due else Color.White,
                        height = 50.dp,
                        modifier = Modifier.weight(1f)
                    )
                    HishabPrimaryButton(
                        text = if (bn) "পেমেন্ট" else "Add Payment",
                        icon = HishabIcons.PaymentArrow,
                        onClick = { haptic(); addDialog = TxType.PAYMENT },
                        containerColor = if (c.isDark) c.brandStrong else c.brand,
                        contentColor = c.onBrandSolid,
                        height = 50.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Statement Export Chips
            item(key = "exports") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportActionChip(HishabIcons.Share, if (bn) "শেয়ার" else "Share") { haptic(); shareStatement = true }
                    ExportActionChip(HishabIcons.DocumentPdf, "PDF") {
                        haptic()
                        pdfLauncher.launch("HishabLedger_${shop.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}_Statement.pdf")
                    }
                    ExportActionChip(HishabIcons.TableCsv, "CSV") {
                        haptic()
                        csvLauncher.launch("HishabLedger_${shop.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.csv")
                    }
                    ExportActionChip(HishabIcons.Receipt, if (bn) "সারাংশ" else "Summary") { haptic(); showSummary = true }
                }
            }

            // Transaction Timeline Header
            item(key = "timeline_header") {
                SectionHeader(
                    title = if (bn) "লেনদেনের ইতিহাস (${localizedNumber(history.size)})" else "Ledger Timeline (${history.size})",
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp)
                )
            }

            if (history.isEmpty()) {
                item(key = "empty_tx") {
                    LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(8.dp)) {
                        EmptyStateView(
                            icon = HishabIcons.Receipt,
                            title = if (bn) "কোনো লেনদেন নেই" else "No entries yet",
                            subtitle = if (bn) "প্রথম বাকি বা পেমেন্ট যোগ করে হিসাব শুরু করুন।" else "Tap Add Due or Add Payment above to record your first entry."
                        )
                    }
                }
            } else {
                var currentMonth = ""
                history.forEach { t ->
                    val month = formatMonth(t.transactionDate)
                    if (month != currentMonth) {
                        currentMonth = month
                        item(key = "month_$month") {
                            Text(
                                text = month.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.champagneText,
                                modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                    }
                    item(key = t.id) {
                        val isPayment = t.type == TxType.PAYMENT
                        val label = when {
                            t.type == TxType.PAYMENT -> tr("Payment", "পেমেন্ট")
                            t.type == TxType.OPENING_BALANCE -> tr("Previous Due", "আগের বাকি")
                            t.id == latestDueId -> tr("Latest Due", "নতুন বাকি")
                            else -> tr("Due", "বাকি")
                        }
                        LayeredCard(
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Timeline badge
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isPayment) c.paymentContainer else c.dueContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (t.type) {
                                            TxType.PAYMENT -> HishabIcons.PaymentArrow
                                            TxType.OPENING_BALANCE -> HishabIcons.OpeningBalance
                                            TxType.DUE -> HishabIcons.DueArrow
                                        },
                                        contentDescription = label,
                                        tint = if (isPayment) c.payment else c.due,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(label, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                        if (t.id == latestDueId && t.type == TxType.DUE) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(c.due))
                                        }
                                    }
                                    Text(formatDay(t.transactionDate), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                    if (t.note.isNotBlank()) {
                                        Text(t.note, style = MaterialTheme.typography.bodySmall, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(
                                        tr("Entered ", "এন্ট্রি ") + formatFull(t.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isPayment) "−" else "+"}${money(t.amount)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPayment) c.payment else c.due
                                    )
                                    IconButton(onClick = { haptic(); deleteTx = t }, modifier = Modifier.size(36.dp)) {
                                        Icon(HishabIcons.Delete, contentDescription = tr("Delete", "মুছুন"), tint = c.error.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Transaction sheet (saved transactions cannot be edited)
    addDialog?.let { initialType ->
        AddTxDialog(
            type = initialType,
            close = { addDialog = null },
            saveWithType = { chosenType, amount, note, transactionDate ->
                vm.addTx(shop.id, amount, chosenType, note, transactionDate)
                addDialog = null
                toast(if (chosenType == TxType.PAYMENT) tr("Payment added", "পেমেন্ট যোগ হয়েছে") else tr("Due added", "বাকি যোগ হয়েছে"))
            }
        )
    }

    deleteTx?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTx = null },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text(tr("Delete ${if (t.type == TxType.PAYMENT) "payment" else "entry"}?", "এন্ট্রি মুছে ফেলবেন?"), color = c.textPrimary) },
            text = { Text(tr("This moves ${money(t.amount)} to Recently Deleted for 30 days. You can restore it anytime from Settings.", "${money(t.amount)} ৩০ দিনের জন্য সম্প্রতি মুছে ফেলা-তে যাবে। যেকোনো সময় ফিরিয়ে আনতে পারবেন।"), color = c.textSecondary) },
            confirmButton = {
                TextButton({
                    val deleted = vm.softDeleteTx(t.id)
                    deleteTx = null
                    deleted?.let(onDeleted)
                }) { Text(tr("Delete", "মুছুন"), color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton({ deleteTx = null }) { Text(tr("Cancel", "বাতিল"), color = c.textSecondary) } }
        )
    }

    if (deleteShop) {
        AlertDialog(
            onDismissRequest = { deleteShop = false },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text(tr("Delete ${shop.name}?", "${shop.name} মুছবেন?"), color = c.textPrimary) },
            text = { Text(tr("This moves the account to Recently Deleted for 30 days before permanent removal.", "এই হিসাবটি ৩০ দিনের জন্য সম্প্রতি মুছে ফেলা-তে চলে যাবে।"), color = c.textSecondary) },
            confirmButton = {
                TextButton({
                    vm.softDeleteShop(shop.id)
                    deleteShop = false
                    back()
                    toast(tr("Moved to Recently Deleted", "সম্প্রতি মুছে ফেলা-তে সরানো হয়েছে"))
                }) { Text(tr("Delete", "মুছুন"), color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton({ deleteShop = false }) { Text(tr("Cancel", "বাতিল"), color = c.textSecondary) } }
        )
    }

    if (showSummary) SummaryDialog(vm, shop, history) { showSummary = false }
    if (shareStatement) ShareStatementDialog(vm, shop) { shareStatement = false }
    if (showPhoneActions) {
        AlertDialog(
            onDismissRequest = { showPhoneActions = false },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text(shop.phone, color = c.textPrimary) },
            text = { Text(tr("Call or copy this number.", "এই নম্বরে কল করুন বা কপি করুন।"), color = c.textSecondary) },
            confirmButton = {
                TextButton({
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(shop.phone)}"))) }
                    showPhoneActions = false
                }) { Text(tr("Call", "কল"), color = c.brand, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton({
                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clip.setPrimaryClip(android.content.ClipData.newPlainText("Phone", shop.phone))
                    toast(tr("Phone copied", "নম্বর কপি হয়েছে"))
                    showPhoneActions = false
                }) { Text(tr("Copy", "কপি"), color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun ExportActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(c.surface)
            .border(0.75.dp, c.hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = c.brand, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
    }
}

@Composable
fun SummaryDialog(vm: HishabViewModel, shop: Shop, history: List<Tx>, close: () -> Unit) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val today = history.filter { isToday(it.transactionDate) }
    val dueSafe = runCatching { SafeMoney.sum(today.filter { it.type != TxType.PAYMENT }.map { it.amount }) }.getOrNull()
    val paidSafe = runCatching { SafeMoney.sum(today.filter { it.type == TxType.PAYMENT }.map { it.amount }) }.getOrNull()
    val netSafe = if (dueSafe != null && paidSafe != null) SafeMoney.subtractOrNull(dueSafe, paidSafe) else null
    AlertDialog(
        onDismissRequest = close,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (bn) "আজকের সারাংশ" else "Today's Summary", fontWeight = FontWeight.Bold, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(shop.name, style = MaterialTheme.typography.titleSmall, color = c.brand)
                SummaryRow(if (bn) "বাকি যোগ" else "Added Due", dueSafe?.let(::money) ?: tr("Overflow", "সীমা অতিক্রম"), c.due)
                SummaryRow(if (bn) "পেমেন্ট" else "Payments", paidSafe?.let(::money) ?: tr("Overflow", "সীমা অতিক্রম"), c.payment)
                SummaryRow(
                    if (bn) "নিট পরিবর্তন" else "Net Change",
                    if (netSafe == null) tr("Overflow", "সীমা অতিক্রম")
                    else (if (netSafe > 0) "+" else if (netSafe < 0) "−" else "") + money(if (netSafe == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(netSafe)),
                    c.textPrimary
                )
                HorizontalDivider(color = c.hairline)
                SummaryRow(if (bn) "বর্তমান বাকি" else "Current Balance", money(vm.balance(shop.id)), c.brand)
            }
        },
        confirmButton = { TextButton(close) { Text(if (bn) "বন্ধ করুন" else "Close", color = c.brand, fontWeight = FontWeight.SemiBold) } }
    )
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color) {
    val c = HishabThemeTokens.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
