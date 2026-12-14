package io.github.yuuarr.flowcast.ui.plan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yuuarr.flowcast.core.MonthPoint
import io.github.yuuarr.flowcast.core.Projection
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.Scenario
import io.github.yuuarr.flowcast.ui.ChoiceRow
import io.github.yuuarr.flowcast.ui.Panel
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.theme.Brand

/** Parses an optional amount field: blank is 0, junk is null. */
private fun optional(text: String): Long? = if (text.isBlank()) 0 else Rupiah.parse(text)

/** "What if I take a Rp1,5jt/month instalment?" — month-end balances with and without the change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatIfScreen(vm: PlanViewModel, onBack: () -> Unit, initialMonthly: String = "") {
    val s by vm.state.collectAsStateWithLifecycle()
    var monthly by remember { mutableStateOf(initialMonthly) }
    var once by remember { mutableStateOf("") }
    var income by remember { mutableStateOf("") }
    var months by remember { mutableIntStateOf(6) }

    val m = optional(monthly); val o = optional(once); val i = optional(income)
    val projection = if (s.loaded && m != null && o != null && i != null)
        vm.whatIf(Scenario(extraMonthlyExpense = m, oneTimeCost = o, extraMonthlyIncome = i, months = months)) else null

    if (s.ai.needsNotice) AiNoticeDialog(vm::acceptAiNotice, vm::dismissAiNotice)
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            title = { Text("Simulasi Bagaimana Jika") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } })
    }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (s.averages.income == 0L && s.averages.expense == 0L)
                    "Belum ada transaksi di 3 bulan terakhir, jadi proyeksi hanya memakai saldo sekarang. Hasilnya makin akurat setelah kamu mencatat beberapa bulan."
                else "Dasar hitungan: saldo sekarang ${Rupiah.format(s.balance)}, rata-rata ${s.averages.months} bulan terakhir " +
                    "masuk ${Rupiah.format(s.averages.income)} dan keluar ${Rupiah.format(s.averages.expense)} per bulan.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(monthly, { monthly = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Cicilan / biaya baru per bulan") }, placeholder = { Text("mis. 1,5jt") }, isError = m == null)
            OutlinedTextField(once, { once = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Pengeluaran sekali bayar (DP, beli barang)") }, placeholder = { Text("mis. 500rb") }, isError = o == null)
            OutlinedTextField(income, { income = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Tambahan pemasukan per bulan") }, placeholder = { Text("mis. 300rb dari freelance") }, isError = i == null)
            Text("Lihat ke depan", style = MaterialTheme.typography.labelLarge)
            ChoiceRow(listOf(3, 6, 12), { it == months }, { "$it bulan" }, onSelect = { months = it })

            androidx.compose.runtime.LaunchedEffect(monthly, once, income, months) { vm.clearAi() }
            if (projection != null) {
                Result(projection)
                AiExplain(s.ai) { vm.explainWhatIf(Scenario(extraMonthlyExpense = m!!, oneTimeCost = o!!, extraMonthlyIncome = i!!, months = months)) }
            }
            else Text("Periksa angka yang ditandai merah (contoh: 1,5jt, 500rb).", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Result(p: Projection) {
    val end = p.scenario.last()
    val diff = end.balance - p.baseline.last().balance
    val negative = p.firstNegative
    Surface(shape = MaterialTheme.shapes.large, color = if (p.firstNegative != null) MaterialTheme.colorScheme.errorContainer else Brand.Lime,
        contentColor = if (p.firstNegative != null) MaterialTheme.colorScheme.onErrorContainer else Brand.Ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (negative != null) "Saldo mulai minus di ${negative.label()}" else "Saldo tetap aman",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Akhir ${end.month.label()}: ${money(end.balance)}" +
                    if (diff != 0L) " (${if (diff < 0) "turun" else "naik"} ${Rupiah.format(kotlin.math.abs(diff))} dibanding tanpa perubahan)." else ".",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chart(p.baseline, p.scenario, Modifier.fillMaxWidth().height(160.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(Brand.LimeDeep, "Dengan perubahan")
                Legend(MaterialTheme.colorScheme.onSurfaceVariant, "Tanpa perubahan")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            p.scenario.zip(p.baseline).forEach { (after, before) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(after.month.label(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(money(before.balance), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(after.balance), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                        color = if (after.balance < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** "✨ Jelaskan dengan AI": a plain-language reading of the projection plus two tips. */
@Composable
private fun AiExplain(ai: PlanAiState, onClick: () -> Unit) {
    if (ai.whatIf != null) {
        Surface(shape = MaterialTheme.shapes.large, color = Brand.LimeSoft, contentColor = Brand.Ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("✨ Kata AI", fontWeight = FontWeight.Bold)
                Text(ai.whatIf, style = MaterialTheme.typography.bodyMedium)
                Text("Angka dihitung aplikasi; AI hanya menjelaskan. Tetap cek sendiri.", style = MaterialTheme.typography.labelSmall)
            }
        }
        return
    }
    Surface(onClick = onClick, enabled = !ai.busy, shape = CircleShape, color = Brand.Ink, contentColor = Color.White) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ai.busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Brand.Lime)
            else Text("✨")
            Text(if (ai.busy) "  AI sedang membaca hasilnya…" else "  Jelaskan dengan AI", fontWeight = FontWeight.Bold)
        }
    }
    ai.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}

private fun money(v: Long) = (if (v < 0) "-" else "") + Rupiah.format(kotlin.math.abs(v))

@Composable
private fun Legend(color: Color, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).padding(0.dp)) { Surface(shape = CircleShape, color = color, modifier = Modifier.size(10.dp)) {} }
    Text(" $text", style = MaterialTheme.typography.labelSmall)
}

/** Two lines (before/after) with a zero line when the balance goes negative. */
@Composable
private fun Chart(before: List<MonthPoint>, after: List<MonthPoint>, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val danger = MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val all = (before + after).map { it.balance } + 0L
        val min = all.min().toFloat(); val max = all.max().toFloat()
        val span = (max - min).takeIf { it > 0f } ?: 1f
        fun y(v: Long) = size.height - (v - min) / span * size.height
        fun x(i: Int, n: Int) = if (n <= 1) size.width / 2 else i * size.width / (n - 1)
        if (min < 0) drawLine(danger.copy(alpha = 0.5f), Offset(0f, y(0)), Offset(size.width, y(0)), 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        listOf(before to muted, after to Brand.LimeDeep).forEach { (line, color) ->
            line.zipWithNext().forEachIndexed { i, (a, b) ->
                drawLine(color, Offset(x(i, line.size), y(a.balance)), Offset(x(i + 1, line.size), y(b.balance)), 6f)
            }
            line.forEachIndexed { i, p -> drawCircle(if (p.balance < 0) danger else color, 7f, Offset(x(i, line.size), y(p.balance))) }
        }
    }
}
