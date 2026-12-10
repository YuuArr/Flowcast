package io.github.yuuarr.flowcast.ui.summary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.CircleIconButton
import io.github.yuuarr.flowcast.ui.EmojiBadge
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.SectionHeader
import io.github.yuuarr.flowcast.ui.emojiFor
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.theme.Brand
import java.time.format.TextStyle
import java.util.Locale

private val id = Locale.forLanguageTag("id-ID")

@Composable
fun SummaryScreen(vm: SummaryViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
            Text("Laporan", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
        }
        // month switcher as a pill
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = io.github.yuuarr.flowcast.ui.edge(), modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.setMonth(s.month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                }
                Surface(shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink, modifier = Modifier.weight(1f)) {
                    Text(s.month.label(), style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                IconButton(onClick = { vm.setMonth(s.month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                }
            }
        }
        val sum = s.summary ?: return@Column
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Pemasukan", Rupiah.format(sum.totalIncome), "masuk bulan ini", Brand.Lime, Brand.Ink, Modifier.weight(1f))
            val left = sum.totalIncome - sum.totalExpense
            StatCard("Pengeluaran", Rupiah.format(sum.totalExpense),
                "sisa ${Rupiah.format(left)}", Brand.Ink, Color.White, Modifier.weight(1f))
        }
        Panel {
            Column(Modifier.padding(bottom = 16.dp)) {
                SectionHeader("6 bulan terakhir")
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend(Brand.Lime, "Pemasukan"); Legend(Brand.Ink, "Pengeluaran")
                }
                BarChart(s.history, Modifier.fillMaxWidth().height(190.dp).padding(horizontal = 16.dp, vertical = 12.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    s.history.forEach {
                        Text(it.month.month.getDisplayName(TextStyle.SHORT, id).uppercase(),
                            style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontWeight = if (it.month == s.month) FontWeight.Bold else FontWeight.Normal,
                            color = if (it.month == s.month) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Panel {
            Column(Modifier.padding(bottom = 12.dp)) {
                SectionHeader("Per kategori")
                if (sum.byCategory.isEmpty()) Text("Belum ada pengeluaran.", Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val max = sum.byCategory.maxOfOrNull { it.second } ?: 1L
                sum.byCategory.forEach { (name, amount) ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmojiBadge(emojiFor(name, TxType.EXPENSE))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Row {
                                Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(Rupiah.format(amount), fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { amount.toFloat() / max },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(8.dp).clip(CircleShape),
                                color = Brand.Lime, trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                drawStopIndicator = {},
                            )
                            Text(sum.changeVsPrevPct[name]?.let { if (it >= 0) "▲ $it% dari bulan lalu" else "▼ ${-it}% dari bulan lalu" }
                                ?: "baru bulan ini", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Surface(shape = RoundedCornerShape(28.dp), color = Brand.Ink, contentColor = Color.White, border = io.github.yuuarr.flowcast.ui.inkEdge(), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("✨ Insight AI", style = MaterialTheme.typography.titleMedium, color = Brand.Lime)
                Text(s.insight ?: "Minta AI membaca ringkasan bulan ini dan memberi satu saran kecil.",
                    color = Color.White.copy(alpha = if (s.insight == null) 0.7f else 1f))
                Button(onClick = vm::loadInsight, enabled = !s.insightBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Lime, contentColor = Brand.Ink)) {
                    Text(if (s.insightBusy) "Meminta insight…" else "Minta insight")
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, note: String, bg: Color, fg: Color, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(26.dp), color = bg, contentColor = fg, modifier = modifier.height(132.dp),
        border = if (bg == Brand.Ink) io.github.yuuarr.flowcast.ui.inkEdge() else null) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(shape = CircleShape, color = fg.copy(alpha = 0.1f)) {
                Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(note, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.65f), maxLines = 1)
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 6.dp))
    }
}

/** Pairs of rounded bars per month: lime = income, ink = expense. */
@Composable
private fun BarChart(history: List<MonthBar>, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        if (history.isEmpty()) return@Canvas
        val max = history.maxOf { maxOf(it.expense, it.income) }.coerceAtLeast(1L).toFloat()
        repeat(4) { i ->
            val y = size.height * i / 3f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        val slot = size.width / history.size
        val bar = (slot * 0.26f).coerceAtMost(14.dp.toPx())
        val gap = 3.dp.toPx()
        val r = CornerRadius(bar / 2, bar / 2)
        history.forEachIndexed { i, m ->
            val cx = slot * i + slot / 2
            val hi = (m.income / max) * size.height
            val he = (m.expense / max) * size.height
            if (hi > 0) drawRoundRect(Brand.Lime, Offset(cx - gap / 2 - bar, size.height - hi), Size(bar, hi), r)
            if (he > 0) drawRoundRect(ink, Offset(cx + gap / 2, size.height - he), Size(bar, he), r)
        }
    }
}
