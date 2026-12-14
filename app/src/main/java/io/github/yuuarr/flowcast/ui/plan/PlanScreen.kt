package io.github.yuuarr.flowcast.ui.plan

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.BudgetLevel
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Debt
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.core.model.Recurring
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.ScreenTitle
import io.github.yuuarr.flowcast.ui.SectionHeader
import io.github.yuuarr.flowcast.ui.inkEdge
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.theme.Brand

private val Warn = Color(0xFFF5A524)

internal sealed interface PlanDialog {
    data object Payday : PlanDialog
    data class Budget(val categoryId: Long?) : PlanDialog
    data class Repeat(val recurring: Recurring?) : PlanDialog
    data object NewGoal : PlanDialog
    data class Deposit(val goal: GoalItem, val withdraw: Boolean) : PlanDialog
    data object NewDebt : PlanDialog
}

/** Budgets, monthly bills, savings goals, debts, the daily safe amount and the what-if simulator. */
@Composable
fun PlanScreen(vm: PlanViewModel, onWhatIf: () -> Unit, modifier: Modifier = Modifier) {
    val s by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<PlanDialog?>(null) }

    s.ai.budgets?.let { list -> AiBudgetDialog(list, s, onApply = vm::applyBudgets, onDismiss = vm::clearAi) }
    if (s.ai.needsNotice) AiNoticeDialog(vm::acceptAiNotice, vm::dismissAiNotice)

    LazyColumn(
        modifier.statusBarsPadding(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Rencana", "Anggaran, tagihan, tabungan dan utang") }
        item { SafeCard(s, onPayday = { dialog = PlanDialog.Payday }) }
        if (s.pending.isNotEmpty()) item { PendingPanel(s.pending, vm::post, vm::skip) }
        item {
            Panel {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SectionHeader("Anggaran bulan ini", "Atur") { dialog = PlanDialog.Budget(null) }
                    if (s.budgets.isEmpty()) Hint("Batasi pengeluaran per kategori, misalnya Makan Rp800rb per bulan.")
                    AiBudgetButton(s.ai, s.averagesEstimated, onClick = vm::suggestBudgets)
                    s.budgets.forEach { b ->
                        Column(Modifier.fillMaxWidth().clickable { dialog = PlanDialog.Budget(b.category.id) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(b.category.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${Rupiah.format(b.status.spent)} / ${Rupiah.format(b.status.limit)}",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            LinearProgressIndicator(
                                progress = { b.status.ratio.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(8.dp),
                                color = when (b.status.level) { BudgetLevel.OK -> Brand.LimeDeep; BudgetLevel.WARN -> Warn; BudgetLevel.OVER -> MaterialTheme.colorScheme.error },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {},
                            )
                            Text(
                                if (b.status.left >= 0) "Sisa ${Rupiah.format(b.status.left)}" else "Lewat ${Rupiah.format(-b.status.left)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (b.status.left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SectionHeader("Rutin bulanan", "Tambah") { dialog = PlanDialog.Repeat(null) }
                    if (s.recurring.isEmpty()) Hint("Kos, pulsa, langganan atau uang saku yang datang tiap bulan. Tiap bulan jadi draf untuk kamu konfirmasi.")
                    s.recurring.forEach { r ->
                        Row(Modifier.fillMaxWidth().clickable { dialog = PlanDialog.Repeat(r) }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.titleSmall)
                                Text("Tiap tanggal ${r.dayOfMonth} · ${s.wallets.firstOrNull { it.id == r.walletId }?.name ?: "?"}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text((if (r.type == TxType.INCOME) "+" else "-") + Rupiah.format(r.amount), fontWeight = FontWeight.Bold,
                                color = if (r.type == TxType.INCOME) Brand.LimeDeep else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SectionHeader("Target tabungan", "Tambah") { dialog = PlanDialog.NewGoal }
                    if (s.goals.isEmpty()) Hint("Contoh: Laptop Rp8jt. Aplikasi memperkirakan kapan tercapai dari kecepatan menabungmu.")
                    s.goals.forEachIndexed { i, g ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        GoalRow(g, onDeposit = { dialog = PlanDialog.Deposit(g, false) },
                            onWithdraw = { dialog = PlanDialog.Deposit(g, true) }, onDelete = { vm.deleteGoal(g.goal.id) })
                    }
                }
            }
        }
        item { DebtPanel(s.debts, onAdd = { dialog = PlanDialog.NewDebt }, onSettle = vm::setSettled, onDelete = vm::deleteDebt) }
        item {
            Surface(onClick = onWhatIf, shape = MaterialTheme.shapes.large, color = Brand.Lime, contentColor = Brand.Ink,
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Simulasi \"Bagaimana Jika\"", style = MaterialTheme.typography.titleMedium)
                    Text("Coba dulu dampak cicilan baru, pengeluaran besar atau kenaikan uang saku sebelum memutuskan.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    PlanDialogs(dialog, s, vm) { dialog = null }
}

@Composable
private fun Hint(text: String) = Text(
    text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** The daily safe-to-spend amount with what was set aside to get there. */
@Composable
fun SafeCard(s: PlanState, onPayday: () -> Unit, compact: Boolean = false) {
    val safe = s.safe ?: return
    if (compact) { CompactSafeCard(safe); return }
    var open by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(28.dp), color = Brand.Ink, contentColor = Color.White, border = inkEdge(),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Aman dibelanjakan hari ini", style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
                Surface(onClick = onPayday, shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink) {
                    Text(s.payday?.let { "Uang saku tgl $it" } ?: "Atur tgl uang saku", style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            Text(Rupiah.format(safe.leftToday.coerceAtLeast(0)), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                color = if (safe.leftToday < 0) Color(0xFFFF8A80) else Brand.Lime, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
            val until = safe.cycleEnd.minusDays(1).label()
            Text(
                when {
                    safe.free <= 0 -> "Uangmu belum cukup untuk tagihan dan tabungan sampai ${safe.cycleEnd.label()}. Kurang ${Rupiah.format(-safe.free)}."
                    safe.leftToday < 0 -> "Hari ini sudah lewat ${Rupiah.format(-safe.leftToday)}. Jatah ${Rupiah.format(safe.perDay)}/hari sampai $until."
                    else -> "Jatah ${Rupiah.format(safe.perDay)}/hari sampai $until (${safe.daysLeft} hari)."
                },
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f),
            )
            if (!compact) {
                TextButton(onClick = { open = !open }, contentPadding = PaddingValues(0.dp)) {
                    Text(if (open) "Tutup rincian" else "Lihat rincian", color = Brand.Lime)
                }
                if (open) {
                    val r = s.reserved
                    Breakdown("Saldo semua dompet", s.balance)
                    Breakdown("Tagihan rutin sebelum uang saku", -r.bills)
                    Breakdown("Setoran target yang direncanakan", -r.goalPlan)
                    Breakdown("Sudah ditabung (disisihkan)", -r.savedInGoals)
                    Breakdown("Utang jatuh tempo", -r.debts)
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color.White.copy(alpha = 0.2f))
                    Breakdown("Bebas dipakai (termasuk hari ini)", safe.free, bold = true)
                }
            }
        }
    }
}

/** Home version: a light lime strip so it does not compete with the balance card. */
@Composable
private fun CompactSafeCard(safe: io.github.yuuarr.flowcast.core.SafeToSpend) {
    Surface(shape = RoundedCornerShape(24.dp), color = Brand.Lime, contentColor = Brand.Ink, border = inkEdge(),
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Aman dibelanjakan hari ini", style = MaterialTheme.typography.bodySmall)
                Text(Rupiah.format(safe.leftToday.coerceAtLeast(0)), fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    color = if (safe.leftToday < 0 || safe.free <= 0) Brand.Danger else Brand.Ink)
                Text(
                    when {
                        safe.free <= 0 -> "Belum cukup untuk tagihan & tabungan"
                        safe.leftToday < 0 -> "Lewat ${Rupiah.format(-safe.leftToday)} hari ini"
                        else -> "${Rupiah.format(safe.perDay)}/hari · ${safe.daysLeft} hari lagi"
                    },
                    style = MaterialTheme.typography.bodySmall, color = Brand.Ink.copy(alpha = 0.75f),
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Buka Rencana")
        }
    }
}

@Composable
private fun Breakdown(label: String, amount: Long, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.weight(1f))
        Text((if (amount < 0) "-" else "") + Rupiah.format(kotlin.math.abs(amount)),
            style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

/** Monthly bills whose date has come; one tap records them. */
@Composable
fun PendingPanel(pending: List<BillDue>, onPost: (BillDue) -> Unit, onSkip: (BillDue) -> Unit) {
    Panel {
        Column(Modifier.padding(bottom = 8.dp)) {
            SectionHeader("Menunggu dicatat")
            pending.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.recurring.name, style = MaterialTheme.typography.titleSmall)
                        Text("${b.date.label()} · ${Rupiah.format(b.recurring.amount)}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onSkip(b) }) { Text("Lewati") }
                    Surface(onClick = { onPost(b) }, shape = CircleShape, color = Brand.Lime, contentColor = Brand.Ink) {
                        Text("Catat", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalRow(g: GoalItem, onDeposit: () -> Unit, onWithdraw: () -> Unit, onDelete: () -> Unit) {
    val p = g.progress
    val ratio = if (g.goal.target <= 0) 0f else (p.saved.toFloat() / g.goal.target).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.goal.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${(ratio * 100).toInt()}%", fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { ratio }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(8.dp),
            color = Brand.LimeDeep, trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {},
        )
        Text("${Rupiah.format(p.saved)} dari ${Rupiah.format(g.goal.target)}", style = MaterialTheme.typography.bodySmall)
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val eta = p.eta
        val deadline = g.goal.deadline
        when {
            p.remaining == 0L -> Text("Tercapai! 🎉", style = MaterialTheme.typography.bodySmall, color = Brand.LimeDeep)
            eta == null -> Text("Belum ada setoran 3 bulan terakhir, jadi tanggal tercapai belum bisa diperkirakan.",
                style = MaterialTheme.typography.bodySmall, color = muted)
            else -> Text("Perkiraan tercapai ${eta.label()} (rata-rata ${Rupiah.format((p.pacePerDay * 30.44).toLong())}/bulan).",
                style = MaterialTheme.typography.bodySmall, color = muted)
        }
        if (deadline != null && p.remaining > 0) {
            Text(
                "Supaya tercapai ${deadline.label()}: ${Rupiah.format(p.neededPerMonth ?: 0)}/bulan" +
                    if (p.onTrack) " · sesuai jalur ✓" else " · masih kurang cepat",
                style = MaterialTheme.typography.bodySmall,
                color = if (p.onTrack) Brand.LimeDeep else Warn,
            )
        }
        Row {
            TextButton(onClick = onDeposit) { Text("Setor") }
            TextButton(onClick = onWithdraw) { Text("Ambil") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun DebtPanel(debts: List<Debt>, onAdd: () -> Unit, onSettle: (Debt, Boolean) -> Unit, onDelete: (Long) -> Unit) {
    Panel {
        Column(Modifier.padding(bottom = 8.dp)) {
            SectionHeader("Utang & piutang", "Tambah", onAdd)
            val open = debts.filter { !it.settled }
            if (debts.isEmpty()) Hint("Catat \"pinjam ke Andi 50rb\" atau \"Budi pinjam 20rb\" supaya tidak lupa.")
            else Text(
                "Aku berutang ${Rupiah.format(open.filter { it.kind == DebtKind.OWE }.sumOf { it.amount })} · " +
                    "Dipinjam orang ${Rupiah.format(open.filter { it.kind == DebtKind.LENT }.sumOf { it.amount })}",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            debts.forEach { d ->
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(d.settled, { onSettle(d, it) })
                    Column(Modifier.weight(1f)) {
                        Text(
                            (if (d.kind == DebtKind.OWE) "Aku → ${d.person}" else "${d.person} → aku"),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (d.settled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            listOfNotNull(d.note.ifBlank { null }, d.due?.let { "jatuh tempo ${it.label()}" }, "lunas".takeIf { d.settled })
                                .joinToString(" · ").ifEmpty { if (d.kind == DebtKind.OWE) "utang" else "piutang" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(Rupiah.format(d.amount), fontWeight = FontWeight.Bold)
                    if (d.settled) TextButton(onClick = { onDelete(d.id) }) { Text("Hapus") } else Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}

/** "✨ Saran anggaran AI" with its progress and error text. */
@Composable
private fun AiBudgetButton(ai: PlanAiState, estimated: Boolean, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Surface(onClick = onClick, enabled = !ai.busy, shape = CircleShape, color = Brand.LimeSoft, contentColor = Brand.Ink) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ai.busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Brand.Ink)
                else Text("✨")
                Text(if (ai.busy) "  AI sedang menyusun…" else "  Saran anggaran dari AI", fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
        if (estimated) Text("Belum ada sebulan penuh: AI memakai perkiraan dari catatan bulan ini.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        ai.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 4.dp)) }
    }
}

/** The same privacy notice as Tambah cepat and Tanya AI; the request continues after "Saya mengerti". */
@Composable
internal fun AiNoticeDialog(onAccept: () -> Unit, onDismiss: () -> Unit) = androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Sebelum memakai AI") },
    text = { Text(io.github.yuuarr.flowcast.ui.entry.AI_PRIVACY_NOTICE) },
    confirmButton = { TextButton(onClick = onAccept) { Text("Saya mengerti") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
)

/** Review the AI's budget suggestions; only the ticked ones are saved. */
@Composable
private fun AiBudgetDialog(
    list: List<io.github.yuuarr.flowcast.core.ai.PlanAi.BudgetSuggestion>, s: PlanState,
    onApply: (List<io.github.yuuarr.flowcast.core.ai.PlanAi.BudgetSuggestion>) -> Unit, onDismiss: () -> Unit,
) {
    var picked by remember(list) { mutableStateOf(list.map { it.category }.toSet()) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saran anggaran AI") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Dari rata-rata 3 bulan terakhir. Centang yang mau dipakai; anggaran lama di kategori itu diganti.",
                    style = MaterialTheme.typography.bodySmall)
                list.forEach { b ->
                    val avg = s.categoryAverages[b.category]
                    Row(Modifier.fillMaxWidth().clickable {
                        picked = if (b.category in picked) picked - b.category else picked + b.category
                    }, verticalAlignment = Alignment.Top) {
                        androidx.compose.material3.Checkbox(b.category in picked, null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text("${b.category}: ${Rupiah.format(b.limit)}/bulan", fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(avg?.let { "rata-rata ${Rupiah.format(it)}" }, b.reason.ifBlank { null }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(list.filter { it.category in picked }) }, enabled = picked.isNotEmpty()) { Text("Pakai") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
