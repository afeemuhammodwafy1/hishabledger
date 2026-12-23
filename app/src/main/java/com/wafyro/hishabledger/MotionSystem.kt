package com.wafyro.hishabledger

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/**
 * Centralized motion language for Hishab Ledger 2.0.
 * Smooth, restrained, Apple-inspired springs that respect system reduced-motion preferences.
 */
object HishabMotion {
    val EaseFluid: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseExit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> springGentle() = spring<T>(dampingRatio = 0.84f, stiffness = 360f)
    fun <T> springSnappy() = spring<T>(dampingRatio = 0.78f, stiffness = 480f)
    fun <T> tweenFluid(durationMs: Int = 340, delayMs: Int = 0) =
        tween<T>(durationMillis = durationMs, delayMillis = delayMs, easing = EaseFluid)
}

/** Reads Android's animator duration scale so we respect accessibility / reduced-motion settings. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Subtle scale-down press response for glossy cards and primary buttons. */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.975f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) targetScale else 1f,
        animationSpec = if (reduced) snap() else HishabMotion.springSnappy(),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Lightweight fade + gentle vertical rise on first composition (capped delay for responsiveness). */
fun Modifier.subtleEntrance(delayMs: Int = 0): Modifier = composed {
    val reduced = rememberReducedMotion()
    if (reduced) return@composed this
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = delayMs.coerceAtMost(240), easing = HishabMotion.EaseFluid),
        label = "entrance_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = tween(durationMillis = 380, delayMillis = delayMs.coerceAtMost(240), easing = HishabMotion.EaseFluid),
        label = "entrance_y"
    )
    this.graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/** Tasteful animated Taka counter using tabular numerals so digits never jitter while counting. */
@Composable
fun AnimatedMoneyText(
    value: Long,
    style: TextStyle,
    color: Color,
    prefix: String = "",
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val reduced = rememberReducedMotion()
    val animated by animateFloatAsState(
        targetValue = value.toFloat(),
        animationSpec = if (reduced) snap() else tween(durationMillis = 520, easing = HishabMotion.EaseFluid),
        label = "money_counter"
    )
    val shown = if (reduced) value else animated.toLong()
    Text(
        text = "$prefix${money(shown)}",
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** Quick helper for subtle haptic confirmation on key financial actions. */
@Composable
fun rememberHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    }
}
