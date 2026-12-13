package io.github.yuuarr.flowcast.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.DateButton
import java.time.LocalDate

@Composable
internal fun PlanDialogs(dialog: PlanDialog?, s: PlanState, vm: PlanViewModel, close: () -> Unit) {
    val dismiss = { vm.clearError(); close() }
    when (dialog) {
        null -> Unit
        PlanDialog.Payday -> {
            var day by remember { mutableStateOf(s.payday?.toString().orEmpty()) }
            FormDialog("Tanggal uang saku / gajian", s.error, dismiss, onSave = {
                val d = day.trim().toIntOrNull()
                if (day.isNotBlank() && (d == null || d !in 1..31)) false else { vm.setPayday(d); true }
            }) {
                Text("Batas aman harian dihitung sampai tanggal ini. Kosongkan untuk menghitung sampai akhir bulan.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Tanggal (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
        is PlanDialog.Budget -> {
            var category by remember { mutableStateOf(dialog.categoryId ?: s.categories.firstOrNull()?.id) }
            val current = s.budgets.firstOrNull { it.category.id == category }?.status?.limit
            var text by remember(category) { mutableStateOf(current?.toString().orEmpty()) }
            FormDialog("Anggaran bulanan", s.error, dismiss, onSave = { category?.let { vm.setBudget(it, text) } ?: false }) {
                ChoiceRow(s.categories, { it.id == category }, { it.name }, onSelect = { category = it.id })
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Batas per bulan") }, placeholder = { Text("mis. 800rb") },
                    supportingText = { Text("Kosongkan atau 0 untuk menghapus anggaran ini.") })
            }
        }
        is PlanDialog.Repeat -> {
            val r = dialog.recurring
            var name by remember { mutableStateOf(r?.name.orEmpty()) }
            var type by remember { mutableStateOf(r?.type ?: TxType.EXPENSE) }
            var amount by remember { mutableStateOf(r?.amount?.toString().orEmpty()) }
            var day by remember { mutableStateOf(r?.dayOfMonth?.toString().orEmpty()) }
            var wallet by remember { mutableStateOf(r?.walletId ?: s.wallets.firstOrNull()?.id) }
            var category by remember { mutableStateOf(r?.categoryId) }
            FormDialog(
                if (r == null) "Rutin bulanan baru" else "Ubah rutin bulanan", s.error, dismiss,
                onSave = { vm.saveRecurring(r?.id ?: 0, name, type, amount, wallet, category, day.toIntOrNull()) },
                onDelete = r?.let { { vm.deleteRecurring(it.id); close() } },
            ) {
                ChoiceRow(listOf(TxType.EXPENSE, TxType.INCOME), { it == type },
                    { if (it == TxType.EXPENSE) "Tagihan" else "Pemasukan" }, onSelect = { type = it; category = null })
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nama") },
                    placeholder = { Text(if (type == TxType.EXPENSE) "mis. Kos" else "mis. Uang saku") })
                OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nominal") },
                    placeholder = { Text("mis. 800rb") })
                OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Tiap tanggal (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text("Dompet", style = MaterialTheme.typography.labelLarge)
                ChoiceRow(s.wallets, { it.id == wallet }, { it.name }, onSelect = { wallet = it.id })
                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                ChoiceRow(s.allCategories.filter { it.type == type }, { it.id == category }, { it.name }, onSelect = { category = it.id })
            }
        }
        PlanDialog.NewGoal -> {
            var name by remember { mutableStateOf("") }
            var target by remember { mutableStateOf("") }
            var deadline by remember { mutableStateOf<LocalDate?>(null) }
            FormDialog("Target tabungan baru", s.error, dismiss, onSave = { vm.addGoal(name, target, deadline) }) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Untuk apa?") },
                    placeholder = { Text("mis. Laptop") })
                OutlinedTextField(target, { target = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Jumlah target") },
                    placeholder = { Text("mis. 8jt") })
                Text("Tenggat (opsional)", style = MaterialTheme.typography.labelLarge)
                DateButton(deadline, "Tanpa tenggat", { deadline = it })
            }
        }
        is PlanDialog.Deposit -> {
            var text by remember { mutableStateOf("") }
            FormDialog(
                (if (dialog.withdraw) "Ambil dari " else "Setor ke ") + dialog.goal.goal.name, s.error, dismiss,
                onSave = { vm.deposit(dialog.goal.goal.id, text, dialog.withdraw) },
            ) {
                Text(
                    "Terkumpul ${Rupiah.format(dialog.goal.progress.saved)}. " +
                        if (dialog.withdraw) "Uang yang diambil kembali bisa dipakai lagi." else "Uang ini dianggap disisihkan dari saldomu.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nominal") },
                    placeholder = { Text("mis. 100rb") })
            }
        }
        PlanDialog.NewDebt -> {
            var person by remember { mutableStateOf("") }
            var kind by remember { mutableStateOf(DebtKind.OWE) }
            var amount by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }
            var due by remember { mutableStateOf<LocalDate?>(null) }
            FormDialog("Utang / piutang baru", s.error, dismiss, onSave = { vm.addDebt(person, kind, amount, note, due) }) {
                ChoiceRow(DebtKind.entries, { it == kind }, { if (it == DebtKind.OWE) "Aku pinjam" else "Orang pinjam" },
                    onSelect = { kind = it })
                OutlinedTextField(person, { person = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nama orang") })
                OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nominal") },
                    placeholder = { Text("mis. 50rb") })
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Keterangan (opsional)") })
                Text("Jatuh tempo (opsional)", style = MaterialTheme.typography.labelLarge)
                DateButton(due, "Tanpa tanggal", { due = it })
            }
        }
    }
}

/** A dialog with a form; [onSave] returns false to keep it open (the error is shown inside). */
@Composable
private fun FormDialog(
    title: String, error: String?, onDismiss: () -> Unit, onSave: () -> Boolean,
    onDelete: (() -> Unit)? = null, content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { if (onSave()) onDismiss() }) { Text("Simpan") } },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                onDelete?.let { TextButton(onClick = it) { Text("Hapus", color = MaterialTheme.colorScheme.error) } }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

