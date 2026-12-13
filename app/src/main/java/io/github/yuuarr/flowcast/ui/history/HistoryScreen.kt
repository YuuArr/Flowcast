package io.github.yuuarr.flowcast.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.yuuarr.flowcast.ui.theme.Brand
import io.github.yuuarr.flowcast.ui.ScreenTitle
import io.github.yuuarr.flowcast.ui.Panel
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.TxRowItem
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.FlowIcons
import io.github.yuuarr.flowcast.ui.edge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpenTx: (Long) -> Unit, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    HistoryContent(s, vm::setMonth, vm::setQuery, vm::selectDay, vm::filterWallet, vm::filterCategory, onOpenTx, modifier)
}

@Composable
fun HistoryContent(
    s: HistoryState,
    setMonth: (YearMonth) -> Unit, setQuery: (String) -> Unit, selectDay: (LocalDate?) -> Unit,
    filterWallet: (Long?) -> Unit, filterCategory: (Long?) -> Unit,
    onOpenTx: (Long) -> Unit, modifier: Modifier = Modifier, calendarOn: Boolean = false,
) {
    var calendar by rememberSaveable { mutableStateOf(calendarOn) }
    val searching = s.query.isNotBlank()
    LazyColumn(modifier.statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ScreenTitle("Riwayat", if (searching) "${s.items.size} hasil" else "${s.items.size} transaksi")
                }
                IconButton(onClick = { calendar = !calendar }) {
                    Icon(if (calendar) FlowIcons.ListView else FlowIcons.Calendar,
                        if (calendar) "Tampilan daftar" else "Tampilan kalender")
                }
            }
        }
        item {
            OutlinedTextField(s.query, setQuery, Modifier.fillMaxWidth(), singleLine = true,
                shape = CircleShape,
                placeholder = { Text("Cari nama, detail, atau nominal (18rb)") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = if (searching) {
                    { IconButton(onClick = { setQuery("") }) { Icon(Icons.Filled.Close, "Hapus pencarian") } }
                } else null)
        }
        if (!searching) item {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = io.github.yuuarr.flowcast.ui.edge(), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { setMonth(s.month.minusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                    }
                    Surface(shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink, modifier = Modifier.weight(1f)) {
                        Text(s.month.label(), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp))
                    }
                    IconButton(onClick = { setMonth(s.month.plusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                    }
                }
            }
        }
        item {
            ChoiceRow(listOf(null) + s.wallets, { it?.id == s.walletId }, { it?.name ?: "Semua dompet" },
                { filterWallet(it?.id) })
        }
        item {
            ChoiceRow(listOf(null) + s.categories, { it?.id == s.categoryId }, { it?.name ?: "Semua kategori" },
                { filterCategory(it?.id) })
        }
        if (calendar && !searching) item { CalendarPanel(s, selectDay) }
        item {
            Panel {
                Column(Modifier.padding(vertical = 6.dp)) {
                    if (s.items.isEmpty()) Text(when {
                        searching -> "Tidak ada yang cocok dengan \"${s.query.trim()}\"."
                        s.day != null -> "Tidak ada transaksi tanggal ${s.day.dayOfMonth}."
                        else -> "Tidak ada transaksi."
                    }, Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.items.forEachIndexed { i, row ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant)
                        TxRowItem(row) { onOpenTx(row.id) }
                    }
                }
            }
        }
    }
}

/** Month grid: each day tinted by how much was spent; tap a day to list only that day. */
@Composable
private fun CalendarPanel(s: HistoryState, selectDay: (LocalDate?) -> Unit) {
    val max = s.dailyExpense.values.maxOrNull() ?: 0L
    val first = s.month.atDay(1)
    val lead = first.dayOfWeek.value - 1 // Monday first
    val cells = List(lead) { null } + (1..s.month.lengthOfMonth()).map { s.month.atDay(it) }
    Panel {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
                listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            cells.chunked(7).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { day -> DayCell(day, s, max, selectDay, Modifier.weight(1f)) }
                    repeat(7 - week.size) { Box(Modifier.weight(1f)) }
                }
            }
            Text(
                "Total ${s.month.label()}: ${io.github.yuuarr.flowcast.core.Rupiah.format(s.dailyExpense.values.sum())}" +
                    if (s.day != null) " · ketuk lagi tanggal ${s.day.dayOfMonth} untuk sebulan penuh" else " · ketuk tanggal",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun DayCell(day: LocalDate?, s: HistoryState, max: Long, selectDay: (LocalDate?) -> Unit, modifier: Modifier) {
    if (day == null) { Box(modifier); return }
    val spent = s.dailyExpense[day] ?: 0L
    val strength = if (max == 0L || spent == 0L) 0f else 0.25f + 0.75f * spent / max
    val selected = s.day == day
    val shape = RoundedCornerShape(10.dp)
    val text = if (strength > 0.6f) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        modifier.aspectRatio(0.9f).background(if (strength > 0f) Brand.Danger.copy(alpha = strength) else Color.Transparent, shape)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable { selectDay(day) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${day.dayOfMonth}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = text)
            if (spent > 0) Text(shortAmount(spent), fontSize = 9.sp, color = text, maxLines = 1)
        }
    }
}

/** 1.250.000 -> "1,3jt", 45.000 -> "45rb". */
internal fun shortAmount(v: Long): String = when {
    v >= 1_000_000 -> String.format(java.util.Locale.forLanguageTag("id-ID"), "%.1fjt", v / 1_000_000.0).replace(",0jt", "jt")
    v >= 1_000 -> "${v / 1_000}rb"
    else -> "$v"
}
