package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CloudSquadSnapshot
import com.example.data.firebase.CloudSyncRepository
import com.example.data.firebase.KickAiService
import com.example.data.firebase.currentFirebaseUserOrNull
import com.example.data.firebase.TactixAiModel
import com.example.data.firebase.TactixCoachPersona
import com.example.data.firebase.TactixImageResolution
import com.example.data.local.DemoSeedData
import com.example.data.local.TactixDatabase
import com.example.data.model.AtlasHandoffEntity
import com.example.data.model.CoachMessageEntity
import com.example.data.model.ConsentSettingsEntity
import com.example.data.model.DataSourceMode
import com.example.data.model.ExtractedPlayerDraft
import com.example.data.model.KnowledgeEntryEntity
import com.example.data.model.MarketObservationEntity
import com.example.data.model.MatchEntity
import com.example.data.model.MatchEventEntity
import com.example.data.model.PlayerCardEntity
import com.example.data.model.SquadSnapshotEntity
import com.example.data.model.SyncStateCode
import com.example.data.model.TrainingDrillEntity
import com.example.data.model.VideoAssetEntity
import com.example.data.network.BackendSyncResult
import com.example.data.network.ConnectionProbeResult
import com.example.data.network.IntegrationGatewayClient
import com.example.data.network.SystemStatusChecker
import com.example.data.repository.TactixRepository
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "TactixViewModel"

sealed interface QuickTipUiState {
    data object Idle : QuickTipUiState
    data object Loading : QuickTipUiState
    data class Streaming(val text: String) : QuickTipUiState
    data class Success(val text: String, val latencyMs: Long) : QuickTipUiState
    data class Error(val message: String) : QuickTipUiState
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val resolution: String, val prompt: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

sealed interface VisionAiUiState {
    data object Idle : VisionAiUiState
    data object Loading : VisionAiUiState
    data class Success(val text: String) : VisionAiUiState
    data class Error(val message: String) : VisionAiUiState
}

sealed interface CloudSyncUiState {
    data object SignedOut : CloudSyncUiState
    data object Loading : CloudSyncUiState
    data class Ready(val squads: List<CloudSquadSnapshot>, val statusMessage: String? = null) : CloudSyncUiState
    data class Error(val message: String) : CloudSyncUiState
}

sealed interface KnowledgeSyncUiState {
    data object Idle : KnowledgeSyncUiState
    data object Syncing : KnowledgeSyncUiState
    data class Completed(
        val notionResult: BackendSyncResult,
        val driveResult: BackendSyncResult
    ) : KnowledgeSyncUiState
}

data class CockpitData(
    val players: List<PlayerCardEntity> = emptyList(),
    val matches: List<MatchEntity> = emptyList(),
    val matchEvents: List<MatchEventEntity> = emptyList(),
    val drills: List<TrainingDrillEntity> = emptyList(),
    val marketObservations: List<MarketObservationEntity> = emptyList(),
    val videoAssets: List<VideoAssetEntity> = emptyList(),
    val coachMessages: List<CoachMessageEntity> = emptyList(),
    val snapshots: List<SquadSnapshotEntity> = emptyList(),
    val consents: ConsentSettingsEntity = DemoSeedData.defaultConsents
) {
    val activeMode: DataSourceMode
        get() = DataSourceMode.entries.firstOrNull { it.code == consents.dataMode } ?: DataSourceMode.DEMO

    val squadPlayers: List<PlayerCardEntity>
        get() = players.filter { it.isInSquad }.sortedBy { it.squadSlotIndex }

    val teamOvr: Int
        get() = if (squadPlayers.isEmpty()) 0 else squadPlayers.map { it.effectiveOvr }.average().toInt()

    fun filteredForActiveMode(): CockpitData {
        if (activeMode == DataSourceMode.DEMO) return this
        return copy(
            players = players.filter { it.verificationStatus != "DEMO" },
            matches = matches.filter { it.verificationStatus != "DEMO" },
            matchEvents = matchEvents.filter { it.verificationStatus != "DEMO" },
            marketObservations = marketObservations.filter { it.verificationStatus != "DEMO" },
            snapshots = snapshots.filter { it.verificationStatus != "DEMO" }
        )
    }
}

class TactixViewModel(application: Application) : AndroidViewModel(application) {
    private val db = TactixDatabase.getInstance(application)
    private val repository = TactixRepository(db.tactixDao())
    private val aiService = KickAiService()
    private val cloudSyncRepo by lazy { CloudSyncRepository(application) }

