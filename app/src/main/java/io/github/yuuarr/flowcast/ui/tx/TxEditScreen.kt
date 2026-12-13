package io.github.yuuarr.flowcast.ui.tx

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.emojiFor
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.theme.Brand
import java.time.Instant
import java.time.ZoneOffset

/** Colours per transaction type, so the form says at a glance what is being recorded. */
private data class TypeLook(val label: String, val card: Color, val onCard: Color, val accent: Color)

private fun look(type: TxType) = when (type) {
    TxType.EXPENSE -> TypeLook("Pengeluaran", Color(0xFFFFD9D2), Color(0xFF4A1410), Color(0xFFE5484D))
    TxType.INCOME -> TypeLook("Pemasukan", Brand.Lime, Brand.Ink, Brand.LimeDeep)
    TxType.TRANSFER -> TypeLook("Transfer", Color(0xFFCFE6FF), Color(0xFF0E2A47), Color(0xFF3B82F6))
}

private val tileColors = listOf(
    Color(0xFFFFE8C7), Color(0xFFDDF0FF), Color(0xFFE9E0FF), Color(0xFFD7F5E6), Color(0xFFFFDDE6), Color(0xFFF1F5C8),
)
private val quickAmounts = listOf(5_000L, 10_000L, 20_000L, 50_000L, 100_000L)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxEditScreen(vm: TxEditViewModel, onDone: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    var pickDate by remember { mutableStateOf(false) }
    LaunchedEffect(s.saved) { if (s.saved) onDone() }
    val l = look(s.type)
    val card by animateColorAsState(l.card, label = "card")
    val parsed = Rupiah.parse(s.amountText)

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = { Text(if (s.isEdit) "Ubah transaksi" else "Catat transaksi") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            actions = { if (s.isEdit) IconButton(onClick = vm::delete) { Icon(Icons.Filled.Delete, "Hapus") } },
        )
    }, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 6.dp)) }
                Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(54.dp), shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = l.accent,
                        contentColor = if (s.type == TxType.INCOME) Brand.Ink else Color.White)) {
                    Text(
                        "Simpan ${l.label.lowercase()}" + (parsed?.takeIf { it > 0 }?.let { " · ${Rupiah.format(it)}" } ?: ""),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TypeSwitch(s.type, vm::setType)

            // Amount card: big number in the type's colour, with quick amounts underneath.
            Surface(shape = RoundedCornerShape(28.dp), color = card, contentColor = l.onCard, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nominal ${l.label.lowercase()}", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rp", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = l.onCard.copy(alpha = 0.6f))
                        Spacer(Modifier.width(6.dp))
                        BasicTextField(
                            s.amountText, vm::setAmount, Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, color = l.onCard),
                            cursorBrush = SolidColor(l.onCard),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            decorationBox = { inner ->
                                if (s.amountText.isEmpty()) Text("0", fontSize = 34.sp, fontWeight = FontWeight.Black,
                                    color = l.onCard.copy(alpha = 0.3f))
                                inner()
                            },
                        )
                    }
                    Text(
                        when {
                            s.amountText.isBlank() -> "Bisa ketik 15rb, 1,5jt, goceng"
                            parsed == null -> "Belum terbaca. Contoh: 15000, 15rb, 1,5jt"
                            else -> "Terbaca: ${Rupiah.format(parsed)}"
                        },
                        style = MaterialTheme.typography.bodySmall, color = l.onCard.copy(alpha = 0.75f),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickAmounts) { a ->
                            Surface(onClick = { vm.addAmount(a) }, shape = CircleShape, color = Color.White.copy(alpha = 0.55f),
                                contentColor = l.onCard) {
                                Text("+${a / 1000}rb", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                }
            }

            if (s.type != TxType.TRANSFER) {
                Section(if (s.type == TxType.INCOME) "Dari mana?" else "Untuk apa?") {
                    OutlinedTextField(s.merchant, vm::setMerchant, Modifier.fillMaxWidth(), singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        placeholder = { Text(if (s.type == TxType.INCOME) "mis. Uang saku" else "mis. Makan siang") })
                    if (s.recent.isNotEmpty() && !s.isEdit) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(s.recent) { r ->
                                val name = s.allCategories.firstOrNull { it.id == r.categoryId }?.name
                                Surface(onClick = { vm.useRecent(r) }, shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface, border = io.github.yuuarr.flowcast.ui.edge()) {
                                    Text("${emojiFor(name, r.type)} ${r.name}", fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
                Section("Kategori") {
                    s.categories.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                val i = s.categories.indexOf(c)
                                Tile(emojiFor(c.name, s.type), c.name, c.id == s.categoryId, tileColors[i % tileColors.size],
                                    Modifier.weight(1f)) { vm.setCategory(c.id) }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            Section(if (s.type == TxType.TRANSFER) "Dari dompet" else "Pakai dompet") {
                WalletRow(s, s.walletId, vm::setWallet)
            }
            if (s.type == TxType.TRANSFER) Section("Ke dompet") { WalletRow(s, s.toWalletId, vm::setToWallet) }

            Section("Kapan?") {
                val today = s.today
                val date = s.occurredAt.toLocalDate()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Hari ini", date == today) { vm.setOccurredAt(today.atTime(s.occurredAt.toLocalTime())) }
                    Pill("Kemarin", date == today.minusDays(1)) { vm.setOccurredAt(today.minusDays(1).atTime(s.occurredAt.toLocalTime())) }
                    Pill(if (date != today && date != today.minusDays(1)) s.occurredAt.label() else "📅 Pilih", 
                        date != today && date != today.minusDays(1)) { pickDate = true }
                }
            }

            Section("Detail (opsional)") {
                OutlinedTextField(s.note, vm::setNote, Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("mis. nasi padang + es teh, di kantin kampus") })
            }
        }
    }

    if (pickDate) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = s.occurredAt.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.setOccurredAt(date.atTime(s.occurredAt.toLocalTime()))
                    }
                    pickDate = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Batal") } },
        ) { DatePicker(picker) }
    }
}

