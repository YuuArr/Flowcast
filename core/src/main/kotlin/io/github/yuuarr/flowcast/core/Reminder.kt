package io.github.yuuarr.flowcast.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Text and timing of the daily reminder notification. */
object Reminder {
    data class Item(val name: String, val amount: Long)
    data class DebtDue(val person: String, val amount: Long, val due: LocalDate)
    data class Message(val title: String, val body: String)

    /** Next reminder at [hour]:00, today if it has not passed yet, otherwise tomorrow. */
    fun nextAt(now: LocalDateTime, hour: Int): LocalDateTime {
        val today = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), 0))
        return if (now.isBefore(today)) today else today.plusDays(1)
    }

    /** Null when there is nothing worth a notification. */
    fun message(recordedToday: Boolean, bills: List<Item>, debtsDue: List<DebtDue>, today: LocalDate): Message? {
        if (recordedToday && bills.isEmpty() && debtsDue.isEmpty()) return null
        val parts = mutableListOf<String>()
        if (bills.isNotEmpty()) {
            val shown = bills.take(2).joinToString(", ") { "${it.name} ${Rupiah.format(it.amount)}" }
            val more = if (bills.size > 2) ", +${bills.size - 2} lagi" else ""
            parts += "Tagihan menunggu dicatat: $shown$more."
        }
        debtsDue.forEach { d ->
            val whenText = when {
                d.due.isBefore(today) -> "lewat jatuh tempo"
                d.due == today -> "jatuh tempo hari ini"
                else -> "jatuh tempo besok"
            }
            parts += "Utang ke ${d.person} ${Rupiah.format(d.amount)} $whenText."
        }
        val title = when {
            !recordedToday -> "Belum ada catatan hari ini"
            bills.isNotEmpty() -> "${bills.size} tagihan menunggu dicatat"
            else -> "Utang jatuh tempo"
        }
        return Message(title, parts.joinToString(" ").ifEmpty { "Catat pengeluaranmu hari ini sebelum lupa." })
    }
}
