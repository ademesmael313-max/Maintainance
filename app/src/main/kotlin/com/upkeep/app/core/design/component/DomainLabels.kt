package com.upkeep.app.core.design.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.upkeep.app.R
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.ItemCategory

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
