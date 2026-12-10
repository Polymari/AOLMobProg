package com.bandingjalan.app.ui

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
import androidx.compose.ui.unit.dp
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.bandingjalan.app.domain.ACTIVITY_TAGS
import com.bandingjalan.app.domain.formatRupiah
import com.bandingjalan.app.ui.theme.BrandMotion
import java.text.SimpleDateFormat
import java.util.Locale

/** Top bar with an optional text back button (no icon pack in the default template). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTopBar(title: String, onBack: (() -> Unit)? = null) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            if (onBack != null) {
                TextButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Text("<", style = MaterialTheme.typography.headlineSmall)
                }
            }
        },
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun ErrorMessage(text: String?) {
    if (!text.isNullOrBlank()) {
        Text(
            text = text,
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
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(12.dp)) { content() }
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
