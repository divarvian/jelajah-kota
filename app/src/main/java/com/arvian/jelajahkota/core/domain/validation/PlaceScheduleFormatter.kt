package com.arvian.jelajahkota.core.domain.validation

import java.util.Locale

enum class ScheduleDay(
    val order: Int,
    val shortLabel: String,
    val fullLabel: String
) {
    MONDAY(0, "Sen", "Senin"),
    TUESDAY(1, "Sel", "Selasa"),
    WEDNESDAY(2, "Rab", "Rabu"),
    THURSDAY(3, "Kam", "Kamis"),
    FRIDAY(4, "Jum", "Jumat"),
    SATURDAY(5, "Sab", "Sabtu"),
    SUNDAY(6, "Min", "Minggu");

    companion object {
        val ALL: Set<ScheduleDay> = entries.toSet()
        val WEEKDAYS: Set<ScheduleDay> = setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)
        val WEEKEND: Set<ScheduleDay> = setOf(SATURDAY, SUNDAY)

        fun fromToken(raw: String): ScheduleDay? {
            val clean = raw.trim().lowercase(Locale.ROOT)
            return when {
                clean.startsWith("sen") || clean.startsWith("mon") -> MONDAY
                clean.startsWith("sel") || clean.startsWith("tue") -> TUESDAY
                clean.startsWith("rab") || clean.startsWith("wed") -> WEDNESDAY
                clean.startsWith("kam") || clean.startsWith("thu") -> THURSDAY
                clean.startsWith("jum") || clean.startsWith("fri") -> FRIDAY
                clean.startsWith("sab") || clean.startsWith("sat") -> SATURDAY
                clean.startsWith("min") || clean.startsWith("ahad") || clean.startsWith("sun") -> SUNDAY
                else -> null
            }
        }
    }
}

data class DurationPreset(
    val label: String,
    val minMinutes: Int,
    val maxMinutes: Int
)

data class ParsedOperationalDays(
    val selectedDays: Set<ScheduleDay>,
    val note: String
)

data class ParsedOpeningHours(
    val is24Hours: Boolean,
    val openHour: Int,
    val openMinute: Int,
    val closeHour: Int,
    val closeMinute: Int,
    val note: String
)

object PlaceScheduleFormatter {

    val DURATION_PRESETS: List<DurationPreset> = listOf(
        DurationPreset("30–60 mnt", 30, 60),
        DurationPreset("1–2 Jam", 60, 120),
        DurationPreset("2–3 Jam", 120, 180),
        DurationPreset("2–4 Jam", 120, 240),
        DurationPreset("3–5 Jam", 180, 300)
    )

    val TICKET_UNIT_SUFFIXES: List<String> = listOf(
        "/ orang",
        "/ zona",
        "/ kendaraan"
    )

    private val PAREN_NOTE_REGEX = Regex("""\s*\(([^()]*)\)\s*$""")
    private val TIME_RANGE_REGEX = Regex("""(\d{1,2})[.:](\d{2})\s*[-–—]\s*(\d{1,2})[.:](\d{2})""")
    private val DAY_RANGE_REGEX = Regex("""([A-Za-z]+)\s*[-–—]\s*([A-Za-z]+)""")

    fun parseOperationalDays(raw: String): ParsedOperationalDays {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedOperationalDays(ScheduleDay.ALL, "")
        }

        val noteMatch = PAREN_NOTE_REGEX.find(trimmed)
        val rawNote = noteMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val mainPart = if (noteMatch != null) trimmed.removeRange(noteMatch.range).trim() else trimmed
        val normalizedNote = if (
            rawNote.equals("Senin - Minggu", ignoreCase = true) ||
            rawNote.equals("Senin-Minggu", ignoreCase = true)
        ) {
            ""
        } else {
            rawNote
        }

        val mainLower = mainPart.lowercase(Locale.ROOT)
        if (mainLower.contains("setiap hari") || mainLower.contains("tiap hari")) {
            return ParsedOperationalDays(ScheduleDay.ALL, normalizedNote)
        }
        if (mainLower.contains("akhir pekan") || mainLower.contains("weekend")) {
            return ParsedOperationalDays(ScheduleDay.WEEKEND, normalizedNote)
        }
        if (mainLower.contains("hari kerja") || mainLower.contains("weekday")) {
            return ParsedOperationalDays(ScheduleDay.WEEKDAYS, normalizedNote)
        }

        val rangeMatch = DAY_RANGE_REGEX.find(mainPart)
        if (rangeMatch != null) {
            val start = ScheduleDay.fromToken(rangeMatch.groupValues[1])
            val end = ScheduleDay.fromToken(rangeMatch.groupValues[2])
            if (start != null && end != null) {
                val days = buildSet {
                    var idx = start.order
                    while (true) {
                        add(ScheduleDay.entries[idx])
                        if (idx == end.order) break
                        idx = (idx + 1) % 7
                    }
                }
                return ParsedOperationalDays(days, normalizedNote)
            }
        }

