package io.github.yuuarr.flowcast.ui.tx

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.label
import io.github.yuuarr.flowcast.ui.toRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything about one transaction, as text ready to show. */
data class TxDetail(
    val type: TxType,
    val title: String,
    val amountLabel: String,
    val typeLabel: String,
    val category: String?,
    val wallet: String,
    val toWallet: String?,
    val details: String?,
    val dateLabel: String,
    val sourceLabel: String,
)

data class TxDetailState(val detail: TxDetail? = null, val missing: Boolean = false, val deleted: Boolean = false)

/** Read-only view of a transaction; editing is a separate, explicit step. */
class TxDetailViewModel(private val repo: FlowcastRepository, private val id: Long) : ViewModel() {
    private val _state = MutableStateFlow(TxDetailState())
    val state: StateFlow<TxDetailState> = _state

    init { reload() }

    fun reload() = viewModelScope.launch {
        val tx = repo.tx(id) ?: run { _state.update { it.copy(missing = true) }; return@launch }
        val wallets = repo.wallets().first()
        val categories = repo.categories().first()
        val row = tx.toRow(wallets, categories)
        val sign = when (tx.type) { TxType.EXPENSE -> "-"; TxType.INCOME -> "+"; TxType.TRANSFER -> "" }
        val detail = TxDetail(
            type = tx.type,
            title = row.title,
            amountLabel = sign + Rupiah.format(tx.amount),
            typeLabel = tx.type.label(),
            category = row.categoryName.takeIf { tx.type != TxType.TRANSFER },
            wallet = wallets.firstOrNull { it.id == tx.walletId }?.name ?: "?",
            toWallet = tx.toWalletId?.let { to -> wallets.firstOrNull { it.id == to }?.name },
            details = tx.note.trim().takeIf { it.isNotEmpty() && it != row.title },
            dateLabel = tx.occurredAt.label(),
            sourceLabel = when (tx.source) {
                TxSource.MANUAL -> "Dicatat manual"
                TxSource.AI_TEXT -> "Teks + AI"
                TxSource.AI_PHOTO -> "Foto + AI"
                TxSource.NOTIFICATION -> "Dari notifikasi"
            },
        )
        _state.update { it.copy(detail = detail, missing = false) }
    }

    fun delete() = viewModelScope.launch {
        repo.deleteTx(id)
        _state.update { it.copy(deleted = true) }
    }
}
