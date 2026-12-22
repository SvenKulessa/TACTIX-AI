package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VerificationStatus(val labelDe: String) {
    VERIFIED("VERIFIZIERT"),
    IMPORTED("IMPORTIERT"),
    MANUAL("MANUELL"),
    INFERRED("ABGELEITET"),
    DEMO("DEMO"),
    NOT_PROVEN("NOT_PROVEN")
}

enum class GameMode(val code: String, val labelDe: String) {
    H2H("H2H", "Kopf-an-Kopf"),
    VSA("VSA", "VS-Angriff"),
    MM("MM", "Manager-Modus")
}

enum class DataSourceMode(val code: String, val labelDe: String, val hintDe: String) {
    DEMO("DEMO", "DEMO", "Explizit markierte Pilot-Demodaten + eigene Einträge"),
    OFFLINE("OFFLINE", "OFFLINE", "Nur lokal bestätigte / importierte Echtdaten (ohne DEMO)"),
    LIVE("LIVE", "LIVE", "Eigene Daten + Firestore Cloud-Sync (Google Sign-In nötig)")
}

data class ExtractedPlayerDraft(
    val name: String,
    val primaryPosition: String,
    val baseOvr: Int,
    val rankLevel: Int,
    val programEvent: String,
    val pace: Int,
    val shooting: Int,
    val passing: Int,
    val dribbling: Int,
    val defending: Int,
    val physical: Int,
    val confidence: Float,
    val notes: String
)

@Entity(tableName = "player_cards")
data class PlayerCardEntity(
    @PrimaryKey val id: String,
    val playerIdentityId: String,
    val name: String,
    val cardVersionLabel: String,
    val programEvent: String,
    val primaryPosition: String,
    val altPositionsCsv: String,
    val baseOvr: Int,
    val rankLevel: Int,
    val trainingLevel: Int,
    val pace: Int,
    val shooting: Int,
    val passing: Int,
    val dribbling: Int,
    val defending: Int,
    val physical: Int,
    val heightCm: Int,
    val age: Int,
    val weakFoot: Int,
    val skillMoves: Int,
    val traitsCsv: String,
    val marketPriceMillions: Double,
    val h2hScore: Int,
    val vsaScore: Int,
    val mmScore: Int,
    val source: String,
    val observedAt: String,
    val dataVersion: String,
    val confidence: Float,
    val verificationStatus: String,
    val isInSquad: Boolean,
    val squadSlotIndex: Int
) {
    val effectiveOvr: Int get() = baseOvr + rankLevel
    val altPositions: List<String> get() = altPositionsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val traits: List<String> get() = traitsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val opponentLabel: String,
    val mode: String,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val possessionPct: Int,
    val shotsFor: Int,
    val shotsOnTarget: Int,
    val xG: Double,
    val passAccuracyPct: Int,
    val defensiveErrors: Int,
    val counterAttacks: Int,
    val tacticalNote: String,
    val source: String,
    val observedAt: String,
    val confidence: Float,
    val verificationStatus: String,
    val createdAtMillis: Long
)

@Entity(tableName = "match_events")
data class MatchEventEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val minute: Int,
    val eventType: String,
    val playerLabel: String,
    val pitchX: Float,
    val pitchY: Float,
    val targetX: Float,
    val targetY: Float,
    val outcome: String,
    val confidence: Float,
    val evidenceRef: String,
    val correctedByUser: Boolean,
    val verificationStatus: String
)

@Entity(tableName = "training_drills")
data class TrainingDrillEntity(
    @PrimaryKey val id: String,
    val drillKey: String,
    val title: String,
    val focusArea: String,
    val priorityReason: String,
    val durationMinutes: Int,
    val targetMetric: String,
    val currentProgressPct: Int,
    val completedToday: Boolean,
    val totalCompletions: Int,
    val lastCompletedAt: String,
    val confidence: Float
)

