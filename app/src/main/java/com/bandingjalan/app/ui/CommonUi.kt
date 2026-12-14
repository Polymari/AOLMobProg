package com.bandingjalan.app.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.ui.theme.BrandMotion
import com.bandingjalan.app.ui.theme.E3CardSurface
import com.bandingjalan.app.ui.theme.E3Error
import com.bandingjalan.app.ui.theme.E3ErrorContainer
import com.bandingjalan.app.ui.theme.E3Line
import com.bandingjalan.app.ui.theme.E3Olive
import com.bandingjalan.app.ui.theme.E3OliveText
import com.bandingjalan.app.ui.theme.E3Paper
import com.bandingjalan.app.ui.theme.E3PrimaryBorder
import com.bandingjalan.app.ui.theme.E3PrimaryContainer
import com.bandingjalan.app.ui.theme.E3SecondaryBorder
import com.bandingjalan.app.ui.theme.E3SecondaryContainer
import com.bandingjalan.app.ui.theme.E3SurfaceContainer
import com.bandingjalan.app.ui.theme.E3Terracotta
import com.bandingjalan.app.ui.theme.E3TerracottaAccent
import com.bandingjalan.app.ui.theme.E3TerracottaText
import java.text.SimpleDateFormat
import java.util.Locale

enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    Dashboard("dashboard", "Beranda", Icons.Rounded.Home),
    Explore("explore", "Jelajahi", Icons.Rounded.Explore),
    History("history", "Riwayat", Icons.Rounded.History),
    Profile("profile", "Profil", Icons.Rounded.Person),
}

/**
 * Clean editorial top bar on warm journal paper with real vector back icon,
 * optional tracked terracotta eyebrow, Fraunces title, and right-padded actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    eyebrow: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (leading != null) {
                        leading()
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    if (eyebrow == null) {
                        Text(
                            title,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Column {
                            Text(
                                eyebrow.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = E3TerracottaAccent,
                                letterSpacing = 1.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            actions = {
                if (trailing != null) {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        trailing()
                    }
                }
            },
        )
        HorizontalDivider(color = E3Line, thickness = 1.dp)
    }
}

/** Persistent bottom navigation bar shared across the 4 top-level tabs. */
@Composable
fun AppBottomBar(
    current: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    Surface(
        color = E3CardSurface,
        tonalElevation = 0.dp,
    ) {
        Column {
            HorizontalDivider(color = E3Line, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == current
                    val bgColor = if (selected) E3PrimaryContainer else Color.Transparent
                    val tint = if (selected) E3Terracotta else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !selected) { onSelect(tab) }
                            .padding(vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(bgColor)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Crisp ivory Travel Journal card with delicate hairline border. */
@Composable
fun JournalCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    oliveTint: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val bg = when {
        highlighted -> E3PrimaryContainer
        oliveTint -> E3SecondaryContainer
        else -> E3CardSurface
    }
    val border = when {
        highlighted -> BorderStroke(1.dp, E3PrimaryBorder)
        oliveTint -> BorderStroke(1.dp, E3SecondaryBorder)
        else -> BorderStroke(1.dp, E3Line)
    }
    val shape = RoundedCornerShape(16.dp)
    val baseModifier = modifier
        .fillMaxWidth()
        .padding(vertical = 5.dp)
        .let { m -> if (onClick != null) m.clip(shape).clickable(onClick = onClick) else m }

    Card(
        modifier = baseModifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = bg),
        border = border,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    JournalCard(modifier = modifier, highlighted = highlighted, content = content)
}

@Composable
fun BjMotif(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    filled: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) E3PrimaryContainer else E3CardSurface)
            .border(1.5.dp, E3Terracotta, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.84f)
                .border(0.75.dp, E3Terracotta.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "BJ",
                style = when {
                    size >= 80.dp -> MaterialTheme.typography.displaySmall
                    size >= 44.dp -> MaterialTheme.typography.titleLarge
                    else -> MaterialTheme.typography.labelLarge
                },
                color = E3Terracotta,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = E3Terracotta,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** Small hand-drawn terracotta accent rule beneath hero greetings. */
@Composable
fun JournalRule(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 56.dp, height = 5.dp)) {
        val path = Path().apply {
            moveTo(0f, size.height * 0.65f)
            quadraticTo(size.width * 0.35f, size.height * 0.15f, size.width * 0.65f, size.height * 0.5f)
            quadraticTo(size.width * 0.85f, size.height * 0.72f, size.width, size.height * 0.3f)
        }
        drawPath(
            path = path,
            color = E3TerracottaAccent.copy(alpha = 0.85f),
            style = Stroke(width = size.height * 0.42f, cap = StrokeCap.Round),
        )
    }
}

/** Perforated travel-ticket divider with half-circle edge cutouts and dashed rule. */
@Composable
fun TicketDivider(
    modifier: Modifier = Modifier,
    topColor: Color = Color.Transparent,
    bottomColor: Color = Color.Transparent,
    cutoutColor: Color = E3Paper,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(20.dp)) {
        val y = size.height / 2f
        val r = 8.dp.toPx()
        if (topColor != Color.Transparent) {
            drawRect(color = topColor, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, y))
        }
        if (bottomColor != Color.Transparent) {
            drawRect(color = bottomColor, topLeft = Offset(0f, y), size = androidx.compose.ui.geometry.Size(size.width, size.height - y))
        }
        drawLine(
            color = E3Line,
            start = Offset(r + 6.dp.toPx(), y),
            end = Offset(size.width - r - 6.dp.toPx(), y),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
        drawCircle(color = cutoutColor, radius = r, center = Offset(0f, y))
        drawCircle(color = cutoutColor, radius = r, center = Offset(size.width, y))
    }
}

