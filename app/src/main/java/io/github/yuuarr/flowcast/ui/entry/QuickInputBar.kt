package io.github.yuuarr.flowcast.ui.entry

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.yuuarr.flowcast.image.ImagePrep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val EXAMPLES = listOf("makan 15rb", "parkir 2rb", "kopi 18rb pakai dana", "gaji 3jt masuk bank")

/**
 * Free text plus an optional photo (gallery or camera). Simple notes are read on the phone;
 * photos and harder sentences go to the AI, with a cancel button while it works.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickInputBar(
    text: String, image: ByteArray?, busy: Boolean,
    onText: (String) -> Unit, onImage: (ByteArray?) -> Unit, onSubmit: () -> Unit, onError: (String) -> Unit,
    onCancel: () -> Unit = {}, autoFocus: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun cameraUri(): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "photo.jpg"))
    }
    fun load(uri: Uri) = scope.launch {
        runCatching { withContext(Dispatchers.IO) { ImagePrep.toJpeg(context, uri) } }
            .onSuccess(onImage).onFailure { onError("Foto tidak bisa dibaca") }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::load) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) load(cameraUri()) }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            text, onText, Modifier.fillMaxWidth().focusRequester(focus), minLines = 2, enabled = !busy,
            label = { Text(if (image != null) "Keterangan foto (opsional)" else "Tulis seperti chat") },
            placeholder = { Text("beli makan 5k, parkir 7k pakai dana") },
        )
        if (text.isBlank() && image == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EXAMPLES.forEach { ex -> AssistChip(onClick = { onText(ex) }, label = { Text(ex) }) }
            }
        }
        if (image != null) {
            val bitmap = remember(image) { BitmapFactory.decodeByteArray(image, 0, image.size)?.asImageBitmap() }
            bitmap?.let { Image(it, "Foto terpilih", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit) }
            if (!busy) TextButton(onClick = { onImage(null) }) { Text("Hapus foto") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Galeri")
            }
            OutlinedButton(enabled = !busy, onClick = { runCatching { camera.launch(cameraUri()) }.onFailure { onError("Kamera tidak bisa dibuka") } }) { Text("Kamera") }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Column(Modifier.weight(1f)) {
                    Text("AI sedang membaca…", style = MaterialTheme.typography.bodyMedium)
                    Text("Biasanya 5–30 detik.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onCancel) { Text("Batal") }
            }
        } else {
            Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (image != null) "Baca foto dengan AI" else "Catat")
            }
            Text(
                "Ketikan sederhana dibaca langsung di HP. Foto dan kalimat yang rumit dibaca AI.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
