package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExtractedPlayerDraft
import com.example.data.model.MatchEntity
import com.example.data.model.MatchEventEntity
import com.example.data.model.VideoAssetEntity
import com.example.ui.CockpitData
import com.example.ui.VisionAiUiState
import com.example.ui.components.CinematicEnvironmentBackdrop
import com.example.ui.components.ConfidenceMeter
import com.example.ui.components.MatchEventPitchMap
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TactixCard
import com.example.ui.components.VerificationBadge
import com.example.ui.theme.TactixAnalytics
import com.example.ui.theme.TactixBackground
import com.example.ui.theme.TactixMarket
import com.example.ui.theme.TactixOnPrimary
import com.example.ui.theme.TactixOutline
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixSecondary
import com.example.ui.theme.TactixSurface
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning

@Composable
fun VisionLabScreen(
    data: CockpitData,
    visionAiState: VisionAiUiState,
    extractedDraft: ExtractedPlayerDraft?,
    isExtractingCard: Boolean,
    onImportVideo: (Uri) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onAnalyzeScreenshot: (Uri, String) -> Unit,
    onExtractPlayerCard: (Uri) -> Unit,
    onCommitExtractedPlayer: () -> Unit,
    onDismissExtractedPlayer: () -> Unit,
    onCreateMatchFromVideo: (VideoAssetEntity) -> Unit,
    onOpenMatchAnalysis: () -> Unit
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportVideo(uri) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzeScreenshot(
                uri,
                "Analysiere diesen FC-Mobile Squad- oder Match-Screenshot auf Deutsch: Formation, erkennbare Stärken/Lücken, nächste Trainings-Prio und Unsicherheit (Konfidenz). Erfinde keine unlesbaren Zahlen."
            )
        }
    }

    val cardPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onExtractPlayerCard(uri) }

    val pipelineStages = listOf(
        "1. Video-Import (Zero-Permission Picker)" to "AKTIV",
        "2. Frame-Extraktion (Media3 / MMR)" to "AKTIV",
        "3. Pitch-Kalibrierung (Homographie)" to "ARCHITEKTUR",
        "4. Spieler- & Ball-Erkennung (ONNX/YOLO)" to "NOT_PROVEN",
        "5. Multi-Object Tracking" to "NOT_PROVEN",
        "6. Event-Klassifizierung (Pass/Schuss/Tor)" to "MANUELL+DEMO",
        "7. Taktische Metriken & xG-Schätzung" to "DEMO",
        "8. KICK KI-Empfehlungen (Gemini)" to "AKTIV"
    )

    CinematicEnvironmentBackdrop(
        backdropResId = R.drawable.img_r3_vision_science_lab,
        backdropAlpha = 0.36f,
        topScrimAlpha = 0.56f,
        bottomScrimAlpha = 0.96f
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Vision Lab", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    StatusBadge("LOCAL FIRST", TactixPrimary)
                }
                Text(
                    "Gameplay-Import, Screenshot-Analyse & MediaProjection-Architektur",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_r3_vision_science_lab),
                    contentDescription = "Sportwissenschaftliches Biomechanik-Labor ohne Vereinslogos",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    TactixBackground.copy(alpha = 0.16f),
                                    TactixBackground.copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge("KEIN MEMORY-INJECT", TactixPrimary)
                    StatusBadge(
                        if (data.consents.mediaProjectionConsent) "AUFNAHME-CONSENT: AN" else "AUFNAHME-CONSENT: AUS",
                        if (data.consents.mediaProjectionConsent) TactixSecondary else TactixWarning
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("import_video_button")
                    ) {
                        Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Video import.", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, TactixAnalytics),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("analyze_screenshot_button")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = TactixAnalytics, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Screenshot-KI", color = TactixAnalytics, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { cardPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isExtractingCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TactixMarket),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("extract_card_button")
                ) {
                    if (isExtractingCard) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TactixMarket)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Lese Spielerkarte (JSON-Struktur)…", color = TactixMarket, maxLines = 1)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TactixMarket, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Karte importieren (Screenshot → DB)", color = TactixMarket, maxLines = 1)
                    }
                }
            }
        }

        // Structured Extracted Player Draft Preview
        extractedDraft?.let { draft ->
            item {
                TactixCard(borderColor = TactixMarket.copy(alpha = 0.7f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Erkannte Karte prüfen", style = MaterialTheme.typography.titleMedium, color = TactixMarket)
                            StatusBadge("KONFIDENZ ${(draft.confidence * 100).toInt()}%", TactixMarket)
                        }
                        Text(
                            "${draft.name} · ${draft.primaryPosition} · OVR ${draft.baseOvr} (+${draft.rankLevel} Rang) · ${draft.programEvent}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "TEM ${draft.pace} · SCH ${draft.shooting} · PAS ${draft.passing} · DRI ${draft.dribbling} · DEF ${draft.defending} · PHY ${draft.physical}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TactixPrimary
                        )
                        if (draft.notes.isNotBlank()) {
                            Text(draft.notes, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onCommitExtractedPlayer,
                                colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("commit_extracted_player_btn")
                            ) { Text("In DB speichern", maxLines = 1) }
                            OutlinedButton(
                                onClick = onDismissExtractedPlayer,
                                border = BorderStroke(1.dp, TactixOutline),
                                modifier = Modifier.height(48.dp)
                            ) { Text("Verwerfen", color = TactixTextSecondary, maxLines = 1) }
                        }
                    }
                }
            }
        }

        // Multimodal Gemini Screenshot Result
        if (visionAiState !is VisionAiUiState.Idle) {
            item {
                TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.5f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TactixAnalytics, modifier = Modifier.size(18.dp))
                            Text("Multimodale Screenshot-Analyse", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        when (visionAiState) {
                            is VisionAiUiState.Loading -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TactixAnalytics)
                                Text("Gemini analysiert deinen Screenshot…", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                            }
                            is VisionAiUiState.Success -> Text(visionAiState.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            is VisionAiUiState.Error -> Text("Fehler: ${visionAiState.message}", style = MaterialTheme.typography.bodySmall, color = TactixWarning)
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Imported Local Videos
        item {
            SectionHeader(
                title = "Importierte Clips (${data.videoAssets.size})",
                actionLabel = "Match-Events",
                onActionClick = onOpenMatchAnalysis
            )
        }

        if (data.videoAssets.isEmpty()) {
            item {
                TactixCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Icon(Icons.Filled.VideoFile, contentDescription = null, tint = TactixTextMuted, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Noch kein lokaler Gameplay-Clip importiert.", style = MaterialTheme.typography.bodyMedium, color = TactixTextSecondary)
                        Text("Nutzt den sicheren Android Photo Picker (keine Speicher-Berechtigung).", style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                    }
                }
            }
        } else {
            items(data.videoAssets, key = { it.id }) { clip ->
                TactixCard(borderColor = TactixSecondary.copy(alpha = 0.4f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(clip.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                val durSec = clip.durationMs / 1000L
                                val sizeMb = String.format("%.1f MB", clip.fileSizeBytes / (1024f * 1024f))
                                Text("${durSec}s · ${clip.width}x${clip.height} · $sizeMb · ${clip.importedAt}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                                Text(clip.analysisSummary, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                StatusBadge(clip.pipelineStage, TactixSecondary)
                            }
                            IconButton(onClick = { onDeleteVideo(clip.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Clip entfernen", tint = TactixWarning)
                            }
                        }
                        OutlinedButton(
                            onClick = { onCreateMatchFromVideo(clip) },
                            border = BorderStroke(1.dp, TactixPrimary.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_match_from_video_btn")
                        ) {
                            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = TactixPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Match-Entwurf erstellen (IMPORTED)", color = TactixPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 8-Stage Pipeline Blueprint
        item {
            TactixCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("8-Stufen Computer-Vision-Pipeline")
                    pipelineStages.forEach { (step, status) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(step, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary, modifier = Modifier.weight(1f))
                            VerificationBadge(status)
                        }
                    }
                    Text(
                        "Wichtig: Private Gameplay-Videos verlassen das Gerät niemals automatisch und werden nicht im öffentlichen GitHub-Repo gespeichert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
    }
}

@Composable
fun MatchAnalysisScreen(
    data: CockpitData,
    selectedMatchId: String,
    isSignedIn: Boolean,
    onSelectMatch: (String) -> Unit,
    onCorrectEvent: (MatchEventEntity, String, String) -> Unit,
    onAddMatchLog: (String, String, Int, Int, String) -> Unit,
    onSyncMatchCloud: (MatchEntity) -> Unit,
    onBack: () -> Unit
) {
    val activeMatch = data.matches.find { it.id == selectedMatchId } ?: data.matches.firstOrNull()
    val events = data.matchEvents.filter { it.matchId == activeMatch?.id }
    var editingEvent by remember { mutableStateOf<MatchEventEntity?>(null) }
    var showAddMatch by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Match-Analyse",
            subtitle = "Event-Timeline, Schuss- & Passkarte",
            badge = activeMatch?.verificationStatus,
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showAddMatch = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Match erfassen", tint = TactixPrimary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.matches.take(4).forEach { m ->
                        FilterChip(
                            selected = m.id == activeMatch?.id,
                            onClick = { onSelectMatch(m.id) },
                            label = { Text("${m.mode} ${m.goalsFor}:${m.goalsAgainst}", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (activeMatch != null) {
                item {
                    TactixCard(borderColor = TactixSecondary.copy(alpha = 0.4f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(activeMatch.opponentLabel, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                                    Text("${activeMatch.mode} · xG ${activeMatch.xG} · Ballbesitz ${activeMatch.possessionPct}%", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                }
                                if (isSignedIn) {
                                    IconButton(onClick = { onSyncMatchCloud(activeMatch) }) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = "In Firestore speichern", tint = TactixPrimary)
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Passquote: ${activeMatch.passAccuracyPct}%", style = MaterialTheme.typography.labelMedium, color = TactixPrimary)
                                Text("Schüsse: ${activeMatch.shotsOnTarget}/${activeMatch.shotsFor}", style = MaterialTheme.typography.labelMedium, color = TactixMarket)
                                Text("Konter: ${activeMatch.counterAttacks}", style = MaterialTheme.typography.labelMedium, color = TactixSecondary)
                            }
                            Text(activeMatch.tacticalNote, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                            ConfidenceMeter("Analyse-Konfidenz", activeMatch.confidence, TactixSecondary)
                        }
                    }
                }
            }

            if (events.isNotEmpty()) {
                item {
                    SectionHeader("Schuss- & Passvektoren", badge = "DEMO", badgeColor = TactixMarket)
                    MatchEventPitchMap(events = events)
                }
            }

            item {
                SectionHeader("Erkannte Events (antippen zur Korrektur)")
            }

            if (events.isEmpty()) {
                item {
                    TactixCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = TactixTextMuted)
                            Text("Für dieses Match sind noch keine Einzel-Events hinterlegt.", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        }
                    }
                }
            } else {
                items(events, key = { it.id }) { ev ->
                    TactixCard(onClick = { editingEvent = ev }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge("${ev.minute}'", TactixSecondary)
                                    StatusBadge(
                                        ev.eventType,
                                        when (ev.eventType) {
                                            "GOAL" -> TactixPrimary
                                            "ERROR" -> TactixWarning
                                            "SHOT" -> TactixMarket
                                            else -> TactixSecondary
                                        }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VerificationBadge(if (ev.correctedByUser) "MANUELL" else ev.verificationStatus)
                                    Icon(Icons.Filled.Edit, contentDescription = "Event korrigieren", tint = TactixTextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text("${ev.playerLabel} — ${ev.outcome}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            Text("Evidenz: ${ev.evidenceRef}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                            ConfidenceMeter("Konfidenz", ev.confidence, if (ev.correctedByUser) TactixPrimary else TactixMarket)
                        }
                    }
                }
            }
        }
    }

    editingEvent?.let { ev ->
        var newType by remember { mutableStateOf(ev.eventType) }
        var newOutcome by remember { mutableStateOf(ev.outcome) }
        AlertDialog(
            onDismissRequest = { editingEvent = null },
            containerColor = TactixSurface,
            title = { Text("Event #${ev.minute}' korrigieren") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PASS", "SHOT", "GOAL", "ERROR").forEach { t ->
                            FilterChip(selected = newType == t, onClick = { newType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = newOutcome, onValueChange = { newOutcome = it }, label = { Text("Ergebnis / Notiz") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = { onCorrectEvent(ev, newType, newOutcome); editingEvent = null },
                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary)
                ) { Text("Korrektur sichern") }
            },
            dismissButton = { TextButton(onClick = { editingEvent = null }) { Text("Abbrechen") } }
        )
    }

    if (showAddMatch) {
        var opp by remember { mutableStateOf("") }
        var mode by remember { mutableStateOf("H2H") }
        var gf by remember { mutableStateOf("2") }
        var ga by remember { mutableStateOf("1") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMatch = false },
            containerColor = TactixSurface,
            title = { Text("Match manuell loggen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = opp, onValueChange = { opp = it }, label = { Text("Gegner") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("H2H", "VSA", "MM").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = gf, onValueChange = { gf = it.filter { c -> c.isDigit() } }, label = { Text("Eigene Tore") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = ga, onValueChange = { ga = it.filter { c -> c.isDigit() } }, label = { Text("Gegentore") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Taktik-Notiz") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMatchLog(opp, mode, gf.toIntOrNull() ?: 0, ga.toIntOrNull() ?: 0, note)
                        showAddMatch = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary)
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { showAddMatch = false }) { Text("Abbrechen") } }
        )
    }
}
