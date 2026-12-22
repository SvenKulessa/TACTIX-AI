package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AtlasHandoffEntity
import com.example.data.model.CoachMessageEntity
import com.example.data.model.ConsentSettingsEntity
import com.example.data.model.KnowledgeEntryEntity
import com.example.data.model.MarketObservationEntity
import com.example.data.model.MatchEntity
import com.example.data.model.MatchEventEntity
import com.example.data.model.PlayerCardEntity
import com.example.data.model.SquadSnapshotEntity
import com.example.data.model.TrainingDrillEntity
import com.example.data.model.VideoAssetEntity

@Database(
    entities = [
        PlayerCardEntity::class,
        MatchEntity::class,
        MatchEventEntity::class,
        TrainingDrillEntity::class,
        MarketObservationEntity::class,
        VideoAssetEntity::class,
        CoachMessageEntity::class,
        ConsentSettingsEntity::class,
        SquadSnapshotEntity::class,
        KnowledgeEntryEntity::class,
        AtlasHandoffEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class TactixDatabase : RoomDatabase() {
    abstract fun tactixDao(): TactixDao

    companion object {
        @Volatile
        private var INSTANCE: TactixDatabase? = null

        fun getInstance(context: Context): TactixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TactixDatabase::class.java,
                    "tactix_pilot_e01.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
