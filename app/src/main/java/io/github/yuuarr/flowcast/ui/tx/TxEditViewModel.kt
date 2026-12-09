package io.github.yuuarr.flowcast.ui.tx

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDateTime

data class TxEditState(
    val isEdit: Boolean = false,
    val type: TxType = TxType.EXPENSE,
    val amountText: String = "",
    val walletId: Long? = null,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val merchant: String = "",
    val occurredAt: LocalDateTime = LocalDateTime.MIN,
    val wallets: List<Wallet> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
) {
    val categories: List<Category> get() = allCategories.filter { it.type == type && !it.internal }
}

class TxEditViewModel(
    private val repo: FlowcastRepository,
    private val clock: Clock,
    private val txId: Long?,
) : ViewModel() {
    private val _state = MutableStateFlow(TxEditState(occurredAt = LocalDateTime.now(clock).withSecond(0).withNano(0)))
    val state: StateFlow<TxEditState> = _state
    private var original: Tx? = null

    init {
        viewModelScope.launch {
            val existing = txId?.let { repo.tx(it) }
            original = existing
            combine(repo.wallets(), repo.categories()) { w, c -> w to c }.first { it.first.isNotEmpty() }.let { (w, c) ->
                val active = w.filter { !it.archived }
                _state.update { s ->
                    if (existing != null) s.copy(
                        isEdit = true, type = existing.type, amountText = existing.amount.toString(),
                        walletId = existing.walletId, toWalletId = existing.toWalletId, categoryId = existing.categoryId,
                        note = existing.note, merchant = existing.merchant.orEmpty(), occurredAt = existing.occurredAt,
                        wallets = active, allCategories = c,
                    ) else s.copy(
                        wallets = active, allCategories = c, walletId = active.first().id,
                        categoryId = defaultCategory(c, s.type),
                    )
                }
            }
        }
    }

    private fun defaultCategory(categories: List<Category>, type: TxType): Long? =
        if (type == TxType.TRANSFER) null
        else categories.lastOrNull { it.type == type && !it.internal && it.name == "Lainnya" }?.id
            ?: categories.firstOrNull { it.type == type && !it.internal }?.id

    fun setType(type: TxType) = _state.update {
        it.copy(type = type, categoryId = defaultCategory(it.allCategories, type), error = null,
            toWalletId = if (type == TxType.TRANSFER) it.wallets.firstOrNull { w -> w.id != it.walletId }?.id else null)
    }
    fun setAmount(text: String) = _state.update { it.copy(amountText = text, error = null) }
    fun setWallet(id: Long) = _state.update { it.copy(walletId = id, error = null) }
    fun setToWallet(id: Long) = _state.update { it.copy(toWalletId = id, error = null) }
    fun setCategory(id: Long) = _state.update { it.copy(categoryId = id, error = null) }
    fun setNote(text: String) = _state.update { it.copy(note = text) }
    fun setMerchant(text: String) = _state.update { it.copy(merchant = text) }
    fun setOccurredAt(at: LocalDateTime) = _state.update { it.copy(occurredAt = at) }

    fun save() {
        val s = _state.value
        val amount = Rupiah.parse(s.amountText)
        val error = when {
            amount == null -> "Nominal tidak valid. Contoh: 15000, 15rb, 1,5jt"
            s.walletId == null -> "Pilih dompet"
            s.type == TxType.TRANSFER && (s.toWalletId == null || s.toWalletId == s.walletId) -> "Pilih dua dompet yang berbeda"
            s.type != TxType.TRANSFER && s.categoryId == null -> "Pilih kategori"
            else -> null
        }
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        viewModelScope.launch {
            repo.saveTx(
                Tx(
                    id = original?.id ?: 0, type = s.type, amount = amount!!, walletId = s.walletId!!,
                    toWalletId = if (s.type == TxType.TRANSFER) s.toWalletId else null,
                    categoryId = if (s.type == TxType.TRANSFER) null else s.categoryId,
                    note = s.note.trim(), merchant = s.merchant.trim().ifBlank { null }, occurredAt = s.occurredAt,
                    source = original?.source ?: TxSource.MANUAL, isAdjustment = original?.isAdjustment ?: false,
                ),
            )
            _state.update { it.copy(saved = true, error = null) }
        }
    }

    fun delete() {
        val id = original?.id ?: return
        viewModelScope.launch {
            repo.deleteTx(id)
            _state.update { it.copy(saved = true) }
        }
    }
}
