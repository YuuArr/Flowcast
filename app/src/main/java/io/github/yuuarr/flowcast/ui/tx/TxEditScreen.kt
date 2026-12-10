package io.github.yuuarr.flowcast.ui.tx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.label
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxEditScreen(vm: TxEditViewModel, onDone: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var pickDate by remember { mutableStateOf(false) }
    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = { Text(if (s.isEdit) "Ubah transaksi" else "Catat transaksi") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            actions = { if (s.isEdit) IconButton(onClick = vm::delete) { Icon(Icons.Filled.Delete, "Hapus") } },
        )
    }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChoiceRow(TxType.entries, { it == s.type }, { it.label() }, vm::setType)
            OutlinedTextField(
                value = s.amountText, onValueChange = vm::setAmount, modifier = Modifier.fillMaxWidth(),
                label = { Text("Nominal") }, placeholder = { Text("15000, 15rb, 1,5jt") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            if (s.type != TxType.TRANSFER) {
                // The name is what lists show; details below are optional.
                OutlinedTextField(s.merchant, vm::setMerchant, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(if (s.type == TxType.INCOME) "Pemasukan" else "Pengeluaran") },
                    placeholder = { Text(if (s.type == TxType.INCOME) "mis. Uang saku" else "mis. Makan siang") })
                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                ChoiceRow(s.categories, { it.id == s.categoryId }, { it.name }, onSelect = { vm.setCategory(it.id) })
            }
            Text(if (s.type == TxType.TRANSFER) "Dari dompet" else "Dompet", style = MaterialTheme.typography.labelLarge)
            ChoiceRow(s.wallets, { it.id == s.walletId }, { it.name }, onSelect = { vm.setWallet(it.id) })
            if (s.type == TxType.TRANSFER) {
                Text("Ke dompet", style = MaterialTheme.typography.labelLarge)
                ChoiceRow(s.wallets, { it.id == s.toWalletId }, { it.name }, onSelect = { vm.setToWallet(it.id) })
            }
            OutlinedTextField(s.note, vm::setNote, Modifier.fillMaxWidth(), minLines = 2,
                label = { Text("Detail (opsional)") }, placeholder = { Text("mis. nasi padang + es teh, di kantin kampus") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }) { Text(s.occurredAt.label()) }
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth()) { Text("Simpan") }
        }
    }

    if (pickDate) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = s.occurredAt.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.setOccurredAt(date.atTime(s.occurredAt.toLocalTime()))
                    }
                    pickDate = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Batal") } },
        ) { DatePicker(picker) }
    }
}

