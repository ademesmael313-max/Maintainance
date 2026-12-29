package com.upkeep.app.core.model.receipt

import java.time.DateTimeException
import java.time.LocalDate
import java.time.Month
import java.util.Locale

/** What the recogniser thinks a receipt says. Every field is a suggestion the user confirms. */
data class ReceiptSuggestions(
    val store: String? = null,
    val date: LocalDate? = null,
    val totalMinor: Long? = null,
    val currencyCode: String? = null,
) {
    val isEmpty: Boolean get() = store == null && date == null && totalMinor == null
}

/**
 * Reads a store, a date and a total out of recognised receipt text.
 *
 * Deliberately conservative: a wrong suggestion costs the user more than a missing one, because
 * a missing one is simply typed. So every guess has to survive a plausibility check (a date must
 * be a real calendar day that is not in the future; an amount must look like money), and the UI
 * offers each suggestion for confirmation rather than filling the form in.
 *
 * Pure Kotlin with the clock passed in, so all of it is unit tested.
 */
object ReceiptParser {

    /** Keywords that label a line as the amount actually paid. */
    private val TOTAL_KEYWORDS = listOf(
        "total", "grand total", "amount due", "total due", "balance due", "to pay", "paid",
        "gesamtsumme", "gesamt", "summe", "zu zahlen", "montant", "total ttc", "à payer",
        "importe", "totale", "da pagare", "totaal", "te betalen", "jami", "jumla", "kiasi",
        "итого", "المجموع", "total a pagar", "valor total",
    )

    /** Lines that contain these are not the total even when they contain a total keyword. */
    private val NOT_TOTAL_KEYWORDS = listOf("subtotal", "sub-total", "sub total", "zwischensumme", "net")

    private val CURRENCY_CODES = listOf(
        "ETB", "USD", "EUR", "GBP", "KES", "NGN", "ZAR", "AED", "SAR", "EGP", "INR",
        "CAD", "AUD", "JPY", "CNY", "CHF", "SEK", "NOK", "DKK", "TRY", "BRL", "MXN",
    )

    private val CURRENCY_SYMBOLS = mapOf(
        "$" to "USD",
        "€" to "EUR",
        "£" to "GBP",
        "₹" to "INR",
        "¥" to "JPY",
        "ብር" to "ETB",
        "₦" to "NGN",
        "R" to "ZAR",
        "د.إ" to "AED",
        "﷼" to "SAR",
    )

