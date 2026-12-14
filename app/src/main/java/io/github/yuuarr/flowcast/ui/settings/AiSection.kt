package io.github.yuuarr.flowcast.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.ai.CLAUDE_MODELS
import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.GEMINI_DEFAULT_MODEL
import io.github.yuuarr.flowcast.core.ai.listGeminiModels
import io.github.yuuarr.flowcast.security.AiProviderId
import io.github.yuuarr.flowcast.security.KeyVault
import io.github.yuuarr.flowcast.ui.ChoiceRow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

const val GEMINI_FREE_TIER_NOTICE =
    "Gemini versi gratis: Google dapat memakai isi yang dikirim (teks, foto struk, pertanyaan beserta transaksi " +
        "periode itu) untuk meningkatkan modelnya. Data lain tetap hanya di HP ini. Bila tidak ingin, pakai Gemini " +
        "berbayar (aktifkan billing di Google AI Studio) atau Claude."

/** Provider choice, API key (stored encrypted), model choice and the free-tier notice. */
@Composable
fun AiSection(store: SettingsStore, vault: KeyVault, http: OkHttpClient) {
    val scope = rememberCoroutineScope()
    val provider by store.aiProvider.collectAsStateWithLifecycle(AiProviderId.GEMINI)
    val configured by vault.configured.collectAsStateWithLifecycle(emptySet())
    val geminiModel by store.geminiModel.collectAsStateWithLifecycle(GEMINI_DEFAULT_MODEL)
    val claudeModel by store.claudeModel.collectAsStateWithLifecycle("")
    var keyText by remember(provider) { mutableStateOf("") }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI", style = MaterialTheme.typography.titleMedium)
        ChoiceRow(AiProviderId.entries, { it == provider }, {
            when (it) { AiProviderId.GEMINI -> "Gemini (gratis)"; AiProviderId.CLAUDE -> "Claude (berbayar)" }
        }, onSelect = { scope.launch { store.setAiProvider(it); status = null } })

        val hasKey = provider in configured
        Text(
            if (hasKey) "API key tersimpan (terenkripsi di HP ini)." else when (provider) {
                AiProviderId.GEMINI -> "Belum ada API key. Buat gratis di aistudio.google.com → Get API key."
                AiProviderId.CLAUDE -> "Belum ada API key. Buat di console.anthropic.com → API Keys."
            },
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            keyText, { keyText = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(if (hasKey) "Ganti API key" else "Tempel API key") },
            visualTransformation = PasswordVisualTransformation(),
            // Password type: the keyboard does not learn, suggest or sync what is typed here.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = keyText.isNotBlank(), onClick = {
                scope.launch { vault.put(provider, keyText); keyText = ""; status = "API key disimpan" }
            }) { Text("Simpan key") }
            if (hasKey) OutlinedButton(onClick = { scope.launch { vault.put(provider, null); status = "API key dihapus" } }) {
                Text("Hapus key")
            }
        }

        when (provider) {
            AiProviderId.GEMINI -> {
                Text("Model: $geminiModel", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(enabled = hasKey, onClick = {
                    scope.launch {
                        status = "Memuat model…"
                        status = runCatching { listGeminiModels(vault.get(provider) ?: throw AiError.NoKey, client = http) }
                            .fold({ models = it; if (it.isEmpty()) "Tidak ada model" else null }, { it.message })
                    }
                }) { Text("Muat model") }
                if (models.isNotEmpty()) ChoiceRow(models, { it == geminiModel }, { it },
                    onSelect = { scope.launch { store.setGeminiModel(it) } })
                Text(GEMINI_FREE_TIER_NOTICE, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AiProviderId.CLAUDE -> {
                Text("Model (harga per 1 juta token, masukan / keluaran):", style = MaterialTheme.typography.bodyMedium)
                CLAUDE_MODELS.forEach { (id, price) ->
                    ChoiceRow(listOf(id), { it == claudeModel }, { "$it · $price" },
                        onSelect = { scope.launch { store.setClaudeModel(it) } })
                }
                Text("Claude berbayar per pemakaian; tidak dipakai untuk melatih model secara default.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        val sharePlan by store.sharePlanAi.collectAsStateWithLifecycle(true)
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sertakan rencana", style = MaterialTheme.typography.bodyLarge)
                Text("Tanya AI dan insight bulanan ikut membaca anggaran, tagihan, target dan utang (tanpa nama orang)",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.Switch(sharePlan, { scope.launch { store.setSharePlanAi(it) } })
        }
    }
    HorizontalDivider()
}
