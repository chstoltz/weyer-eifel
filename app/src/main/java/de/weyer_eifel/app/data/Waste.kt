package de.weyer_eifel.app.data

import java.time.LocalDate
import org.json.JSONObject

/** Ein Abfuhrtag mit allem, was an diesem Tag abgeholt wird. */
data class Pickup(val day: LocalDate, val kinds: List<String>)

/** Abfallkalender. Die Termine liefert `Site.WASTE`; reine Logik, ohne Android. */
object Waste {
    /** Antwort der Schnittstelle: `{"stand": …, "termine": [{"datum": "2027-01-07", "art": "Restabfall"}]}`. */
    fun parse(json: String): List<Pickup> {
        val list = JSONObject(json).getJSONArray("termine")
        return (0 until list.length()).mapNotNull { i ->
            val entry = list.optJSONObject(i) ?: return@mapNotNull null
            val day = runCatching { LocalDate.parse(entry.optString("datum")) }.getOrNull()
            val kind = entry.optString("art").trim()
            if (day == null || kind.isEmpty()) null else day to kind
        }.groupBy({ it.first }, { it.second }).toSortedMap().map { (day, kinds) -> Pickup(day, kinds.distinct().sorted()) }
    }

    /** Alle Abfallarten, die im Kalender vorkommen. */
    fun kinds(list: List<Pickup>): List<String> = list.flatMap { it.kinds }.distinct().sorted()

    /** Termine ab `today`, ohne die ausgeblendeten Abfallarten. */
    fun coming(list: List<Pickup>, today: LocalDate, hidden: Set<String>): List<Pickup> =
        list.filter { !it.day.isBefore(today) }.mapNotNull { p -> p.kinds.filter { it !in hidden }.takeIf { it.isNotEmpty() }?.let { p.copy(kinds = it) } }

    /** Was am Tag nach `today` abgeholt wird, ohne die ausgeblendeten Abfallarten. */
    fun tomorrow(list: List<Pickup>, today: LocalDate, hidden: Set<String>): List<String> =
        coming(list, today, hidden).firstOrNull { it.day == today.plusDays(1) }?.kinds.orEmpty()

    /** „Heute“ oder „Morgen“, sonst leer. */
    fun soon(day: LocalDate, today: LocalDate): String = when (day) {
        today -> "Heute"
        today.plusDays(1) -> "Morgen"
        else -> ""
    }
}
