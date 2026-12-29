package com.upkeep.app.core.design.component

import androidx.annotation.StringRes
import com.upkeep.app.R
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