        val tokens = mainPart.split(",", "&", " dan ", "/", ";")
            .mapNotNull { ScheduleDay.fromToken(it) }
            .toSet()
        if (tokens.isNotEmpty()) {
            return ParsedOperationalDays(tokens, normalizedNote)
        }

        return ParsedOperationalDays(ScheduleDay.ALL, trimmed)
    }

    fun formatOperationalDays(selectedDays: Set<ScheduleDay>, note: String = ""): String {
        val cleanNote = collapseNote(note)
        val base = when {
            selectedDays.isEmpty() || selectedDays.size == 7 -> "Setiap Hari"
            selectedDays.size == 1 -> selectedDays.first().fullLabel
            else -> {
                val contiguous = findContiguousRange(selectedDays)
                if (contiguous != null) {
                    "${contiguous.first.fullLabel} - ${contiguous.second.fullLabel}"
                } else {
                    selectedDays.sortedBy { it.order }.joinToString(", ") { it.fullLabel }
                }
            }
        }
        return if (cleanNote.isBlank()) base else "$base ($cleanNote)"
    }

    fun parseOpeningHours(raw: String): ParsedOpeningHours {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedOpeningHours(
                is24Hours = false,
                openHour = 8,
                openMinute = 0,
                closeHour = 17,
                closeMinute = 0,
                note = ""
            )
        }

        val noteMatch = PAREN_NOTE_REGEX.find(trimmed)
        val rawNote = noteMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val mainPart = if (noteMatch != null) trimmed.removeRange(noteMatch.range).trim() else trimmed

        if (mainPart.contains("24", ignoreCase = true) && mainPart.contains("jam", ignoreCase = true)) {
            val cleanNote = if (rawNote.equals("Setiap Hari", ignoreCase = true)) "" else rawNote
            return ParsedOpeningHours(
                is24Hours = true,
                openHour = 0,
                openMinute = 0,
                closeHour = 23,
                closeMinute = 59,
                note = cleanNote
            )
        }

        val match = TIME_RANGE_REGEX.find(mainPart)
        if (match != null) {
            val oh = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 8
            val om = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            val ch = match.groupValues[3].toIntOrNull()?.coerceIn(0, 23) ?: 17
            val cm = match.groupValues[4].toIntOrNull()?.coerceIn(0, 59) ?: 0
            return ParsedOpeningHours(
                is24Hours = false,
                openHour = oh,
                openMinute = om,
                closeHour = ch,
                closeMinute = cm,
                note = rawNote
            )
        }

        return ParsedOpeningHours(
            is24Hours = false,
            openHour = 8,
            openMinute = 0,
            closeHour = 17,
            closeMinute = 0,
            note = trimmed
        )
    }

    fun formatTime(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23).toString().padStart(2, '0')
        val m = minute.coerceIn(0, 59).toString().padStart(2, '0')
        return "$h.$m"
    }

    fun formatOpeningHours(
        is24Hours: Boolean,
        openHour: Int,
        openMinute: Int,
        closeHour: Int,
        closeMinute: Int,
        note: String = ""
    ): String {
        val cleanNote = collapseNote(note)
        val base = if (is24Hours) {
            "24 Jam"
        } else {
            "${formatTime(openHour, openMinute)} - ${formatTime(closeHour, closeMinute)} WIB"
        }
        return if (cleanNote.isBlank()) base else "$base ($cleanNote)"
    }

    fun formatTicketLabel(amount: Int, suffix: String = "/ orang"): String {
        if (amount <= 0) return "Gratis"
        val grouped = amount.toString().reversed().chunked(3).joinToString(".").reversed()
        val cleanSuffix = suffix.trim()
        return if (cleanSuffix.isBlank()) "Rp $grouped" else "Rp $grouped $cleanSuffix"
    }

    fun defaultCoordinatesForCity(cityId: String): Pair<Double, Double> = when (cityId.lowercase(Locale.ROOT)) {
        "malang" -> -7.9797 to 112.6304
        "batu" -> -7.8712 to 112.5269
        "kab_malang" -> -8.1319 to 112.5726
        "jogja" -> -7.7956 to 110.3695
        "semarang" -> -6.9667 to 110.4167
        else -> -7.9797 to 112.6304
    }

    private fun findContiguousRange(days: Set<ScheduleDay>): Pair<ScheduleDay, ScheduleDay>? {
        val present = BooleanArray(7)
        days.forEach { present[it.order] = true }
        for (start in 0 until 7) {
            if (!present[start]) continue
            val prev = (start + 6) % 7
            if (present[prev]) continue
            var count = 0
            var idx = start
            var last = start
            while (present[idx] && count < 7) {
                last = idx
                count++
                idx = (idx + 1) % 7
            }
            return if (count == days.size) {
                ScheduleDay.entries[start] to ScheduleDay.entries[last]
            } else {
                null
            }
        }
        return null
    }

    private fun collapseNote(raw: String): String =
        raw.replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .removePrefix("(")
            .removeSuffix(")")
            .trim()
}
