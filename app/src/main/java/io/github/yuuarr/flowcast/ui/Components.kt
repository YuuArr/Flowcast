package io.github.yuuarr.flowcast.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.theme.Brand

/** One-line horizontal choice list (wallets, categories, types) as rounded pills. */
@Composable
fun <T> ChoiceRow(
    options: List<T>,
    selected: (T) -> Boolean,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { option ->
            val on = selected(option)
            FilterChip(
                selected = on, onClick = { onSelect(option) }, label = { Text(label(option)) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = Brand.Ink, selectedLabelColor = Color.White,
                ),
                border = if (on) null else FilterChipDefaults.filterChipBorder(true, false,
                    borderColor = MaterialTheme.colorScheme.outline),
            )
        }
    }
}

private val categoryEmoji = mapOf(
    "Makan" to "🍜", "Minuman & Jajan" to "☕", "Transportasi" to "🛵", "Belanja" to "🛍️",
    "Pulsa & Internet" to "📶", "Tagihan" to "🧾", "Kos/Rumah" to "🏠", "Kesehatan" to "💊",
    "Hiburan" to "🎬", "Pendidikan" to "📚", "Gaji/Uang Saku" to "💰", "Penyesuaian saldo" to "⚖️",
)

fun emojiFor(category: String?, type: TxType): String = when {
    type == TxType.TRANSFER -> "🔁"
    category != null -> categoryEmoji[category] ?: if (type == TxType.INCOME) "💵" else "📦"
    else -> "📦"
}

/** Circle with an emoji in it (category icon). */
@Composable
fun EmojiBadge(emoji: String, modifier: Modifier = Modifier, background: Color = MaterialTheme.colorScheme.surfaceVariant) {
    Box(modifier.size(44.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(emoji, fontSize = 20.sp)
    }
}

@Composable
fun TxRowItem(row: TxRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(emojiFor(row.categoryName, row.type))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val sign = when (row.type) { TxType.EXPENSE -> "-"; TxType.INCOME -> "+"; TxType.TRANSFER -> "" }
        Text(
            sign + Rupiah.format(row.amount),
            fontWeight = FontWeight.Bold,
            color = if (row.type == TxType.INCOME) Brand.LimeDeep else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** White rounded panel used for every content block. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
        border = edge(), content = content)
}

/** Thin outline that keeps cards apart from the page, in both themes. */
@Composable
fun edge() = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** True on the dark theme (checked from the colours, so previews follow the theme passed in). */
@Composable
fun isDarkTheme() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Ink-black blocks (balance card, nav bar) need a visible edge on the dark theme, whose page is nearly black too. */
@Composable
fun inkEdge(): androidx.compose.foundation.BorderStroke? =
    if (isDarkTheme()) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null

/** "Title ........ Lihat semua >" header inside a panel. */
@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) Row(
            Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(action, style = MaterialTheme.typography.labelMedium)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp))
        }
    }
}

/** Round quick-action button: icon over a small label, lime when [highlight]. */
@Composable
fun CircleAction(label: String, icon: ImageVector, onClick: () -> Unit, highlight: Boolean = false, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, modifier = modifier.size(76.dp), shape = CircleShape,
        color = if (highlight) Brand.Lime else MaterialTheme.colorScheme.surface,
        border = if (highlight) null else edge(),
        contentColor = if (highlight) Brand.Ink else MaterialTheme.colorScheme.onSurface,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 12.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Round icon button on a white disc (header buttons). */
@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit, dark: Boolean = false) {
    Surface(onClick = onClick, shape = CircleShape, modifier = Modifier.size(44.dp),
        color = if (dark) Brand.Ink else MaterialTheme.colorScheme.surface,
        border = if (dark) inkEdge() else edge(),
        contentColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size(20.dp)) }
    }
}

fun TxType.label() = when (this) {
    TxType.EXPENSE -> "Pengeluaran"
    TxType.INCOME -> "Pemasukan"
    TxType.TRANSFER -> "Transfer"
}

/** Big bold page title for the tab screens. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
