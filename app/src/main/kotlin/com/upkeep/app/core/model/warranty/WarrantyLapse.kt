package com.upkeep.app.core.model.warranty

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * How much warranty is left, as a share of the whole rather than a count of days.
 *
 * The share is what a ring can show honestly: "most of it is gone" and "it ran out last week"
 * look different at a glance, where "412 days" and "3 days" both read as a number. It is pure —
 * no clock, no Android — so the awkward cases (no purchase date, a warranty that ends on the
 * purchase day, a date in the future) are unit tests rather than guesses.
 */
object WarrantyLapse {

    /**
     * 1 at the start of the cover, 0 at the end of it, and null when there is no end date to
     * speak of — the caller then draws no ring at all rather than an empty one, which would look
     * like a warranty that had run out.
     *
     * Without a purchase date the length is unknown, so it can only be all or nothing.
     */
    fun remainingFraction(purchased: LocalDate?, ends: LocalDate?, today: LocalDate): Float? {
        if (ends == null) return null
        if (purchased == null) return if (today.isAfter(ends)) 0f else 1f

        val total = ChronoUnit.DAYS.between(purchased, ends)
        if (total <= 0L) return if (today.isAfter(ends)) 0f else 1f

        val left = ChronoUnit.DAYS.between(today, ends)
        return (left.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}
