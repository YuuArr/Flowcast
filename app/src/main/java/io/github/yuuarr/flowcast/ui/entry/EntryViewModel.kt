package io.github.yuuarr.flowcast.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.ai.AiContext
import io.github.yuuarr.flowcast.core.ai.AiError
import io.github.yuuarr.flowcast.core.ai.AiInput
import io.github.yuuarr.flowcast.core.ai.AiProvider
import io.github.yuuarr.flowcast.core.ai.DraftTx
import io.github.yuuarr.flowcast.core.ai.QuickParse
import io.github.yuuarr.flowcast.core.model.Category
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxSource
import io.github.yuuarr.flowcast.core.model.TxType
import io.github.yuuarr.flowcast.core.model.Wallet
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** One AI draft as the user edits it on the review screen. */
data class EditDraft(
    val type: TxType,
    val amountText: String,
    val categoryId: Long?,
    val walletId: Long?,
    val merchant: String,
    val note: String,
    val date: LocalDate,
    /** The AI or the validator saw a problem; cleared once the user edits the draft. */
    val flagged: Boolean,
    val reason: String?,
    /** What the AI chose, so a user correction can be learned as a rule. */
    val aiCategoryId: Long?,
    /** Exact time when known (notifications); otherwise now for today, noon for other days. */
    val time: LocalTime? = null,
) {
    val amount: Long? get() = Rupiah.parse(amountText)
    val isValid: Boolean get() = !flagged && amount != null && categoryId != null && walletId != null
}

data class EntryState(
    val text: String = "",
    val image: ByteArray? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val needsNotice: Boolean = false,
    val drafts: List<EditDraft> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val savedCount: Int = 0,
) {
    val canSave: Boolean get() = !busy && drafts.isNotEmpty() && drafts.all { it.isValid }
}

/**
 * Short typed notes ("makan 5k") are read on the phone by [QuickParse]; anything else, and every
 * photo, goes to the AI. Text or photo → drafts → user review → save. Nothing is saved without [saveAll];
 * on any AI error the user's text and photo stay in place.
 */
