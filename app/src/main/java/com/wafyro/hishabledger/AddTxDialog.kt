package com.wafyro.hishabledger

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

/**
 * Focused, frictionless new Transaction Entry sheet.
 * Saved transactions cannot be edited once recorded; delete & re-enter if needed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTxDialog(
    type: TxType,
    close: () -> Unit,
    save: ((Long, String, Long) -> Unit)? = null,
    saveWithType: ((TxType, Long, String, Long) -> Unit)? = null
) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()

    var selectedType by remember { mutableStateOf(if (type == TxType.PAYMENT) TxType.PAYMENT else TxType.DUE) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var transactionDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val isPayment = selectedType == TxType.PAYMENT
    val accent = if (isPayment) c.payment else c.due
    val accentBg = if (isPayment) c.paymentContainer else c.dueContainer
    val suggestions = if (isPayment) listOf(500L, 1000L, 2000L, 5000L) else listOf(100L, 500L, 1000L, 2000L)
    val parsedAmount = amount.toLongOrNull() ?: 0L

    fun submit() {
        if (isSaving) return
        if (parsedAmount <= 0L) {
            errorText = if (bn) "অনুগ্রহ করে সঠিক পরিমাণ লিখুন" else "Please enter an amount greater than 0"
            return
        }
        isSaving = true
        haptic()
        if (saveWithType != null) saveWithType(selectedType, parsedAmount, note.trim(), transactionDate)
        else save?.invoke(parsedAmount, note.trim(), transactionDate)
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            TopAppBar(
                colors = hishabTopBarColors(),
                modifier = Modifier.statusBarsPadding(),
                title = {
                    Column {
                        Text(
                            text = if (isPayment) {
                                if (bn) "পেমেন্ট যোগ করুন" else "Add Payment"
                            } else {
                                if (bn) "বাকি যোগ করুন" else "Add Due"
                            },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary
                        )
                        Text(
                            text = if (isPayment) (if (bn) "বাকি কমবে" else "Reduces account balance")
                            else (if (bn) "বাকি বাড়বে" else "Increases account balance"),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(close) { Icon(HishabIcons.Close, contentDescription = tr("Close", "বন্ধ করুন")) }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        },
        bottomBar = {
            Surface(color = c.glassSurface, tonalElevation = 0.dp) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .border(width = 0.6.dp, color = c.hairline, shape = RoundedCornerShape(0.dp))
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    HishabPrimaryButton(
                        text = if (isPayment) {
                            if (bn) "পেমেন্ট সংরক্ষণ" else "Save Payment"
                        } else {
                            if (bn) "বাকি সংরক্ষণ" else "Save Due"
                        },
                        icon = HishabIcons.Check,
                        enabled = parsedAmount > 0L && !isSaving,
                        containerColor = if (c.isDark) (if (isPayment) c.brandStrong else c.dueContainer) else accent,
                        contentColor = if (c.isDark) (if (isPayment) c.onBrandSolid else c.due) else c.onBrandSolid,
                        onClick = { submit() },
                        modifier = Modifier.fillMaxWidth()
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Segmented Transaction Type Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceSubtle)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TypeSegment(
                    label = if (bn) "বাকি (Due)" else "Due",
                    icon = HishabIcons.DueArrow,
                    selected = selectedType == TxType.DUE,
                    selectedColor = c.dueContainer,
                    selectedTint = c.due,
                    onClick = { haptic(); selectedType = TxType.DUE },
                    modifier = Modifier.weight(1f)
                )
                TypeSegment(
                    label = if (bn) "পেমেন্ট (Payment)" else "Payment",
                    icon = HishabIcons.PaymentArrow,
                    selected = selectedType == TxType.PAYMENT,
                    selectedColor = c.paymentContainer,
                    selectedTint = c.payment,
                    onClick = { haptic(); selectedType = TxType.PAYMENT },
                    modifier = Modifier.weight(1f)
                )
            }

            // Focused Amount Entry Card
            LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SemanticPill(
                            text = if (isPayment) (if (bn) "পেমেন্ট" else "Payment") else (if (bn) "বাকি" else "Due"),
                            containerColor = accentBg,
                            contentColor = accent,
                            icon = if (isPayment) HishabIcons.PaymentArrow else HishabIcons.DueArrow
                        )
                        if (parsedAmount > 0L) {
                            Text(
                                text = money(parsedAmount),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { raw ->
                            val clean = raw.filter(Char::isDigit).take(12)
                            amount = clean
                            errorText = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (bn) "পরিমাণ (৳)" else "Amount (৳)") },
                        placeholder = { Text("0", color = c.textMuted) },
                        singleLine = true,
                        isError = errorText != null,
                        supportingText = errorText?.let { { Text(it, color = c.error) } },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = c.hairline,
                            focusedLabelColor = accent,
                            focusedContainerColor = c.surfaceElevated,
                            unfocusedContainerColor = c.surfaceElevated,
                            cursorColor = accent
                        )
                    )

                    Text(
                        text = if (bn) "দ্রুত যোগ করুন" else "Quick add",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textMuted
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { s ->
                            val chipShape = RoundedCornerShape(12.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(chipShape)
                                    .background(c.surfaceSubtle)
                                    .border(0.6.dp, c.hairline, chipShape)
                                    .clickable {
                                        haptic()
                                        val next = SafeMoney.addOrNull(parsedAmount, s)?.takeIf { it <= 999_999_999_999L }
                                        if (next != null) {
                                            amount = next.toString()
                                            errorText = null
                                        } else {
                                            errorText = if (bn) "পরিমাণ সীমা অতিক্রম করেছে" else "Amount exceeds maximum allowed limit"
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+${if (bn) localizedNumber(s.toInt()) else String.format(Locale.US, "%,d", s)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Date & Note Card
            LayeredCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(
                        onClick = { haptic(); showDatePicker = true },
                        shape = RoundedCornerShape(16.dp),
                        color = c.surfaceElevated,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, c.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlossIconTile(icon = HishabIcons.Calendar, size = 40.dp, iconSize = 19.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (bn) "লেনদেনের তারিখ" else "Transaction date",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                                Text(
                                    text = SimpleDateFormat("dd MMMM yyyy", if (bn) Locale("bn", "BD") else Locale.getDefault()).format(Date(transactionDate)),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary
                                )
                            }
                            Icon(HishabIcons.ChevronRight, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (bn) "নোট (ঐচ্ছিক)" else "Note (Optional)") },
                        placeholder = { Text(if (bn) "বিবরণ লিখুন..." else "Add a short note...", color = c.textMuted) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.brand,
                            unfocusedBorderColor = c.hairline,
                            focusedLabelColor = c.brand,
                            focusedContainerColor = c.surfaceElevated,
                            unfocusedContainerColor = c.surfaceElevated,
                            cursorColor = c.brand
                        )
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = transactionDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { picked ->
                        val cal = Calendar.getInstance().apply {
                            timeInMillis = picked
                            set(Calendar.HOUR_OF_DAY, 12)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        transactionDate = cal.timeInMillis
                    }
                    showDatePicker = false
                }) { Text(if (bn) "নির্বাচন" else "Select", color = c.brand, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(if (bn) "বাতিল" else "Cancel", color = c.textSecondary) }
            }
        ) {
            DatePicker(
                state = dateState,
                title = {
                    Text(
                        if (bn) "লেনদেনের তারিখ বেছে নিন" else "Choose transaction date",
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun TypeSegment(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    selectedColor: Color,
    selectedTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(if (selected) selectedColor else Color.Transparent)
            .border(0.75.dp, if (selected) selectedTint.copy(alpha = 0.35f) else Color.Transparent, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (selected) selectedTint else c.textMuted, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) selectedTint else c.textSecondary
        )
    }
}
