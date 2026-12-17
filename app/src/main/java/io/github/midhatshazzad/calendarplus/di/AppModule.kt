package io.github.midhatshazzad.calendarplus.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.midhatshazzad.calendarplus.data.db.CalendarDao
import io.github.midhatshazzad.calendarplus.data.db.ChecklistDao
import io.github.midhatshazzad.calendarplus.data.db.CalendarDatabase
import io.github.midhatshazzad.calendarplus.data.db.CategoryDao
import io.github.midhatshazzad.calendarplus.data.db.EventDao
import io.github.midhatshazzad.calendarplus.data.db.ReminderDao
import io.github.midhatshazzad.calendarplus.data.db.ScheduleDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CalendarDatabase =
        Room.databaseBuilder<CalendarDatabase>(context, "calendar_plus.db")
            .setDriver(BundledSQLiteDriver())
            .addMigrations(
                CalendarDatabase.MIGRATION_1_2,
                CalendarDatabase.MIGRATION_2_3,
                CalendarDatabase.MIGRATION_3_4,
                CalendarDatabase.MIGRATION_4_5,
            )
            .build()

    @Provides
    fun provideCalendarDao(db: CalendarDatabase): CalendarDao = db.calendarDao()

    @Provides
    fun provideCategoryDao(db: CalendarDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideEventDao(db: CalendarDatabase): EventDao = db.eventDao()

    @Provides
    fun provideReminderDao(db: CalendarDatabase): ReminderDao = db.reminderDao()

    @Provides
    fun provideScheduleDao(db: CalendarDatabase): ScheduleDao = db.scheduleDao()

    @Provides
    fun provideChecklistDao(db: CalendarDatabase): ChecklistDao = db.checklistDao()
}
