package io.github.yuuarr.flowcast.ui.category

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.label
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoryViewModel(private val repo: FlowcastRepository) : ViewModel() {
    val categories = repo.categories().map { list -> list.filter { !it.internal } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun add(name: String, type: TxType) {
        if (name.isNotBlank()) viewModelScope.launch { repo.addCategory(name, type) }
    }

    fun rename(category: Category, name: String) {
        if (name.isNotBlank()) viewModelScope.launch { repo.renameCategory(category, name) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(vm: CategoryViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),title = { Text("Kategori") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        Column(Modifier.padding(padding)) {
            ChoiceRow(listOf(TxType.EXPENSE, TxType.INCOME), { it == type }, { it.label() }, { type = it },
                Modifier.padding(16.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(categories.filter { it.type == type }, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().clickable { editing = c }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Button(onClick = { adding = true }, modifier = Modifier.padding(16.dp)) { Text("Tambah kategori") }
        }
    }

    if (adding || editing != null) {
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        AlertDialog(
            onDismissRequest = { adding = false; editing = null },
            title = { Text(if (editing != null) "Ubah kategori" else "Tambah kategori ${type.label().lowercase()}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
            } },
            confirmButton = {
                TextButton(onClick = {
                    editing?.let { vm.rename(it, name) } ?: vm.add(name, type)
                    adding = false; editing = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { adding = false; editing = null }) { Text("Batal") } },
        )
    }
}
