package io.github.yuuarr.flowcast.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.security.AppLock
import kotlinx.coroutines.launch

/** "Kunci aplikasi" switch. Turning it on or off asks for the fingerprint/PIN first. */
@Composable
fun LockSetting(store: SettingsStore, activity: FragmentActivity) {
    val enabled by store.lockEnabled.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val available = AppLock.isAvailable(activity)
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Kunci aplikasi", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (available) "Minta sidik jari/PIN saat dibuka dan setelah 1 menit di latar belakang"
                else "Atur kunci layar HP (PIN/sidik jari) dulu untuk memakai fitur ini",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, enabled = available, onCheckedChange = { want ->
            AppLock.authenticate(activity, if (want) "Aktifkan kunci" else "Matikan kunci") { ok ->
                if (ok) scope.launch { store.setLockEnabled(want) }
            }
        })
    }
    HorizontalDivider()
}
