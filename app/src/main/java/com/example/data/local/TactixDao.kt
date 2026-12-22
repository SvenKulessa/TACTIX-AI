package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
import kotlinx.coroutines.flow.Flow

@Dao
interface TactixDao {
    @Query("SELECT * FROM player_cards ORDER BY (baseOvr + rankLevel) DESC, name ASC")
    fun observeAllPlayers(): Flow<List<PlayerCardEntity>>

    @Query("SELECT COUNT(*) FROM player_cards")
    suspend fun countPlayers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayers(players: List<PlayerCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerCardEntity)

    @Query("SELECT * FROM matches ORDER BY createdAtMillis DESC")
    fun observeMatches(): Flow<List<MatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<MatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Query("SELECT * FROM match_events ORDER BY matchId, minute ASC")
    fun observeAllEvents(): Flow<List<MatchEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<MatchEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: MatchEventEntity)

    @Query("SELECT * FROM training_drills ORDER BY id ASC")
    fun observeDrills(): Flow<List<TrainingDrillEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrills(drills: List<TrainingDrillEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrill(drill: TrainingDrillEntity)

    @Query("SELECT * FROM market_observations ORDER BY observedAt DESC, playerName ASC")
    fun observeMarketObservations(): Flow<List<MarketObservationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMarketObservations(items: List<MarketObservationEntity>)

    @Query("SELECT * FROM video_assets ORDER BY importedAt DESC")
    fun observeVideoAssets(): Flow<List<VideoAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoAsset(asset: VideoAssetEntity)

    @Query("DELETE FROM video_assets WHERE id = :id")
    suspend fun deleteVideoAsset(id: String)

    @Query("SELECT * FROM coach_messages ORDER BY timestampMillis ASC")
    fun observeCoachMessages(): Flow<List<CoachMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoachMessage(msg: CoachMessageEntity)

    @Query("DELETE FROM coach_messages")
    suspend fun clearCoachMessages()

    @Query("SELECT * FROM app_consents WHERE key = 'global' LIMIT 1")
    fun observeConsents(): Flow<ConsentSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConsents(consents: ConsentSettingsEntity)

    @Query("SELECT * FROM squad_snapshots ORDER BY createdAt DESC")
    fun observeSquadSnapshots(): Flow<List<SquadSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSquadSnapshot(snapshot: SquadSnapshotEntity)

    @Query("DELETE FROM squad_snapshots WHERE id = :id")
    suspend fun deleteSquadSnapshot(id: String)

    @Query("SELECT * FROM knowledge_entries ORDER BY updatedAtMillis DESC")
    fun observeKnowledgeEntries(): Flow<List<KnowledgeEntryEntity>>

    @Query("SELECT COUNT(*) FROM knowledge_entries")
    suspend fun countKnowledgeEntries(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKnowledgeEntries(entries: List<KnowledgeEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledgeEntry(entry: KnowledgeEntryEntity)

    @Query("SELECT * FROM atlas_handoffs ORDER BY taskId ASC")
    fun observeAtlasHandoffs(): Flow<List<AtlasHandoffEntity>>

    @Query("SELECT COUNT(*) FROM atlas_handoffs")
    suspend fun countAtlasHandoffs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAtlasHandoffs(handoffs: List<AtlasHandoffEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAtlasHandoff(handoff: AtlasHandoffEntity)
}
