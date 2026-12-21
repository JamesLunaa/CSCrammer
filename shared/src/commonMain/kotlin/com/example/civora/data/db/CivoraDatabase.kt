package com.example.civora.data.db

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor

/** Database file name. Android keeps it in the app's databases dir; desktop in the app data dir. */
const val DATABASE_NAME = "civora.db"

@Database(
    entities = [QuestionEntity::class, SessionEntity::class, AttemptEntity::class, BookmarkEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ConstructedBy(CivoraDatabaseConstructor::class)
abstract class CivoraDatabase : RoomDatabase() {
    abstract fun questionDao(): QuestionDao
    abstract fun sessionDao(): SessionDao
    abstract fun attemptDao(): AttemptDao
    abstract fun bookmarkDao(): BookmarkDao
}

// Room generates the actual implementations.
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object CivoraDatabaseConstructor : RoomDatabaseConstructor<CivoraDatabase> {
    override fun initialize(): CivoraDatabase
}
