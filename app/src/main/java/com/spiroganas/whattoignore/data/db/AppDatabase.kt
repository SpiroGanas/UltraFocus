package com.spiroganas.whattoignore.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BlockedSiteEntity::class, BlockedAppEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun blockListDao(): BlockListDao

    companion object {
        const val NAME = "whattoignore.db"

        /** Every migration, oldest first. Add new ones here and cover them in MigrationTest. */
        val MIGRATIONS = emptyArray<androidx.room.migration.Migration>()

        fun build(context: Context): AppDatabase =
            Room
                .databaseBuilder(context, AppDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
