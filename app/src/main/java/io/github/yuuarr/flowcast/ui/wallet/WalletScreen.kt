package io.github.yuuarr.flowcast.ui.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import io.github.yuuarr.flowcast.ui.theme.Brand
import io.github.yuuarr.flowcast.ui.ScreenTitle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Wallet

private sealed interface WalletDialog {
    data object Add : WalletDialog
    data class Edit(val wallet: Wallet) : WalletDialog
    data class Adjust(val wallet: Wallet, val balance: Long) : WalletDialog
}

@Composable
fun WalletScreen(vm: WalletViewModel, onTransfer: () -> Unit, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<WalletDialog?>(null) }

    LazyColumn(modifier.statusBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Dompet", "Total ${Rupiah.format(s.items.sumOf { it.balance })}") }
        items(s.items, key = { it.wallet.id }) { item ->
            val dark = s.items.firstOrNull() == item
            Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth(),
                border = if (dark) io.github.yuuarr.flowcast.ui.inkEdge() else io.github.yuuarr.flowcast.ui.edge(),
                color = if (dark) Brand.Ink else MaterialTheme.colorScheme.surface,
                contentColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.Lime), contentAlignment = Alignment.Center) {
                            Text(item.wallet.name.take(1).uppercase(), color = Brand.Ink, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(item.wallet.name, style = MaterialTheme.typography.titleMedium)
                            Text("Saldo awal ${Rupiah.format(item.wallet.openingBalance)}", style = MaterialTheme.typography.bodySmall,
                                color = LocalContentColor.current.copy(alpha = 0.6f))
                        }
                    }
                    Text(Rupiah.format(item.balance), fontSize = 28.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(onClick = { dialog = WalletDialog.Adjust(item.wallet, item.balance) }, shape = CircleShape,
                            color = Brand.Lime, contentColor = Brand.Ink) {
                            Text("Sesuaikan saldo", style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                        Surface(onClick = { dialog = WalletDialog.Edit(item.wallet) }, shape = CircleShape,
                            color = LocalContentColor.current.copy(alpha = 0.08f)) {
                            Text("Ubah", style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { dialog = WalletDialog.Add }) { Text("+ Tambah dompet") }
                androidx.compose.material3.OutlinedButton(onClick = onTransfer) { Text("Transfer") }
            }
        }
        if (s.archived.isNotEmpty()) {
            item {
                Text("Diarsipkan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp))
                Text("Tidak muncul di pilihan dompet dan total saldo.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(s.archived, key = { "a" + it.wallet.id }) { item ->
                io.github.yuuarr.flowcast.ui.Panel {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.wallet.name, style = MaterialTheme.typography.titleSmall)
                            Text("Saldo ${Rupiah.format(item.balance)}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { vm.unarchive(item.wallet) }) { Text("Keluarkan") }
                    }
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        WalletDialog.Add -> TwoFieldDialog("Tambah dompet", "Nama", "", "Saldo awal (contoh: 250rb)", "",
            s.error, { vm.clearError(); dialog = null }) { name, opening -> if (vm.add(name, opening)) dialog = null }
        is WalletDialog.Edit -> TwoFieldDialog("Ubah dompet", "Nama", d.wallet.name, "Saldo awal", d.wallet.openingBalance.toString(),
            s.error, { vm.clearError(); dialog = null },
            extra = { TextButton(onClick = { vm.archive(d.wallet); dialog = null }) { Text("Arsipkan (bisa dikeluarkan lagi)") } },
        ) { name, opening -> if (vm.edit(d.wallet, name, opening)) dialog = null }
        is WalletDialog.Adjust -> TwoFieldDialog(
            "Sesuaikan saldo ${d.wallet.name}", null, "", "Saldo sebenarnya sekarang", d.balance.toString(), s.error,
            { vm.clearError(); dialog = null },
            note = "Selisihnya dicatat sebagai penyesuaian, tidak dihitung sebagai pengeluaran.",
        ) { _, actual -> if (vm.adjust(d.wallet, actual)) dialog = null }
    }
}

@Composable
private fun TwoFieldDialog(
    title: String, firstLabel: String?, firstInitial: String, secondLabel: String, secondInitial: String,
    error: String?, onDismiss: () -> Unit, note: String? = null, extra: @Composable () -> Unit = {},
    onConfirm: (String, String) -> Unit,
) {
    var first by remember { mutableStateOf(firstInitial) }
    var second by remember { mutableStateOf(secondInitial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (firstLabel != null) OutlinedTextField(first, { first = it }, label = { Text(firstLabel) }, singleLine = true)
                OutlinedTextField(second, { second = it }, label = { Text(secondLabel) }, singleLine = true)
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                extra()
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(first, second) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
