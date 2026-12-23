package com.wafyro.hishabledger

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Refined Add & Edit Account screen with custom icons, Shop/Person segment control,
 * phone contact picker, and smart duplicate-account warning.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddShopDialog(
    onDismiss: () -> Unit,
    editing: Shop? = null,
    similar: (name: String, phone: String) -> List<Shop> = { _, _ -> emptyList() },
    balanceOf: (String) -> Long = { 0L },
    onOpenExisting: (Shop) -> Unit = {},
    onSave: (String, String, String, Long, PartyType) -> Unit
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    val context = LocalContext.current

    var name by remember { mutableStateOf(editing?.name ?: "") }
    var phone by remember { mutableStateOf(editing?.phone ?: "") }
    var address by remember { mutableStateOf(editing?.address ?: "") }
    var opening by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(editing?.type ?: PartyType.SHOP) }
    var similarFound by remember { mutableStateOf<List<Shop>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (uri != null) runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val displayName = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)).orEmpty()
                    val selectedPhone = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)).orEmpty()
                    if (name.isBlank()) name = displayName
                    phone = selectedPhone
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.brand,
        unfocusedBorderColor = c.hairline,
        focusedLabelColor = c.brand,
        cursorColor = c.brand,
        focusedContainerColor = c.surfaceElevated,
        unfocusedContainerColor = c.surfaceElevated
    )

    fun doSave() {
        if (isSaving) return
        val parsedOpening = if (editing == null) SafeMoney.parseOptionalNonNegativeAmount(opening) ?: return else 0L
        isSaving = true
        haptic()
        onSave(name.trim(), phone.trim(), address.trim(), parsedOpening, type)
    }

    fun attemptSave() {
        val matches = similar(name, phone)
        if (matches.isEmpty()) doSave() else similarFound = matches
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                colors = hishabTopBarColors(),
                title = {
                    Column {
                        Text(
                            text = if (editing != null) { if (bn) "হিসাব এডিট" else "Edit Account" } else { if (bn) "নতুন হিসাব" else "New Account" },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (editing != null) { if (bn) "নাম, ফোন ও ঠিকানা আপডেট করুন" else "Update account details" } else { if (bn) "দোকান বা ব্যক্তির হিসাব খুলুন" else "Create a ledger account" },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(HishabIcons.Close, contentDescription = tr("Close", "বন্ধ করুন"))
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        },
        bottomBar = {
            Surface(color = c.glassSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.6.dp, c.hairline)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HishabSecondaryButton(
                        text = if (bn) "বাতিল" else "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.8f)
                    )
                    HishabPrimaryButton(
                        text = if (editing != null) { if (bn) "সংরক্ষণ" else "Save Changes" } else { if (bn) "হিসাব সংরক্ষণ" else "Save Account" },
                        icon = HishabIcons.Check,
                        enabled = name.isNotBlank() && !isSaving,
                        onClick = { attemptSave() },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Subtle Branded Header Card
            LayeredCard(
                containerColor = if (type == PartyType.PERSON) c.champagneSoft else c.brandSoft,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GlossIconTile(
                        icon = if (type == PartyType.PERSON) HishabIcons.Person else HishabIcons.Shop,
                        size = 50.dp,
                        iconSize = 24.dp,
                        cornerRadius = 16.dp,
                        containerColor = c.surface.copy(alpha = if (c.isDark) 0.45f else 0.9f),
                        tint = if (type == PartyType.PERSON) c.champagne else c.brand
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (editing != null) (if (bn) "তথ্য পরিবর্তন" else "Edit details") else (if (bn) "নতুন শুরু" else "A fresh ledger"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (editing != null) {
                                if (bn) "আগের বাকি এখান থেকে পরিবর্তন করা যায় না।" else "Previous due stays preserved in its own entry."
                            } else {
                                if (bn) "সব তথ্য শুধু আপনার ফোনে অফলাইনে সংরক্ষিত থাকবে।" else "Stored securely and privately on this device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                }
            }

            // Form Card
            LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    // Segmented Shop / Person toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(c.surfaceSubtle)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PartySegment(
                            label = if (bn) "দোকান" else "Shop",
                            icon = HishabIcons.Shop,
                            selected = type == PartyType.SHOP,
                            onClick = { haptic(); type = PartyType.SHOP },
                            modifier = Modifier.weight(1f)
                        )
                        PartySegment(
                            label = if (bn) "ব্যক্তি" else "Person",
                            icon = HishabIcons.Person,
                            selected = type == PartyType.PERSON,
                            onClick = { haptic(); type = PartyType.PERSON },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (type == PartyType.PERSON) tr("Person's name *", "ব্যক্তির নাম *") else tr("Shop name *", "দোকানের নাম *")) },
                        leadingIcon = { Icon(if (type == PartyType.PERSON) HishabIcons.Person else HishabIcons.Shop, null, tint = c.textMuted, modifier = Modifier.size(19.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        colors = fieldColors
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Phone (Optional)", "ফোন নম্বর (ঐচ্ছিক)")) },
                        leadingIcon = { Icon(HishabIcons.Phone, null, tint = c.brand, modifier = Modifier.size(19.dp)) },
                        trailingIcon = {
                            IconButton(onClick = {
                                runCatching {
                                    contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                                }
                            }) {
                                Icon(HishabIcons.ContactCard, contentDescription = tr("Choose from contacts", "কন্টাক্ট থেকে বাছাই"), tint = c.brand, modifier = Modifier.size(20.dp))
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(15.dp),
                        colors = fieldColors
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Address (Optional)", "ঠিকানা (ঐচ্ছিক)")) },
                        leadingIcon = { Icon(HishabIcons.Location, null, tint = c.textMuted, modifier = Modifier.size(19.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        colors = fieldColors
                    )

                    if (editing == null) {
                        OutlinedTextField(
                            value = opening,
                            onValueChange = { opening = it.filter(Char::isDigit).take(12) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("Previous due (Optional)", "আগের বাকি (ঐচ্ছিক)")) },
                            placeholder = { Text("৳ 0", color = c.textMuted) },
                            leadingIcon = { Icon(HishabIcons.Wallet, null, tint = c.champagne, modifier = Modifier.size(19.dp)) },
                            supportingText = { Text(tr("Existing balance before tracking in Hishab Ledger.", "আগের কোনো বাকি থাকলে লিখুন।"), color = c.textMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(15.dp),
                            colors = fieldColors
                        )
                    }
                }
            }
        }
    }

    if (similarFound.isNotEmpty()) {
        SimilarAccountDialog(
            matches = similarFound,
            balanceOf = balanceOf,
            onOpen = { similarFound = emptyList(); onOpenExisting(it) },
            onSaveAnyway = { similarFound = emptyList(); doSave() },
            onDismiss = { similarFound = emptyList() }
        )
    }
}

@Composable
private fun PartySegment(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (selected) c.surface else Color.Transparent)
            .border(0.6.dp, if (selected) c.hairline else Color.Transparent, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) c.brand else c.textMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) c.textPrimary else c.textSecondary)
    }
}

@Composable
private fun SimilarAccountDialog(
    matches: List<Shop>,
    balanceOf: (String) -> Long,
    onOpen: (Shop) -> Unit,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = HishabThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text(tr("This account may already exist", "এই হিসাব আগে থেকেই থাকতে পারে"), color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                matches.take(3).forEach { s ->
                    Surface(
                        onClick = { onOpen(s) },
                        shape = RoundedCornerShape(14.dp),
                        color = c.surfaceSubtle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(s.name, fontWeight = FontWeight.SemiBold, color = c.textPrimary)
                            val extra = listOf(s.phone, s.address).filter { it.isNotBlank() }.joinToString(" • ")
                            if (extra.isNotBlank()) Text(extra, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            Text(tr("Current Due: ", "বর্তমান বাকি: ") + money(balanceOf(s.id)), style = MaterialTheme.typography.bodySmall, color = c.brand)
                        }
                    }
                }
                Text(
                    tr("Tap one to open it, or save this as a separate account.", "আগেরটি খুলতে ট্যাপ করুন, অথবা আলাদা হিসাব হিসেবে সংরক্ষণ করুন।"),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
        },
        confirmButton = { TextButton(onSaveAnyway) { Text(tr("Save anyway", "তবুও সংরক্ষণ"), color = c.brand, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Go back", "ফিরে যান"), color = c.textSecondary) } }
    )
}
