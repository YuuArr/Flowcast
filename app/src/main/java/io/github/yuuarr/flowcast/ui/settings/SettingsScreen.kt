package io.github.yuuarr.flowcast.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yuuarr.flowcast.BuildConfig

@Composable
fun SettingsScreen(onCategories: () -> Unit, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        SettingsItem("Kategori", "Tambah atau ubah nama kategori", onCategories)
        HorizontalDivider()
        extra()
        Text(
            "Flowcast ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · data hanya tersimpan di HP ini",
            Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SettingsItem(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
