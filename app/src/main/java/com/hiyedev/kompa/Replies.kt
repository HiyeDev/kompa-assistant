package com.hiyedev.kompa

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Textos de respuesta en español. */
object Replies {

    private val es = Locale.forLanguageTag("es-ES")
    private val dayFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", es)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun join(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString(", ") + " y " + items.last()
    }

    fun whenText(date: LocalDate, time: LocalTime?, today: LocalDate = LocalDate.now()): String {
        val day = when (date) {
            today -> "hoy"
            today.plusDays(1) -> "mañana"
            else -> "el " + date.format(dayFormat)
        }
        return if (time == null) "$day, todo el día" else "$day a las ${time.format(timeFormat)}"
    }
}
