package io.github.yuuarr.flowcast.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.CircleAction
import io.github.yuuarr.flowcast.ui.FlowIcons
import io.github.yuuarr.flowcast.ui.inkEdge
import io.github.yuuarr.flowcast.ui.CircleIconButton
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.SectionHeader
import io.github.yuuarr.flowcast.ui.TxRowItem
import io.github.yuuarr.flowcast.ui.theme.Brand

private val walletColors = listOf(Brand.Lime, Color(0xFFBFE3FF), Color(0xFFFFD6A5), Color(0xFFE5D4FF), Color(0xFFC9F2E0))

@Composable
fun HomeScreen(
    vm: HomeViewModel, onAdd: () -> Unit, onOpenTx: (Long) -> Unit, onAi: () -> Unit, onAsk: () -> Unit,
    onSummary: () -> Unit, onHistory: () -> Unit = {}, onWallets: () -> Unit = {}, modifier: Modifier = Modifier,
    userName: String = "", onRename: (String) -> Unit = {},
    hideBalance: Boolean = false, onToggleHide: () -> Unit = {}, onTransfer: () -> Unit = {},
    plan: io.github.yuuarr.flowcast.ui.plan.PlanState? = null, onPlan: () -> Unit = {},
    onPostBill: (io.github.yuuarr.flowcast.ui.plan.BillDue) -> Unit = {}, onSkipBill: (io.github.yuuarr.flowcast.ui.plan.BillDue) -> Unit = {},
    notif: List<io.github.yuuarr.flowcast.data.NotifDraftEntity> = emptyList(),
    onReviewNotif: () -> Unit = {}, onDismissNotif: (Long) -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editingName by remember { mutableStateOf(false) }
    if (editingName) NameDialog(userName, onDismiss = { editingName = false }) { onRename(it); editingName = false }
    LazyColumn(
        modifier.fillMaxWidth().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(state.greeting, userName, { editingName = true }, hideBalance, onToggleHide) }
        item { BalanceCard(state, hideBalance, onTransfer, onSummary) }
        if (plan?.safe != null && !hideBalance) item {
            androidx.compose.foundation.layout.Box(Modifier.clickable(onClick = onPlan)) {
                io.github.yuuarr.flowcast.ui.plan.SafeCard(plan, onPayday = onPlan, compact = true)
            }
        }
        if (notif.isNotEmpty()) item { NotifPanel(notif, hideBalance, onReviewNotif, onDismissNotif) }
        if (!plan?.pending.isNullOrEmpty()) item { io.github.yuuarr.flowcast.ui.plan.PendingPanel(plan!!.pending, onPostBill, onSkipBill) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                CircleAction("Catat", Icons.Filled.Edit, onAdd)
                CircleAction("Tambah\ncepat", Icons.Filled.Add, onAi, highlight = true)
                CircleAction("Tanya AI", Icons.Filled.Search, onAsk)
                CircleAction("Laporan", Icons.Filled.DateRange, onSummary)
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 14.dp)) {
                    SectionHeader("Dompet", "Kelola", onWallets)
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(state.wallets.withIndex().toList(), key = { it.value.id }) { (i, w) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                                Box(Modifier.size(52.dp).clip(CircleShape).background(walletColors[i % walletColors.size]),
                                    contentAlignment = Alignment.Center) {
                                    Text(w.name.take(1).uppercase(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Brand.Ink)
                                }
                                Text(w.name, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                Text(moneyText(w.balance, hideBalance), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SectionHeader("Aktivitas terbaru", "Lihat semua", onHistory)
                    if (state.recent.isEmpty()) Text(
                        "Belum ada transaksi bulan ini. Tekan \"Tambah cepat\" lalu ketik misalnya \"makan 15rb\".",
                        Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.recent.forEachIndexed { i, row ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant)
                        TxRowItem(row) { onOpenTx(row.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(greeting: String, name: String, onAvatar: () -> Unit, hidden: Boolean, onToggleHide: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val initial = initialOf(name)
        Surface(onClick = onAvatar, shape = CircleShape, color = Brand.Ink, border = inkEdge(), modifier = Modifier.size(46.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (initial.isEmpty()) Icon(Icons.Filled.Person, "Isi nama", tint = Brand.Lime)
                else Text(initial, color = Brand.Lime, fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(welcomeFor(name), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CircleIconButton(if (hidden) FlowIcons.EyeOff else FlowIcons.Eye, if (hidden) "Tampilkan saldo" else "Sembunyikan saldo",
            onToggleHide, dark = hidden)
    }
}

@Composable
private fun BalanceCard(state: HomeState, hidden: Boolean, onTransfer: () -> Unit, onSummary: () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = Brand.Ink, contentColor = Color.White, border = inkEdge(),
        modifier = Modifier.fillMaxWidth().height(196.dp)) {
        Row(Modifier.padding(18.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("FLOWCAST", fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    Surface(onClick = onSummary, shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink) {
                        Text(state.monthLabel, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                Column {
                    Text("Total saldo", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
                    Text(moneyText(state.totalBalance, hidden), fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column {
                        Text("Keluar bulan ini", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                        Text(moneyText(state.monthExpense, hidden), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Column {
                        Text("Masuk", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                        Text(moneyText(state.monthIncome, hidden), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Brand.Lime)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(onClick = onTransfer, shape = RoundedCornerShape(22.dp), color = Brand.Lime, contentColor = Brand.Ink,
                modifier = Modifier.width(58.dp).fillMaxHeight()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(FlowIcons.Swap, null, Modifier.size(26.dp))
                    Text("Transfer", fontSize = 10.sp, maxLines = 1, fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** Asks for the nickname shown on Home. */
@Composable
fun NameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nama panggilan") },
        text = {
            OutlinedTextField(text, { text = it.take(20) }, singleLine = true, placeholder = { Text("mis. Rina") },
                supportingText = { Text("Hanya disimpan di HP ini.") })
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Transactions read from payment notifications, waiting for one tap to review. */
@Composable
private fun NotifPanel(
    items: List<io.github.yuuarr.flowcast.data.NotifDraftEntity>, hidden: Boolean, onReview: () -> Unit, onDismiss: (Long) -> Unit,
) {
    io.github.yuuarr.flowcast.ui.Panel {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🔔 Dari notifikasi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${items.size} baru", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items.take(3).forEach { d ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.merchant ?: if (d.type == io.github.yuuarr.flowcast.core.model.TxType.INCOME) "Uang masuk" else "Pembayaran",
                            style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text("${d.app} · ${d.occurredAt.toLocalTime()}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        if (hidden) "Rp•••••" else (if (d.type == io.github.yuuarr.flowcast.core.model.TxType.INCOME) "+" else "-") +
                            io.github.yuuarr.flowcast.core.Rupiah.format(d.amount),
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = { onDismiss(d.id) }) { Text("Abaikan") }
                }
            }
            if (items.size > 3) Text("+${items.size - 3} lagi", style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            androidx.compose.material3.Button(onClick = onReview, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Lime, contentColor = Brand.Ink)) {
                Text("Tinjau & simpan (${items.size})", fontWeight = FontWeight.Bold)
            }
        }
    }
}
