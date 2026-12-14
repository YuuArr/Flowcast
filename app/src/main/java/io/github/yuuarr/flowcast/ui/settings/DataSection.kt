package io.github.yuuarr.flowcast.ui.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.yuuarr.flowcast.core.io.Backup
import io.github.yuuarr.flowcast.core.io.Snapshot
import io.github.yuuarr.flowcast.core.io.exportCsv
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate

/** Export to CSV, back up to a JSON file and restore from one, all through the system file picker. */
@Composable
fun DataSection(repo: FlowcastRepository, clock: Clock) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pair<Snapshot, Int>?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            message = runCatching {
                val s = repo.snapshot()
                context.write(uri, exportCsv(s.transactions, s.wallets, s.categories))
                "${s.transactions.size} transaksi diekspor ke CSV"
            }.getOrElse { "Gagal ekspor: ${it.message}" }
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            message = runCatching {
                val s = repo.snapshot()
                context.write(uri, Backup.encode(s))
                "Cadangan tersimpan (${s.transactions.size} transaksi)"
            }.getOrElse { "Gagal mencadangkan: ${it.message}" }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { context.read(uri) }.mapCatching { Backup.decode(it).getOrThrow() }
                .onSuccess { pending = it to repo.snapshot().transactions.size }
                .onFailure { message = "Tidak bisa memulihkan: ${it.message}" }
        }
    }

    val today = LocalDate.now(clock)
    SettingsItem("Ekspor CSV", "Untuk dibuka di Excel atau Google Sheets") { csvLauncher.launch("flowcast-$today.csv") }
    SettingsItem("Cadangkan data", "Simpan semua data ke berkas (misalnya ke Google Drive)") {
        backupLauncher.launch("flowcast-cadangan-$today.json")
    }
    SettingsItem("Pulihkan dari cadangan", "Mengganti semua data di HP ini") {
        restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
    }
    message?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium) }
    HorizontalDivider()

    pending?.let { (snapshot, currentCount) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Pulihkan cadangan?") },
            text = {
                Text("Semua data sekarang ($currentCount transaksi) akan DIGANTI dengan isi cadangan " +
                    "(${snapshot.transactions.size} transaksi, ${snapshot.wallets.size} dompet). Ini tidak bisa dibatalkan.")
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        message = runCatching { repo.restore(snapshot); "Data berhasil dipulihkan" }
                            .getOrElse { "Gagal memulihkan, data lama tetap utuh: ${it.message}" }
                    }
                }) { Text("Ganti data") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Batal") } },
        )
    }
}

private suspend fun Context.write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
}

private const val MAX_BACKUP_BYTES = 50 * 1024 * 1024

private suspend fun Context.read(uri: Uri): String = withContext(Dispatchers.IO) {
    contentResolver.openInputStream(uri)!!.use { input ->
        // A real backup of years of data is a few MB; refuse anything far bigger instead of running out of memory.
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            require(out.size() <= MAX_BACKUP_BYTES) { "berkas terlalu besar untuk cadangan Flowcast" }
        }
        out.toString(Charsets.UTF_8.name())
    }
}
