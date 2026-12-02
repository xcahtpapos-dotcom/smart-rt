package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.*
import com.example.data.model.*
import kotlinx.coroutines.CoroutineScope

@Database(
    entities = [
        UserEntity::class,
        CitizenEntity::class,
        LetterEntity::class,
        ComplaintEntity::class,
        ComplaintReplyEntity::class,
        FinanceEntity::class,
        BillEntity::class,
        UmkmEntity::class,
        OrphanEntity::class,
        NewsEntity::class,
        DevelopmentProjectEntity::class,
        ChatMessageEntity::class,
        NotificationItemEntity::class,
        BansosProgramEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun citizenDao(): CitizenDao
    abstract fun letterDao(): LetterDao
    abstract fun complaintDao(): ComplaintDao
    abstract fun financeDao(): FinanceDao
    abstract fun billDao(): BillDao
    abstract fun umkmDao(): UmkmDao
    abstract fun orphanDao(): OrphanDao
    abstract fun newsDao(): NewsDao
    abstract fun developmentDao(): DevelopmentDao
    abstract fun chatDao(): ChatDao
    abstract fun notificationDao(): NotificationDao
    abstract fun bansosDao(): BansosDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, @Suppress("UNUSED_PARAMETER") scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "desa_digital_db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