    private val MONTH_NAMES = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12,
    )

    private val ISO_DATE = Regex("""\b(20\d{2})-(\d{1,2})-(\d{1,2})\b""")
    private val DOTTED_DATE = Regex("""\b(\d{1,2})[.](\d{1,2})[.](20\d{2}|\d{2})\b""")
    private val SLASHED_DATE = Regex("""\b(\d{1,2})/(\d{1,2})/(20\d{2}|\d{2})\b""")
    private val WORD_DATE = Regex("""\b(\d{1,2})\s+([A-Za-z]{3,9})\.?,?\s+(20\d{2})\b""")
    private val WORD_DATE_US = Regex("""\b([A-Za-z]{3,9})\.?\s+(\d{1,2}),?\s+(20\d{2})\b""")

    /** A number that could be money: 12, 12.50, 1,234.56, 1.234,56, 1 234,56. */
    private val AMOUNT = Regex("""(?<![\w/.-])(\d{1,3}(?:[ .,]\d{3})*(?:[.,]\d{2})?|\d+(?:[.,]\d{2})?)(?![\w/.-])""")

    /** "Tel 0123 456", "No. 2024-8841": digits that are not money. */
    private val NOT_MONEY_HINTS = listOf("tel", "phone", "fax", "vat", "tin", "no.", "no ", "invoice", "receipt #")

    fun suggest(text: String, today: LocalDate = LocalDate.now()): ReceiptSuggestions {
        val lines = text.lines().map { line -> line.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ReceiptSuggestions()

        val currencyCode = detectCurrency(text)

        return ReceiptSuggestions(
            store = detectStore(lines),
            date = detectDate(text, today),
            totalMinor = detectTotal(lines, currencyCode),
            currencyCode = currencyCode,
        )
    }

    // ---------------------------------------------------------------- dates

    private fun detectDate(text: String, today: LocalDate): LocalDate? {
        val candidates = mutableListOf<LocalDate>()

        ISO_DATE.findAll(text).forEach { match ->
            val (year, month, day) = match.destructured
            candidates += buildDate(day.toInt(), month.toInt(), year.toInt())
        }
        DOTTED_DATE.findAll(text).forEach { match ->
            val (first, second, year) = match.destructured
            candidates += buildDate(first.toInt(), second.toInt(), year.toInt())
        }
        SLASHED_DATE.findAll(text).forEach { match ->
            val (first, second, year) = match.destructured
            val a = first.toInt()
            val b = second.toInt()
            // 03/04/2026 is either 3 April or 4 March. Day-first is the wider convention and
            // the receipt itself is the only thing that could settle it, so day-first wins and
            // the user confirms the date before it is saved.
            candidates += if (a > 12 && b <= 12) {
                buildDate(a, b, year.toInt())
            } else if (b > 12 && a <= 12) {
                buildDate(b, a, year.toInt())
            } else {
                buildDate(a, b, year.toInt())
            }
        }
        WORD_DATE.findAll(text).forEach { match ->
            val (day, monthName, year) = match.destructured
            val month = MONTH_NAMES[monthName.lowercase(Locale.ROOT)] ?: return@forEach
            candidates += buildDate(day.toInt(), month, year.toInt())
        }
        WORD_DATE_US.findAll(text).forEach { match ->
            val (monthName, day, year) = match.destructured
            val month = MONTH_NAMES[monthName.lowercase(Locale.ROOT)] ?: return@forEach
            candidates += buildDate(day.toInt(), month, year.toInt())
        }

        return candidates
            .filterNotNull()
            .filter { date -> !date.isAfter(today) && date.year >= 1990 }
            .maxOrNull()
    }

    private fun buildDate(day: Int, month: Int, year: Int): LocalDate? {
        val fullYear = when {
            year in 0..99 -> if (year >= 70) 1900 + year else 2000 + year
            else -> year
        }
        if (month !in 1..12 || day !in 1..31 || fullYear !in 1990..2100) return null
        return try {
            LocalDate.of(fullYear, Month.of(month), day)
        } catch (error: DateTimeException) {
            null
        }
    }

    // --------------------------------------------------------------- totals

    /** The most plausible total: a labelled total first, then the largest amount on the page. */
    private fun detectTotal(lines: List<String>, currencyCode: String?): Long? {
        lines
            .filter { line -> isTotalLine(line) }
            .mapNotNull { line -> lastAmount(line) }
            .lastOrNull()
            ?.let { amount -> return amount }

        return lines
            .filterNot { line -> NOT_MONEY_HINTS.any { hint -> line.lowercase().contains(hint) } }
            .mapNotNull { line -> lastAmount(line) }
            .maxOrNull()
    }

    private fun isTotalLine(line: String): Boolean {
        val lower = line.lowercase(Locale.ROOT)
        if (NOT_TOTAL_KEYWORDS.any { keyword -> lower.contains(keyword) }) return false
        return TOTAL_KEYWORDS.any { keyword -> lower.contains(keyword) }
    }

    /** The last money-looking number on a line: receipts print the amount after the label. */
    private fun lastAmount(line: String): Long? {
        val match = AMOUNT.findAll(line).lastOrNull() ?: return null
        val minor = parseAmountToMinor(match.value) ?: return null
        return minor.takeIf { value -> value > 0L }
    }

    /**
     * "1,234.56" → 123456, "1.234,56" → 123456, "1234" → 123400, "12.50" → 1250.
     *
     * The last separator decides: everything after it is the fraction when it has two digits,
     * otherwise the separators are thousands marks. A bare integer is read as whole units, which
     * is what a receipt means by "TOTAL 25".
     */
    fun parseAmountToMinor(raw: String): Long? {
        val cleaned = raw.trim().replace(" ", "").replace("\u00A0", "")
        if (cleaned.isEmpty()) return null
        if (cleaned.any { character -> !character.isDigit() && character != ',' && character != '.' }) {
            return null
        }

        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')
        val separatorIndex = maxOf(lastComma, lastDot)

        val (wholePart, fractionPart) = if (separatorIndex < 0) {
            cleaned to ""
        } else {
            val digitsAfter = cleaned.length - separatorIndex - 1
            if (digitsAfter in 1..2) {
                cleaned.substring(0, separatorIndex) to cleaned.substring(separatorIndex + 1)
            } else {
                // 1,234 or 1.234: a thousands separator, not a decimal point.
                cleaned.replace(",", "").replace(".", "") to ""
            }
        }

        val whole = wholePart.replace(",", "").replace(".", "").ifEmpty { "0" }
        if (whole.any { character -> !character.isDigit() }) return null
        val fraction = fractionPart.padEnd(2, '0').take(2)
        val wholeValue = whole.toLongOrNull() ?: return null
        val fractionValue = if (fraction.isEmpty()) 0L else fraction.toLongOrNull() ?: return null
        if (whole.length > 12) return null
        return wholeValue * 100 + fractionValue
    }

    // ------------------------------------------------------------- currency

    private fun detectCurrency(text: String): String? {
        val upper = text.uppercase(Locale.ROOT)
        CURRENCY_CODES.firstOrNull { code ->
            Regex("""(?<![A-Z])$code(?![A-Z])""").containsMatchIn(upper)
        }?.let { return it }
        CURRENCY_SYMBOLS.forEach { (symbol, code) ->
            if (text.contains(symbol)) return code
        }
        return null
    }

    // ---------------------------------------------------------------- store

    /**
     * The store is almost always the first line with words on it — above the address, above the
     * receipt number, above everything. Lines that are mostly digits, or that mention taxes,
     * phones or receipt numbers, are skipped rather than guessed at.
     */
    private fun detectStore(lines: List<String>): String? {
        val rejected = listOf(
            "receipt", "invoice", "tax", "vat", "tel", "phone", "fax", "www", "http", "@",
            "date", "time", "cashier", "terminal", "thank you", "welcome", "customer copy",
        )
        return lines.take(8).firstOrNull { line ->
            val letters = line.count { character -> character.isLetter() }
            val digits = line.count { character -> character.isDigit() }
            val lower = line.lowercase(Locale.ROOT)
            letters >= 3 &&
                letters >= digits &&
                line.length in 3..48 &&
                rejected.none { word -> lower.contains(word) }
        }?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.trim('-', '*', '=', ':', '#', '.', ',')
            ?.takeIf { it.length >= 3 }
    }
}
