package io.github.yuuarr.flowcast.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.TxRow
import io.github.yuuarr.flowcast.ui.toRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.YearMonth

data class HistoryFilter(val month: YearMonth, val walletId: Long? = null, val categoryId: Long? = null)

data class HistoryState(
    val month: YearMonth,
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val items: List<TxRow> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(repo: FlowcastRepository, clock: Clock) : ViewModel() {
    private val filter = MutableStateFlow(HistoryFilter(YearMonth.now(clock)))

    val state: StateFlow<HistoryState> = filter.flatMapLatest { f ->
        combine(repo.wallets(), repo.categories(), repo.transactions(f.month)) { wallets, categories, txs ->
            HistoryState(
                month = f.month, walletId = f.walletId, categoryId = f.categoryId,
                wallets = wallets, categories = categories.filter { !it.internal },
                items = txs.filter { tx ->
                    (f.walletId == null || tx.walletId == f.walletId || tx.toWalletId == f.walletId) &&
                        (f.categoryId == null || tx.categoryId == f.categoryId)
                }.map { it.toRow(wallets, categories) },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HistoryState(month = YearMonth.now(clock)))

    fun setMonth(month: YearMonth) = filter.update { it.copy(month = month) }
    fun filterWallet(id: Long?) = filter.update { it.copy(walletId = id) }
    fun filterCategory(id: Long?) = filter.update { it.copy(categoryId = id) }
}
