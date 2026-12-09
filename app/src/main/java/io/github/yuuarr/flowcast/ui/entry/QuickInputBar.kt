package io.github.yuuarr.flowcast.ui.entry

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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

/** Free text plus an optional photo (gallery or camera), then "Baca dengan AI". */
@Composable
fun QuickInputBar(
    text: String, image: ByteArray?, busy: Boolean,
    onText: (String) -> Unit, onImage: (ByteArray?) -> Unit, onSubmit: () -> Unit, onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cameraUri = remember {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "photo.jpg"))
    }
    fun load(uri: Uri) = scope.launch {
        runCatching { withContext(Dispatchers.IO) { ImagePrep.toJpeg(context, uri) } }
            .onSuccess(onImage).onFailure { onError("Foto tidak bisa dibaca") }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::load) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) load(cameraUri) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            text, onText, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text(if (image != null) "Keterangan foto (opsional)" else "Tulis seperti chat") },
            placeholder = { Text("makan siang 25rb pakai dana, parkir goceng") },
        )
        if (image != null) {
            val bitmap = remember(image) { BitmapFactory.decodeByteArray(image, 0, image.size)?.asImageBitmap() }
            bitmap?.let { Image(it, "Foto terpilih", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit) }
            TextButton(onClick = { onImage(null) }) { Text("Hapus foto") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text("Galeri")
            }
            OutlinedButton(onClick = { camera.launch(cameraUri) }) { Text("Kamera") }
            Button(onClick = onSubmit, enabled = !busy) {
                if (busy) CircularProgressIndicator(Modifier.height(18.dp)) else Text("Baca dengan AI")
            }
        }
    }
}
