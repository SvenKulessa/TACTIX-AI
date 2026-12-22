package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.DemoSeedData
import com.example.data.local.TactixDao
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class TactixRepository(private val dao: TactixDao) {

    val players: Flow<List<PlayerCardEntity>> = dao.observeAllPlayers()
    val matches: Flow<List<MatchEntity>> = dao.observeMatches()
    val matchEvents: Flow<List<MatchEventEntity>> = dao.observeAllEvents()
    val drills: Flow<List<TrainingDrillEntity>> = dao.observeDrills()
    val marketObservations: Flow<List<MarketObservationEntity>> = dao.observeMarketObservations()
    val videoAssets: Flow<List<VideoAssetEntity>> = dao.observeVideoAssets()
    val coachMessages: Flow<List<CoachMessageEntity>> = dao.observeCoachMessages()
    val squadSnapshots: Flow<List<SquadSnapshotEntity>> = dao.observeSquadSnapshots()
    val knowledgeEntries: Flow<List<KnowledgeEntryEntity>> = dao.observeKnowledgeEntries()
    val atlasHandoffs: Flow<List<AtlasHandoffEntity>> = dao.observeAtlasHandoffs()
    val consents: Flow<ConsentSettingsEntity> = dao.observeConsents().map { it ?: DemoSeedData.defaultConsents }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countPlayers() == 0) {
            dao.insertPlayers(DemoSeedData.players)
            dao.insertMatches(DemoSeedData.matches)
            dao.insertEvents(DemoSeedData.matchEvents)
            dao.insertDrills(DemoSeedData.drills)
            dao.insertMarketObservations(DemoSeedData.marketObservations)
            dao.upsertConsents(DemoSeedData.defaultConsents)
            DemoSeedData.snapshots.forEach { dao.upsertSquadSnapshot(it) }
        }
        if (dao.countKnowledgeEntries() == 0) {
            dao.insertKnowledgeEntries(DemoSeedData.knowledgeEntries)
        }
        if (dao.countAtlasHandoffs() == 0) {
            dao.insertAtlasHandoffs(DemoSeedData.atlasHandoffs)
        }
    }

    suspend fun resetDemoData() = withContext(Dispatchers.IO) {
        dao.insertPlayers(DemoSeedData.players)
        dao.insertMatches(DemoSeedData.matches)
        dao.insertEvents(DemoSeedData.matchEvents)
        dao.insertDrills(DemoSeedData.drills)
        dao.insertMarketObservations(DemoSeedData.marketObservations)
        dao.upsertConsents(DemoSeedData.defaultConsents)
        dao.clearCoachMessages()
    }

    suspend fun addManualPlayer(
        name: String,
        position: String,
        baseOvr: Int,
        rankLevel: Int,
        program: String,
        pace: Int,
        shooting: Int,
        passing: Int,
        dribbling: Int,
        defending: Int,
        physical: Int
    ) = withContext(Dispatchers.IO) {
        val now = isoDate()
        val id = "manual_${UUID.randomUUID().toString().take(8)}"
        dao.upsertPlayer(
            PlayerCardEntity(
                id = id,
                playerIdentityId = "id_${name.lowercase(Locale.ROOT).replace(" ", "_")}",
                name = name.trim(),
                cardVersionLabel = "Manuell erfasst",
                programEvent = program.ifBlank { "Manueller Import" },
                primaryPosition = position,
                altPositionsCsv = "",
                baseOvr = baseOvr.coerceIn(50, 130),
                rankLevel = rankLevel.coerceIn(0, 5),
                trainingLevel = (rankLevel * 5).coerceIn(0, 30),
                pace = pace.coerceIn(40, 160),
                shooting = shooting.coerceIn(40, 160),
                passing = passing.coerceIn(40, 160),
                dribbling = dribbling.coerceIn(40, 160),
                defending = defending.coerceIn(40, 160),
                physical = physical.coerceIn(40, 160),
                heightCm = 182,
                age = 24,
                weakFoot = 4,
                skillMoves = 4,
                traitsCsv = "Manuell bestätigt",
                marketPriceMillions = 0.0,
                h2hScore = ((pace + shooting + passing + dribbling) / 4).coerceIn(50, 99),
                vsaScore = ((shooting + dribbling + pace) / 3).coerceIn(50, 99),
                mmScore = ((passing + defending + physical) / 3).coerceIn(50, 99),
                source = "USER-MANUAL-INPUT",
                observedAt = now,
                dataVersion = "user-v1",
                confidence = 1.0f,
                verificationStatus = "MANUAL",
                isInSquad = false,
                squadSlotIndex = -1
            )
        )
    }

    suspend fun togglePlayerInSquad(player: PlayerCardEntity, slotIndex: Int) = withContext(Dispatchers.IO) {
        val updated = if (player.isInSquad && slotIndex == player.squadSlotIndex) {
            player.copy(isInSquad = false, squadSlotIndex = -1)
        } else {
            player.copy(isInSquad = true, squadSlotIndex = slotIndex)
        }
        dao.upsertPlayer(updated)
    }

    suspend fun saveSquadSnapshot(name: String, formation: String, teamOvr: Int, playerCount: Int, note: String) =
        withContext(Dispatchers.IO) {
            dao.upsertSquadSnapshot(
                SquadSnapshotEntity(
                    id = "snap_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim().ifBlank { "Squad ${isoDate()}" },
                    formation = formation,
                    teamOvr = teamOvr,
                    playerCount = playerCount,
                    chemistryNote = note.trim(),
                    verificationStatus = "MANUAL",
                    createdAt = isoDate()
                )
            )
        }

    suspend fun toggleDrillComplete(drill: TrainingDrillEntity) = withContext(Dispatchers.IO) {
        val nowCompleted = !drill.completedToday
        val nextCount = if (nowCompleted) drill.totalCompletions + 1 else (drill.totalCompletions - 1).coerceAtLeast(0)
        val nextProgress = if (nowCompleted) (drill.currentProgressPct + 4).coerceAtMost(100) else (drill.currentProgressPct - 4).coerceAtLeast(0)
        dao.upsertDrill(
            drill.copy(
                completedToday = nowCompleted,
                totalCompletions = nextCount,
                currentProgressPct = nextProgress,
                lastCompletedAt = isoDate()
            )
        )
    }

    suspend fun updateEventCorrection(event: MatchEventEntity, newType: String, newOutcome: String) =
        withContext(Dispatchers.IO) {
            dao.upsertEvent(
                event.copy(
                    eventType = newType,
                    outcome = newOutcome,
                    correctedByUser = true,
                    confidence = 1.0f,
                    verificationStatus = "MANUAL"
                )
            )
        }

    suspend fun addManualMatch(opponent: String, mode: String, goalsFor: Int, goalsAgainst: Int, note: String) =
        withContext(Dispatchers.IO) {
            dao.upsertMatch(
                MatchEntity(
                    id = "m_${UUID.randomUUID().toString().take(8)}",
                    opponentLabel = opponent.trim().ifBlank { "Gegner" },
                    mode = mode,
                    goalsFor = goalsFor.coerceIn(0, 30),
                    goalsAgainst = goalsAgainst.coerceIn(0, 30),
                    possessionPct = 50,
                    shotsFor = (goalsFor + 3).coerceAtMost(25),
                    shotsOnTarget = (goalsFor + 1).coerceAtMost(20),
                    xG = (goalsFor * 0.78).coerceAtLeast(0.2),
                    passAccuracyPct = 85,
                    defensiveErrors = (goalsAgainst / 2).coerceAtLeast(0),
                    counterAttacks = 2,
                    tacticalNote = note.trim().ifBlank { "Manuell erfasstes Match-Protokoll." },
                    source = "USER-MANUAL-LOG",
                    observedAt = isoDate(),
                    confidence = 1.0f,
                    verificationStatus = "MANUAL",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }

    suspend fun importLocalVideoAsset(context: Context, uri: Uri, consentRecorded: Boolean): VideoAssetEntity =
        withContext(Dispatchers.IO) {
            var displayName = "gameplay_clip.mp4"
            var fileSize = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            var durationMs = 0L
            var width = 0
            var height = 0
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            } catch (_: Exception) {
                // Metadaten nicht lesbar — bleibt 0 (keine erfundenen Werte!)
            } finally {
                runCatching { retriever.release() }
            }

            val asset = VideoAssetEntity(
                id = "vid_${UUID.randomUUID().toString().take(8)}",
                displayName = displayName,
                uriString = uri.toString(),
                durationMs = durationMs,
                width = width,
                height = height,
                fileSizeBytes = fileSize,
                pipelineStage = if (durationMs > 0L) "FRAME_READY" else "IMPORTED",
                analysisSummary = "Lokal importiert (nur Metadaten). Keine automatischen Spielstatistiken ohne validiertes CV-Modell oder Gemini-Multimodal-Prüfung.",
                consentRecorded = consentRecorded,
                importedAt = isoDateTime()
            )
            dao.upsertVideoAsset(asset)
            asset
        }

    suspend fun deleteVideoAsset(id: String) = withContext(Dispatchers.IO) {
        dao.deleteVideoAsset(id)
    }

    suspend fun updateVideoSummary(asset: VideoAssetEntity, stage: String, summary: String) =
        withContext(Dispatchers.IO) {
            dao.upsertVideoAsset(asset.copy(pipelineStage = stage, analysisSummary = summary))
        }

    suspend fun saveCoachMessage(message: CoachMessageEntity) = withContext(Dispatchers.IO) {
        dao.insertCoachMessage(message)
    }

    suspend fun clearCoachHistory() = withContext(Dispatchers.IO) {
        dao.clearCoachMessages()
    }

    suspend fun updateConsents(consents: ConsentSettingsEntity) = withContext(Dispatchers.IO) {
        dao.upsertConsents(consents.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun swapSquadSlots(first: PlayerCardEntity, second: PlayerCardEntity) = withContext(Dispatchers.IO) {
        val firstSlot = first.squadSlotIndex
        val secondSlot = second.squadSlotIndex
        dao.upsertPlayer(first.copy(squadSlotIndex = secondSlot, isInSquad = secondSlot >= 0))
        dao.upsertPlayer(second.copy(squadSlotIndex = firstSlot, isInSquad = firstSlot >= 0))
    }

    suspend fun importExtractedPlayer(draft: com.example.data.model.ExtractedPlayerDraft) = withContext(Dispatchers.IO) {
        val now = isoDate()
        val id = "imp_${UUID.randomUUID().toString().take(8)}"
        dao.upsertPlayer(
            PlayerCardEntity(
                id = id,
                playerIdentityId = "id_${draft.name.lowercase(Locale.ROOT).replace(" ", "_")}",
                name = draft.name.trim().ifBlank { "Importierter Spieler" },
                cardVersionLabel = "Screenshot-Import",
                programEvent = draft.programEvent.ifBlank { "Screenshot (KI)" },
                primaryPosition = draft.primaryPosition.uppercase(Locale.ROOT).take(3).ifBlank { "ST" },
                altPositionsCsv = "",
                baseOvr = draft.baseOvr.coerceIn(50, 140),
                rankLevel = draft.rankLevel.coerceIn(0, 5),
                trainingLevel = (draft.rankLevel * 5).coerceIn(0, 30),
                pace = draft.pace.coerceIn(40, 160),
                shooting = draft.shooting.coerceIn(40, 160),
                passing = draft.passing.coerceIn(40, 160),
                dribbling = draft.dribbling.coerceIn(40, 160),
                defending = draft.defending.coerceIn(40, 160),
                physical = draft.physical.coerceIn(40, 160),
                heightCm = 182,
                age = 24,
                weakFoot = 4,
                skillMoves = 4,
                traitsCsv = "Screenshot-KI-Extraktion",
                marketPriceMillions = 0.0,
                h2hScore = ((draft.pace + draft.shooting + draft.passing + draft.dribbling) / 4).coerceIn(50, 99),
                vsaScore = ((draft.shooting + draft.dribbling + draft.pace) / 3).coerceIn(50, 99),
                mmScore = ((draft.passing + draft.defending + draft.physical) / 3).coerceIn(50, 99),
                source = "GEMINI-SCREENSHOT-IMPORT",
                observedAt = now,
                dataVersion = "e02-import",
                confidence = draft.confidence.coerceIn(0f, 1f),
                verificationStatus = "IMPORTED",
                isInSquad = false,
                squadSlotIndex = -1
            )
        )
    }

    suspend fun createMatchDraftFromVideo(asset: VideoAssetEntity) = withContext(Dispatchers.IO) {
        val durSec = asset.durationMs / 1000L
        dao.upsertMatch(
            MatchEntity(
                id = "m_vid_${UUID.randomUUID().toString().take(6)}",
                opponentLabel = "Video-Import: ${asset.displayName.take(28)}",
                mode = "H2H",
                goalsFor = 0,
                goalsAgainst = 0,
                possessionPct = 50,
                shotsFor = 0,
                shotsOnTarget = 0,
                xG = 0.0,
                passAccuracyPct = 0,
                defensiveErrors = 0,
                counterAttacks = 0,
                tacticalNote = "Aus Clip erstellt (${durSec}s, ${asset.width}x${asset.height}). Keine automatischen Tor-/xG-Werte erfunden — bitte manuell ergänzen.",
                source = "LOCAL-VIDEO-METADATA",
                observedAt = isoDate(),
                confidence = 0.65f,
                verificationStatus = "IMPORTED",
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun addKnowledgeEntry(
        category: String,
        title: String,
        summary: String,
        targetSystem: String,
        ownerAgent: String
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.upsertKnowledgeEntry(
            KnowledgeEntryEntity(
                id = "ke_man_${UUID.randomUUID().toString().take(8)}",
                category = category,
                title = title.trim().ifBlank { "Wissenseintrag" },
                summary = summary.trim().ifBlank { "Lokal erfasst." },
                targetSystem = targetSystem,
                externalRef = "Lokal · $targetSystem",
                ownerAgent = ownerAgent.ifBlank { "NEXUS" },
                verificationStatus = "MANUAL",
                syncState = "LOCAL_ONLY",
                syncMessage = "Lokal gespeichert. Noch nicht mit Server synchronisiert.",
                updatedAt = isoDate(),
                updatedAtMillis = now
            )
        )
    }

    suspend fun updateKnowledgeSyncState(entry: KnowledgeEntryEntity, newState: String, message: String) =
        withContext(Dispatchers.IO) {
            dao.upsertKnowledgeEntry(
                entry.copy(
                    syncState = newState,
                    syncMessage = message,
                    updatedAt = isoDate(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }

    suspend fun updateHandoffStatus(handoff: AtlasHandoffEntity, newStatus: String) =
        withContext(Dispatchers.IO) {
            dao.upsertAtlasHandoff(handoff.copy(status = newStatus))
        }

    private fun isoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun isoDateTime(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
}