@Composable
private fun TypeSwitch(type: TxType, onSelect: (TxType) -> Unit) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, border = io.github.yuuarr.flowcast.ui.edge()) {
        Row(Modifier.padding(4.dp)) {
            TxType.entries.forEach { t ->
                val on = t == type
                val bg by animateColorAsState(if (on) look(t).accent else Color.Transparent, label = "type")
                Box(Modifier.weight(1f).clip(CircleShape).background(bg).clickable { onSelect(t) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center) {
                    Text(
                        when (t) { TxType.EXPENSE -> "− Keluar"; TxType.INCOME -> "+ Masuk"; TxType.TRANSFER -> "⇄ Transfer" },
                        fontWeight = FontWeight.Bold,
                        color = if (on) (if (t == TxType.INCOME) Brand.Ink else Color.White) else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun Tile(emoji: String, name: String, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(if (selected) Brand.Lime else MaterialTheme.colorScheme.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) Brand.LimeDeep else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(if (selected) Color.White else color), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 18.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (selected) Brand.Ink else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

private val walletColors = listOf(Brand.Lime, Color(0xFFBFE3FF), Color(0xFFFFD6A5), Color(0xFFE5D4FF), Color(0xFFC9F2E0))

@Composable
private fun WalletRow(s: TxEditState, selected: Long?, onSelect: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(s.wallets) { w ->
            val on = w.id == selected
            val i = s.wallets.indexOf(w)
            Surface(onClick = { onSelect(w.id) }, shape = CircleShape,
                color = if (on) Brand.Lime else MaterialTheme.colorScheme.surface,
                contentColor = if (on) Brand.Ink else MaterialTheme.colorScheme.onSurface,
                border = if (on) androidx.compose.foundation.BorderStroke(2.dp, Brand.LimeDeep) else io.github.yuuarr.flowcast.ui.edge()) {
                Row(Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(if (on) Color.White else walletColors[i % walletColors.size]),
                        contentAlignment = Alignment.Center) {
                        Text(w.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Brand.Ink, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(w.name, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = if (on) Brand.Lime else MaterialTheme.colorScheme.surface,
        contentColor = if (on) Brand.Ink else MaterialTheme.colorScheme.onSurface,
        border = if (on) null else io.github.yuuarr.flowcast.ui.edge()) {
        Text(text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}
