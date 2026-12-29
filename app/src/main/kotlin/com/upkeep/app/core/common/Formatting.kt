package com.upkeep.app.core.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

/** Locale-aware clock time, so 09:00 becomes 9:00 AM where that is the convention. */
fun formatTimeOfDay(hour: Int, minute: Int): String {
    val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    return time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}

/** "12 Mar 2024" in the user's locale, never an ISO string. */
fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** Whole days from [today] to [date]; negative means the date has passed. */
fun daysUntil(date: LocalDate, today: LocalDate = LocalDate.now()): Long =
    ChronoUnit.DAYS.between(today, date)

/** "ETB · Br" style label for a currency code, falling back to the bare code. */
fun currencyLabel(code: String): String = runCatching {
    val symbol = Currency.getInstance(code).getSymbol(Locale.getDefault())
    if (symbol == code) code else "$code · $symbol"
}.getOrDefault(code)

/** A short, sensible list for the currency picker. More can be added later. */
val CommonCurrencyCodes: List<String> = listOf(
    "ETB", "USD", "EUR", "GBP", "KES", "NGN", "ZAR", "INR",
    "AED", "CAD", "AUD", "CHF", "JPY", "CNY", "BRL",
)

/** How many decimals a currency uses: 2 for most, 3 for the Gulf dinars, 0 for yen. */
fun minorUnitDigits(currencyCode: String): Int = runCatching {
    Currency.getInstance(currencyCode).defaultFractionDigits
}.getOrDefault(2).coerceAtLeast(0)

/**
 * Reads what a person actually types ("1 250.50", "1.250,50", "1250") into minor units.
 * Returns null for anything that is not a non-negative amount, so the caller can show a
 * validation error instead of silently storing a wrong price.
 */
fun parseMoneyToMinor(text: String, currencyCode: String): Long? {
    val compact = text.trim().replace("\u00A0", "").replace(" ", "").replace("'", "")
    if (compact.isEmpty()) return null

    val lastComma = compact.lastIndexOf(',')
    val lastDot = compact.lastIndexOf('.')
    val normalized = when {
        lastComma >= 0 && lastDot >= 0 ->
            // Both present: the later one is the decimal mark, the other groups thousands.
            if (lastComma > lastDot) compact.replace(".", "").replace(',', '.')
            else compact.replace(",", "")

        lastComma >= 0 ->
            if (compact.count { it == ',' } > 1) compact.replace(",", "")
            else compact.replace(',', '.')

        else ->
            if (compact.count { it == '.' } > 1) compact.replace(".", "") else compact
    }

    if (normalized.isEmpty() || normalized.any { char -> !char.isDigit() && char != '.' }) {
        return null
    }
    val value = normalized.toBigDecimalOrNull() ?: return null
    if (value.signum() < 0) return null
    return runCatching {
        value.movePointRight(minorUnitDigits(currencyCode))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }.getOrNull()
}

/** The inverse, for prefilling an edit form: 125050 with USD becomes "1250.5". */
fun formatMoneyForInput(minor: Long, currencyCode: String): String {
    val digits = minorUnitDigits(currencyCode)
    val plain = BigDecimal(minor)
        .movePointLeft(digits)
        .setScale(digits, RoundingMode.HALF_UP)
        .toPlainString()
    return if (plain.contains('.')) plain.trimEnd('0').trimEnd('.') else plain
}
