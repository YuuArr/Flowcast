package io.github.yuuarr.flowcast.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.entry.AI_PRIVACY_NOTICE

private val SUGGESTIONS = listOf(
    "Pengeluaran terbesarku bulan ini untuk apa?",
    "Bulan apa aku paling boros tahun ini?",
    "Bandingkan jajan bulan ini dan bulan lalu",
    "Berapa habis untuk transportasi minggu ini?",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskScreen(vm: AskViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),title = { Text("Tanya AI") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(s.question, vm::setQuestion, Modifier.fillMaxWidth(), minLines = 2,
                label = { Text("Pertanyaan") }, placeholder = { Text(SUGGESTIONS.first()) })
            ChoiceRow(SUGGESTIONS, { it == s.question }, { it }, onSelect = vm::setQuestion)
            Button(onClick = vm::ask, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (s.busy) "Sedang berpikir… ${s.elapsed} dtk" else "Tanya")
            }
            Text("Sebut periodenya di pertanyaan (misal \"Januari\", \"bulan lalu\", \"minggu ini\"); tanpa periode dianggap bulan ini. " +
                "Yang dikirim ke AI: transaksi periode itu dan ringkasan total per bulan.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            s.answer?.let {
                io.github.yuuarr.flowcast.ui.Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.scope?.let { scope ->
                            Text("Periode: $scope", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(it)
                    }
                }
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
