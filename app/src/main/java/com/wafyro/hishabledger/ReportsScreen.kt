package com.wafyro.hishabledger

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Calendar

private enum class ReportRange(val days: Int?, val labelEn: String, val labelBn: String) {
    DAYS_7(7, "7D", "৭ দিন"),
    DAYS_30(30, "30D", "৩০ দিন"),
    DAYS_90(90, "90D", "৯০ দিন"),
    ALL(null, "All Time", "সব সময়")
}

/**
 * Financial Reports built strictly from real ledger transactions.
 * Charts render only when real data exists — never misleading or fabricated.
 */
@Composable
fun ReportsScreen(
    vm: HishabViewModel,
    openShop: (Shop) -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    var range by remember { mutableStateOf(ReportRange.DAYS_30) }

    val allActive = remember(vm.txs, vm.shops) { vm.allActiveTxs() }
    val filteredTxs = remember(allActive, range) {
        val d = range.days
        if (d == null) allActive
        else {
            val cutoff = System.currentTimeMillis() - d * 24L * 60 * 60 * 1000
            allActive.filter { it.transactionDate >= cutoff }
        }
    }

    val dueAdded = remember(filteredTxs) { runCatching { SafeMoney.sum(filteredTxs.filter { it.type != TxType.PAYMENT }.map { it.amount }) }.getOrNull() ?: 0L }
    val paid = remember(filteredTxs) { runCatching { SafeMoney.sum(filteredTxs.filter { it.type == TxType.PAYMENT }.map { it.amount }) }.getOrNull() ?: 0L }
    val netChange = remember(dueAdded, paid) { SafeMoney.subtractOrNull(dueAdded, paid) ?: 0L }

    val dueCount = remember(filteredTxs) { filteredTxs.count { it.type != TxType.PAYMENT } }
    val paidCount = remember(filteredTxs) { filteredTxs.count { it.type == TxType.PAYMENT } }

    val topDueShops = remember(vm.shops, vm.txs) {
        vm.activeShops
            .map { it to vm.balance(it.id) }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(5)
    }
    val maxShopDue = topDueShops.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L

    // Real period buckets for the comparison bar chart (only built when transactions exist)
    val buckets = remember(filteredTxs, range) { buildPeriodBuckets(filteredTxs, range) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                Text(
                    text = if (bn) "আর্থিক রিপোর্ট" else "Reports",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )
                Text(
                    text = if (bn) "আপনার প্রকৃত লেনদেনের ভিত্তিতে বিশ্লেষণ" else "Calculated directly from your saved ledger",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted
                )
            }
        }

        // Date Range Selector
        item(key = "range") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportRange.entries.forEach { r ->
                    val selected = range == r
                    val shape = RoundedCornerShape(50)
                    Box(
                        modifier = Modifier
                            .clip(shape)
                            .background(if (selected) (if (c.isDark) c.brandStrong else c.brand) else c.surface)
                            .border(0.75.dp, if (selected) Color.Transparent else c.hairline, shape)
                            .clickable { haptic(); range = r }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = if (bn) r.labelBn else r.labelEn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) c.onBrandSolid else c.textSecondary
                        )
                    }
                }
            }
        }

        if (filteredTxs.isEmpty()) {
            item(key = "empty") {
                LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(8.dp)) {
                    EmptyStateView(
                        icon = HishabIcons.Reports,
                        title = if (bn) "এই সময়ে কোনো লেনদেন নেই" else "No activity in this period",
                        subtitle = if (bn) "লেনদেন যোগ করলে এখানে আপনার বাকি ও পেমেন্টের তুলনামূলক রিপোর্ট দেখা যাবে।" else "Record dues or payments to see real financial summaries and charts here."
                    )
                }
            }
        } else {
            // KPI Grid
            item(key = "kpi_row") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReportKpiCard(
                        label = if (bn) "বাকি যোগ" else "Due Added",
                        amount = dueAdded,
                        sub = if (bn) "${localizedNumber(dueCount)}টি এন্ট্রি" else "$dueCount entries",
                        accent = c.due,
                        badgeBg = c.dueContainer,
                        icon = HishabIcons.DueArrow,
                        modifier = Modifier.weight(1f)
                    )
                    ReportKpiCard(
                        label = if (bn) "পরিশোধ" else "Payments",
                        amount = paid,
                        sub = if (bn) "${localizedNumber(paidCount)}টি এন্ট্রি" else "$paidCount entries",
                        accent = c.payment,
                        badgeBg = c.paymentContainer,
                        icon = HishabIcons.PaymentArrow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Net Change Glossy Summary Strip
            item(key = "net_card") {
                LayeredCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (bn) "নিট পরিবর্তন" else "Net Period Change",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textSecondary
                            )
                            Text(
                                text = if (netChange > 0) (if (bn) "বাকি বেড়েছে" else "Due increased")
                                else if (netChange < 0) (if (bn) "বাকি কমেছে" else "Due reduced")
                                else (if (bn) "সমান অবস্থানে" else "Balanced"),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted
                            )
                        }
                        AnimatedMoneyText(
                            value = kotlin.math.abs(netChange),
                            prefix = when {
                                netChange > 0 -> "+"
                                netChange < 0 -> "−"
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (netChange > 0) c.due else if (netChange < 0) c.payment else c.textPrimary
                        )
                    }
                }
            }

            // Real Comparison Bar Chart
            if (buckets.isNotEmpty()) {
                item(key = "chart") {
                    LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (bn) "বাকি ও পরিশোধ তুলনা" else "Due vs Payments",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LegendDot(c.due, if (bn) "বাকি" else "Due")
                                    LegendDot(c.payment, if (bn) "পরিশোধ" else "Paid")
                                }
                            }
                            ComparisonBarChart(buckets = buckets)
                        }
                    }
                }
            }

            // Ratio bar (real share of due vs payment volume)
            item(key = "ratio") {
                val totalVolume = (dueAdded + paid).coerceAtLeast(1L)
                val paidFraction by animateFloatAsState(
                    targetValue = (paid.toFloat() / totalVolume.toFloat()).coerceIn(0f, 1f),
                    animationSpec = if (rememberReducedMotion()) snap() else tween(520, easing = HishabMotion.EaseFluid),
                    label = "paid_ratio"
                )
                val pctPaid = ((paid * 100f) / totalVolume).toInt()
                LayeredCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (bn) "পরিশোধের অনুপাত" else "Payment Ratio",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary
                            )
                            Text(
                                text = "${localizedNumber(pctPaid)}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = c.payment,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(c.dueContainer)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(paidFraction)
                                    .clip(CircleShape)
                                    .background(c.payment)
                            )
                        }
                        Text(
                            text = if (bn) "${money(paid)} পরিশোধ বনাম ${money(dueAdded)} বাকি যোগ"
                            else "${money(paid)} paid against ${money(dueAdded)} due added",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted
                        )
                    }
                }
            }
        }

        // Top Accounts by Outstanding Due
        if (topDueShops.isNotEmpty()) {
            item(key = "top_due") {
                LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = if (bn) "সর্বোচ্চ বাকি থাকা হিসাব" else "Highest Outstanding Balances",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary
                        )
                        topDueShops.forEach { (shop, bal) ->
                            val frac by animateFloatAsState(
                                targetValue = (bal.toFloat() / maxShopDue.toFloat()).coerceIn(0.05f, 1f),
                                animationSpec = if (rememberReducedMotion()) snap() else tween(480, easing = HishabMotion.EaseFluid),
                                label = "bar_${shop.id}"
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { openShop(shop) }
                                    .padding(vertical = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = shop.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = money(bal),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = c.due
                                    )
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(c.surfaceSubtle)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxHeight().fillMaxWidth(frac).clip(CircleShape).background(c.due.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiCard(
    label: String,
    amount: Long,
    sub: String,
    accent: Color,
    badgeBg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    LayeredCard(modifier = modifier, cornerRadius = 22.dp, contentPadding = PaddingValues(15.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                AnimatedMoneyText(
                    value = amount,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary
                )
                Text(sub, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val c = HishabThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
    }
}

private data class PeriodBucket(val label: String, val due: Long, val paid: Long)

private fun buildPeriodBuckets(txs: List<Tx>, range: ReportRange): List<PeriodBucket> {
    if (txs.isEmpty()) return emptyList()
    val bn = AppLanguage.isBangla
    val dayMs = 24L * 60 * 60 * 1000
    val now = System.currentTimeMillis()
    val bucketCount = when (range) {
        ReportRange.DAYS_7 -> 7
        ReportRange.DAYS_30 -> 6
        ReportRange.DAYS_90 -> 6
        ReportRange.ALL -> 6
    }

    val minDate = txs.minOf { it.transactionDate }
    val startMs = when (range) {
        ReportRange.DAYS_7 -> now - 6 * dayMs
        ReportRange.DAYS_30 -> now - 29 * dayMs
        ReportRange.DAYS_90 -> now - 89 * dayMs
        ReportRange.ALL -> minDate
    }
    val span = (now - startMs).coerceAtLeast(dayMs)
    val step = span / bucketCount

    return (0 until bucketCount).map { idx ->
        val bStart = startMs + idx * step
        val bEnd = if (idx == bucketCount - 1) Long.MAX_VALUE else startMs + (idx + 1) * step
        val items = txs.filter { it.transactionDate >= bStart && it.transactionDate < bEnd }
        val cal = Calendar.getInstance().apply { timeInMillis = bStart }
        val label = when (range) {
            ReportRange.DAYS_7 -> "${localizedNumber(cal.get(Calendar.DAY_OF_MONTH))}"
            ReportRange.ALL -> {
                val month = java.text.SimpleDateFormat("MMM", if (bn) java.util.Locale("bn", "BD") else java.util.Locale.getDefault()).format(cal.time)
                month
            }
            else -> "${localizedNumber(cal.get(Calendar.DAY_OF_MONTH))}/${localizedNumber(cal.get(Calendar.MONTH) + 1)}"
        }
        PeriodBucket(
            label = label,
            due = runCatching { SafeMoney.sum(items.filter { it.type != TxType.PAYMENT }.map { it.amount }) }.getOrNull() ?: 0L,
            paid = runCatching { SafeMoney.sum(items.filter { it.type == TxType.PAYMENT }.map { it.amount }) }.getOrNull() ?: 0L
        )
    }
}

@Composable
private fun ComparisonBarChart(buckets: List<PeriodBucket>) {
    val c = HishabThemeTokens.colors
    val reduced = rememberReducedMotion()
    val maxVal = buckets.maxOf { maxOf(it.due, it.paid) }.coerceAtLeast(1L)
    var animatedIn by remember(buckets) { mutableStateOf(reduced) }
    LaunchedEffect(buckets) { animatedIn = true }
    val progress by animateFloatAsState(
        targetValue = if (animatedIn) 1f else 0f,
        animationSpec = if (reduced) snap() else tween(560, easing = HishabMotion.EaseFluid),
        label = "chart_grow"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier.fillMaxWidth().height(150.dp)
        ) {
            val h = size.height
            val w = size.width
            // Subtle baseline & midpoint guides
            drawLine(c.hairline, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)
            drawLine(c.hairline.copy(alpha = 0.5f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1f)

            val slotW = w / buckets.size.coerceAtLeast(1)
            val barW = (slotW * 0.28f).coerceIn(8f, 26f)
            val gap = (barW * 0.25f).coerceAtLeast(3f)

            buckets.forEachIndexed { i, b ->
                val cx = i * slotW + slotW / 2f
                val dueH = (b.due.toFloat() / maxVal.toFloat()) * (h - 10f) * progress
                val paidH = (b.paid.toFloat() / maxVal.toFloat()) * (h - 10f) * progress
                if (dueH > 0f) {
                    drawRoundRect(
                        color = c.due,
                        topLeft = Offset(cx - barW - gap / 2f, h - dueH),
                        size = Size(barW, dueH),
                        cornerRadius = CornerRadius(barW / 2.2f, barW / 2.2f)
                    )
                }
                if (paidH > 0f) {
                    drawRoundRect(
                        color = c.payment,
                        topLeft = Offset(cx + gap / 2f, h - paidH),
                        size = Size(barW, paidH),
                        cornerRadius = CornerRadius(barW / 2.2f, barW / 2.2f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEach { b ->
                Text(
                    text = b.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
