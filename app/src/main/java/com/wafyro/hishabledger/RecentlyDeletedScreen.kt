package com.wafyro.hishabledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedScreen(vm: HishabViewModel, back: () -> Unit, toast: (String) -> Unit) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    val deletedShops = vm.deletedShops
    val deletedTxs = vm.deletedTxs()
    var showClearAll by remember { mutableStateOf(false) }

    if (showClearAll) {
        DeleteAllConfirmDialog(
            count = deletedShops.size + deletedTxs.size,
            onConfirm = {
                vm.purgeAllDeleted()
                showClearAll = false
                toast(if (bn) "সব স্থায়ীভাবে মুছে ফেলা হয়েছে" else "Everything permanently deleted")
            },
            onDismiss = { showClearAll = false }
        )
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopAppBar(
                colors = hishabTopBarColors(),
                title = { Text(if (bn) "সম্প্রতি মুছে ফেলা" else "Recently Deleted", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(back) { Icon(HishabIcons.ArrowBack, contentDescription = tr("Back", "ফিরে যান")) }
                },
                actions = {
                    if (deletedShops.isNotEmpty() || deletedTxs.isNotEmpty()) {
                        TextButton({ haptic(); showClearAll = true }) {
                            Icon(HishabIcons.Delete, null, tint = c.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (bn) "সব মুছুন" else "Delete all", color = c.error, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        }
    ) { p ->
        if (deletedShops.isEmpty() && deletedTxs.isEmpty()) {
            Box(Modifier.padding(p).fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = HishabIcons.Restore,
                    title = if (bn) "কিছু মুছে ফেলা হয়নি" else "Nothing recently deleted",
                    subtitle = if (bn) "মুছে ফেলা হিসাব ও লেনদেন ৩০ দিন পর্যন্ত এখানে সংরক্ষিত থাকে।" else "Deleted accounts and entries stay recoverable here for 30 days."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(p).fillMaxSize().background(c.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "info") {
                    Text(
                        text = if (bn) "আইটেমগুলো ৩০ দিন পর স্থায়ীভাবে মুছে যায়।" else "Items are automatically removed after 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (deletedShops.isNotEmpty()) {
                    item(key = "shops_header") {
                        Text(
                            text = if (bn) "হিসাবসমূহ" else "ACCOUNTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textMuted,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                        )
                    }
                    items(deletedShops, key = { "shop_" + it.id }) { s ->
                        LayeredCard(cornerRadius = 18.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlossIconTile(
                                    icon = if (s.type == PartyType.PERSON) HishabIcons.Person else HishabIcons.Shop,
                                    size = 40.dp,
                                    iconSize = 18.dp,
                                    containerColor = c.surfaceSubtle,
                                    tint = c.textSecondary
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(s.name, style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        (if (bn) "মুছে ফেলা: " else "Deleted ") + relativeDate(s.deletedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textMuted
                                    )
                                }
                                TextButton({ haptic(); vm.restoreShop(s.id); toast(tr("Restored", "ফিরিয়ে আনা হয়েছে")) }) {
                                    Text(tr("Restore", "ফেরান"), color = c.brand, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton({ haptic(); vm.purgeShopForever(s.id); toast(tr("Permanently deleted", "স্থায়ীভাবে মুছে ফেলা হয়েছে")) }) {
                                    Icon(HishabIcons.Delete, contentDescription = tr("Delete forever", "স্থায়ীভাবে মুছুন"), tint = c.error, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }

                if (deletedTxs.isNotEmpty()) {
                    item(key = "txs_header") {
                        Text(
                            text = if (bn) "লেনদেনসমূহ" else "ENTRIES",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textMuted,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                        )
                    }
                    items(deletedTxs, key = { "tx_" + it.id }) { t ->
                        val shopName = vm.shops.firstOrNull { it.id == t.shopId }?.name ?: tr("Unknown", "অজানা")
                        val isPayment = t.type == TxType.PAYMENT
                        LayeredCard(cornerRadius = 18.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlossIconTile(
                                    icon = if (isPayment) HishabIcons.PaymentArrow else HishabIcons.DueArrow,
                                    size = 40.dp,
                                    iconSize = 18.dp,
                                    containerColor = if (isPayment) c.paymentContainer else c.dueContainer,
                                    tint = if (isPayment) c.payment else c.due
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("$shopName • ${money(t.amount)}", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        (if (bn) "মুছে ফেলা: " else "Deleted ") + relativeDate(t.deletedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textMuted
                                    )
                                }
                                TextButton({ haptic(); vm.restoreTx(t.id); toast(tr("Restored", "ফিরিয়ে আনা হয়েছে")) }) {
                                    Text(tr("Restore", "ফেরান"), color = c.brand, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton({ haptic(); vm.purgeTxForever(t.id); toast(tr("Permanently deleted", "স্থায়ীভাবে মুছে ফেলা হয়েছে")) }) {
                                    Icon(HishabIcons.Delete, contentDescription = tr("Delete forever", "স্থায়ীভাবে মুছুন"), tint = c.error, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
