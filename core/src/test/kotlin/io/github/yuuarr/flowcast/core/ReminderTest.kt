package io.github.yuuarr.flowcast.core

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class ReminderTest {
    private val today = LocalDate.of(2026, 12, 13)

    @Test
    fun next_time_is_today_if_not_passed_else_tomorrow() {
        assertEquals(LocalDateTime.of(2026, 12, 13, 20, 0), Reminder.nextAt(LocalDateTime.of(2026, 12, 13, 9, 15), 20))
        assertEquals(LocalDateTime.of(2026, 12, 14, 20, 0), Reminder.nextAt(LocalDateTime.of(2026, 12, 13, 20, 0), 20))
        assertEquals(LocalDateTime.of(2026, 12, 14, 7, 0), Reminder.nextAt(LocalDateTime.of(2026, 12, 13, 21, 5), 7))
    }

    @Test
    fun nothing_to_say_when_recorded_and_no_bills_or_debts() {
        assertNull(Reminder.message(recordedToday = true, bills = emptyList(), debtsDue = emptyList(), today = today))
    }

    @Test
    fun asks_to_record_and_lists_bills_and_debts() {
        val m = Reminder.message(
            recordedToday = false,
            bills = listOf(Reminder.Item("Kos", 700_000)),
            debtsDue = listOf(Reminder.DebtDue("Dimas", 150_000, today.plusDays(1))),
            today = today,
        )!!
        assertEquals("Belum ada catatan hari ini", m.title)
        assertEquals(
            "Tagihan menunggu dicatat: Kos Rp700.000. Utang ke Dimas Rp150.000 jatuh tempo besok.",
            m.body,
        )
    }

    @Test
    fun bills_only_title_and_overdue_debt_wording() {
        val m = Reminder.message(
            recordedToday = true,
            bills = listOf(Reminder.Item("Kos", 700_000), Reminder.Item("Paket data", 100_000), Reminder.Item("Musik", 55_000)),
            debtsDue = listOf(Reminder.DebtDue("Ayu", 20_000, today.minusDays(2)), Reminder.DebtDue("Bima", 10_000, today)),
            today = today,
        )!!
        assertEquals("3 tagihan menunggu dicatat", m.title)
        assertEquals(
            "Tagihan menunggu dicatat: Kos Rp700.000, Paket data Rp100.000, +1 lagi. " +
                "Utang ke Ayu Rp20.000 lewat jatuh tempo. Utang ke Bima Rp10.000 jatuh tempo hari ini.",
            m.body,
        )
    }
}
