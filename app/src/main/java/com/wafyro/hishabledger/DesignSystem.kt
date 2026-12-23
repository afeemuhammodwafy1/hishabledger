package com.wafyro.hishabledger

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Glossy hero financial card with Deep Forest layered depth, delicate diagonal
 * specular reflection, and soft hairline inner rim. Never neon, never gaudy.
 */
@Composable
fun HeroLedgerCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (c.isDark) 6.dp else 10.dp,
                shape = shape,
                ambientColor = c.heroEnd.copy(alpha = 0.18f),
                spotColor = c.heroEnd.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(c.heroStart, c.heroMid, c.heroEnd),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 650f)
                )
            )
            .drawBehind {
                // Restrained top-left specular gloss reflection
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = if (c.isDark) 0.08f else 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.04f),
                        radius = size.width * 0.68f
                    )
                )
                // Delicate bottom-right Champagne Bronze ambient warmth
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(c.champagne.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.94f, size.height * 0.96f),
                        radius = size.width * 0.48f
                    )
                )
            }
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = if (c.isDark) 0.14f else 0.22f), Color.White.copy(alpha = 0.04f))
                ),
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            content = content
        )
    }
}

/**
 * Refined elevated white/graphite surface card with restrained soft shadow
 * and delicate top-edge specular highlight rim.
 */
@Composable
fun LayeredCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val c = HishabThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    val bg = containerColor ?: c.surface
    val interactionSource = remember { MutableInteractionSource() }
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (c.isDark) c.glossHighlight else Color.White,
            c.hairline.copy(alpha = if (c.isDark) 0.85f else 0.95f)
        )
    )

    val clickMod = if (onClick != null) {
        Modifier
            .pressScale(interactionSource, 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = c.brand.copy(alpha = 0.08f)),
                role = Role.Button,
                onClick = onClick
            )
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!c.isDark) Modifier.shadow(
                    elevation = 2.dp,
                    shape = shape,
                    ambientColor = c.shadowAmbient.copy(alpha = 0.04f),
                    spotColor = c.shadowAmbient.copy(alpha = 0.05f)
                ) else Modifier
            )
            .clip(shape)
            .background(bg)
            .border(0.75.dp, borderBrush, shape)
            .then(clickMod)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

/** Consistent soft icon badge container used in cards, rows, and headers. */
@Composable
fun GlossIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp,
    cornerRadius: Dp = 14.dp,
    containerColor: Color? = null,
    tint: Color? = null
) {
    val c = HishabThemeTokens.colors
    val bg = containerColor ?: c.brandSoft
    val fg = tint ?: c.brand
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .border(
                width = 0.6.dp,
                color = if (c.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.7f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(iconSize))
    }
}

/** Small pill label for semantic status (Due, Payment, Recommended, Offline, etc.). */
@Composable
fun SemanticPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    val c = HishabThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary
        )
        if (trailingText != null && onTrailingClick != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelLarge,
                color = c.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTrailingClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun HishabPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    height: Dp = 54.dp
) {
    val c = HishabThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val bg = containerColor ?: if (c.isDark) c.brandStrong else c.brand
    val fg = contentColor ?: if (c.isDark) c.onBrandSolid else c.onBrand
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = c.surfaceSubtle,
            disabledContentColor = c.textMuted
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier.height(height).pressScale(interactionSource, 0.98f)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun HishabSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color? = null,
    height: Dp = 54.dp
) {
    val c = HishabThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val fg = tint ?: c.textPrimary
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.hairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.surface,
            contentColor = fg
        ),
        modifier = modifier.height(height).pressScale(interactionSource, 0.98f)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Refined empty-state composition with soft icon enclosure and clear copy. */
@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = HishabThemeTokens.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(c.brandSoft)
                .border(0.75.dp, if (c.isDark) c.glossRim else Color.White, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.brand, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            HishabPrimaryButton(text = actionLabel, onClick = onAction, icon = HishabIcons.Plus, height = 46.dp)
        }
    }
}

/** Primary top-level destinations for the custom floating bottom navigation bar. */
enum class MainTab(val route: String) {
    HOME("home"),
    ACCOUNTS("accounts"),
    REPORTS("reports"),
    SETTINGS("settings")
}

@Composable
fun FloatingGlassNavBar(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    val reduced = rememberReducedMotion()
    val haptic = rememberHaptic()
    val bn = AppLanguage.isBangla
    val barShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = if (c.isDark) 8.dp else 8.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.36f else 0.06f),
                    spotColor = Color.Black.copy(alpha = if (c.isDark) 0.36f else 0.08f)
                )
                .clip(barShape)
                .background(c.glassSurface)
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.96f),
                            c.hairline.copy(alpha = 0.95f)
                        )
                    ),
                    shape = barShape
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            NavTabItem(
                label = if (bn) "হোম" else "Home",
                icon = HishabIcons.Dashboard,
                selectedIcon = HishabIcons.DashboardFilled,
                selected = current == MainTab.HOME,
                reduced = reduced,
                onClick = { haptic(); onSelect(MainTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            NavTabItem(
                label = if (bn) "হিসাব" else "Accounts",
                icon = HishabIcons.Accounts,
                selectedIcon = HishabIcons.AccountsFilled,
                selected = current == MainTab.ACCOUNTS,
                reduced = reduced,
                onClick = { haptic(); onSelect(MainTab.ACCOUNTS) },
                modifier = Modifier.weight(1f)
            )

            // Center tactile quick-add button
            Box(
                modifier = Modifier.padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val addInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pressScale(addInteraction, 0.92f)
                        .shadow(
                            elevation = if (c.isDark) 4.dp else 6.dp,
                            shape = CircleShape,
                            ambientColor = c.heroEnd.copy(alpha = 0.25f),
                            spotColor = c.heroEnd.copy(alpha = 0.28f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(c.heroStart, c.heroEnd)
                            )
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.22f)),
                            onClick = { haptic(); onQuickAdd() }
                        )
                        .semantics { contentDescription = if (bn) "নতুন হিসাব" else "Add account" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        HishabIcons.Plus,
                        contentDescription = null,
                        tint = c.onBrandSolid,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            NavTabItem(
                label = if (bn) "রিপোর্ট" else "Reports",
                icon = HishabIcons.Reports,
                selectedIcon = HishabIcons.ReportsFilled,
                selected = current == MainTab.REPORTS,
                reduced = reduced,
                onClick = { haptic(); onSelect(MainTab.REPORTS) },
                modifier = Modifier.weight(1f)
            )
            NavTabItem(
                label = if (bn) "সেটিংস" else "Settings",
                icon = HishabIcons.Settings,
                selectedIcon = HishabIcons.SettingsFilled,
                selected = current == MainTab.SETTINGS,
                reduced = reduced,
                onClick = { haptic(); onSelect(MainTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    icon: ImageVector,
    selectedIcon: ImageVector,
    selected: Boolean,
    reduced: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HishabThemeTokens.colors
    val tint by animateColorAsState(
        targetValue = if (selected) c.brand else c.textMuted,
        animationSpec = if (reduced) snap() else HishabMotion.tweenFluid(220),
        label = "nav_tint"
    )
    val pillWidth by animateDpAsState(
        targetValue = if (selected) 18.dp else 0.dp,
        animationSpec = if (reduced) snap() else HishabMotion.springSnappy(),
        label = "nav_indicator"
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier
                .width(pillWidth)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (selected) c.brand else Color.Transparent)
        )
    }
}
