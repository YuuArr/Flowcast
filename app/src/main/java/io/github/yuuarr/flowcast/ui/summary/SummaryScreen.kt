package io.github.yuuarr.flowcast.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.label

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(vm: SummaryViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(topBar = {
        TopAppBar(title = { Text("Ringkasan bulanan") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { vm.setMonth(s.month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                }
                Text(s.month.label(), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { vm.setMonth(s.month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                }
            }
            val sum = s.summary ?: return@Column
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Pengeluaran", style = MaterialTheme.typography.labelLarge)
                    Text(Rupiah.format(sum.totalExpense), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Pemasukan ${Rupiah.format(sum.totalIncome)} · Sisa ${Rupiah.format(sum.totalIncome - sum.totalExpense)}")
                }
            }
            if (sum.byCategory.isEmpty()) Text("Belum ada pengeluaran.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val max = sum.byCategory.maxOfOrNull { it.second } ?: 1L
            sum.byCategory.forEach { (name, amount) ->
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name)
                        Text(Rupiah.format(amount), fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(progress = { amount.toFloat() / max }, modifier = Modifier.fillMaxWidth())
                    Text(sum.changeVsPrevPct[name]?.let { if (it >= 0) "▲ $it% dari bulan lalu" else "▼ ${-it}% dari bulan lalu" }
                        ?: "baru bulan ini", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (sum.topItems.isNotEmpty()) {
                Text("Pengeluaran terbesar", style = MaterialTheme.typography.titleSmall)
                sum.topItems.forEach { t ->
                    Text("${Rupiah.format(t.amount)} · ${t.merchant ?: t.note.ifBlank { t.occurredAt.toLocalDate().toString() }}")
                }
            }
            OutlinedButton(onClick = vm::loadInsight, enabled = !s.insightBusy) {
                Text(if (s.insightBusy) "Meminta insight…" else "Minta insight AI")
            }
            s.insight?.let { Card(Modifier.fillMaxWidth()) { Text(it, Modifier.padding(16.dp)) } }
        }
    }
}
