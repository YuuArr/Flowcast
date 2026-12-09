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
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(s.items, key = { it.wallet.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(item.wallet.name, style = MaterialTheme.typography.titleMedium)
                    Text(Rupiah.format(item.balance), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Saldo awal ${Rupiah.format(item.wallet.openingBalance)}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { dialog = WalletDialog.Adjust(item.wallet, item.balance) }) { Text("Sesuaikan saldo") }
                        TextButton(onClick = { dialog = WalletDialog.Edit(item.wallet) }) { Text("Ubah") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { dialog = WalletDialog.Add }) { Text("Tambah dompet") }
                Button(onClick = onTransfer) { Text("Transfer") }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        WalletDialog.Add -> TwoFieldDialog("Tambah dompet", "Nama", "", "Saldo awal (contoh: 250rb)", "",
            s.error, { vm.clearError(); dialog = null }) { name, opening -> if (vm.add(name, opening)) dialog = null }
        is WalletDialog.Edit -> TwoFieldDialog("Ubah dompet", "Nama", d.wallet.name, "Saldo awal", d.wallet.openingBalance.toString(),
            s.error, { vm.clearError(); dialog = null },
            extra = { TextButton(onClick = { vm.archive(d.wallet); dialog = null }) { Text("Arsipkan") } },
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
