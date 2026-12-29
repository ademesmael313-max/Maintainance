package com.upkeep.app.core.database

import androidx.room.TypeConverter
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.ItemCategory
import com.upkeep.app.core.model.RoomIcon
import java.time.LocalDate

/**
 * Dates are stored as epoch day so the database stays timezone independent.
 * Enums are stored by name; an unknown name (for example after a downgrade) falls back
 * to a safe default instead of throwing.
 */
class Converters {

    @TypeConverter
    fun localDateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun roomIconToString(value: RoomIcon?): String? = value?.name

    @TypeConverter
    fun stringToRoomIcon(value: String?): RoomIcon? =
        value?.let { name -> RoomIcon.entries.firstOrNull { it.name == name } ?: RoomIcon.OTHER }

    @TypeConverter
    fun itemCategoryToString(value: ItemCategory?): String? = value?.name

    @TypeConverter
    fun stringToItemCategory(value: String?): ItemCategory? =
        value?.let { name -> ItemCategory.entries.firstOrNull { it.name == name } ?: ItemCategory.OTHER }

    @TypeConverter
    fun intervalUnitToString(value: IntervalUnit?): String? = value?.name

    @TypeConverter
    fun stringToIntervalUnit(value: String?): IntervalUnit? =
        value?.let { name -> IntervalUnit.entries.firstOrNull { it.name == name } ?: IntervalUnit.MONTHS }

    @TypeConverter
    fun documentSourceToString(value: DocumentSource?): String? = value?.name

    @TypeConverter
    fun stringToDocumentSource(value: String?): DocumentSource? =
        value?.let { name -> DocumentSource.entries.firstOrNull { it.name == name } ?: DocumentSource.FILE }

    @TypeConverter
    fun documentTypeToString(value: DocumentType?): String? = value?.name

    @TypeConverter
    fun stringToDocumentType(value: String?): DocumentType? =
        value?.let { name -> DocumentType.entries.firstOrNull { it.name == name } ?: DocumentType.OTHER }
}
