package com.upkeep.app.data.local

import com.upkeep.app.data.local.entity.DocumentType
import com.upkeep.app.data.local.entity.IntervalUnit
import com.upkeep.app.data.local.entity.ItemCategory
import com.upkeep.app.data.local.entity.RoomIcon
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `local dates round trip through epoch day`() {
        val leapDay = LocalDate.of(2024, 2, 29)
        assertEquals(leapDay, converters.epochDayToLocalDate(converters.localDateToEpochDay(leapDay)))

        val endOfYear = LocalDate.of(2026, 12, 31)
        assertEquals(endOfYear, converters.epochDayToLocalDate(converters.localDateToEpochDay(endOfYear)))
    }

    @Test
    fun `epoch day ignores the device timezone`() {
        assertEquals(0L, converters.localDateToEpochDay(LocalDate.of(1970, 1, 1)))
    }

    @Test
    fun `null values stay null`() {
        assertNull(converters.localDateToEpochDay(null))
        assertNull(converters.epochDayToLocalDate(null))
        assertNull(converters.roomIconToString(null))
        assertNull(converters.itemCategoryToString(null))
        assertNull(converters.intervalUnitToString(null))
        assertNull(converters.documentTypeToString(null))
    }

    @Test
    fun `enums round trip by name`() {
        RoomIcon.entries.forEach { icon ->
            assertEquals(icon, converters.stringToRoomIcon(converters.roomIconToString(icon)))
        }
        ItemCategory.entries.forEach { category ->
            assertEquals(category, converters.stringToItemCategory(converters.itemCategoryToString(category)))
        }
        IntervalUnit.entries.forEach { unit ->
            assertEquals(unit, converters.stringToIntervalUnit(converters.intervalUnitToString(unit)))
        }
        DocumentType.entries.forEach { type ->
            assertEquals(type, converters.stringToDocumentType(converters.documentTypeToString(type)))
        }
    }

    @Test
    fun `unknown enum names fall back to a safe default`() {
        assertEquals(RoomIcon.OTHER, converters.stringToRoomIcon("SPACESHIP"))
        assertEquals(ItemCategory.OTHER, converters.stringToItemCategory("SPACESHIP"))
        assertEquals(IntervalUnit.MONTHS, converters.stringToIntervalUnit("FORTNIGHTS"))
        assertEquals(DocumentType.OTHER, converters.stringToDocumentType("SPACESHIP"))
    }
}
