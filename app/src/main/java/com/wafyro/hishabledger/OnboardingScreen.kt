package com.wafyro.hishabledger

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Remembers whether the first-run guide has already been shown. */
object OnboardingStore {
    private fun prefs(context: Context) = context.getSharedPreferences("hishab_onboarding", Context.MODE_PRIVATE)
    fun isSeen(context: Context): Boolean = prefs(context).getBoolean("seen", false)
    fun markSeen(context: Context) { prefs(context).edit().putBoolean("seen", true).apply() }
}

private data class GuidePage(
    val icon: ImageVector,
    val titleEn: String, val titleBn: String,
    val bodyEn: String, val bodyBn: String
)

private val guidePages = listOf(
    GuidePage(
        HishabIcons.LedgerBook,
        "Welcome to Hishab Ledger", "Hishab Ledger-এ স্বাগতম",
        "Keep track of dues and payments with shops and people. Offline-first, private, and stored exclusively on your phone.",
        "দোকান বা মানুষের সাথে বাকি ও পেমেন্টের হিসাব রাখুন। ইন্টারনেট বা অ্যাকাউন্ট লাগে না — সব তথ্য শুধু আপনার ফোনে থাকে।"
    ),
    GuidePage(
        HishabIcons.Accounts,
        "Organize your accounts", "হিসাব গুছিয়ে রাখুন",
        "Tap the center + button to create a Shop or Person account. Include any previous due and contact number if needed.",
        "নিচের মাঝখানের + বাটন চাপুন। দোকান বা ব্যক্তি বেছে নাম লিখুন, আর আগের কোনো বাকি থাকলে যোগ করুন।"
    ),
    GuidePage(
        HishabIcons.Receipt,
        "Clarity on every entry", "প্রতিটি লেনদেন স্পষ্ট রাখুন",
        "Record dues and payments in seconds, recover deleted entries for 30 days, and explore real reports and PDF statements offline.",
        "সেকেন্ডেই বাকি ও পেমেন্ট লিখুন, ভুল এন্ট্রি মুছে ৩০ দিনের মধ্যে ফিরিয়ে আনুন, এবং অফলাইনেই রিপোর্ট ও PDF স্টেটমেন্ট দেখুন।"
    ),
    GuidePage(
        HishabIcons.Backup,
        "Protected with smart backups", "নিরাপদ ব্যাকআপ ও রিমাইন্ডার",
        "Enable optional local backup reminders or pick a phone folder for automatic JSON copies so you never lose your records.",
        "তথ্য হারাতে না চাইলে স্মার্ট ব্যাকআপ রিমাইন্ডার বা অটো লোকাল ব্যাকআপ চালু করুন।"
    )
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val c = HishabThemeTokens.colors
    val context = LocalContext.current
    val bn = AppLanguage.isBangla
    val pagerState = rememberPagerState(pageCount = { guidePages.size })
    val scope = rememberCoroutineScope()
    val haptic = rememberHaptic()
    val isLast = pagerState.currentPage == guidePages.lastIndex

    BackHandler {
        if (pagerState.currentPage > 0) scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        else onFinish()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HishabBrandMark(size = 28.dp)
                Text("Hishab Ledger", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            }
            if (!isLast) {
                TextButton(onClick = onFinish) {
                    Text(if (bn) "এড়িয়ে যান" else "Skip", color = c.textSecondary)
                }
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
            val page = guidePages[index]
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(if (index == 0) Color.Transparent else c.brandSoft)
                        .then(
                            if (index == 0) Modifier
                            else Modifier.border(1.dp, if (c.isDark) c.glossHighlight else Color.White, RoundedCornerShape(36.dp))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (index == 0) {
                        HishabBrandMark(size = 104.dp)
                    } else {
                        Icon(page.icon, contentDescription = null, tint = c.brand, modifier = Modifier.size(50.dp))
                    }
                }
                Spacer(Modifier.height(32.dp))
                Text(
                    text = if (bn) page.titleBn else page.titleEn,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (bn) page.bodyBn else page.bodyEn,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center
                )
                if (index == 0) {
                    Spacer(Modifier.height(30.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LanguagePill("English", !bn) { haptic(); AppLanguage.set(context, false) }
                        LanguagePill("বাংলা", bn) { haptic(); AppLanguage.set(context, true) }
                    }
                }
            }
        }

        // Animated page indicators
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(guidePages.size) { i ->
                val active = i == pagerState.currentPage
                val width by animateDpAsState(if (active) 26.dp else 8.dp, HishabMotion.springSnappy(), label = "dot_w")
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = width, height = 8.dp)
                        .clip(CircleShape)
                        .background(if (active) c.brand else c.hairline)
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            HishabPrimaryButton(
                text = if (isLast) (if (bn) "শুরু করুন" else "Get Started") else (if (bn) "পরবর্তী" else "Continue"),
                onClick = {
                    haptic()
                    if (isLast) onFinish()
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LanguagePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) (if (c.isDark) c.brandStrong else c.brand) else c.surface)
            .border(0.75.dp, if (selected) Color.Transparent else c.hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) c.onBrandSolid else c.textPrimary
        )
    }
}
