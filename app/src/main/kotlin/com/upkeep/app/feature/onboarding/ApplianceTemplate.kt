package com.upkeep.app.feature.onboarding

import androidx.annotation.StringRes
import com.upkeep.app.R
import com.upkeep.app.data.local.entity.ItemCategory
import com.upkeep.app.data.local.entity.RoomIcon

/**
 * A starter appliance offered during onboarding. Names and room names live in string
 * resources so the whole list can be translated; the suggested interval shown in
 * [detailRes] becomes a real task when the task editor arrives in phase 2.
 */
data class ApplianceTemplate(
    val id: String,
    @param:StringRes val nameRes: Int,
    @param:StringRes val detailRes: Int,
    @param:StringRes val roomNameRes: Int,
    val category: ItemCategory,
    val roomIcon: RoomIcon,
)

object ApplianceTemplates {

    val all: List<ApplianceTemplate> = listOf(
        ApplianceTemplate(
            id = "fridge",
            nameRes = R.string.template_fridge,
            detailRes = R.string.template_fridge_detail,
            roomNameRes = R.string.room_kitchen,
            category = ItemCategory.REFRIGERATOR,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "air_conditioner",
            nameRes = R.string.template_air_conditioner,
            detailRes = R.string.template_air_conditioner_detail,
            roomNameRes = R.string.room_living_room,
            category = ItemCategory.AIR_CONDITIONER,
            roomIcon = RoomIcon.LIVING_ROOM,
        ),
        ApplianceTemplate(
            id = "water_filter",
            nameRes = R.string.template_water_filter,
            detailRes = R.string.template_water_filter_detail,
            roomNameRes = R.string.room_kitchen,
            category = ItemCategory.WATER_FILTER,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "smoke_alarm",
            nameRes = R.string.template_smoke_alarm,
            detailRes = R.string.template_smoke_alarm_detail,
            roomNameRes = R.string.room_hallway,
            category = ItemCategory.SMOKE_ALARM,
            roomIcon = RoomIcon.HALLWAY,
        ),
        ApplianceTemplate(
            id = "washing_machine",
            nameRes = R.string.template_washing_machine,
            detailRes = R.string.template_washing_machine_detail,
            roomNameRes = R.string.room_laundry,
            category = ItemCategory.WASHING_MACHINE,
            roomIcon = RoomIcon.LAUNDRY,
        ),
        ApplianceTemplate(
            id = "dishwasher",
            nameRes = R.string.template_dishwasher,
            detailRes = R.string.template_dishwasher_detail,
            roomNameRes = R.string.room_kitchen,
            category = ItemCategory.DISHWASHER,
            roomIcon = RoomIcon.KITCHEN,
        ),
        ApplianceTemplate(
            id = "water_heater",
            nameRes = R.string.template_water_heater,
            detailRes = R.string.template_water_heater_detail,
            roomNameRes = R.string.room_bathroom,
            category = ItemCategory.WATER_HEATER,
            roomIcon = RoomIcon.BATHROOM,
        ),
        ApplianceTemplate(
            id = "car",
            nameRes = R.string.template_car,
            detailRes = R.string.template_car_detail,
            roomNameRes = R.string.room_garage,
            category = ItemCategory.CAR,
            roomIcon = RoomIcon.GARAGE,
        ),
    )
}
