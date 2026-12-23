package com.wafyro.hishabledger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Premium Dashboard for Hishab Ledger 2.0.
 * Displays real ledger balances, quick financial actions, smart backup health,
 * account snapshot, and recent transactions across all active accounts.
 */
@Composable
fun HomeScreen(
    vm: HishabViewModel,
    openShop: (Shop) -> Unit,
    onAddAccount: () -> Unit,
    onQuickTx: (TxType) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBackup: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    val context = androidx.compose.ui.platform.LocalContext.current

    val activeShops = vm.activeShops
    val totalPayable = vm.totalPayable()
    val totalCredit = vm.totalCredit()
    val totalDueAdded = vm.totalDueAddedAll()
    val totalPaid = vm.totalPaidAll()

    val lastBackupAt = remember(vm.backupUpdatedTick) { vm.lastBackup() }
    val changes = remember(vm.backupUpdatedTick, vm.txs, vm.shops) { NotificationPreferences.changesSinceBackup(context) }
    val freqDays = remember { NotificationPreferences.backupFrequencyDays(context) }
    val hasData = activeShops.isNotEmpty() || vm.allActiveTxs().isNotEmpty()
    val backupNeedsAttention = hasData && (
        lastBackupAt == 0L ||
            System.currentTimeMillis() - lastBackupAt >= freqDays * 24L * 60 * 60 * 1000 ||
            (changes >= NotificationPreferences.backupChangeThreshold(context) &&
                System.currentTimeMillis() - lastBackupAt >= 24L * 60 * 60 * 1000)
        )

    val shopMap = remember(vm.shops) { activeShops.associateBy { it.id } }
    val recentTxs = remember(vm.txs, vm.shops) {
        vm.allActiveTxs()
            .sortedWith(compareByDescending<Tx> { it.transactionDate }.thenByDescending { it.timestamp })
            .take(6)
    }
    val topAccounts = remember(vm.shops, vm.txs) {
        activeShops
            .sortedByDescending { s -> vm.lastActivity(s.id).takeIf { it > 0L } ?: s.createdAt }
            .take(4)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Branded Editorial Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HishabBrandMark(size = 38.dp)
                    Column {
                        Text(
                            text = "Hishab Ledger",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (bn) "অফলাইন ব্যক্তিগত হিসাব" else "Offline Ledger",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                }
                SemanticPill(
                    text = if (bn) "অফলাইন" else "Local",
                    containerColor = c.brandSoft,
                    contentColor = c.brand,
                    icon = HishabIcons.Shield
                )
            }
        }

        // Glossy Hero Financial Overview Card
        item(key = "hero") {
            HeroLedgerCard(modifier = Modifier.subtleEntrance(30)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (bn) "মোট বাকি (Payable)" else "TOTAL PAYABLE",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.heroTextMuted,
                        fontWeight = FontWeight.Medium
                    )
                    Surface(
                        color = c.heroBadge,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable { onOpenReports() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(HishabIcons.Reports, null, tint = c.heroText, modifier = Modifier.size(13.dp))
                            Text(
                                text = if (bn) "রিপোর্ট" else "Overview",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.heroText
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                AnimatedMoneyText(
                    value = totalPayable,
                    style = MaterialTheme.typography.displaySmall,
                    color = c.heroText
                )

                if (totalCredit > 0L) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = (if (bn) "অগ্রিম / পাওনা: " else "Advance / Receivable: ") + money(totalCredit),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.heroAccentText
                    )
                }

                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(0.75.dp).background(Color.White.copy(alpha = 0.14f)))
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HeroMiniStat(
                        label = if (bn) "মোট বাকি যোগ" else "Due Added",
                        value = money(totalDueAdded),
                        modifier = Modifier.weight(1f)
                    )
                    HeroMiniStat(
                        label = if (bn) "মোট পরিশোধ" else "Total Paid",
                        value = money(totalPaid),
                        modifier = Modifier.weight(1f),
                        alignEnd = false
                    )
                    HeroMiniStat(
                        label = if (bn) "হিসাব" else "Accounts",
                        value = localizedNumber(activeShops.size),
                        modifier = Modifier.weight(0.7f),
                        alignEnd = true
                    )
                }
            }
        }

        // Quick Actions Row
        item(key = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth().subtleEntrance(70),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = if (bn) "বাকি যোগ" else "Add Due",
                    icon = HishabIcons.DueArrow,
                    iconBg = c.dueContainer,
                    iconTint = c.due,
                    onClick = { haptic(); onQuickTx(TxType.DUE) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = if (bn) "পেমেন্ট" else "Payment",
                    icon = HishabIcons.PaymentArrow,
                    iconBg = c.paymentContainer,
                    iconTint = c.payment,
                    onClick = { haptic(); onQuickTx(TxType.PAYMENT) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    label = if (bn) "নতুন হিসাব" else "New Account",
                    icon = HishabIcons.Plus,
                    iconBg = c.champagneSoft,
                    iconTint = c.champagne,
                    onClick = { haptic(); onAddAccount() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Smart Backup Health Banner
        item(key = "backup_banner") {
            AnimatedVisibility(
                visible = backupNeedsAttention,
                enter = fadeIn(HishabMotion.tweenFluid(280)),
                exit = shrinkVertically()
            ) {
                LayeredCard(
                    onClick = { haptic(); onOpenBackup() },
                    containerColor = c.warningContainer,
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlossIconTile(
                            icon = HishabIcons.Backup,
                            size = 42.dp,
                            iconSize = 20.dp,
                            containerColor = c.surface.copy(alpha = if (c.isDark) 0.5f else 0.85f),
                            tint = c.warning
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (bn) "আপনার হিসাব সুরক্ষিত রাখুন" else "Back up your ledger",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary
                            )
                            Text(
                                text = when {
                                    lastBackupAt == 0L -> if (bn) "এখনও কোনো ব্যাকআপ নেওয়া হয়নি। সংরক্ষণ করতে ট্যাপ করুন।" else "No backup saved yet. Tap to save a local copy."
                                    changes >= NotificationPreferences.backupChangeThreshold(context) ->
                                        if (bn) "সর্বশেষ ব্যাকআপের পর ${localizedNumber(changes)}টি নতুন পরিবর্তন হয়েছে।" else "$changes new changes since your last backup."
                                    else -> if (bn) "সর্বশেষ ব্যাকআপ: ${relativeDate(lastBackupAt)}" else "Last backup: ${relativeDate(lastBackupAt)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        Icon(HishabIcons.ChevronRight, null, tint = c.warning, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Empty State when brand new user has zero accounts
        if (activeShops.isEmpty()) {
            item(key = "empty_home") {
                LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(8.dp)) {
                    EmptyStateView(
                        icon = HishabIcons.LedgerBook,
                        title = if (bn) "আপনার প্রথম হিসাব খুলুন" else "Start your ledger",
                        subtitle = if (bn) "দোকান বা ব্যক্তির বাকি ও পেমেন্ট সহজে ট্র্যাক করুন। সব তথ্য আপনার ফোনেই থাকে।" else "Add a shop or person to begin recording dues and payments securely offline.",
                        actionLabel = if (bn) "হিসাব যোগ করুন" else "Add Account",
                        onAction = onAddAccount
                    )
                }
            }
        } else {
            // Accounts Overview Section
            item(key = "accounts_header") {
                SectionHeader(
                    title = if (bn) "হিসাব সংক্ষিপ্তসার" else "Accounts",
                    trailingText = if (bn) "সব দেখুন (${localizedNumber(activeShops.size)})" else "See all (${activeShops.size})",
                    onTrailingClick = onOpenAccounts,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            item(key = "accounts_preview") {
                LayeredCard(cornerRadius = 22.dp, contentPadding = PaddingValues(vertical = 6.dp)) {
                    topAccounts.forEachIndexed { idx, s ->
                        AccountCompactRow(
                            shop = s,
                            balance = vm.balance(s.id),
                            lastAt = vm.lastActivity(s.id),
                            onClick = { haptic(); openShop(s) }
                        )
                        if (idx < topAccounts.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                                thickness = 0.6.dp,
                                color = c.hairline
                            )
                        }
                    }
                }
            }

            // Recent Transactions Feed
            if (recentTxs.isNotEmpty()) {
                item(key = "recent_header") {
                    SectionHeader(
                        title = if (bn) "সাম্প্রতিক লেনদেন" else "Recent Activity",
                        trailingText = if (bn) "রিপোর্ট" else "Reports",
                        onTrailingClick = onOpenReports,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }

                items(recentTxs, key = { "recent_${it.id}" }) { tx ->
                    val s = shopMap[tx.shopId]
                    val isPayment = tx.type == TxType.PAYMENT
                    LayeredCard(
                        onClick = { if (s != null) { haptic(); openShop(s) } },
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlossIconTile(
                                icon = when (tx.type) {
                                    TxType.PAYMENT -> HishabIcons.PaymentArrow
                                    TxType.OPENING_BALANCE -> HishabIcons.OpeningBalance
                                    TxType.DUE -> HishabIcons.DueArrow
                                },
                                size = 40.dp,
                                iconSize = 18.dp,
                                cornerRadius = 13.dp,
                                containerColor = if (isPayment) c.paymentContainer else c.dueContainer,
                                tint = if (isPayment) c.payment else c.due
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = s?.name ?: tr("Account", "হিসাব"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val kind = when (tx.type) {
                                    TxType.PAYMENT -> tr("Payment", "পেমেন্ট")
                                    TxType.OPENING_BALANCE -> tr("Previous Due", "আগের বাকি")
                                    TxType.DUE -> tr("Due", "বাকি")
                                }
                                Text(
                                    text = listOfNotNull(kind, formatDay(tx.transactionDate), tx.note.takeIf { it.isNotBlank() }?.take(22)).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${if (isPayment) "−" else "+"}${money(tx.amount)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (isPayment) c.payment else c.due
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    val c = HishabThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.heroTextMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = c.heroText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .pressScale(interactionSource, 0.95f)
            .clip(shape)
            .background(c.surface)
            .border(0.75.dp, if (c.isDark) c.glossHighlight else c.hairline, shape)
            .clickable(interactionSource = interactionSource, indication = ripple(color = c.brand.copy(alpha = 0.08f)), onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AccountCompactRow(
    shop: Shop,
    balance: Long,
    lastAt: Long,
    onClick: () -> Unit,
    extraSubtitle: String? = null
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlossIconTile(
            icon = if (shop.type == PartyType.PERSON) HishabIcons.Person else HishabIcons.Shop,
            size = 44.dp,
            iconSize = 20.dp,
            cornerRadius = 15.dp,
            containerColor = if (shop.type == PartyType.PERSON) c.champagneSoft else c.brandSoft,
            tint = if (shop.type == PartyType.PERSON) c.champagne else c.brand
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = shop.name,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildList {
                if (!extraSubtitle.isNullOrBlank()) add(extraSubtitle)
                if (lastAt > 0L) add(relativeDate(lastAt))
                else add(if (shop.type == PartyType.PERSON) tr("Person", "ব্যক্তি") else tr("Shop", "দোকান"))
            }.joinToString(" • ")
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = when {
                    balance < 0L -> money(-balance)
                    else -> money(balance)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = when {
                    balance > 0L -> c.due
                    balance < 0L -> c.payment
                    else -> c.textSecondary
                }
            )
            Text(
                text = when {
                    balance > 0L -> if (bn) "বাকি" else "Due"
                    balance < 0L -> if (bn) "অগ্রিম" else "Advance"
                    else -> if (bn) "পরিশোধিত" else "Settled"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    balance > 0L -> c.due
                    balance < 0L -> c.payment
                    else -> c.textMuted
                }
            )
        }
    }
}