class EntryViewModel(
    private val repo: FlowcastRepository,
    private val provider: suspend () -> AiProvider,
    private val noticeAck: Flow<Boolean>,
    private val ackNotice: suspend () -> Unit,
    private val clock: Clock,
) : ViewModel() {
    private val _state = MutableStateFlow(EntryState())
    val state: StateFlow<EntryState> = _state
    private var source = TxSource.AI_TEXT
    private var job: Job? = null

    fun setText(text: String) = _state.update { it.copy(text = text, error = null, savedCount = 0) }
    fun setImage(jpeg: ByteArray?) = _state.update { it.copy(image = jpeg, error = null, savedCount = 0) }
    fun dismissNotice() = _state.update { it.copy(needsNotice = false) }
    fun showError(message: String) = _state.update { it.copy(error = message) }

    fun acceptNotice() {
        _state.update { it.copy(needsNotice = false) }
        viewModelScope.launch { ackNotice(); submit() }
    }

    /** Stops a slow AI call; the text and photo stay so the user can try again. */
    fun cancel() {
        job?.cancel()
        _state.update { it.copy(busy = false) }
    }

    private suspend fun context(): Triple<AiContext, List<Wallet>, List<Category>> {
        val wallets = repo.wallets().first().filter { !it.archived }
        val categories = repo.categories().first().filter { !it.internal }
        val ctx = AiContext(
            today = LocalDate.now(clock),
            categories = categories.map { it.name }.distinct(),
            wallets = wallets.map { it.name },
            categoryNames = categories.associate { it.id to it.name },
            walletNames = wallets.associate { it.id to it.name },
            rules = repo.rules(),
        )
        return Triple(ctx, wallets, categories)
    }

    private fun show(drafts: List<DraftTx>, ctx: AiContext, wallets: List<Wallet>, categories: List<Category>) {
        val edits = drafts.map { it.toEdit(wallets, categories, ctx.today) }
        _state.update {
            it.copy(
                busy = false, drafts = edits, wallets = wallets, categories = categories,
                error = if (edits.isEmpty()) "AI tidak menemukan transaksi. Coba tulis lebih jelas." else null,
            )
        }
    }

    /** Opens the transactions read from notifications for review; they leave the waiting list now. */
    fun loadNotifications() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null, savedCount = 0) }
        viewModelScope.launch {
            val (ctx, wallets, categories) = context()
            val waiting = repo.takeNotifDrafts()
            source = TxSource.NOTIFICATION
            show(waiting.map { io.github.yuuarr.flowcast.notify.PaymentNotifications.toDraft(it, ctx) }, ctx, wallets, categories)
            if (waiting.isEmpty()) _state.update { it.copy(error = "Tidak ada transaksi dari notifikasi.") }
        }
    }

    fun submit() {
        val s = _state.value
        if (s.busy) return
        if (s.text.isBlank() && s.image == null) {
            _state.update { it.copy(error = "Tulis catatan atau pilih foto dulu") }
            return
        }
        _state.update { it.copy(busy = true, error = null, savedCount = 0) }
        job = viewModelScope.launch {
            try {
                val (ctx, wallets, categories) = context()
                val image = s.image
                // Typed notes the phone can read need no AI, no network and no privacy notice.
                val local = if (image == null) QuickParse.parse(s.text, ctx) else null
                if (local != null) {
                    source = TxSource.MANUAL
                    show(local, ctx, wallets, categories)
                    return@launch
                }
                if (!noticeAck.first()) {
                    _state.update { it.copy(busy = false, needsNotice = true) }
                    return@launch
                }
                source = if (image != null) TxSource.AI_PHOTO else TxSource.AI_TEXT
                val input = if (image != null) AiInput.Image(image, s.text.ifBlank { null }) else AiInput.Text(s.text)
                show(provider().extract(input, ctx), ctx, wallets, categories)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiError) {
                _state.update { it.copy(busy = false, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Terjadi kesalahan, coba lagi sebentar.") }
            }
        }
    }

    private fun DraftTx.toEdit(wallets: List<Wallet>, categories: List<Category>, today: LocalDate): EditDraft {
        val category = categories.firstOrNull { it.type == type && it.name.equals(categoryName, ignoreCase = true) }
        val wallet = wallets.firstOrNull { it.name.equals(walletName, ignoreCase = true) } ?: wallets.firstOrNull()
        return EditDraft(
            type = type, amountText = if (amount > 0) amount.toString() else "", categoryId = category?.id,
            walletId = wallet?.id, merchant = merchant.orEmpty(), note = note,
            date = occurredAt?.toLocalDate() ?: today, flagged = flagged, reason = reason, aiCategoryId = category?.id,
            time = occurredAt?.toLocalTime()?.takeIf { it != LocalTime.MIDNIGHT },
        )
    }

    private fun edit(index: Int, change: (EditDraft) -> EditDraft) = _state.update { s ->
        s.copy(error = null, drafts = s.drafts.mapIndexed { i, d -> if (i == index) change(d).copy(flagged = false) else d })
    }

    fun updateAmount(index: Int, text: String) = edit(index) { it.copy(amountText = text) }
    fun updateCategory(index: Int, categoryId: Long) = edit(index) { it.copy(categoryId = categoryId) }
    fun updateWallet(index: Int, walletId: Long) = edit(index) { it.copy(walletId = walletId) }
    fun updateType(index: Int, type: TxType) = edit(index) {
        it.copy(type = type, categoryId = _state.value.categories.firstOrNull { c -> c.type == type && c.name == "Lainnya" }?.id)
    }
    fun updateNote(index: Int, note: String) = edit(index) { it.copy(note = note) }
    fun updateMerchant(index: Int, merchant: String) = edit(index) { it.copy(merchant = merchant) }
    fun updateDate(index: Int, date: LocalDate) = edit(index) { it.copy(date = date, time = null) }
    fun remove(index: Int) = _state.update { s -> s.copy(drafts = s.drafts.filterIndexed { i, _ -> i != index }) }

    fun saveAll() {
        val s = _state.value
        if (!s.canSave) {
            _state.update { it.copy(error = "Periksa draf yang ditandai merah dulu (nominal, kategori, dompet).") }
            return
        }
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val now = LocalDateTime.now(clock).withSecond(0).withNano(0)
            s.drafts.forEach { d ->
                val at = d.time?.let { d.date.atTime(it) } ?: if (d.date == now.toLocalDate()) now else d.date.atTime(LocalTime.NOON)
                repo.saveTx(
                    Tx(0, d.type, d.amount!!, d.walletId!!, null, d.categoryId, d.note.trim(),
                        d.merchant.trim().ifEmpty { null }, at, source),
                )
                if (d.merchant.isNotBlank() && d.categoryId != d.aiCategoryId) repo.saveRule(d.merchant.trim(), d.categoryId!!)
            }
            _state.update { it.copy(busy = false, drafts = emptyList(), text = "", image = null, savedCount = s.drafts.size) }
        }
    }
}
