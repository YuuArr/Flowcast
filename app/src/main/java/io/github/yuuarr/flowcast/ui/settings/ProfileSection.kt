package io.github.yuuarr.flowcast.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.ui.home.NameDialog
import kotlinx.coroutines.launch

/** The nickname shown on Home (also editable by tapping the avatar there). */
@Composable
fun ProfileSection(store: SettingsStore) {
    val scope = rememberCoroutineScope()
    val name by store.userName.collectAsStateWithLifecycle("")
    var editing by remember { mutableStateOf(false) }
    if (editing) NameDialog(name, onDismiss = { editing = false }) { scope.launch { store.setUserName(it) }; editing = false }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Profil", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Nama panggilan", style = MaterialTheme.typography.bodyMedium)
                Text(name.ifEmpty { "Belum diisi" }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { editing = true }) { Text("Ubah") }
        }
    }
}