@Composable
fun ErrorMessage(text: String?) {
    if (!text.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(E3ErrorContainer)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = E3Error,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = E3Error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Label/value row used across detail, compare, and itinerary (missing = "—"). */
@Composable
fun LabeledRow(
    label: String,
    value: String,
    valueColor: Color? = null,
    boldValue: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (boldValue) FontWeight.SemiBold else FontWeight.Medium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

/** Clean wrapping tag chips using FlowRow (FR-02/FR-09). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TagChips(
    selected: Set<String>,
    onToggle: (String) -> Unit,
    options: List<String> = ACTIVITY_TAGS,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { tag ->
            val isSelected = tag in selected
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(tag) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    null
                },
                label = { Text(tag, style = MaterialTheme.typography.labelLarge) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = E3CardSurface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = E3SecondaryContainer,
                    selectedLabelColor = E3OliveText,
                    selectedLeadingIconColor = E3Olive,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = E3Line,
                    selectedBorderColor = E3SecondaryBorder,
                ),
                modifier = Modifier.heightIn(min = 42.dp),
            )
        }
    }
}

/** Clean 3-tab / N-tab pill segmented control inside a warm track. */
@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(E3SurfaceContainer)
            .border(1.dp, E3Line, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) E3CardSurface else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(1.dp, E3Line, RoundedCornerShape(10.dp))
                        else Modifier,
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) E3Terracotta else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Subtle metric pill badge (icon + concise text). */
@Composable
fun MetricPill(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = E3SurfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = E3Terracotta,
            contentColor = Color(0xFFFFFDF9),
            disabledContainerColor = E3SurfaceContainer,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .heightIn(min = 52.dp),
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** "Diperbarui 9 Des 2026, 14:32" — staleness is displayed, never hidden (NFR-04). */
fun formatFetchedAt(epochMillis: Long): String {
    val format = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID"))
    return format.format(epochMillis)
}

/** Format ISO "2026-12-11" → "11 Des 2026" for display; falls back to raw string. */
fun formatIndonesianDate(iso: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!
    SimpleDateFormat("d MMM yyyy", Locale("in", "ID")).format(parsed)
}.getOrDefault(iso)

/** Short day+month label ("9 Des") for weather strips. */
fun shortWeatherDate(iso: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!
    SimpleDateFormat("d MMM", Locale("in", "ID")).format(parsed)
}.getOrDefault(iso)

/** Material Rounded weather icon tinted to match condition (with day/night awareness). */
@Composable
fun WeatherIcon(
    code: Int?,
    modifier: Modifier = Modifier.size(22.dp),
    isDay: Boolean = true,
) {
    val (icon, tint) = when (code) {
        0 -> if (isDay) Icons.Rounded.WbSunny to Color(0xFFD9822B) else Icons.Rounded.NightsStay to Color(0xFF4A5880)
        1, 2 -> if (isDay) Icons.Rounded.WbCloudy to Color(0xFFC98A3C) else Icons.Rounded.NightsStay to Color(0xFF5D6B8C)
        3, 45, 48 -> Icons.Rounded.Cloud to MaterialTheme.colorScheme.onSurfaceVariant
        51, 53, 55, 56, 57 -> Icons.Rounded.Grain to Color(0xFF4B7B9C)
        61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop to Color(0xFF3A6C8E)
        71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit to Color(0xFF5D8AA8)
        95, 96, 99 -> Icons.Rounded.Thunderstorm to E3Terracotta
        else -> Icons.Rounded.Cloud to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = modifier)
}

/** Honors device animator-duration scale for reduced motion (§9.3). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

/** Rupiah amount that counts up to its value (§7.2/§9.3); static when reduced-motion. */
@Composable
fun AnimatedRupiah(
    amount: Long,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    if (rememberReducedMotion()) {
        Text(formatRupiah(amount), style = style, color = color)
        return
    }
    val animatable = remember { Animatable(0f) }
    LaunchedEffect(amount) {
        animatable.animateTo(
            targetValue = amount.toFloat(),
            animationSpec = tween(BrandMotion.COUNT_DURATION_MS, easing = FastOutSlowInEasing),
        )
    }
    Text(formatRupiah(animatable.value.toLong().coerceAtLeast(0L)), style = style, color = color)
}

/** Travel-journal ticket row: label, dotted leader in hairline token, Fraunces amount. */
@Composable
fun TicketLeaderRow(label: String, sub: String?, amountText: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (!sub.isNullOrBlank()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Canvas(
            modifier = Modifier.weight(1f).height(16.dp).padding(horizontal = 8.dp),
        ) {
            drawLine(
                color = E3Line,
                start = Offset(0f, size.height - 4f),
                end = Offset(size.width, size.height - 4f),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 8f)),
            )
        }
        Text(
            amountText,
            style = MaterialTheme.typography.titleMedium,
            color = E3TerracottaText,
        )
    }
}

/** Rotated rubber-stamp chip from the E3 journal signature. */
@Composable
fun Stamp(text: String) {
    Box(
        modifier = Modifier
            .rotate(-4f)
            .border(1.5.dp, E3Terracotta, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text.uppercase(),
            color = E3Terracotta,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
    }
}

enum class FitKind { HEMAT, PAS, LEWAT, NONE }

/** Semantic status pill with crisp vector icon + words (never color alone). */
@Composable
fun FitPill(
    text: String,
    kind: FitKind,
    iconOverride: ImageVector? = null,
) {
    val (bg, border, fg, defaultIcon) = when (kind) {
        FitKind.HEMAT, FitKind.PAS -> Quad(E3SecondaryContainer, E3SecondaryBorder, E3OliveText, Icons.Rounded.CheckCircle)
        FitKind.LEWAT -> Quad(E3ErrorContainer, E3Error.copy(alpha = 0.25f), E3Error, Icons.Rounded.WarningAmber)
        FitKind.NONE -> Quad(E3SurfaceContainer, E3Line, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Info)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = iconOverride ?: defaultIcon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

/** Circular double-ring passport/journal rubber stamp (SIAP / TERPILIH). */
@Composable
fun CircularStamp(text: String, size: Dp = 76.dp) {
    val stampColor = E3TerracottaAccent
    Box(
        modifier = Modifier
            .rotate(-8f)
            .size(size)
            .border(1.5.dp, stampColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.84f)
                .border(1.dp, stampColor.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text.uppercase(),
                color = stampColor,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (size >= 76.dp) 10.sp else 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
