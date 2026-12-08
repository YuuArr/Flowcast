package io.github.yuuarr.flowcast.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    private fun parses(text: String, expected: Long) = assertEquals("\"$text\"", expected, Rupiah.parse(text))
    private fun rejects(text: String) = assertNull("\"$text\" must be rejected", Rupiah.parse(text))

    @Test
    fun parse_slang() {
        parses("15rb", 15_000)
        parses("15 ribu", 15_000)
        parses("15k", 15_000)
        parses("15K", 15_000)
        parses("1,5jt", 1_500_000)
        parses("1.5jt", 1_500_000)
        parses("2 juta", 2_000_000)
        parses("2,5rb", 2_500)
        parses("goceng", 5_000)
        parses("Goceng", 5_000)
        parses("ceban", 10_000)
        parses("gocap", 50_000)
        parses("cepek", 100)
        parses("seceng", 1_000)
        parses("noceng", 2_000)
    }

    @Test
    fun parse_indonesian_separators() {
        parses("15000", 15_000)
        parses("Rp15.000", 15_000)
        parses("Rp 15.000", 15_000)
        parses("rp15.000", 15_000)
        parses("Rp15.000,-", 15_000)
        parses("15.000,00", 15_000)
        parses("1.500", 1_500)
        parses("1.500.000", 1_500_000)
        parses("IDR 20,000", 20_000)
        parses("20,000.00", 20_000)
        rejects("12,5")
        rejects("15.000,50")
        rejects("1.50")
        rejects("1.5000")
    }

    @Test
    fun parse_rejects() {
        rejects("")
        rejects("   ")
        rejects("abc")
        rejects("-5000")
        rejects("0")
        rejects("0rb")
        rejects("1,2345jt")
        rejects("15rbu")
    }

    @Test
    fun parse_rejects_overflow() {
        rejects("999.999.999.999.999.999.999")
        rejects("99999999999999999999")
        rejects("99999999999999999999jt")
        rejects("2.000.000.000.000")
    }

    @Test
    fun format() {
        assertEquals("Rp15.000", Rupiah.format(15_000))
        assertEquals("Rp1.500.000", Rupiah.format(1_500_000))
        assertEquals("Rp0", Rupiah.format(0))
        assertEquals("Rp999", Rupiah.format(999))
        assertEquals("-Rp2.500", Rupiah.format(-2_500))
    }
}
