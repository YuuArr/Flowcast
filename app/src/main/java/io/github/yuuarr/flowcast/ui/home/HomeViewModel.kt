package io.github.yuuarr.flowcast.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.Ledger
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.TxRow
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.toRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalTime
import java.time.YearMonth

data class WalletBalance(val id: Long, val name: String, val balance: Long)

data class HomeState(
    val monthLabel: String = "",
    val monthExpense: Long = 0,
    val monthIncome: Long = 0,
    val wallets: List<WalletBalance> = emptyList(),
    val recent: List<TxRow> = emptyList(),
    val greeting: String = "Halo",
) {
    /** Money across all active wallets. */
    val totalBalance: Long get() = wallets.sumOf { it.balance }
}

/** "Selamat pagi/siang/sore/malam" for the given hour. */
fun greetingFor(hour: Int): String = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

class HomeViewModel(repo: FlowcastRepository, clock: Clock) : ViewModel() {
    private val month = YearMonth.now(clock)

    val state: StateFlow<HomeState> = combine(
        repo.wallets(), repo.categories(), repo.transactions(month), repo.balances(),
    ) { wallets, categories, txs, balances ->
        HomeState(
            monthLabel = month.label(),
            monthExpense = Ledger.total(txs, TxType.EXPENSE),
            monthIncome = Ledger.total(txs, TxType.INCOME),
            wallets = wallets.filter { !it.archived }.map { WalletBalance(it.id, it.name, balances[it.id] ?: it.openingBalance) },
            recent = txs.take(10).map { it.toRow(wallets, categories) },
            greeting = greetingFor(LocalTime.now(clock).hour),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeState(monthLabel = month.label(), greeting = greetingFor(LocalTime.now(clock).hour)))
}

/** The avatar letter: the name's first letter, or "" when the name has none. */
fun initialOf(name: String): String = name.trim().firstOrNull { it.isLetter() }?.uppercase().orEmpty()

/** "Halo, Yudis 👋" once the user gave a name, otherwise a plain welcome. */
fun welcomeFor(name: String): String = name.trim().let { if (it.isEmpty()) "Selamat datang 👋" else "Halo, $it 👋" }

/** A name as stored: one line, trimmed, at most 20 characters. */
fun cleanName(name: String): String = name.replace(Regex("""\s+"""), " ").trim().take(20)

/** An amount, or a mask when the user hid their balance. */
fun moneyText(amount: Long, hidden: Boolean): String = if (hidden) "Rp•••••" else io.github.yuuarr.flowcast.core.Rupiah.format(amount)
