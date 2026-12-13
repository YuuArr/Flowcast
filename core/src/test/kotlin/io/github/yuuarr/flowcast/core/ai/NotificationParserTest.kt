package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.ai.NotificationParser.Parsed
import io.github.yuuarr.flowcast.core.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Made-up notification texts in the style of Indonesian e-wallets and banks. */
class NotificationParserTest {
    private fun p(title: String?, text: String?) = NotificationParser.parse(title, text)

    @Test
    fun ewallet_payment_and_incoming_money() {
        assertEquals(Parsed(TxType.EXPENSE, 25_000, "Warung Bu Sri"),
            p("Pembayaran Berhasil", "Kamu berhasil membayar Rp25.000 ke Warung Bu Sri."))
        assertEquals(Parsed(TxType.INCOME, 150_000, "Budi Santoso"),
            p("Dana Masuk", "Kamu menerima Rp150.000 dari Budi Santoso"))
        assertEquals(Parsed(TxType.EXPENSE, 50_000, "Rina"),
            p(null, "Kirim uang Rp 50.000 ke Rina berhasil"))
    }

    @Test
    fun bank_formats() {
        assertEquals(Parsed(TxType.INCOME, 1_500_000, "RINA"), p("Transfer masuk", "Transfer masuk IDR 1,500,000.00 dari RINA"))
        assertEquals(Parsed(TxType.EXPENSE, 12_500, "INDOMARET JL MERDEKA"),
            p("Notifikasi Transaksi", "Pembayaran Rp12.500,00 di INDOMARET JL MERDEKA berhasil"))
        assertEquals(Parsed(TxType.EXPENSE, 200_000, null), p("Tarik Tunai", "Penarikan tunai sebesar Rp200.000 berhasil"))
    }

    @Test
    fun ignores_promos_codes_balances_and_top_ups() {
        assertNull(p("Promo!", "Diskon hingga Rp50.000 untuk pembayaran pertamamu"))
        assertNull(p("Kode OTP", "Kode OTP kamu 123456. Jangan berikan ke siapa pun."))
        assertNull(p("Info saldo", "Saldo kamu Rp200.000"))
        assertNull(p("Top Up Berhasil", "Top up Rp100.000 berhasil"))
        assertNull(p("Pesan baru", "Rina: nanti aku bayar ya"))
        assertNull(p(null, null))
    }
}
