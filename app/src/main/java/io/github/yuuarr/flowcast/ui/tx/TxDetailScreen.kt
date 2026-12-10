package io.github.yuuarr.flowcast.ui.tx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.EmojiBadge
import io.github.yuuarr.flowcast.ui.emojiFor
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.theme.Brand

/** Full details of one transaction. Editing and deleting are explicit buttons, not the tap itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxDetailScreen(vm: TxDetailViewModel, onBack: () -> Unit, onEdit: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(s.deleted, s.missing) { if (s.deleted || s.missing) onBack() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = { Text("Rincian transaksi") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        val d = s.detail ?: return@Scaffold
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Panel {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmojiBadge(emojiFor(d.category, d.type))
                    Text(d.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Text(
                        d.amountLabel, style = MaterialTheme.typography.headlineMedium,
                        color = if (d.type == TxType.INCOME) Brand.LimeDeep else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(d.dateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Panel {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    val rows = buildList {
                        add("Jenis" to d.typeLabel)
                        d.category?.let { add("Kategori" to it) }
                        add((if (d.type == TxType.TRANSFER) "Dari dompet" else "Dompet") to d.wallet)
                        d.toWallet?.let { add("Ke dompet" to it) }
                        add("Detail" to (d.details ?: "-"))
                        add("Sumber" to d.sourceLabel)
                    }
                    rows.forEachIndexed { i, (k, v) ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
                            Text(k, Modifier.weight(0.4f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, Modifier.weight(0.6f), textAlign = TextAlign.End)
                        }
                    }
                }
            }
            Button(onClick = onEdit, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Ubah") }
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Hapus", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Hapus transaksi?") },
        text = { Text("Transaksi ini akan dihapus dan saldo dompet dihitung ulang.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text("Hapus", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal") } },
    )
}
