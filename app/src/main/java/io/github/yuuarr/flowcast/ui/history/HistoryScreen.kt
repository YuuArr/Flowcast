package io.github.yuuarr.flowcast.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.TxRowItem
import io.github.yuuarr.flowcast.ui.label

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpenTx: (Long) -> Unit, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyColumn(modifier) {
        item {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { vm.setMonth(s.month.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                }
                Text(s.month.label(), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { vm.setMonth(s.month.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                }
            }
        }
        item {
            ChoiceRow(listOf(null) + s.wallets, { it?.id == s.walletId }, { it?.name ?: "Semua dompet" },
                { vm.filterWallet(it?.id) }, Modifier.padding(horizontal = 16.dp))
        }
        item {
            ChoiceRow(listOf(null) + s.categories, { it?.id == s.categoryId }, { it?.name ?: "Semua kategori" },
                { vm.filterCategory(it?.id) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (s.items.isEmpty()) item {
            Text("Tidak ada transaksi.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(s.items, key = { it.id }) { row -> TxRowItem(row) { onOpenTx(row.id) } }
    }
}
