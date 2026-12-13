package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.model.TxType

/**
 * Reads payment notifications from e-wallets and banks on the phone, without the AI. Returns null for
 * anything that is not clearly one completed transaction: promos, OTP codes, balance info, top-ups
 * between the user's own wallets, chats.
 */
object NotificationParser {
    data class Parsed(val type: TxType, val amount: Long, val merchant: String?)

    /** Apps read by default once the user turns the feature on. Package names, best effort. */
    val KNOWN_APPS: Map<String, String> = linkedMapOf(
        "id.dana" to "DANA",
        "com.gojek.gopay" to "GoPay",
        "com.gojek.app" to "Gojek",
        "ovo.id" to "OVO",
        "com.shopee.id" to "Shopee",
        "com.telkom.mwallet" to "LinkAja",
        "com.bca" to "BCA mobile",
        "com.bca.mybca.omni.android" to "myBCA",
        "com.bcadigital.blu" to "blu",
        "id.co.bri.brimo" to "BRImo",
        "id.bmri.livin" to "Livin' by Mandiri",
        "src.com.bni" to "BNI Mobile",
        "id.co.bankbkemobile.digitalbank" to "SeaBank",
        "com.jago.digitalBanking" to "Jago",
    )

    private val amountRe = Regex("""(?i)(?:\brp\.?|\bidr)\s?(\d[\d.,]*)""")
    private val skipRe = Regex(
        """(?i)\b(otp|kode verifikasi|kode rahasia|promo|diskon|voucher|hingga|s\.d\.|gratis|undian|menangkan|dapatkan|yuk|ayo|jangan lewatkan|top ?up|isi saldo|saldo kamu|saldo anda|sisa saldo|limit|tagihan .*jatuh tempo|menunggu pembayaran|segera bayar|gagal|dibatalkan)\b""",
    )
    private val incomeRe = Regex("""(?i)\b(menerima|diterima|terima|masuk|refund|pengembalian dana|cashback|kredit|received|incoming)\b""")
    private val expenseRe = Regex(
        """(?i)\b(membayar|bayar|pembayaran|dibayar|kirim|mengirim|terkirim|transfer ke|keluar|debit|debet|pembelian|beli|tarik tunai|penarikan|paid|payment|sent)\b""",
    )
    private val partyRe = Regex(
        """(?i)\b(?:ke|di|kepada|dari|at|to|from)\s+([A-Za-z0-9][^.,\n!?]{0,40}?)(?=\s+(?:sebesar|senilai|berhasil|pada|tgl|tanggal|via|dengan|telah|sudah)\b|[.,\n!?]|$)""",
    )

    fun parse(title: String?, text: String?): Parsed? {
        val all = listOfNotNull(title, text).joinToString(". ").trim()
        if (all.isEmpty() || skipRe.containsMatchIn(all)) return null
        val amount = amountRe.find(all)?.groupValues?.get(1)?.let(::number) ?: return null
        val type = when {
            incomeRe.containsMatchIn(all) -> TxType.INCOME
            expenseRe.containsMatchIn(all) -> TxType.EXPENSE
            else -> return null
        }
        val party = partyRe.findAll(text ?: all).map { it.groupValues[1].trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("rp", ignoreCase = true) && !it.startsWith("idr", ignoreCase = true) }
        return Parsed(type, amount, party)
    }

    /** "12.500,00", "1,500,000.00", "25.000" → whole Rupiah. */
    private fun number(raw: String): Long? {
        val trimmed = raw.trimEnd('.', ',')
        val noCents = Regex("""[.,]\d{2}$""").let { re ->
            // A two-digit tail after the last separator is cents only when another separator came before it,
            // or when it is ",00"/".00" ("25.000" has three digits, so it stays).
            if (re.containsMatchIn(trimmed)) trimmed.dropLast(3) else trimmed
        }
        val digits = noCents.replace(".", "").replace(",", "")
        return digits.toLongOrNull()?.takeIf { it in 1..9_999_999_999 }
    }
}
