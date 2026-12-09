package com.buyless.app.bridge

import com.buyless.app.data.model.Category
import com.buyless.app.limits.LimitStatus
import com.buyless.app.data.model.ALL_CATEGORIES
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

// Pure helpers for SpendSummaryProvider: no Android, no Room. Kept apart so the rules about what
// another app is allowed to ask for, and what it gets back, can be unit tested on a PC.

/** A day range resolved to epoch millis: [from] inclusive, [to] exclusive. */
data class DayRange(val fromDay: LocalDate, val toDay: LocalDate, val from: Long, val to: Long)

object BridgeQueries {

    /**
     * Turns the "from" and "to" query parameters into a time window. Missing values default to today,
     * so a bare query answers "what did I spend today". Returns null for anything malformed, reversed
     * or longer than MAX_DAYS, which the provider reports as an error instead of guessing.
     */
    fun parseRange(fromParam: String?, toParam: String?, today: LocalDate, zone: ZoneId): DayRange? = try {
        rangeOrNull(fromParam, toParam, today, zone)
    } catch (_: DateTimeException) {
        null // dates near the ends of the calendar overflow; treat them like any other bad range
    } catch (_: ArithmeticException) {
        null
    }

    private fun rangeOrNull(fromParam: String?, toParam: String?, today: LocalDate, zone: ZoneId): DayRange? {
        val fromDay = parseDay(fromParam) ?: if (fromParam == null) today else return null
        val toDay = parseDay(toParam) ?: if (toParam == null) fromDay else return null
        if (toDay.isBefore(fromDay)) return null
        if (fromDay.plusDays(BridgeContract.MAX_DAYS.toLong()) <= toDay) return null
        val from = fromDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = toDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return DayRange(fromDay, toDay, from, to)
    }

    private fun parseDay(value: String?): LocalDate? =
        value?.let { try { LocalDate.parse(it) } catch (_: DateTimeParseException) { null } }

    /**
     * One row per limit for the limits path. Period bounds are sent as local dates so BuatLah never has
     * to repeat KiraLah's week and month rules. period_end is inclusive, the last day of the window.
     */
    fun limitRows(statuses: List<LimitStatus>, zone: ZoneId): List<Array<Any>> = statuses.map { s ->
        arrayOf(
            s.limit.period.name,
            s.limit.categoryKey,
            s.limit.amountSen,
            s.spentSen,
            dayOf(s.window.from, zone).toString(),
            dayOf(s.window.to - 1, zone).toString(),
        )
    }

    /**
     * Category keys and display names: the all-spending key first (limits use it), then built-ins, then
     * custom ones. TRANSFER and INCOME are left out because the bridge only reports money spent, and
     * transfers between your own apps are never counted.
     */
    fun categoryRows(custom: List<Pair<String, String>>): List<Array<Any>> {
        val all = listOf(arrayOf<Any>(ALL_CATEGORIES, "All spending"))
        val builtIns = Category.entries
            .filter { it != Category.TRANSFER && it != Category.INCOME }
            .map { arrayOf<Any>(it.name, it.name.lowercase().replaceFirstChar { c -> c.uppercase() }) }
        return all + builtIns + custom.map { (key, label) -> arrayOf<Any>(key, label) }
    }

    private fun dayOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
