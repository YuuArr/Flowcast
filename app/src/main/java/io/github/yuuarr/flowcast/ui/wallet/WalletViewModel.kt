package io.github.yuuarr.flowcast.ui.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDateTime

data class WalletItem(val wallet: Wallet, val balance: Long)
data class WalletState(
    val items: List<WalletItem> = emptyList(),
    val error: String? = null,
    /** Hidden from pickers and totals; the user can bring them back. */
    val archived: List<WalletItem> = emptyList(),
)

class WalletViewModel(private val repo: FlowcastRepository, private val clock: Clock) : ViewModel() {
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<WalletState> = combine(repo.wallets(), repo.balances(), error) { wallets, balances, err ->
        val (archived, active) = wallets.map { WalletItem(it, balances[it.id] ?: it.openingBalance) }.partition { it.wallet.archived }
        WalletState(active, err, archived)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WalletState())

    /** "0" and empty mean no opening balance; returns false (and sets an error) when the input is invalid. */
    private fun parseBalance(text: String): Long? =
        if (text.isBlank() || text.trim() == "0") 0L else Rupiah.parse(text)

    fun add(name: String, openingText: String): Boolean {
        val opening = parseBalance(openingText)
        if (name.isBlank()) { error.value = "Nama dompet wajib diisi"; return false }
        if (opening == null) { error.value = "Saldo awal tidak valid"; return false }
        error.value = null
        viewModelScope.launch { repo.addWallet(name, opening) }
        return true
    }

    fun edit(wallet: Wallet, name: String, openingText: String): Boolean {
        val opening = parseBalance(openingText)
        if (name.isBlank() || opening == null) { error.value = "Nama atau saldo awal tidak valid"; return false }
        error.value = null
        viewModelScope.launch { repo.updateWallet(wallet.copy(name = name, openingBalance = opening)) }
        return true
    }

    fun adjust(wallet: Wallet, actualText: String): Boolean {
        val actual = parseBalance(actualText)
        if (actual == null) { error.value = "Saldo tidak valid"; return false }
        error.value = null
        viewModelScope.launch { repo.adjustBalance(wallet.id, actual, LocalDateTime.now(clock).withNano(0)) }
        return true
    }

    fun archive(wallet: Wallet) = viewModelScope.launch { repo.updateWallet(wallet.copy(archived = true)) }
    fun unarchive(wallet: Wallet) = viewModelScope.launch { repo.updateWallet(wallet.copy(archived = false)) }
    fun clearError() { error.value = null }
}
