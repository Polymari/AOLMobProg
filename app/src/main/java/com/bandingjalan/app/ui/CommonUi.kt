package com.bandingjalan.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.ui.theme.BrandMotion
import com.bandingjalan.app.ui.theme.E3OliveText
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Round 7 (Stitch prototypes): editorial top bar — optional terracotta
 * eyebrow over a Fraunces headline, hairline below, optional trailing slot.
 * Call sites without [eyebrow] keep the plain M3 title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    eyebrow: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        TopAppBar(
            title = {
                if (eyebrow == null) {
                    Text(title)
                } else {
                    Column {
                        Text(
                            eyebrow,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.5.sp,
                        )
                        Text(title, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    TextButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Text("<", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            },
            actions = { trailing?.invoke() },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun BjMotif(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    filled: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (filled) {
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                } else {
                    Modifier
                },
            )
            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "BJ",
            style = if (size >= 80.dp) {
                MaterialTheme.typography.displayMedium
            } else {
                MaterialTheme.typography.headlineMedium
            },
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
    )
}

/**
 * Round 6 (NN/g handmade trust signal, research note 04): a small
 * hand-drawn terracotta rule used once, under the Dashboard greeting.
 * Drawn in Canvas so the accent is authentic without extra assets.
 */
@Composable
fun JournalRule(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.size(width = 72.dp, height = 6.dp)) {
        val path = Path().apply {
            moveTo(0f, size.height * 0.65f)
            quadraticTo(size.width * 0.35f, size.height * 0.15f, size.width * 0.62f, size.height * 0.45f)
            quadraticTo(size.width * 0.84f, size.height * 0.68f, size.width, size.height * 0.32f)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.75f),
            style = Stroke(width = size.height * 0.32f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun ErrorMessage(text: String?) {
    if (!text.isNullOrBlank()) {
        // Round 5 (NNGroup errors): icon + words together — never color alone.
        Text(
            text = "⚠ $text",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}

/** Label/value row used across detail, compare, and itinerary (missing = "—"). */
@Composable
fun LabeledRow(label: String, value: String, valueColor: Color? = null) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Fixed-set tag chips (FR-02/FR-09). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagChips(selected: Set<String>, onToggle: (String) -> Unit, options: List<String> = ACTIVITY_TAGS) {
    Column {
        // Two chips per row keeps targets >= 48dp and text readable at 200% scale.
        options.chunked(2).forEach { rowTags ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowTags.forEach { tag ->
                    FilterChip(
                        selected = tag in selected,
                        onClick = { onToggle(tag) },
                        leadingIcon = { if (tag in selected) Text("✓") },
                        label = { Text(tag) },
                        modifier = Modifier.padding(end = 8.dp, bottom = 8.dp).heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun InfoCard(content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp)) {
        Text(text)
    }
}

/** "Diperbarui 9 Des 2026, 14.32" — staleness is displayed, never hidden (NFR-04). */
fun formatFetchedAt(epochMillis: Long): String {
    val format = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID"))
    return format.format(epochMillis)
}

/**
 * Honors the device animator-duration setting (the Android equivalent of
 * prefers-reduced-motion): when animations are scaled to 0, counts/meters
 * render their final values immediately (spec §9.3).
 */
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

/** Rupiah amount that counts up to its value (spec §7.2/§9.3); static when reduced-motion. */
@Composable
fun AnimatedRupiah(amount: Long, style: TextStyle = MaterialTheme.typography.titleLarge) {
    if (rememberReducedMotion()) {
        Text(formatRupiah(amount), style = style)
        return
    }
    val animatable = remember { Animatable(0f) }
    LaunchedEffect(amount) {
        animatable.animateTo(
            targetValue = amount.toFloat(),
            animationSpec = tween(BrandMotion.COUNT_DURATION_MS, easing = FastOutSlowInEasing),
        )
    }
    Text(formatRupiah(animatable.value.toLong().coerceAtLeast(0L)), style = style)
}

/**
 * Travel-journal ticket row (spec §9.3 signature): label, dotted leader in
 * the "line" token, amount in the journal voice.
 */
@Composable
fun TicketLeaderRow(label: String, sub: String?, amountText: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (!sub.isNullOrBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall)
            }
        }
        val lineColor = MaterialTheme.colorScheme.outline
        Canvas(
            modifier = Modifier.weight(1f).height(18.dp).padding(horizontal = 8.dp),
        ) {
            drawLine(
                color = lineColor,
                start = Offset(0f, size.height - 4f),
                end = Offset(size.width, size.height - 4f),
                strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 9f)),
            )
        }
        Text(amountText, style = MaterialTheme.typography.titleLarge)
    }
}

/** Rotated rubber-stamp chip ("Pilihan tersimpan") from the E3 journal signature. */
@Composable
fun Stamp(text: String) {
    val terracotta = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .rotate(-3f)
            .border(1.5.dp, terracotta, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = terracotta,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
}

/** Round 7 fit tones for [FitPill]: words + glyph always, color only reinforces. */
enum class FitKind { HEMAT, PAS, LEWAT, NONE }

/**
 * Round 7 (Stitch prototypes): pill with glyph + label — ✓ Hemat/Pas in
 * olive-soft, ! Lewat in error-soft, • Belum ada estimasi in neutral.
 */
@Composable
fun FitPill(text: String, kind: FitKind) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg, glyph) = when (kind) {
        FitKind.HEMAT, FitKind.PAS -> Triple(scheme.secondaryContainer, E3OliveText, "✓")
        FitKind.LEWAT -> Triple(scheme.errorContainer, scheme.error, "!")
        FitKind.NONE -> Triple(scheme.surfaceVariant, scheme.onSurfaceVariant, "•")
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = "$glyph $text",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
}

/** Round 7: circular double-ring rubber stamp (SIAP / TERPILIH). Round 8: [size] lets dense cards shrink it. */
@Composable
fun CircularStamp(text: String, size: Dp = 88.dp) {
    val terracotta = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .rotate(-3f)
            .size(size)
            .border(1.5.dp, terracotta, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.86f)
                .border(1.dp, terracotta.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = terracotta,
                style = if (size >= 88.dp) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.labelLarge
                },
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
