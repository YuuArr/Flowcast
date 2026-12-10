package io.github.yuuarr.flowcast.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.CircleAction
import io.github.yuuarr.flowcast.ui.CircleIconButton
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.SectionHeader
import io.github.yuuarr.flowcast.ui.TxRowItem
import io.github.yuuarr.flowcast.ui.theme.Brand

private val walletColors = listOf(Brand.Lime, Color(0xFFBFE3FF), Color(0xFFFFD6A5), Color(0xFFE5D4FF), Color(0xFFC9F2E0))

@Composable
fun HomeScreen(
    vm: HomeViewModel, onAdd: () -> Unit, onOpenTx: (Long) -> Unit, onAi: () -> Unit, onAsk: () -> Unit,
    onSummary: () -> Unit, onHistory: () -> Unit = {}, onWallets: () -> Unit = {}, modifier: Modifier = Modifier,
    userName: String = "", onRename: (String) -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editingName by remember { mutableStateOf(false) }
    if (editingName) NameDialog(userName, onDismiss = { editingName = false }) { onRename(it); editingName = false }
    LazyColumn(
        modifier.fillMaxWidth().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(state.greeting, userName, { editingName = true }, onAsk) }
        item { BalanceCard(state, onAdd, onSummary) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CircleAction("Catat", Icons.Filled.Edit, onAdd)
                CircleAction("Tambah\ncepat", Icons.Filled.Add, onAi, highlight = true)
                CircleAction("Tanya", Icons.Filled.Search, onAsk)
                CircleAction("Laporan", Icons.Filled.DateRange, onSummary)
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 14.dp)) {
                    SectionHeader("Dompet", "Kelola", onWallets)
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(state.wallets.withIndex().toList(), key = { it.value.id }) { (i, w) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                                Box(Modifier.size(52.dp).clip(CircleShape).background(walletColors[i % walletColors.size]),
                                    contentAlignment = Alignment.Center) {
                                    Text(w.name.take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Brand.Ink)
                                }
                                Text(w.name, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                Text(Rupiah.format(w.balance), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SectionHeader("Aktivitas terbaru", "Lihat semua", onHistory)
                    if (state.recent.isEmpty()) Text(
                        "Belum ada transaksi bulan ini. Tekan \"Tambah cepat\" lalu ketik misalnya \"makan 15rb\".",
                        Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.recent.forEachIndexed { i, row ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant)
                        TxRowItem(row) { onOpenTx(row.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(greeting: String, name: String, onAvatar: () -> Unit, onAsk: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val initial = initialOf(name)
        Surface(onClick = onAvatar, shape = CircleShape, color = Brand.Ink, modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (initial.isEmpty()) Icon(Icons.Filled.Person, "Isi nama", tint = Brand.Lime)
                else Text(initial, color = Brand.Lime, fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(welcomeFor(name), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CircleIconButton(Icons.Filled.Send, "Tanya AI", onAsk)
    }
}

@Composable
private fun BalanceCard(state: HomeState, onAdd: () -> Unit, onSummary: () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = Brand.Ink, contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().height(196.dp)) {
        Row(Modifier.padding(18.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("FLOWCAST", fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Surface(onClick = onSummary, shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink) {
                        Text(state.monthLabel, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                Column {
                    Text("Total saldo", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
                    Text(Rupiah.format(state.totalBalance), fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column {
                        Text("Keluar bulan ini", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                        Text(Rupiah.format(state.monthExpense), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Column {
                        Text("Masuk", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                        Text(Rupiah.format(state.monthIncome), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Brand.Lime)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(onClick = onAdd, shape = RoundedCornerShape(22.dp), color = Brand.Lime, contentColor = Brand.Ink,
                modifier = Modifier.width(54.dp).fillMaxHeight()) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, "Catat transaksi", Modifier.size(28.dp)) }
            }
        }
    }
}

/** Asks for the nickname shown on Home. */
@Composable
fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nama panggilan") },
        text = {
            OutlinedTextField(text, { text = it.take(20) }, singleLine = true, placeholder = { Text("mis. Yudis") },
                supportingText = { Text("Hanya disimpan di HP ini.") })
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
