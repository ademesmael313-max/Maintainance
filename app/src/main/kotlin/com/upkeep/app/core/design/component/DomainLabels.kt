package com.upkeep.app.core.design.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.upkeep.app.R
import com.upkeep.app.core.common.daysUntil
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.ItemCategory
import java.time.LocalDate

/** Keeps category names in one place so the list, the detail and the editor agree. */
@StringRes
fun ItemCategory.labelRes(): Int = when (this) {
    ItemCategory.REFRIGERATOR -> R.string.category_refrigerator
    ItemCategory.AIR_CONDITIONER -> R.string.category_air_conditioner
    ItemCategory.WATER_FILTER -> R.string.category_water_filter
    ItemCategory.SMOKE_ALARM -> R.string.category_smoke_alarm
    ItemCategory.CAR -> R.string.category_car
    ItemCategory.WASHING_MACHINE -> R.string.category_washing_machine
    ItemCategory.DISHWASHER -> R.string.category_dishwasher
    ItemCategory.WATER_HEATER -> R.string.category_water_heater
    ItemCategory.OVEN -> R.string.category_oven
    ItemCategory.HVAC -> R.string.category_hvac
    ItemCategory.OTHER -> R.string.category_other
}

/** Receipt, warranty, manual, other — the same words the vault filters use. */
@StringRes
fun DocumentType.labelRes(): Int = when (this) {
    DocumentType.RECEIPT -> R.string.document_type_receipt
    DocumentType.WARRANTY -> R.string.document_type_warranty
    DocumentType.MANUAL -> R.string.document_type_manual
    DocumentType.OTHER -> R.string.document_type_other
}

/** The unit names used on the interval chips. */
@StringRes
fun IntervalUnit.labelRes(): Int = when (this) {
    IntervalUnit.DAYS -> R.string.interval_unit_days
    IntervalUnit.WEEKS -> R.string.interval_unit_weeks
    IntervalUnit.MONTHS -> R.string.interval_unit_months
    IntervalUnit.YEARS -> R.string.interval_unit_years
}

/** "Every 3 months" / "Every day", with the plural handled by the resource. */
@Composable
fun intervalSummary(value: Int, unit: IntervalUnit): String {
    val count = value.coerceAtLeast(1)
    return when (unit) {
        IntervalUnit.DAYS -> pluralStringResource(R.plurals.interval_every_days, count, count)
        IntervalUnit.WEEKS -> pluralStringResource(R.plurals.interval_every_weeks, count, count)
        IntervalUnit.MONTHS -> pluralStringResource(R.plurals.interval_every_months, count, count)
        IntervalUnit.YEARS -> pluralStringResource(R.plurals.interval_every_years, count, count)
    }
}

/**
 * "3 days overdue" / "Due today" / "Due in 12 days" / "Due 12 Mar 2027". Urgency is in the
 * words, so colour and an icon only ever reinforce what is already written.
 */
@Composable
fun dueDateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val days = daysUntil(date, today)
    return when {
        days < 0L -> pluralStringResource(
            R.plurals.task_overdue,
            (-days).toInt(),
            (-days).toInt(),
        )

        days == 0L -> stringResource(R.string.task_due_today)
        days <= 30L -> pluralStringResource(R.plurals.task_due_in_days, days.toInt(), days.toInt())
        else -> stringResource(R.string.task_due_on, formatDate(date))
    }
}
