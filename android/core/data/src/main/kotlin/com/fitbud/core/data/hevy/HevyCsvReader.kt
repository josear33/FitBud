package com.fitbud.core.data.hevy

import com.fitbud.core.domain.strength.StrengthSetType
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId
import java.util.Locale

/**
 * Pure-Kotlin RFC-4180 CSV reader and Hevy localized timestamp/value parser.
 */
object HevyCsvReader {
    private const val UTF8_BOM = '\uFEFF'
    private const val MONTH_GROUP = 2
    private const val DAY_GROUP = 1
    private const val YEAR_GROUP = 3
    private const val HOUR_GROUP = 4
    private const val MINUTE_GROUP = 5

    private val dateRegex =
        Regex("""^\s*(\d{1,2})\s+([a-zA-ZáéíóúñÁÉÍÓÚÑ]+)\.?\s*,?\s*(\d{4}),?\s+(\d{1,2}):(\d{2})\s*$""")

    private val monthMap: Map<String, Int> =
        mapOf(
            "ene" to Month.JANUARY.value,
            "jan" to Month.JANUARY.value,
            "feb" to Month.FEBRUARY.value,
            "mar" to Month.MARCH.value,
            "abr" to Month.APRIL.value,
            "apr" to Month.APRIL.value,
            "may" to Month.MAY.value,
            "jun" to Month.JUNE.value,
            "jul" to Month.JULY.value,
            "ago" to Month.AUGUST.value,
            "aug" to Month.AUGUST.value,
            "sep" to Month.SEPTEMBER.value,
            "sept" to Month.SEPTEMBER.value,
            "set" to Month.SEPTEMBER.value,
            "oct" to Month.OCTOBER.value,
            "nov" to Month.NOVEMBER.value,
            "dic" to Month.DECEMBER.value,
            "dec" to Month.DECEMBER.value,
        )

    private val setTypeMap: Map<String, StrengthSetType> =
        mapOf(
            "normal" to StrengthSetType.NORMAL,
            "warmup" to StrengthSetType.WARMUP,
            "failure" to StrengthSetType.FAILURE,
            "dropset" to StrengthSetType.DROP_SET,
            "drop_set" to StrengthSetType.DROP_SET,
            "drop set" to StrengthSetType.DROP_SET,
        )

    fun parseRecords(csvText: String): List<List<String>> {
        val cleaned = csvText.trimStart(UTF8_BOM)
        if (cleaned.isBlank()) return emptyList()

        val state = CsvParserState()
        var idx = 0
        while (idx < cleaned.length) {
            idx += state.consume(cleaned[idx], cleaned.getOrNull(idx + 1))
        }
        state.finish()
        return state.rows
    }

    fun detectCsvType(headers: List<String>): HevyCsvType {
        val normalized = headers.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        return when {
            "exercise_title" in normalized && "start_time" in normalized -> HevyCsvType.WORKOUTS
            "date" in normalized && ("weight_kg" in normalized || "waist_cm" in normalized) ->
                HevyCsvType.MEASUREMENTS
            else -> HevyCsvType.UNKNOWN
        }
    }

    fun parseHevyTimestampMillis(
        raw: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val match = dateRegex.matchEntire(raw.trim())
        val month = match?.groupValues?.get(MONTH_GROUP)?.lowercase(Locale.ROOT)?.let(monthMap::get)
        return if (match == null || month == null) {
            null
        } else {
            val day = match.groupValues[DAY_GROUP].toInt()
            val year = match.groupValues[YEAR_GROUP].toInt()
            val hour = match.groupValues[HOUR_GROUP].toInt()
            val minute = match.groupValues[MINUTE_GROUP].toInt()
            runCatching {
                LocalDateTime
                    .of(year, month, day, hour, minute)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
    }

    fun parseDoubleOrNull(raw: String?): Double? =
        raw
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.replace(',', '.')
            ?.toDoubleOrNull()

    fun parseIntOrNull(raw: String?): Int? =
        raw
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.toDoubleOrNull()
            ?.toInt()

    fun parseSetType(raw: String?): StrengthSetType =
        setTypeMap[raw?.trim()?.lowercase(Locale.ROOT)] ?: StrengthSetType.NORMAL

    private class CsvParserState {
        val rows = mutableListOf<List<String>>()
        private var currentRow = mutableListOf<String>()
        private val field = StringBuilder()
        private var inQuotes = false

        fun consume(
            ch: Char,
            next: Char?,
        ): Int = if (inQuotes) consumeQuoted(ch, next) else consumeUnquoted(ch, next)

        private fun consumeQuoted(
            ch: Char,
            next: Char?,
        ): Int =
            when {
                ch == '"' && next == '"' -> {
                    field.append('"')
                    2
                }
                ch == '"' -> {
                    inQuotes = false
                    1
                }
                else -> {
                    field.append(ch)
                    1
                }
            }

        private fun consumeUnquoted(
            ch: Char,
            next: Char?,
        ): Int =
            when (ch) {
                '"' -> {
                    inQuotes = true
                    1
                }
                ',' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                    1
                }
                '\r', '\n' -> {
                    finish()
                    if (ch == '\r' && next == '\n') 2 else 1
                }
                else -> {
                    field.append(ch)
                    1
                }
            }

        fun finish() {
            if (field.isNotEmpty() || currentRow.isNotEmpty()) {
                currentRow.add(field.toString())
                field.setLength(0)
                if (currentRow.any { it.isNotEmpty() }) {
                    rows.add(currentRow)
                }
                currentRow = mutableListOf()
            }
        }
    }
}
