package com.upkeep.app.di

import android.content.Context
import androidx.room.Room
import com.upkeep.app.data.local.UpkeepDatabase
import com.upkeep.app.data.local.dao.DocumentDao
import com.upkeep.app.data.local.dao.ItemDao
import com.upkeep.app.data.local.dao.RoomDao
import com.upkeep.app.data.local.dao.ServiceLogDao
import com.upkeep.app.data.local.dao.TaskDao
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
        // Migrations are added (and tested) as the schema grows; see app/schemas.
        Room.databaseBuilder(context, UpkeepDatabase::class.java, UpkeepDatabase.NAME).build()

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
}