@Entity(tableName = "market_observations")
data class MarketObservationEntity(
    @PrimaryKey val id: String,
    val playerCardId: String,
    val playerName: String,
    val cardVersion: String,
    val priceMillions: Double,
    val delta24hPct: Double,
    val liquidityLabel: String,
    val valueIndex: Double,
    val source: String,
    val observedAt: String,
    val verificationStatus: String
)

@Entity(tableName = "video_assets")
data class VideoAssetEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val uriString: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val pipelineStage: String,
    val analysisSummary: String,
    val consentRecorded: Boolean,
    val importedAt: String
)

@Entity(tableName = "coach_messages")
data class CoachMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val content: String,
    val modelUsed: String,
    val persona: String,
    val latencyMs: Long,
    val timestampMillis: Long
)

@Entity(tableName = "app_consents")
data class ConsentSettingsEntity(
    @PrimaryKey val key: String,
    val mediaProjectionConsent: Boolean,
    val liveCoachExperimentalEnabled: Boolean,
    val telemetryEnabled: Boolean,
    val localOnlyProcessing: Boolean,
    val activeFormation: String,
    val dataMode: String = "DEMO",
    val updatedAtMillis: Long
)

@Entity(tableName = "squad_snapshots")
data class SquadSnapshotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val formation: String,
    val teamOvr: Int,
    val playerCount: Int,
    val chemistryNote: String,
    val verificationStatus: String,
    val createdAt: String
)

data class OrchestraAgent(
    val code: String,
    val roleDe: String,
    val domain: String,
    val skills: String,
    val reviewer: String,
    val advisor: String
)

data class HandoffTask(
    val taskId: String,
    val fromAgent: String,
    val toAgent: String,
    val reviewer: String,
    val objective: String,
    val inputRef: String,
    val acceptanceCriteria: String,
    val evidence: String,
    val status: String
)

data class InfrastructureItem(
    val name: String,
    val target: String,
    val role: String,
    val status: String,
    val note: String
)

data class FormationSlot(
    val index: Int,
    val label: String,
    val x: Float,
    val y: Float
)

enum class KnowledgeCategory(val code: String, val labelDe: String) {
    CONCEPT("CONCEPT", "Konzepte"),
    ADR("ADR", "ADRs"),
    TRAINING("TRAINING", "Training"),
    MARKET("MARKET", "Markt"),
    WORK_PACKAGE("WORK_PACKAGE", "Aufträge")
}

enum class SyncStateCode(val code: String, val labelDe: String) {
    LOCAL_ONLY("LOCAL_ONLY", "LOKAL"),
    SYNC_PENDING("SYNC_PENDING", "WARTEND"),
    SYNCED("SYNCED", "SYNCED"),
    AUTH_REQUIRED("AUTH_REQUIRED", "AUTH NÖTIG"),
    BLOCKED("BLOCKED", "BLOCKIERT"),
    ERROR("ERROR", "FEHLER")
}

@Entity(tableName = "knowledge_entries")
data class KnowledgeEntryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val targetSystem: String,
    val externalRef: String,
    val ownerAgent: String,
    val verificationStatus: String,
    val syncState: String,
    val syncMessage: String,
    val updatedAt: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "atlas_handoffs")
data class AtlasHandoffEntity(
    @PrimaryKey val taskId: String,
    val fromAgent: String,
    val toAgent: String,
    val reviewer: String,
    val phase: String,
    val objective: String,
    val blockers: String,
    val acceptanceCriteria: String,
    val evidenceRef: String,
    val status: String,
    val syncState: String
) {
    fun toStructuredJson(): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
        return """{
  "task_id": "${esc(taskId)}",
  "project": "FC-MOBILE_27",
  "phase": "${esc(phase)}",
  "from_agent": "${esc(fromAgent)}",
  "to_agent": "${esc(toAgent)}",
  "reviewer": "${esc(reviewer)}",
  "objective": "${esc(objective)}",
  "blockers": "${esc(blockers)}",
  "acceptance_criteria": "${esc(acceptanceCriteria)}",
  "evidence_ref": "${esc(evidenceRef)}",
  "status": "${esc(status)}",
  "automatic_chat_transport": "NOT_PROVEN"
}"""
    }
}

