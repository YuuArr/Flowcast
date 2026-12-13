package io.github.yuuarr.flowcast.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.notify.DailyReminder
import io.github.yuuarr.flowcast.ui.ChoiceRow
import kotlinx.coroutines.launch

private val hours = listOf(7, 12, 18, 19, 20, 21, 22)

/** Daily reminder on/off and its hour. Asks for the notification permission on Android 13+. */
@Composable
fun ReminderSection(store: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by store.reminderEnabled.collectAsStateWithLifecycle(false)
    val hour by store.reminderHour.collectAsStateWithLifecycle(20)
    var denied by remember { mutableStateOf(false) }

    fun save(on: Boolean, h: Int) = scope.launch {
        store.setReminder(on, h)
        DailyReminder.schedule(context, on, h)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        denied = !ok
        if (ok) save(true, hour)
    }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pengingat", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pengingat harian", style = MaterialTheme.typography.bodyLarge)
                Text("Kalau belum mencatat hari itu, ada tagihan menunggu, atau utang jatuh tempo besok",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = enabled, onCheckedChange = { want ->
                if (want && Build.VERSION.SDK_INT >= 33 && !DailyReminder.canNotify(context)) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else save(want, hour)
            })
        }
        if (denied) Text("Izin notifikasi ditolak. Aktifkan di Pengaturan HP → Aplikasi → Flowcast → Notifikasi.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        if (enabled) {
            Text("Jam", style = MaterialTheme.typography.bodyMedium)
            ChoiceRow(hours, { it == hour }, { "%02d.00".format(it) }, { save(true, it) })
        }
    }
    HorizontalDivider()
}
