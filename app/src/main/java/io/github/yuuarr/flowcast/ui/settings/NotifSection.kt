package io.github.yuuarr.flowcast.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.ai.NotificationParser
import io.github.yuuarr.flowcast.notify.PaymentNotifications
import kotlinx.coroutines.launch

/** "Catat dari notifikasi": on/off, the system access, and which apps are read. */
@Composable
fun NotifSection(store: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val on by store.notifReader.collectAsStateWithLifecycle(false)
    val apps by store.notifApps.collectAsStateWithLifecycle(emptySet())
    val seen by store.notifSeen.collectAsStateWithLifecycle(emptySet())
    var access by remember { mutableStateOf(PaymentNotifications.hasAccess(context)) }
    LifecycleResumeEffect(Unit) { access = PaymentNotifications.hasAccess(context); onPauseOrDispose { } }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Catat dari notifikasi", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Baca notifikasi pembayaran", style = MaterialTheme.typography.bodyLarge)
                Text("Notifikasi DANA, GoPay, OVO, bank, dll. dibaca di HP (tanpa AI) dan jadi draf di Beranda. " +
                    "Tidak ada yang tersimpan sebelum kamu tinjau. Isi notifikasi tidak disimpan dan tidak dikirim ke mana pun.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(on, { scope.launch { store.setNotifReader(it) } })
        }
        if (on && !access) {
            Text("Izinkan \"Akses notifikasi\" untuk Flowcast. Di Samsung, kalau pilihan itu abu-abu: " +
                "Pengaturan → Aplikasi → Flowcast → ⋮ → Izinkan pengaturan terbatas, lalu coba lagi.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Buka pengaturan akses notifikasi") }
        }
        if (on) {
            Text("Aplikasi yang dibaca", style = MaterialTheme.typography.bodyMedium)
            val all = NotificationParser.KNOWN_APPS.keys + (seen - NotificationParser.KNOWN_APPS.keys)
            all.forEach { pkg ->
                val label = NotificationParser.KNOWN_APPS[pkg]
                    ?: runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }
                        .getOrDefault(pkg)
                Row(Modifier.fillMaxWidth().clickable { scope.launch { store.setNotifApp(pkg, pkg !in apps) } },
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(pkg in apps, null)
                    Column(Modifier.padding(start = 8.dp)) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        if (pkg !in NotificationParser.KNOWN_APPS) Text("terdeteksi mengirim nominal Rupiah",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    HorizontalDivider()
}
