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

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpenTx: (Long) -> Unit, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyColumn(modifier.statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Riwayat", "${s.items.size} transaksi") }
        item {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = io.github.yuuarr.flowcast.ui.edge(), modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.setMonth(s.month.minusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Bulan sebelumnya")
                    }
                    Surface(shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink, modifier = Modifier.weight(1f)) {
                        Text(s.month.label(), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp))
                    }
                    IconButton(onClick = { vm.setMonth(s.month.plusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Bulan berikutnya")
                    }
                }
            }
        }
        item {
            ChoiceRow(listOf(null) + s.wallets, { it?.id == s.walletId }, { it?.name ?: "Semua dompet" },
                { vm.filterWallet(it?.id) })
        }
        item {
            ChoiceRow(listOf(null) + s.categories, { it?.id == s.categoryId }, { it?.name ?: "Semua kategori" },
                { vm.filterCategory(it?.id) })
        }
        item {
            Panel {
                Column(Modifier.padding(vertical = 6.dp)) {
                    if (s.items.isEmpty()) Text("Tidak ada transaksi.", Modifier.padding(16.dp),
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