    val cockpitData: StateFlow<CockpitData> = combine(
        combine(
            repository.players,
            repository.matches,
            repository.matchEvents,
            repository.drills
        ) { p, m, e, d -> Quad(p, m, e, d) },
        combine(
            repository.marketObservations,
            repository.videoAssets,
            repository.coachMessages,
            repository.squadSnapshots,
            repository.consents
        ) { mk, v, cm, sn, c -> Quint(mk, v, cm, sn, c) }
    ) { q, qi ->
        CockpitData(
            players = q.first,
            matches = q.second,
            matchEvents = q.third,
            drills = q.fourth,
            marketObservations = qi.first,
            videoAssets = qi.second,
            coachMessages = qi.third,
            snapshots = qi.fourth,
            consents = qi.fifth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CockpitData()
    )

    private val _selectedModel = MutableStateFlow(TactixAiModel.GENERAL_HELIUM)
    val selectedModel: StateFlow<TactixAiModel> = _selectedModel.asStateFlow()

    private val _selectedPersona = MutableStateFlow(TactixCoachPersona.KICK)
    val selectedPersona: StateFlow<TactixCoachPersona> = _selectedPersona.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _quickTipState = MutableStateFlow<QuickTipUiState>(QuickTipUiState.Idle)
    val quickTipState: StateFlow<QuickTipUiState> = _quickTipState.asStateFlow()

    private val _selectedResolution = MutableStateFlow(TactixImageResolution.SIZE_1K)
    val selectedResolution: StateFlow<TactixImageResolution> = _selectedResolution.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _visionAiState = MutableStateFlow<VisionAiUiState>(VisionAiUiState.Idle)
    val visionAiState: StateFlow<VisionAiUiState> = _visionAiState.asStateFlow()

    private val _compareLeftId = MutableStateFlow("p_lindner_v2")
    val compareLeftId: StateFlow<String> = _compareLeftId.asStateFlow()

    private val _compareRightId = MutableStateFlow("p_almeida")
    val compareRightId: StateFlow<String> = _compareRightId.asStateFlow()

    private val _selectedMatchId = MutableStateFlow("m_001")
    val selectedMatchId: StateFlow<String> = _selectedMatchId.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(CloudSyncUiState.SignedOut)
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _probeResults = MutableStateFlow<List<ConnectionProbeResult>>(emptyList())
    val probeResults: StateFlow<List<ConnectionProbeResult>> = _probeResults.asStateFlow()

    private val _isProbing = MutableStateFlow(false)
    val isProbing: StateFlow<Boolean> = _isProbing.asStateFlow()

    private val _extractedDraft = MutableStateFlow<ExtractedPlayerDraft?>(null)
    val extractedDraft: StateFlow<ExtractedPlayerDraft?> = _extractedDraft.asStateFlow()

    private val _isExtractingCard = MutableStateFlow(false)
    val isExtractingCard: StateFlow<Boolean> = _isExtractingCard.asStateFlow()

    val knowledgeEntries: StateFlow<List<KnowledgeEntryEntity>> = repository.knowledgeEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val atlasHandoffs: StateFlow<List<AtlasHandoffEntity>> = repository.atlasHandoffs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _knowledgeSyncState = MutableStateFlow<KnowledgeSyncUiState>(KnowledgeSyncUiState.Idle)
    val knowledgeSyncState: StateFlow<KnowledgeSyncUiState> = _knowledgeSyncState.asStateFlow()

    val activeCockpitData: StateFlow<CockpitData> = cockpitData
        .map { it.filteredForActiveMode() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CockpitData()
        )

    private var cloudObserverJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun setDataMode(mode: DataSourceMode) {
        viewModelScope.launch {
            val current = cockpitData.value.consents
            repository.updateConsents(current.copy(dataMode = mode.code))
            _statusBanner.value = when (mode) {
                DataSourceMode.DEMO -> "Datenmodus: DEMO (explizit markiert)."
                DataSourceMode.OFFLINE -> "Datenmodus: OFFLINE (nur eigene bestätigte/importierte Daten)."
                DataSourceMode.LIVE -> "Datenmodus: LIVE (Cloud-Sync über Google Sign-In + Statusprüfung)."
            }
            if (mode == DataSourceMode.LIVE) {
                runConnectionProbes()
            }
        }
    }

    fun runConnectionProbes() {
        if (_isProbing.value) return
        viewModelScope.launch {
            _isProbing.value = true
            try {
                _probeResults.value = SystemStatusChecker.runAllProbes(getApplication())
            } finally {
                _isProbing.value = false
            }
        }
    }

    fun addKnowledgeEntry(
        category: String,
        title: String,
        summary: String,
        targetSystem: String,
        ownerAgent: String
    ) {
        viewModelScope.launch {
            repository.addKnowledgeEntry(category, title, summary, targetSystem, ownerAgent)
            _statusBanner.value = "Wissenseintrag '$title' lokal in Room gespeichert."
        }
    }

    fun updateHandoffStatus(handoff: AtlasHandoffEntity, newStatus: String) {
        viewModelScope.launch {
            repository.updateHandoffStatus(handoff, newStatus)
            _statusBanner.value = "Handoff ${handoff.taskId} → $newStatus."
        }
    }

    fun syncKnowledgeWithBackend() {
        if (_knowledgeSyncState.value is KnowledgeSyncUiState.Syncing) return
        viewModelScope.launch {
            _knowledgeSyncState.value = KnowledgeSyncUiState.Syncing
            val idToken = runCatching {
                currentFirebaseUserOrNull(getApplication())?.getIdToken(false)?.await()?.token
            }.getOrNull()

            val currentEntries = knowledgeEntries.value
            val notionEntries = currentEntries.filter { it.targetSystem == "NOTION" && it.verificationStatus != "DEMO" }
            val notionRes = IntegrationGatewayClient.triggerNotionSync(
                entriesCount = notionEntries.size,
                bearerToken = idToken
            )
            val driveRes = IntegrationGatewayClient.checkDriveFolderAccess(bearerToken = idToken)

            // Propagate honest server state back into Room entries (never fake SYNCED on error/block!)
            notionEntries.forEach { entry ->
                repository.updateKnowledgeSyncState(
                    entry = entry,
                    newState = notionRes.syncState.code,
                    message = notionRes.detail
                )
            }
            currentEntries.filter { it.targetSystem == "DRIVE" }.forEach { entry ->
                repository.updateKnowledgeSyncState(
                    entry = entry,
                    newState = driveRes.syncState.code,
                    message = driveRes.detail
                )
            }

            _knowledgeSyncState.value = KnowledgeSyncUiState.Completed(notionRes, driveRes)
            _statusBanner.value = when {
                notionRes.syncState == SyncStateCode.SYNCED && driveRes.syncState == SyncStateCode.SYNCED ->
                    "Notion- & Drive-Serverprüfung erfolgreich."
                notionRes.syncState == SyncStateCode.AUTH_REQUIRED || driveRes.syncState == SyncStateCode.AUTH_REQUIRED ->
                    "Server verlangt Authentifizierung (Google Sign-In / Server-OAuth)."
                notionRes.syncState == SyncStateCode.BLOCKED || driveRes.syncState == SyncStateCode.BLOCKED ->
                    "Server-Connector noch PENDING / nicht konfiguriert."
                else -> "Render-Backend aktuell nicht erreichbar (Timeout/Fehler)."
            }
        }
    }

    fun swapPlayers(first: PlayerCardEntity, second: PlayerCardEntity) {
        viewModelScope.launch {
            repository.swapSquadSlots(first, second)
            _statusBanner.value = "Positionen getauscht: ${first.name} ↔ ${second.name}"
        }
    }

    fun extractPlayerCard(uri: Uri) {
        viewModelScope.launch {
            _isExtractingCard.value = true
            _visionAiState.value = VisionAiUiState.Loading
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri, maxDim = 1024) }
                    ?: run {
                        _visionAiState.value = VisionAiUiState.Error("Screenshot konnte nicht geladen werden.")
                        return@launch
                    }
                val draft = aiService.extractPlayerFromScreenshot(bitmap)
                _extractedDraft.value = draft
                _visionAiState.value = VisionAiUiState.Success(
                    "Karte erkannt: ${draft.name} (${draft.primaryPosition}, OVR ${draft.baseOvr}, Konfidenz ${(draft.confidence * 100).toInt()}%). Bitte unten prüfen & übernehmen."
                )
            } catch (e: TimeoutCancellationException) {
                _visionAiState.value = VisionAiUiState.Error("Zeitüberschreitung bei der Karten-Extraktion.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Card extraction failed", e)
                _visionAiState.value = VisionAiUiState.Error(e.localizedMessage ?: "Extraktion fehlgeschlagen.")
            } finally {
                _isExtractingCard.value = false
            }
        }
    }

    fun commitExtractedPlayer() {
        val draft = _extractedDraft.value ?: return
        viewModelScope.launch {
            repository.importExtractedPlayer(draft)
            _extractedDraft.value = null
            _statusBanner.value = "'${draft.name}' als IMPORTED in der Datenbank gespeichert."
        }
    }

    fun dismissExtractedPlayer() {
        _extractedDraft.value = null
    }

    fun createMatchFromVideo(asset: VideoAssetEntity) {
        viewModelScope.launch {
            repository.createMatchDraftFromVideo(asset)
            _statusBanner.value = "Match-Entwurf aus '${asset.displayName}' erstellt (IMPORTED)."
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setModel(model: TactixAiModel) {
        _selectedModel.value = model
    }

    fun setPersona(persona: TactixCoachPersona) {
        _selectedPersona.value = persona
    }

    fun setImageResolution(resolution: TactixImageResolution) {
        _selectedResolution.value = resolution
    }

    fun setComparePlayers(leftId: String, rightId: String) {
        _compareLeftId.value = leftId
        _compareRightId.value = rightId
    }

    fun setSelectedMatch(matchId: String) {
        _selectedMatchId.value = matchId
    }

    fun addManualPlayer(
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
    ) {
        viewModelScope.launch {
            repository.addManualPlayer(name, position, baseOvr, rankLevel, program, pace, shooting, passing, dribbling, defending, physical)
            _statusBanner.value = "Spieler '$name' lokal gespeichert (MANUELL)."
        }
    }

    fun toggleSquadSlot(player: PlayerCardEntity, slotIndex: Int) {
        viewModelScope.launch {
            repository.togglePlayerInSquad(player, slotIndex)
        }
    }

    fun saveFormation(formation: String) {
        viewModelScope.launch {
            val current = cockpitData.value.consents
            repository.updateConsents(current.copy(activeFormation = formation))
            _statusBanner.value = "Formation '$formation' aktiviert."
        }
    }

    fun saveSnapshot(name: String, note: String) {
        viewModelScope.launch {
            val data = cockpitData.value
            repository.saveSquadSnapshot(
                name = name,
                formation = data.consents.activeFormation,
                teamOvr = data.teamOvr,
                playerCount = data.squadPlayers.size,
                note = note
            )
            _statusBanner.value = "Squad-Snapshot lokal gesichert."
        }
    }

    fun toggleDrill(drill: TrainingDrillEntity) {
        viewModelScope.launch {
            repository.toggleDrillComplete(drill)
        }
    }

    fun correctEvent(event: MatchEventEntity, newType: String, newOutcome: String) {
        viewModelScope.launch {
            repository.updateEventCorrection(event, newType, newOutcome)
            _statusBanner.value = "Event #${event.minute}' manuell korrigiert (100% Konfidenz)."
        }
    }

    fun addMatchLog(opponent: String, mode: String, goalsFor: Int, goalsAgainst: Int, note: String) {
        viewModelScope.launch {
            repository.addManualMatch(opponent, mode, goalsFor, goalsAgainst, note)
            _statusBanner.value = "Match gegen '$opponent' gespeichert."
        }
    }

    fun updateConsentSettings(consents: ConsentSettingsEntity) {
        viewModelScope.launch {
            repository.updateConsents(consents)
        }
    }

    fun resetLocalDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            _statusBanner.value = "Lokale DEMO-Daten zurückgesetzt."
        }
    }

    fun importVideo(uri: Uri) {
        viewModelScope.launch {
            val consents = cockpitData.value.consents
            val asset = repository.importLocalVideoAsset(getApplication(), uri, consents.mediaProjectionConsent)
            _statusBanner.value = "Video '${asset.displayName}' lokal importiert."
        }
    }

    fun deleteVideo(id: String) {
        viewModelScope.launch {
            repository.deleteVideoAsset(id)
        }
    }

    fun analyzeImageWithVision(uri: Uri, promptText: String) {
        viewModelScope.launch {
            _visionAiState.value = VisionAiUiState.Loading
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(uri, maxDim = 1024)
                } ?: run {
                    _visionAiState.value = VisionAiUiState.Error("Bild konnte nicht gelesen werden.")
                    return@launch
                }
                val reply = aiService.analyzeScreenshotMultimodal(bitmap, promptText)
                if (reply.isNotBlank()) {
                    _visionAiState.value = VisionAiUiState.Success(reply)
                } else {
                    _visionAiState.value = VisionAiUiState.Error("Das Modell lieferte keine Analyse.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Multimodal vision timed out", e)
                _visionAiState.value = VisionAiUiState.Error("Zeitüberschreitung bei der Bildanalyse. Bitte erneut versuchen.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Multimodal vision failed", e)
                _visionAiState.value = VisionAiUiState.Error(e.localizedMessage ?: "Analyse fehlgeschlagen.")
            }
        }
    }

    fun sendCoachMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isChatLoading.value) return

        val model = _selectedModel.value
        val persona = _selectedPersona.value
        val existingHistory = cockpitData.value.coachMessages.takeLast(12).map { msg ->
            content(if (msg.role == "user") "user" else "model") { text(msg.content) }
        }

        viewModelScope.launch {
            _chatError.value = null
            _isChatLoading.value = true
            _streamingReply.value = ""
            val start = System.currentTimeMillis()
            repository.saveCoachMessage(
                CoachMessageEntity(
                    id = "u_${UUID.randomUUID().toString().take(8)}",
                    role = "user",
                    content = text,
                    modelUsed = "user",
                    persona = persona.labelDe,
                    latencyMs = 0L,
                    timestampMillis = start
                )
            )
            try {
                val (replyText, usedModelId) = aiService.streamChatTurn(
                    history = existingHistory,
                    userMessage = text,
                    selectedModel = model,
                    persona = persona,
                    onChunk = { accumulated -> _streamingReply.value = accumulated }
                )
                val elapsed = System.currentTimeMillis() - start
                if (replyText.isNotBlank()) {
                    repository.saveCoachMessage(
                        CoachMessageEntity(
                            id = "m_${UUID.randomUUID().toString().take(8)}",
                            role = "model",
                            content = replyText,
                            modelUsed = usedModelId,
                            persona = persona.labelDe,
                            latencyMs = elapsed,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                } else {
                    _chatError.value = "Leere Antwort vom Modell erhalten."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach chat timed out", e)
                _chatError.value = "Zeitüberschreitung beim KI-Coach. Bitte erneut versuchen."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach chat failed", e)
                _chatError.value = e.localizedMessage ?: "KI-Antwort fehlgeschlagen."
            } finally {
                _streamingReply.value = ""
                _isChatLoading.value = false
            }
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch {
            repository.clearCoachHistory()
            _chatError.value = null
        }
    }

    fun requestQuickTip() {
        viewModelScope.launch {
            val data = cockpitData.value
            val start = System.currentTimeMillis()
            _quickTipState.value = QuickTipUiState.Loading
            val prompt = "Gib exakt 3 kurze, konkrete FC-Mobile Taktik-Tipps (je max. 14 Wörter) auf Deutsch für Formation ${data.consents.activeFormation}, Team-OVR ${data.teamOvr} (DEMO-Kader). Fokus: Direktpass, Flanken in den Lauf, Heel-to-Heel."
            try {
                val result = aiService.generateQuickLowLatencyTip(prompt) { chunk ->
                    _quickTipState.value = QuickTipUiState.Streaming(chunk)
                }
                if (result.isNotBlank()) {
                    _quickTipState.value = QuickTipUiState.Success(result, System.currentTimeMillis() - start)
                } else {
                    _quickTipState.value = QuickTipUiState.Error("Keine Antwort von gemini-3.5-flash-lite.")
                }
            } catch (e: TimeoutCancellationException) {
                _quickTipState.value = QuickTipUiState.Error("Zeitüberschreitung (Fast-Tip).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quick tip failed", e)
                _quickTipState.value = QuickTipUiState.Error(e.localizedMessage ?: "Kurzanalyse fehlgeschlagen.")
            }
        }
    }

    fun generateTacticsImage(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        val res = _selectedResolution.value
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            try {
                val bitmap = aiService.generateTacticsVisual(cleanPrompt, res)
                if (bitmap != null) {
                    _imageGenState.value = ImageGenUiState.Success(bitmap, res.label, cleanPrompt)
                } else {
                    _imageGenState.value = ImageGenUiState.Error("Kein Bild vom Modell zurückgegeben.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageGenState.value = ImageGenUiState.Error("Bildgenerierung dauerte länger als 60 Sekunden.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = ImageGenUiState.Error(e.localizedMessage ?: "Bildgenerierung fehlgeschlagen.")
            }
        }
    }

    // Cloud Sync — strictly gated behind authenticated Google UID
    fun bindCloudUser(uid: String?) {
        cloudObserverJob?.cancel()
        if (uid.isNullOrBlank()) {
            _cloudSyncState.value = CloudSyncUiState.SignedOut
            return
        }
        _cloudSyncState.value = CloudSyncUiState.Loading
        cloudObserverJob = viewModelScope.launch {
            cloudSyncRepo.observeSquads(uid)
                .map<List<CloudSquadSnapshot>, CloudSyncUiState> { CloudSyncUiState.Ready(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(CloudSyncUiState.Error((fsError ?: error).localizedMessage ?: "Cloud-Sync Fehler"))
                }
                .collect { _cloudSyncState.value = it }
        }
    }

    fun syncCurrentSquadToCloud() {
        val uid = currentFirebaseUserOrNull(getApplication())?.uid
        if (uid.isNullOrBlank()) {
            _statusBanner.value = "Bitte zuerst in Einstellungen mit Google anmelden."
            return
        }
        viewModelScope.launch {
            val data = cockpitData.value
            val result = cloudSyncRepo.uploadSquadSnapshot(
                name = "TACTIX ${data.consents.activeFormation}",
                formation = data.consents.activeFormation,
                teamOvr = data.teamOvr.coerceIn(50, 140),
                playerCount = data.squadPlayers.size.coerceIn(1, 18),
                chemistryNote = "Pilot E01 Snapshot (aifinancial-500208 isolated DB)"
            )
            _statusBanner.value = if (result.isSuccess) {
                "Squad-Snapshot in Firestore gesichert."
            } else {
                "Cloud-Sync fehlgeschlagen: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun syncTrainingToCloud(drill: TrainingDrillEntity) {
        val uid = currentFirebaseUserOrNull(getApplication())?.uid ?: return
        if (uid.isBlank()) return
        viewModelScope.launch {
            val result = cloudSyncRepo.uploadTrainingLog(
                drillKey = drill.drillKey,
                title = drill.title,
                focusArea = drill.focusArea,
                minutes = drill.durationMinutes,
                confidenceScore = (drill.confidence * 100.0).coerceIn(0.0, 100.0),
                completed = drill.completedToday
            )
            _statusBanner.value = if (result.isSuccess) {
                "Training '${drill.title}' in Firestore gesichert."
            } else {
                "Sync-Fehler: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun syncMatchToCloud(match: MatchEntity) {
        val uid = currentFirebaseUserOrNull(getApplication())?.uid ?: return
        if (uid.isBlank()) return
        viewModelScope.launch {
            val status = when (match.verificationStatus) {
                "MANUAL", "IMPORTED", "INFERRED" -> match.verificationStatus
                else -> "MANUAL"
            }
            val result = cloudSyncRepo.uploadMatchNote(
                opponentLabel = match.opponentLabel,
                mode = match.mode,
                scoreline = "${match.goalsFor}:${match.goalsAgainst}",
                tacticalTakeaway = match.tacticalNote,
                verificationStatus = status
            )
            _statusBanner.value = if (result.isSuccess) {
                "Match-Notiz in Firestore gesichert."
            } else {
                "Sync-Fehler: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
private data class Quint<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
