package com.upkeep.app.feature.onboarding

import androidx.annotation.StringRes
import com.upkeep.app.R
import com.upkeep.app.core.model.Interval
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.ItemCategory
import com.upkeep.app.core.model.RoomIcon

/**
 * A starter appliance offered during onboarding, with the reminder Upkeep would suggest for
 * it. The interval is a starting point, never a rule: the review step lets the user change it
 * before anything is written, and the copy says to check the manufacturer's manual.
 */
data class ApplianceTemplate(
    val id: String,
    @param:StringRes val nameRes: Int,
    @param:StringRes val roomNameRes: Int,
    @param:StringRes val taskTitleRes: Int,
    val interval: Interval,
    val category: ItemCategory,
    val roomIcon: RoomIcon,
)

object ApplianceTemplates {

    val all: List<ApplianceTemplate> = listOf(
        ApplianceTemplate(
            id = "fridge",
            nameRes = R.string.template_fridge,
            roomNameRes = R.string.room_kitchen,
            taskTitleRes = R.string.template_fridge_task,
            interval = Interval(value = 6, unit = IntervalUnit.MONTHS),
            category = ItemCategory.REFRIGERATOR,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "air_conditioner",
            nameRes = R.string.template_air_conditioner,
            roomNameRes = R.string.room_living_room,
            taskTitleRes = R.string.template_air_conditioner_task,
            interval = Interval(value = 3, unit = IntervalUnit.MONTHS),
            category = ItemCategory.AIR_CONDITIONER,
            roomIcon = RoomIcon.LIVING_ROOM,
        ),
        ApplianceTemplate(
            id = "water_filter",
            nameRes = R.string.template_water_filter,
            roomNameRes = R.string.room_kitchen,
            taskTitleRes = R.string.template_water_filter_task,
            interval = Interval(value = 3, unit = IntervalUnit.MONTHS),
            category = ItemCategory.WATER_FILTER,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "smoke_alarm",
            nameRes = R.string.template_smoke_alarm,
            roomNameRes = R.string.room_hallway,
            taskTitleRes = R.string.template_smoke_alarm_task,
            interval = Interval(value = 6, unit = IntervalUnit.MONTHS),
            category = ItemCategory.SMOKE_ALARM,
            roomIcon = RoomIcon.HALLWAY,
        ),
        ApplianceTemplate(
            id = "washing_machine",
            nameRes = R.string.template_washing_machine,
            roomNameRes = R.string.room_laundry,
            taskTitleRes = R.string.template_washing_machine_task,
            interval = Interval(value = 12, unit = IntervalUnit.MONTHS),
            category = ItemCategory.WASHING_MACHINE,
            roomIcon = RoomIcon.LAUNDRY,
        ),
        ApplianceTemplate(
            id = "dishwasher",
            nameRes = R.string.template_dishwasher,
            roomNameRes = R.string.room_kitchen,
            taskTitleRes = R.string.template_dishwasher_task,
            interval = Interval(value = 3, unit = IntervalUnit.MONTHS),
            category = ItemCategory.DISHWASHER,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "water_heater",
            nameRes = R.string.template_water_heater,
            roomNameRes = R.string.room_bathroom,
            taskTitleRes = R.string.template_water_heater_task,
            interval = Interval(value = 12, unit = IntervalUnit.MONTHS),
            category = ItemCategory.WATER_HEATER,
            roomIcon = RoomIcon.BATHROOM,
        ),
        ApplianceTemplate(
            id = "car",
            nameRes = R.string.template_car,
            roomNameRes = R.string.room_garage,
            taskTitleRes = R.string.template_car_task,
            interval = Interval(value = 6, unit = IntervalUnit.MONTHS),
            category = ItemCategory.CAR,
            roomIcon = RoomIcon.GARAGE,
        ),
    )
}
