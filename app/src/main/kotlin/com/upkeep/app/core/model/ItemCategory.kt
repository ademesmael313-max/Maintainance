package com.upkeep.app.core.model

/**
 * The kind of thing the user owns. Phase 2 hangs smart defaults (suggested intervals,
 * warranty length) off these values.
 */
enum class ItemCategory {
    REFRIGERATOR,
    AIR_CONDITIONER,
    WATER_FILTER,
    SMOKE_ALARM,
    CAR,
    WASHING_MACHINE,
    DISHWASHER,
    WATER_HEATER,
    OVEN,
    HVAC,
    OTHER,
}
