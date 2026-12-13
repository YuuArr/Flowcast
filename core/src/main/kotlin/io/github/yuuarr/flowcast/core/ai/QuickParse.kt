package io.github.yuuarr.flowcast.core.ai

import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.core.model.TxType

/**
 * Reads short notes like "makan 5k", "parkir 7rb pakai dana" or "gaji 3jt masuk bank" on the phone,
 * without the AI. Returns null when any item has no amount, so the caller can ask the AI instead.
 * The result is a draft like the AI's: the user still reviews it before it is saved.
 */
object QuickParse {
    private val splitter = Regex("""\n|;|\+|(?<!\d),|,(?!\d)|\s+dan\s+""")
    private val rupiahPrefix = Regex("""\brp\.?\s*(?=\d)""")
    private val digitsOnly = Regex("""^\d+$""")
    private val walletWords = setOf("pakai", "pake", "via", "dari", "lewat", "ke")

    private val incomeWords = listOf("gaji", "terima", "dapat", "dapet", "uang saku", "masuk", "transferan", "bonus", "dikasih", "thr", "refund")
    private val salaryWords = listOf("gaji", "uang saku", "saku")

    /** Category name → words that point to it; the first category with a hit wins. */
    private val keywords = listOf(
        "Makan" to listOf("makan", "makanan", "nasi", "bakso", "mie", "mi", "ayam", "soto", "sate", "warteg", "sarapan", "gorengan", "roti", "padang", "burger", "pizza", "seblak", "martabak"),
        "Minuman & Jajan" to listOf("kopi", "teh", "es", "jajan", "minum", "minuman", "susu", "boba", "snack", "cemilan", "camilan", "jus"),
        "Transportasi" to listOf("parkir", "bensin", "pertalite", "pertamax", "ojek", "ojol", "grab", "gojek", "gocar", "maxim", "tol", "angkot", "bus", "kereta", "krl", "taksi", "busway"),
        "Pulsa & Internet" to listOf("pulsa", "kuota", "internet"),
        "Tagihan" to listOf("listrik", "pln", "token", "pdam", "wifi", "indihome", "tagihan", "bpjs", "cicilan"),
        "Kos/Rumah" to listOf("kos", "kost", "kontrakan", "sewa"),
        "Kesehatan" to listOf("obat", "dokter", "apotek", "klinik", "vitamin"),
        "Pendidikan" to listOf("buku", "kuliah", "ukt", "spp", "kursus"),
        "Belanja" to listOf("belanja", "indomaret", "alfamart", "sabun", "sampo", "shampo", "baju", "sepatu", "shopee", "tokopedia"),
        "Hiburan" to listOf("nonton", "bioskop", "game", "netflix", "spotify", "karaoke"),
    )
    private val walletAliases = mapOf("cash" to "tunai")

    fun parse(text: String, ctx: AiContext): List<DraftTx>? {
        val segments = text.lowercase().split(splitter).map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        return segments.map { segment(it, ctx) ?: return null }
    }

    private fun segment(raw: String, ctx: AiContext): DraftTx? {
        val tokens = rupiahPrefix.replace(raw, "").split(Regex("""\s+""")).filter { it.isNotEmpty() }
        var amount: Long? = null
        var amountAt = IntRange.EMPTY
        var i = 0
        while (i < tokens.size) {
            val pair = tokens.getOrNull(i + 1)?.let { Rupiah.parse("${tokens[i]} $it") }
            val single = Rupiah.parse(tokens[i])?.takeUnless { tokens[i].matches(digitsOnly) && it < 100 }
            when {
                pair != null -> { amount = pair; amountAt = i..i + 1; i += 2 }
                single != null -> { amount = single; amountAt = i..i; i += 1 }
                else -> i += 1
            }
        }
        if (amount == null) return null

        val words = tokens.filterIndexed { idx, _ -> idx !in amountAt }
        val joined = " ${words.joinToString(" ")} "
        val wallet = ctx.wallets.firstOrNull { name ->
            val n = name.lowercase()
            (listOf(n) + walletAliases.filterValues { it == n }.keys).any { joined.contains(" $it ") }
        }
        val walletTokens = wallet?.lowercase()?.let { n -> setOf(n) + walletAliases.filterValues { it == n }.keys }.orEmpty()

        val noteWords = words.filterIndexed { idx, w ->
            w !in walletTokens && w != "kemarin" &&
                !(w in walletWords && words.getOrNull(idx + 1) in walletTokens)
        }
        val note = noteWords.joinToString(" ").replaceFirstChar { it.uppercase() }
        val hay = " ${noteWords.joinToString(" ")} "

        val income = incomeWords.any { hay.contains(" $it ") }
        val type = if (income) TxType.INCOME else TxType.EXPENSE
        val ruleCategory = ctx.rules.firstOrNull { it.keyword.isNotBlank() && hay.contains(it.keyword.lowercase()) }
            ?.let { ctx.categoryNames[it.categoryId] }
        val guessed = if (income) {
            if (salaryWords.any { hay.contains(" $it ") }) ctx.categories.firstOrNull { it.startsWith("Gaji") } else null
        } else {
            keywords.firstOrNull { (name, kws) -> name in ctx.categories && kws.any { hay.contains(" $it ") } }?.first
        }
        val category = ruleCategory ?: guessed ?: ctx.categories.firstOrNull { it == "Lainnya" }
        val date = if (" kemarin " in " $raw ") ctx.today.minusDays(1).atStartOfDay() else null

        // What the user typed becomes the transaction's name (what lists show); details stay empty.
        return DraftTx(type, amount, category, wallet, note.ifEmpty { null }, "", date, flagged = false, reason = null)
    }

    /** Category name for a merchant/name (learned rules first, then keywords); null when nothing fits. */
    fun guessCategory(name: String, type: TxType, ctx: AiContext): String? {
        val hay = " ${name.lowercase()} "
        ctx.rules.firstOrNull { it.keyword.isNotBlank() && hay.contains(it.keyword.lowercase()) }
            ?.let { ctx.categoryNames[it.categoryId] }?.let { return it }
        return if (type == TxType.INCOME) {
            if (salaryWords.any { hay.contains(" $it ") }) ctx.categories.firstOrNull { it.startsWith("Gaji") } else null
        } else {
            keywords.firstOrNull { (cat, kws) -> cat in ctx.categories && kws.any { hay.contains(" $it ") } }?.first
        }
    }
}
