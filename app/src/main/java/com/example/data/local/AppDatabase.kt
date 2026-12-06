package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RunnerHighScoreEntity::class,
        BlindBoxRewardEntity::class,
        PelmenVariantEntity::class,
        GameSaveEntity::class,
        PlayerInventoryEntity::class,
        UnlockedSkinEntity::class,
        StickerEntity::class,
        EntitlementEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun runnerHighScoreDao(): RunnerHighScoreDao
    abstract fun blindBoxRewardDao(): BlindBoxRewardDao
    abstract fun pelmenVariantDao(): PelmenVariantDao
    abstract fun gameSaveDao(): GameSaveDao
    abstract fun playerInventoryDao(): PlayerInventoryDao
    abstract fun unlockedSkinDao(): UnlockedSkinDao
    abstract fun stickerDao(): StickerDao
    abstract fun entitlementDao(): EntitlementDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pelmen_runner.db"
                )
                    // Цепочка миграций начинается с версии 5 (первая со схемой в app/schemas).
                    // Разрушительный откат разрешён только для пред-релизных версий 1–4; для любой
                    // новой версии без Migration Room упадёт сразу, а не молча сотрёт прогресс.
                    .addMigrations(*ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationFrom(*UNSUPPORTED_OLD_VERSIONS)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
