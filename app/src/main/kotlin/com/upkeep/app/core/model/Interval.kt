package com.upkeep.app.core.model

enum class IntervalUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS,
}

/**
 * How often a task repeats. This is the value type the recurrence engine works on in
 * phase 2, where month ends and leap years are handled by calendar arithmetic
 * ([java.time.LocalDate.plusMonths] clamps to the last valid day, which is the behaviour
 * we want: 31 January + 1 month is 28 or 29 February).
 */
data class Interval(val value: Int, val unit: IntervalUnit) {
    init {
        require(value > 0) { "An interval must be at least one $unit." }
    }
}
