package com.wafyro.hishabledger

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun showBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    title: String = "Unlock Hishab Ledger"
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            onError(errString.toString())
        }
    })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
    prompt.authenticate(info)
}

/**
 * Apple-inspired tactile PIN Lock Screen with animated dot indicators,
 * subtle horizontal shake on wrong entry, live lockout countdown, and biometric unlock.
 */
@Composable
fun LockScreen(onUnlocked: () -> Unit, onResetData: () -> Unit) {
    val c = HishabThemeTokens.colors
    val bn = AppLanguage.isBangla
    val haptic = rememberHaptic()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var lockoutRemaining by remember { mutableLongStateOf(SecurityStore.lockoutRemainingMs(context)) }
    var showNewPin by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }
    val biometricEnabled = remember { SecurityStore.isBiometricEnabled(context) && SecurityStore.canUseBiometric(context) }

    BackHandler { activity?.moveTaskToBack(true) }

    LaunchedEffect(Unit) {
        if (biometricEnabled && activity != null) {
            showBiometricPrompt(activity, onSuccess = onUnlocked, onError = { })
        }
    }
    LaunchedEffect(lockoutRemaining) {
        if (lockoutRemaining > 0L) {
            delay(1000)
            lockoutRemaining = SecurityStore.lockoutRemainingMs(context)
        }
    }

    fun triggerWrongPin() {
        scope.launch {
            repeat(3) {
                shakeX.animateTo(16f, spring(stiffness = 1200f))
                shakeX.animateTo(-16f, spring(stiffness = 1200f))
            }
            shakeX.animateTo(0f, spring(stiffness = 900f))
        }
    }

    fun submitPin(value: String) {
        lockoutRemaining = SecurityStore.lockoutRemainingMs(context)
        if (lockoutRemaining > 0L || value.length < 4) return
        if (SecurityStore.verifyPin(context, value)) {
            SecurityStore.registerSuccessfulUnlock(context)
            haptic()
            onUnlocked()
        } else {
            SecurityStore.registerFailedAttempt(context)
            lockoutRemaining = SecurityStore.lockoutRemainingMs(context)
            error = lockoutRemaining == 0L
            pin = ""
            triggerWrongPin()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(16.dp))

        // Top Emblem & Dots
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HishabBrandMark(size = 64.dp)
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("Hishab Ledger", "Hishab Ledger"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary
            )
            Text(
                text = tr("Enter your PIN to unlock", "আনলক করতে আপনার PIN দিন"),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary
            )

            Spacer(Modifier.height(8.dp))

            // Animated PIN dots (supports 4 to 6 digits)
            Row(
                modifier = Modifier.offset(x = shakeX.value.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(maxOf(4, pin.length).coerceAtMost(6)) { index ->
                    val filled = index < pin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (error) c.error else if (filled) c.brand else Color.Transparent)
                            .border(1.5.dp, if (error) c.error else if (filled) c.brand else c.hairline, CircleShape)
                    )
                }
            }

            if (lockoutRemaining > 0L) {
                val seconds = (lockoutRemaining + 999) / 1000
                Text(
                    text = tr(
                        "Too many attempts. Try again in ${seconds}s.",
                        "অনেকবার ভুল PIN। ${localizedNumber(seconds.toInt())} সেকেন্ড পরে চেষ্টা করুন।"
                    ),
                    color = c.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            } else if (error) {
                Text(
                    text = tr("Incorrect PIN — try again", "PIN ভুল হয়েছে — আবার চেষ্টা করুন"),
                    color = c.error,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                Spacer(Modifier.height(18.dp))
            }
        }

        // Tactile Numeric Keypad
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    row.forEach { digit ->
                        PinKey(label = digit, enabled = lockoutRemaining == 0L) {
                            haptic()
                            error = false
                            if (pin.length < 6) {
                                pin += digit
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                // Biometric or empty slot
                if (biometricEnabled && activity != null) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(c.brandSoft)
                            .clickable {
                                haptic()
                                showBiometricPrompt(activity, onSuccess = onUnlocked, onError = { })
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(HishabIcons.Fingerprint, contentDescription = tr("Biometric", "বায়োমেট্রিক"), tint = c.brand, modifier = Modifier.size(28.dp))
                    }
                } else {
                    Spacer(Modifier.size(72.dp))
                }
                PinKey(label = "0", enabled = lockoutRemaining == 0L) {
                    haptic()
                    error = false
                    if (pin.length < 6) pin += "0"
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(enabled = pin.isNotEmpty()) {
                            haptic()
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(HishabIcons.Backspace, contentDescription = tr("Backspace", "মুছুন"), tint = if (pin.isNotEmpty()) c.textPrimary else c.textMuted, modifier = Modifier.size(24.dp))
                }
            }

            Spacer(Modifier.height(4.dp))
            HishabPrimaryButton(
                text = tr("Unlock", "আনলক"),
                enabled = lockoutRemaining == 0L && pin.length >= 4,
                onClick = { submitPin(pin) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                height = 50.dp
            )

            TextButton(onClick = {
                if (activity != null && SecurityStore.canUseBiometric(context)) {
                    showBiometricPrompt(
                        activity,
                        onSuccess = { showNewPin = true },
                        onError = { },
                        title = tr("Confirm it's you", "আপনার পরিচয় নিশ্চিত করুন")
                    )
                } else showReset = true
            }) {
                Text(tr("Forgot PIN?", "PIN ভুলে গেছেন?"), color = c.textSecondary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showNewPin) {
        SetPinDialog(
            onDismiss = { showNewPin = false },
            onConfirm = { newPin ->
                SecurityStore.setPin(context, newPin)
                showNewPin = false
                onUnlocked()
            }
        )
    }

    if (showReset) {
        CountdownConfirmDialog(
            title = tr("Erase all data?", "সব ডেটা মুছবেন?"),
            text = tr(
                "This phone has no screen lock, so the PIN cannot be recovered. Resetting permanently erases ALL accounts and entries from this phone. Only a saved backup can bring them back.",
                "এই ফোনে স্ক্রিন লক নেই, তাই PIN ফিরিয়ে আনা যাবে না। রিসেট করলে এই ফোনের সব হিসাব ও এন্ট্রি স্থায়ীভাবে মুছে যাবে।"
            ),
            confirmLabel = tr("Erase everything", "সব মুছে ফেলুন"),
            onConfirm = { showReset = false; onResetData() },
            onDismiss = { showReset = false }
        )
    }
}

@Composable
private fun PinKey(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = HishabThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(72.dp)
            .pressScale(interactionSource, 0.92f)
            .clip(CircleShape)
            .background(c.surface)
            .border(0.75.dp, c.hairline, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = c.brand.copy(alpha = 0.14f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (AppLanguage.isBangla) localizedNumber(label.toInt()) else label,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium,
            color = if (enabled) c.textPrimary else c.textMuted
        )
    }
}
