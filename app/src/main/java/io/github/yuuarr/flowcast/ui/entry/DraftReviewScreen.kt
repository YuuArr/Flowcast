package io.github.yuuarr.flowcast.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.settings.GEMINI_FREE_TIER_NOTICE

const val AI_PRIVACY_NOTICE =
    "Fitur AI mengirim teks atau foto yang Anda masukkan ke penyedia AI pilihan Anda (Gemini atau Claude) untuk dibaca. " +
        "Hasilnya selalu berupa draf yang Anda periksa dulu sebelum disimpan.\n\n" + GEMINI_FREE_TIER_NOTICE

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(vm: EntryViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),title = { Text("Tambah cepat") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickInputBar(s.text, s.image, s.busy, vm::setText, vm::setImage, vm::submit, vm::showError, vm::cancel,
                autoFocus = s.drafts.isEmpty() && s.image == null)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (s.savedCount > 0) Text("${s.savedCount} transaksi tersimpan.", color = MaterialTheme.colorScheme.primary)

            s.drafts.forEachIndexed { i, d ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = if (!d.isValid) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = if (!d.isValid) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    else io.github.yuuarr.flowcast.ui.edge(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (d.flagged && d.reason != null) Text(d.reason, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                        ChoiceRow(listOf(TxType.EXPENSE, TxType.INCOME), { it == d.type }, { it.label() },
                            onSelect = { vm.updateType(i, it) })
                        OutlinedTextField(d.amountText, { vm.updateAmount(i, it) }, Modifier.fillMaxWidth(),
                            label = { Text("Nominal") }, singleLine = true, isError = d.amount == null)
                        ChoiceRow(s.categories.filter { it.type == d.type }, { it.id == d.categoryId }, { it.name },
                            onSelect = { vm.updateCategory(i, it.id) })
                        ChoiceRow(s.wallets, { it.id == d.walletId }, { it.name }, onSelect = { vm.updateWallet(i, it.id) })
                        OutlinedTextField(d.merchant, { vm.updateMerchant(i, it) }, Modifier.fillMaxWidth(),
                            label = { Text(if (d.type == io.github.yuuarr.flowcast.core.model.TxType.INCOME) "Pemasukan" else "Pengeluaran") }, singleLine = true)
                        OutlinedTextField(d.note, { vm.updateNote(i, it) }, Modifier.fillMaxWidth(), label = { Text("Detail (opsional)") })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Tanggal ${d.date}", Modifier.padding(top = 12.dp))
                            TextButton(onClick = { vm.updateDate(i, d.date.minusDays(1)) }) { Text("−1 hari") }
                            TextButton(onClick = { vm.remove(i) }) { Text("Buang") }
                        }
                    }
                }
            }
            if (s.drafts.isNotEmpty()) Button(onClick = vm::saveAll, enabled = s.canSave, modifier = Modifier.fillMaxWidth()) {
                Text("Simpan semua (${s.drafts.size})")
            }
        }
    }

    if (s.needsNotice) AlertDialog(
        onDismissRequest = vm::dismissNotice,
        title = { Text("Sebelum memakai AI") },
        text = { Text(AI_PRIVACY_NOTICE) },
        confirmButton = { TextButton(onClick = vm::acceptNotice) { Text("Saya mengerti") } },
        dismissButton = { TextButton(onClick = vm::dismissNotice) { Text("Batal") } },
    )
}
