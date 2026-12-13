package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.Ledger
import io.github.yuuarr.flowcast.core.MonthSummary
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.Tx
import io.github.yuuarr.flowcast.core.model.TxType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.format.DateTimeFormatter

/** Indonesian prompts and the JSON schema every provider asks for. */
object Prompts {
    private const val SLANG = "Bahasa gaul nominal: cepek = 100, gopek = 500, seceng = 1000, noceng = 2000, " +
        "goceng = 5000, ceban = 10000, goban = 50000, gocap = 50000; rb/ribu/k = ×1000, jt/juta = ×1000000. " +
        "Titik adalah pemisah ribuan (15.000 = 15000), koma adalah desimal (1,5jt = 1500000)."

    fun extraction(ctx: AiContext): String = """
        Kamu membaca catatan keuangan pribadi pengguna Indonesia (teks bebas, struk, atau screenshot e-wallet seperti DANA).
        Keluarkan HANYA JSON sesuai skema: {"transactions":[{"type":"EXPENSE|INCOME","amount":integer,"category":string,"wallet":string|null,"merchant":string|null,"note":string,"date":"YYYY-MM-DD"|null}]}.
        Aturan:
        - Hari ini ${ctx.today} (format YYYY-MM-DD). "kemarin" = ${ctx.today.minusDays(1)}. Jika tanggal tidak disebut, isi null.
        - amount = bilangan bulat Rupiah, tanpa titik/koma. $SLANG
        - category HARUS salah satu dari: ${ctx.categories.joinToString(", ")}. Jika ragu pakai "Lainnya".
        - wallet salah satu dari: ${ctx.wallets.joinToString(", ")}, atau null jika tidak disebut.
        - Satu struk = satu transaksi dengan total akhir yang dibayar (bukan per barang), kecuali pengguna jelas menyebut beberapa pembelian.
        - Screenshot DANA: ambil nominal, nama penerima/merchant, tanggal; uang keluar = EXPENSE, uang masuk = INCOME.
        - Abaikan saldo, promo, dan nomor referensi. Jangan mengarang transaksi yang tidak ada; jika tidak ada, kembalikan {"transactions":[]}.
    """.trimIndent()

    private val ROW_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun answer(question: String, periodLabel: String, txs: List<Tx>, ctx: AiContext): String {
        val rows = txs.joinToString("\n") { t ->
            listOf(
                t.occurredAt.format(ROW_DATE),
                when (t.type) { TxType.EXPENSE -> "keluar"; TxType.INCOME -> "masuk"; TxType.TRANSFER -> "transfer" } +
                    if (t.isAdjustment) " (penyesuaian saldo)" else "",
                t.amount.toString(),
                t.categoryId?.let { ctx.categoryNames[it] }.orEmpty(),
                ctx.walletNames[t.walletId].orEmpty(),
                t.merchant.orEmpty(),
                t.note,
            ).joinToString(" | ")
        }
        return """
            Kamu asisten keuangan pribadi. Jawab dalam Bahasa Indonesia, singkat dan jelas (maksimal 5 kalimat atau daftar pendek).
            Periode: $periodLabel. Gunakan HANYA baris transaksi di bawah; jangan mengarang data lain.
            Total yang sudah dihitung aplikasi (pakai angka ini persis): pengeluaran ${Rupiah.format(Ledger.total(txs, TxType.EXPENSE))}, pemasukan ${Rupiah.format(Ledger.total(txs, TxType.INCOME))}.
            Transfer antar dompet dan penyesuaian saldo bukan pengeluaran/pemasukan.
            Jika data tidak cukup untuk menjawab, katakan "tidak ada data" untuk hal itu.${ctx.plan?.let { "\n            Untuk pertanyaan soal boleh/aman membeli sesuatu, anggaran, tagihan, atau target, pakai rencana di bawah (angka sudah dihitung aplikasi).\n            Rencana keuangan pengguna:\n" + it.lines().joinToString("\n") { l -> "            $l" } }.orEmpty()}
            Format baris: tanggal | jenis | jumlah (Rupiah) | kategori | dompet | merchant | catatan
            $rows

            Pertanyaan: $question
        """.trimIndent()
    }

    fun insight(s: MonthSummary, plan: String? = null): String {
        val lines = s.byCategory.joinToString("\n") { (name, amount) ->
            val change = s.changeVsPrevPct[name]?.let { if (it >= 0) "naik $it%" else "turun ${-it}%" } ?: "bulan lalu nol"
            "- $name: ${Rupiah.format(amount)} ($change dibanding bulan lalu)"
        }
        return """
            Beri 2–3 kalimat insight keuangan dalam Bahasa Indonesia yang santai untuk bulan ${s.month}.
            Pakai HANYA angka di bawah (sudah dihitung aplikasi), jangan menghitung ulang atau mengarang angka.
            Sebut satu hal yang menonjol dan satu saran kecil yang realistis.
            Total pengeluaran ${Rupiah.format(s.totalExpense)}, pemasukan ${Rupiah.format(s.totalIncome)}.
            Per kategori:
            $lines
        """.trimIndent() + (plan?.let {
            "\nJika relevan, sebut anggaran yang terlewati atau kemajuan target tabungan dari rencana ini:\n$it"
        } ?: "")
    }

    /** Gemini `responseSchema` (OpenAPI subset: `nullable` instead of type unions). */
    val geminiSchema: JsonObject = schema(
        """
        {"type":"object","properties":{"transactions":{"type":"array","items":{"type":"object","properties":{
          "type":{"type":"string","enum":["EXPENSE","INCOME"]},
          "amount":{"type":"integer"},
          "category":{"type":"string"},
          "wallet":{"type":"string","nullable":true},
          "merchant":{"type":"string","nullable":true},
          "note":{"type":"string"},
          "date":{"type":"string","nullable":true,"description":"YYYY-MM-DD"}},
          "required":["type","amount","category","wallet","merchant","note","date"]}}},
         "required":["transactions"]}
        """,
    )

    /** Claude structured-output JSON Schema (type unions for nullables, closed objects). */
    val claudeSchema: JsonObject = schema(
        """
        {"type":"object","additionalProperties":false,"properties":{"transactions":{"type":"array","items":{
          "type":"object","additionalProperties":false,"properties":{
          "type":{"type":"string","enum":["EXPENSE","INCOME"]},
          "amount":{"type":"integer"},
          "category":{"type":"string"},
          "wallet":{"type":["string","null"]},
          "merchant":{"type":["string","null"]},
          "note":{"type":"string"},
          "date":{"type":["string","null"],"description":"YYYY-MM-DD"}},
          "required":["type","amount","category","wallet","merchant","note","date"]}}},
         "required":["transactions"]}
        """,
    )

    private fun schema(text: String) = Json.parseToJsonElement(text).jsonObject
}
