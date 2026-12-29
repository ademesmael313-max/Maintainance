package com.upkeep.app.core.database

import android.content.Context
import androidx.room.Room
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.RoomDao
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): UpkeepDatabase =
        // Foreign keys are enforced by Room, so deleting a room detaches its items and
        // deleting an item removes its tasks, logs and documents.
        // No destructive fallback: a missing migration is a bug to fix, not data to drop.
        Room.databaseBuilder(context, UpkeepDatabase::class.java, UpkeepDatabase.NAME)
            .addMigrations(*UpkeepMigrations)
            // The search index is hand-written SQL, so it is installed on every open as well as
            // by the migration: an index that is missing can always be rebuilt from the tables.
            .addCallback(SearchSchema.callback())
            .build()

    @Provides
    fun provideRoomDao(database: UpkeepDatabase): RoomDao = database.roomDao()

    @Provides
    fun provideItemDao(database: UpkeepDatabase): ItemDao = database.itemDao()

    @Provides
    fun provideTaskDao(database: UpkeepDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideServiceLogDao(database: UpkeepDatabase): ServiceLogDao = database.serviceLogDao()

    @Provides
    fun provideDocumentDao(database: UpkeepDatabase): DocumentDao = database.documentDao()

    @Provides
    fun provideSearchDao(database: UpkeepDatabase): SearchDao = database.searchDao()
}
