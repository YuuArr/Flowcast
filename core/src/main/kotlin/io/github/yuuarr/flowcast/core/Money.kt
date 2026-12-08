package io.github.yuuarr.flowcast.core

import java.math.BigDecimal

/**
 * Rupiah amounts as typed by Indonesians: "15rb", "1,5jt", "goceng", "Rp15.000,-", "IDR 20,000".
 *
 * Amounts are whole Rupiah stored in a [Long]. Anything ambiguous or fractional is rejected
 * (returns null) rather than guessed, so a typo can never become a wrong amount.
 */
object Rupiah {
    private val slang = mapOf(
        "cepek" to 100L,
        "seceng" to 1_000L,
        "noceng" to 2_000L,
        "goceng" to 5_000L,
        "ceban" to 10_000L,
        "gocap" to 50_000L,
    )

    private val multipliers = mapOf(
        "rb" to 1_000L, "ribu" to 1_000L, "k" to 1_000L,
        "jt" to 1_000_000L, "juta" to 1_000_000L,
    )

    // "15", "1,5", "1.5" followed by a multiplier word.
    private val withMultiplier = Regex("""^(\d+)(?:[.,](\d{1,3}))?\s*(rb|ribu|k|jt|juta)$""")

    // Dot thousands, optional ",00"/",-" ending: "15.000", "1.500.000", "15.000,00", "15.000,-".
    private val dotGrouped = Regex("""^(\d{1,3}(?:\.\d{3})+)(?:,(\d{1,2})|,-)?$""")

    // Comma thousands (English style), optional ".00": "20,000", "20,000.00".
    private val commaGrouped = Regex("""^(\d{1,3}(?:,\d{3})+)(?:\.(\d{1,2}))?$""")

    // Plain digits, optional ",-": "15000", "15000,-".
    private val plain = Regex("""^(\d+)(?:,-)?$""")

    private const val MAX = 1_000_000_000_000L // Rp1 trillion: more than any personal transaction.

    fun parse(text: String): Long? {
        val s = text.trim().lowercase()
            .removePrefix("rp").removePrefix("idr").trim()
            .removePrefix(".").trim()
        if (s.isEmpty()) return null

        slang[s]?.let { return it }

        val amount = withMultiplier.matchEntire(s)?.let { m ->
            val (whole, fraction, unit) = m.destructured
            val value = BigDecimal(if (fraction.isEmpty()) whole else "$whole.$fraction")
                .multiply(BigDecimal(multipliers.getValue(unit)))
            if (value.stripTrailingZeros().scale() > 0 || value > BigDecimal(MAX)) null else value.toLong()
        } ?: dotGrouped.matchEntire(s)?.let { m ->
            if (!zeroFraction(m.groupValues[2])) null else m.groupValues[1].replace(".", "").toLongOrNull()
        } ?: commaGrouped.matchEntire(s)?.let { m ->
            if (!zeroFraction(m.groupValues[2])) null else m.groupValues[1].replace(",", "").toLongOrNull()
        } ?: plain.matchEntire(s)?.groupValues?.get(1)?.toLongOrNull()

        return amount?.takeIf { it in 1..MAX }
    }

    fun format(amount: Long): String {
        val digits = kotlin.math.abs(amount).toString().reversed().chunked(3).joinToString(".").reversed()
        return (if (amount < 0) "-Rp" else "Rp") + digits
    }

    private fun zeroFraction(fraction: String) = fraction.all { it == '0' }
}
