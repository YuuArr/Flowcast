package io.github.yuuarr.flowcast.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.TxRowItem

@Composable
fun HomeScreen(vm: HomeViewModel, onAdd: () -> Unit, onOpenTx: (Long) -> Unit, onAi: () -> Unit, onAsk: () -> Unit, onSummary: () -> Unit, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAdd, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Catat") })
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item {
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Pengeluaran ${state.monthLabel}", style = MaterialTheme.typography.labelLarge)
                        Text(Rupiah.format(state.monthExpense), style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold)
                        Text("Pemasukan ${Rupiah.format(state.monthIncome)}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                androidx.compose.material3.OutlinedButton(onClick = onAi, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text("Catat dengan AI: ketik bebas atau foto struk")
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = onAsk, modifier = Modifier.weight(1f)) { Text("Tanya AI") }
                    androidx.compose.material3.OutlinedButton(onClick = onSummary, modifier = Modifier.weight(1f)) { Text("Ringkasan") }
                }
            }
            item {
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.wallets) { w ->
                        Card { Column(Modifier.padding(12.dp)) {
                            Text(w.name, style = MaterialTheme.typography.labelMedium)
                            Text(Rupiah.format(w.balance), fontWeight = FontWeight.SemiBold)
                        } }
                    }
                }
            }
            item {
                Row(Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp)) {
                    Text("Transaksi bulan ini", style = MaterialTheme.typography.titleSmall)
                }
            }
            if (state.recent.isEmpty()) item {
                Text("Belum ada transaksi. Tekan \"Catat\" untuk mulai.", Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(state.recent, key = { it.id }) { row -> TxRowItem(row) { onOpenTx(row.id) } }
        }
    }
}
