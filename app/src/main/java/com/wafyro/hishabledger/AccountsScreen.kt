package com.wafyro.hishabledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Dedicated Accounts directory for shops and people with category filter pills,
 * instant search, duplicate-name disambiguation, and sorting bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    vm: HishabViewModel,
    openShop: (Shop) -> Unit,
    onAddAccount: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") } // all, shop, person, due, settled
    var sortMode by remember { mutableStateOf("recent") } // name, due, recent
    var showSort by remember { mutableStateOf(false) }

    val activeShops = vm.activeShops
    val duplicateNames = remember(vm.shops) {
        activeShops.groupBy { it.name.trim().lowercase() }.filter { it.value.size > 1 }.keys
    }

    val filtered = remember(vm.shops, vm.txs, query, filter, sortMode) {
        activeShops
            .filter { s ->
                val matchesQuery = query.isBlank() ||
                    s.name.contains(query, true) ||
                    s.phone.contains(query, true) ||
                    s.address.contains(query, true)
                val bal = vm.balance(s.id)
                val matchesFilter = when (filter) {
                    "shop" -> s.type == PartyType.SHOP
                    "person" -> s.type == PartyType.PERSON
                    "due" -> bal > 0L
                    "settled" -> bal == 0L
                    else -> true
                }
                matchesQuery && matchesFilter
            }
            .let { matches ->
                when (sortMode) {
                    "due" -> matches.sortedByDescending { vm.balance(it.id) }
                    "name" -> matches.sortedBy { it.name.lowercase() }
                    else -> matches.sortedByDescending { s -> vm.lastActivity(s.id).takeIf { it > 0L } ?: s.createdAt }
                }
            }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (bn) "হিসাবসমূহ" else "Accounts",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                Text(
                    text = if (bn) "${localizedNumber(activeShops.size)}টি সক্রিয় হিসাব" else "${activeShops.size} active ledger accounts",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { haptic(); showSort = true },
                    shape = RoundedCornerShape(14.dp),
                    color = c.surface,
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, c.hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(HishabIcons.Filter, null, tint = c.brand, modifier = Modifier.size(18.dp))
                        Text(
                            text = when (sortMode) {
                                "due" -> if (bn) "বেশি বাকি" else "Highest"
                                "name" -> if (bn) "নাম" else "A–Z"
                                else -> if (bn) "সাম্প্রতিক" else "Recent"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textPrimary
                        )
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(HishabIcons.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(20.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(HishabIcons.Close, contentDescription = tr("Clear", "মুছুন"), tint = c.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            },
            placeholder = { Text(if (bn) "নাম, ফোন বা ঠিকানা খুঁজুন" else "Search name, phone or address", color = c.textMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.brand,
                unfocusedBorderColor = c.hairline,
                focusedContainerColor = c.surface,
                unfocusedContainerColor = c.surface,
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary,
                cursorColor = c.brand
            )
        )

        // Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "all" to if (bn) "সব" else "All",
                "shop" to if (bn) "দোকান" else "Shops",
                "person" to if (bn) "ব্যক্তি" else "People",
                "due" to if (bn) "বাকি আছে" else "With Due",
                "settled" to if (bn) "পরিশোধিত" else "Settled"
            ).forEach { (key, label) ->
                val selected = filter == key
                val shape = RoundedCornerShape(50)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (selected) (if (c.isDark) c.brandStrong else c.brand) else c.surface)
                        .border(0.75.dp, if (selected) Color.Transparent else c.hairline, shape)
                        .clickable { haptic(); filter = key }
                        .padding(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) c.onBrandSolid else c.textSecondary
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = contentPadding.calculateBottomPadding()),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = if (query.isBlank() && filter == "all") HishabIcons.Accounts else HishabIcons.Search,
                    title = if (query.isBlank() && filter == "all") {
                        if (bn) "এখনও কোনো হিসাব নেই" else "No accounts yet"
                    } else {
                        if (bn) "কোনো মিল পাওয়া যায়নি" else "No matching accounts"
                    },
                    subtitle = if (query.isBlank() && filter == "all") {
                        if (bn) "দোকান বা ব্যক্তির হিসাব যোগ করে শুরু করুন।" else "Create your first shop or person account to track balances."
                    } else {
                        if (bn) "অন্য ফিল্টার বা নাম দিয়ে চেষ্টা করুন।" else "Try clearing your search or choosing another filter."
                    },
                    actionLabel = if (query.isBlank() && filter == "all") (if (bn) "নতুন হিসাব" else "Add Account") else null,
                    onAction = if (query.isBlank() && filter == "all") onAddAccount else null
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { s ->
                    val bal = vm.balance(s.id)
                    val lastAt = vm.lastActivity(s.id)
                    val extra = if (s.name.trim().lowercase() in duplicateNames) {
                        listOf(s.phone, s.address).filter { it.isNotBlank() }.joinToString(" • ")
                    } else {
                        s.phone.takeIf { it.isNotBlank() }
                    }
                    LayeredCard(
                        onClick = { haptic(); openShop(s) },
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        AccountCompactRow(
                            shop = s,
                            balance = bal,
                            lastAt = lastAt,
                            onClick = { haptic(); openShop(s) },
                            extraSubtitle = extra
                        )
                    }
                }
            }
        }
    }

    if (showSort) {
        ModalBottomSheet(
            onDismissRequest = { showSort = false },
            containerColor = c.surfaceElevated,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (bn) "সাজানোর পদ্ধতি" else "Sort accounts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                Text(
                    text = if (bn) "কীভাবে হিসাব দেখতে চান বেছে নিন" else "Choose how accounts are ordered",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                listOf(
                    "recent" to (if (bn) "সর্বশেষ লেনদেন আগে" else "Most recent activity"),
                    "due" to (if (bn) "বেশি বাকি আগে" else "Highest due first"),
                    "name" to (if (bn) "নাম অনুযায়ী (A–Z)" else "Name (A–Z)")
                ).forEach { (key, label) ->
                    val selected = sortMode == key
                    Surface(
                        onClick = { haptic(); sortMode = key; showSort = false },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) c.brandSoft else Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) c.brand else c.textPrimary
                            )
                            if (selected) Icon(HishabIcons.CheckCircle, null, tint = c.brand, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                HishabSecondaryButton(
                    text = if (bn) "ফিল্টার রিসেট" else "Reset filters",
                    onClick = { sortMode = "recent"; filter = "all"; query = ""; showSort = false },
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
