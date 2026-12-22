package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DataSourceMode
import com.example.data.firebase.TactixAiModel
import com.example.data.firebase.TactixCoachPersona
import com.example.data.firebase.TactixImageResolution
import com.example.ui.CockpitData
import com.example.ui.ImageGenUiState
import com.example.ui.components.CinematicEnvironmentBackdrop
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TactixCard
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.TactixAnalytics
import com.example.ui.theme.TactixBackground
import com.example.ui.theme.TactixMarket
import com.example.ui.theme.TactixOnPrimary
import com.example.ui.theme.TactixOutline
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixSecondary
import com.example.ui.theme.TactixSurface
import com.example.ui.theme.TactixSurfaceVariant
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning

@Composable
fun CoachScreen(
    data: CockpitData,
    selectedModel: TactixAiModel,
    selectedPersona: TactixCoachPersona,
    streamingReply: String,
    isChatLoading: Boolean,
    chatError: String?,
    selectedResolution: TactixImageResolution,
    imageGenState: ImageGenUiState,
    onSelectModel: (TactixAiModel) -> Unit,
    onSelectPersona: (TactixCoachPersona) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSelectResolution: (TactixImageResolution) -> Unit,
    onGenerateImage: (String) -> Unit
) {
    var modeTab by remember { mutableStateOf(0) } // 0 = Chat, 1 = Bildstudio (gemini-nano-banana-3)
    var inputText by remember { mutableStateOf("") }
    var imagePrompt by remember {
        mutableStateOf("Dunkle taktische Fußball-Aufstellungsgrafik für 4-3-3 Holding mit mintfarbenen Direktpass-Pfeilen, Esports-Broadcast-Look, kein Text")
    }

    val isBusy = isChatLoading || streamingReply.isNotEmpty() || imageGenState is ImageGenUiState.Loading
    val ringColor = when {
        imageGenState is ImageGenUiState.Loading -> TactixAnalytics
        streamingReply.isNotEmpty() -> TactixPrimary
        isChatLoading -> TactixSecondary
        else -> TactixPrimary
    }

    val reducedMotion = rememberReducedMotion()
    val (avatarScale, radarSweepAngle) = if (reducedMotion) {
        1f to 0f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "kick_pulse")
        val animatedScale by pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
            label = "scale"
        )
        val animatedSweepAngle by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(if (isBusy) 1100 else 6500, easing = LinearEasing), RepeatMode.Restart),
            label = "sweep"
        )
        animatedScale to animatedSweepAngle
    }

    CinematicEnvironmentBackdrop(
        backdropResId = R.drawable.img_r3_coach_center,
        backdropAlpha = 0.36f,
        topScrimAlpha = 0.62f,
        bottomScrimAlpha = 0.96f
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Header with animated KICK avatar + radar status ring
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = ringColor.copy(alpha = if (isBusy) 0.25f else 0.14f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = radarSweepAngle,
                            sweepAngle = if (isBusy) 140f else 75f,
                            useCenter = false,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.img_kick_avatar),
                        contentDescription = "KICK Coach Avatar",
                        modifier = Modifier
                            .size(42.dp)
                            .scale(if (isBusy) avatarScale else 1f)
                            .clip(CircleShape)
                            .border(1.dp, ringColor.copy(alpha = 0.7f), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("KICK KI-Studio", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        StatusBadge(
                            label = data.activeMode.labelDe,
                            accent = when (data.activeMode) {
                                DataSourceMode.DEMO -> TactixMarket
                                DataSourceMode.OFFLINE -> TactixSecondary
                                DataSourceMode.LIVE -> TactixPrimary
                            }
                        )
                    }
                    Text(
                        when {
                            imageGenState is ImageGenUiState.Loading -> "Bildgenerierung läuft (${selectedResolution.label})…"
                            streamingReply.isNotEmpty() -> "Antwort streamt live…"
                            isChatLoading -> "Denkt nach (${selectedModel.labelDe})…"
                            modeTab == 0 -> "${selectedPersona.labelDe} · ${selectedModel.modelId}"
                            else -> "gemini-nano-banana-3 · ${selectedResolution.label}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBusy) ringColor else Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (modeTab == 0) {
                IconButton(onClick = onClearHistory, modifier = Modifier.testTag("clear_chat_button")) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Chatverlauf löschen", tint = TactixTextSecondary)
                }
            }
        }

        // Chat vs Image Studio Tab Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = modeTab == 0,
                onClick = { modeTab = 0 },
                leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Multi-Turn Chat") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixPrimary.copy(alpha = 0.18f), selectedLabelColor = TactixPrimary),
                modifier = Modifier.weight(1f).height(48.dp).testTag("coach_tab_chat")
            )
            FilterChip(
                selected = modeTab == 1,
                onClick = { modeTab = 1 },
                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Bildstudio (1K–4K)") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixAnalytics.copy(alpha = 0.22f), selectedLabelColor = TactixAnalytics),
                modifier = Modifier.weight(1f).height(48.dp).testTag("coach_tab_images")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (modeTab == 0) {
            val listState = rememberLazyListState()
            LaunchedEffect(data.coachMessages.size, streamingReply.length) {
                if (data.coachMessages.isNotEmpty() || streamingReply.isNotEmpty()) {
                    listState.animateScrollToItem(data.coachMessages.size)
                }
            }

            // Labeled 2-column Role & Model Selectors (clear labels, zero clipped options, >= 48dp targets)
            var roleMenuExpanded by remember { mutableStateOf(false) }
            var modelMenuExpanded by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { roleMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = TactixSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, TactixSecondary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("coach_role_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ROLLE", style = MaterialTheme.typography.labelSmall, color = TactixSecondary, fontWeight = FontWeight.Bold)
                                Text(
                                    selectedPersona.labelDe,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFF8FAFC),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Rolle wählen", tint = Color(0xFFCBD5E1))
                        }
                    }
                    DropdownMenu(
                        expanded = roleMenuExpanded,
                        onDismissRequest = { roleMenuExpanded = false },
                        modifier = Modifier.background(TactixSurface)
                    ) {
                        TactixCoachPersona.entries.forEach { persona ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        persona.labelDe,
                                        color = if (persona == selectedPersona) TactixSecondary else Color(0xFFF8FAFC),
                                        fontWeight = if (persona == selectedPersona) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectPersona(persona)
                                    roleMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        onClick = { modelMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = TactixSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, TactixPrimary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("coach_model_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("KI-MODELL", style = MaterialTheme.typography.labelSmall, color = TactixPrimary, fontWeight = FontWeight.Bold)
                                Text(
                                    "${selectedModel.labelDe} · ${selectedModel.badgeDe}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFF8FAFC),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "KI-Modell wählen", tint = Color(0xFFCBD5E1))
                        }
                    }
                    DropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false },
                        modifier = Modifier.background(TactixSurface)
                    ) {
                        TactixAiModel.entries.forEach { model ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            "${model.labelDe} · ${model.badgeDe}",
                                            color = if (model == selectedModel) TactixPrimary else Color(0xFFF8FAFC),
                                            fontWeight = if (model == selectedModel) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(model.descriptionDe, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                    }
                                },
                                onClick = {
                                    onSelectModel(model)
                                    modelMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Scrollable Chat Thread
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (data.coachMessages.isEmpty() && !isChatLoading) {
                    item {
                        TactixCard(borderColor = TactixPrimary.copy(alpha = 0.45f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionHeader(
                                    title = "Coaching-Zentrum bereit",
                                    badge = selectedPersona.labelDe.uppercase(),
                                    badgeColor = TactixSecondary
                                )
                                Text(
                                    text = "Modell: ${selectedModel.labelDe} (${selectedModel.modelId}) — ${selectedModel.descriptionDe}. Verlauf wird lokal in Room gespeichert.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CoachContextChip("Formation", data.consents.activeFormation, TactixPrimary, Modifier.weight(1f))
                                    CoachContextChip("Kader", "${data.squadPlayers.size}/11", TactixSecondary, Modifier.weight(1f))
                                    CoachContextChip("Matches", "${data.matches.size}", TactixAnalytics, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item {
                        TactixCard(borderColor = TactixOutline) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(
                                    title = "Schnellstart-Prompts",
                                    badge = data.activeMode.labelDe,
                                    badgeColor = TactixPrimary
                                )
                                listOf(
                                    "KICK · Taktik" to "Optimiere mein ${data.consents.activeFormation} für schnelles Direktpassspiel",
                                    "KICK · 1v1" to "Wann lohnt sich Heel-to-Heel im 1v1 vor dem Strafraum?",
                                    "VISION · Drill" to "Erstelle einen 20-Min-Plan für Flanken & Freistöße",
                                    "SCOUT · Kader" to "Welche Positionslücke sollte ich laut meinen aktuellen Kaderdaten zuerst schließen?"
                                ).forEach { (tag, suggestion) ->
                                    Surface(
                                        onClick = { onSendMessage(suggestion) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = TactixSurfaceVariant.copy(alpha = 0.90f),
                                        border = BorderStroke(1.dp, TactixOutline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TactixPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = suggestion,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFF8FAFC)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                items(data.coachMessages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isUser) TactixPrimary.copy(alpha = 0.16f) else TactixSurface,
                            border = BorderStroke(1.dp, if (isUser) TactixPrimary.copy(alpha = 0.45f) else TactixOutline),
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!isUser) {
                                    Text(
                                        "${msg.persona} · ${msg.modelUsed}${if (msg.latencyMs > 0) " · ${msg.latencyMs}ms" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TactixPrimary
                                    )
                                }
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }

                if (isChatLoading) {
                    item {
                        TactixCard(borderColor = TactixSecondary.copy(alpha = 0.5f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TactixPrimary)
                                    Text("${selectedModel.modelId} antwortet…", style = MaterialTheme.typography.labelSmall, color = TactixPrimary)
                                }
                                if (streamingReply.isNotEmpty()) {
                                    Text(streamingReply, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                                }
                            }
                        }
                    }
                }

                if (chatError != null) {
                    item {
                        TactixCard(borderColor = TactixWarning.copy(alpha = 0.6f)) {
                            Text("Fehler: $chatError", style = MaterialTheme.typography.bodySmall, color = TactixWarning)
                        }
                    }
                }
            }

            // Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TactixSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Frage an ${selectedPersona.labelDe}…", maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("coach_input_field"),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3
                )
                Button(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    enabled = inputText.isNotBlank() && !isChatLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp).testTag("coach_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Senden")
                }
            }
        } else {
            // Taktik-Bildstudio (gemini-nano-banana-3 + 1K / 2K / 4K picker)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.45f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TactixAnalytics, modifier = Modifier.size(18.dp))
                                Text("Taktik-Visual Generator", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            }
                            Text("Modell: gemini-nano-banana-3 · Wähle die gewünschte Bildauflösung:", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TactixImageResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = res == selectedResolution,
                                        onClick = { onSelectResolution(res) },
                                        label = { Text(res.label, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TactixAnalytics.copy(alpha = 0.25f),
                                            selectedLabelColor = TactixAnalytics
                                        ),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("res_chip_${res.label.lowercase()}")
                                    )
                                }
                            }
                            Text(selectedResolution.hintDe, style = MaterialTheme.typography.labelSmall, color = TactixMarket)

                            OutlinedTextField(
                                value = imagePrompt,
                                onValueChange = { imagePrompt = it },
                                label = { Text("Bild-Prompt") },
                                modifier = Modifier.fillMaxWidth().testTag("image_prompt_input"),
                                minLines = 3
                            )

                            Button(
                                onClick = { onGenerateImage(imagePrompt) },
                                enabled = imagePrompt.isNotBlank() && imageGenState !is ImageGenUiState.Loading,
                                colors = ButtonDefaults.buttonColors(containerColor = TactixAnalytics, contentColor = TactixBackground),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_image_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("In ${selectedResolution.label} generieren")
                            }
                        }
                    }
                }

                item {
                    SectionHeader("Ergebnis")
                    when (val state = imageGenState) {
                        is ImageGenUiState.Idle -> TactixCard {
                            Text("Gib oben einen Taktik- oder Banner-Prompt ein und starte die Generierung (ca. 30–60 Sek.).", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        }
                        is ImageGenUiState.Loading -> TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.5f)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = TactixAnalytics)
                                Text("Generiere ${selectedResolution.label}-Visual mit gemini-nano-banana-3…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text("Kann 30–60 Sekunden dauern", style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                            }
                        }
                        is ImageGenUiState.Success -> TactixCard(borderColor = TactixPrimary.copy(alpha = 0.5f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(
                                    bitmap = state.bitmap.asImageBitmap(),
                                    contentDescription = "Generiertes Taktik-Visual",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusBadge("AUFLÖSUNG: ${state.resolution}", TactixPrimary)
                                    StatusBadge("LIVE · NANO BANANA 3", TactixAnalytics)
                                }
                            }
                        }
                        is ImageGenUiState.Error -> TactixCard(borderColor = TactixWarning.copy(alpha = 0.6f)) {
                            Text("Bildgenerierung fehlgeschlagen: ${state.message}", style = MaterialTheme.typography.bodySmall, color = TactixWarning)
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun CoachContextChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = TactixSurfaceVariant.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
            Text(value, style = MaterialTheme.typography.titleSmall, color = Color(0xFFF8FAFC), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
