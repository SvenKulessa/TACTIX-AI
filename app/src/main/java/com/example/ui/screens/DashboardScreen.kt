package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DataSourceMode
import com.example.ui.CockpitData
import com.example.ui.QuickTipUiState
import com.example.ui.components.CinematicEnvironmentBackdrop
import com.example.ui.components.CloudStatusChip
import com.example.ui.components.ConfidenceMeter
import com.example.ui.components.DataModeSwitcher
import com.example.ui.components.KpiTile
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.example.ui.components.NebulaAmbientBackdrop
import com.example.ui.components.QuickRouteChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpecialistTriadBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.TactixCard
import com.example.ui.components.VerificationBadge
import com.example.ui.theme.SpecialistTriad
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
import com.example.ui.theme.U7Purple

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    data: CockpitData,
    quickTipState: QuickTipUiState,
    isSignedIn: Boolean,
    onSelectDataMode: (DataSourceMode) -> Unit,
    onRequestQuickTip: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val activeMode = data.activeMode
    val modeAccent = when (activeMode) {
        DataSourceMode.DEMO -> TactixMarket
        DataSourceMode.OFFLINE -> TactixSecondary
        DataSourceMode.LIVE -> TactixPrimary
    }
    val hasMatches = data.matches.isNotEmpty()
    val avgPass = if (!hasMatches) 0 else data.matches.map { it.passAccuracyPct }.average().toInt()
    val avgXg = if (!hasMatches) 0.0 else data.matches.map { it.xG }.average()
    val doneToday = data.drills.count { it.completedToday }
    val wins = data.matches.count { it.goalsFor > it.goalsAgainst }

    CinematicEnvironmentBackdrop(
        backdropResId = R.drawable.img_r3_home_night_stadium,
        backdropAlpha = 0.44f,
        topScrimAlpha = 0.50f,
        bottomScrimAlpha = 0.96f
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Top Cockpit Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "TACTIX AI",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            StatusBadge(label = "${activeMode.labelDe} · U7S_03", accent = modeAccent)
                        }
                        Text(
                            text = "FC-MOBILE_27 · Quantum Performance Lab",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CloudStatusChip(
                        signedIn = isSignedIn,
                        onClick = { onNavigate(Routes.SETTINGS) }
                    )
                    IconButton(
                        onClick = { onNavigate(Routes.SETTINGS) },
                        modifier = Modifier.testTag("settings_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Datenschutz und Einstellungen",
                            tint = TactixTextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            DataModeSwitcher(activeMode = activeMode, onSelectMode = onSelectDataMode)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = activeMode.hintDe,
                style = MaterialTheme.typography.labelSmall,
                color = TactixTextMuted
            )
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onNavigate(Routes.FORMATION) }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_stadium),
                    contentDescription = "Taktik-Stadion Hintergrund",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    TactixBackground.copy(alpha = 0.94f),
                                    TactixBackground.copy(alpha = 0.62f),
                                    U7Purple.copy(alpha = 0.22f) // subtle U7S_01 Nebula complement
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusBadge(label = "POST-MATCH DEFAULT · OFFLINE FIRST", accent = TactixPrimary)
                    Column {
                        Text(
                            text = "${data.consents.activeFormation} · ${data.teamOvr} OVR",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Direktpass-Achse aktiv · ${data.squadPlayers.size}/11 aufgestellt",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().testTag("specialist_triads_strip"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecialistTriad.entries.forEach { triad ->
                    SpecialistTriadBadge(triad = triad)
                }
            }
        }

        // 4 Compact KPI Tiles (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "TEAM OVR (${activeMode.labelDe})",
                        value = if (data.squadPlayers.isEmpty()) "—" else "${data.teamOvr}",
                        subLabel = "${data.players.size} Kartenversionen",
                        accent = TactixPrimary,
                        icon = Icons.Filled.Shield,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.SQUAD) }
                    )
                    KpiTile(
                        label = "PASSQUOTE Ø",
                        value = if (!hasMatches) "—" else "$avgPass%",
                        subLabel = if (!hasMatches) "Keine Spiele im Modus" else "$wins/${data.matches.size} Siege · ${activeMode.labelDe}",
                        accent = TactixSecondary,
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.MATCH_ANALYSIS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTile(
                        label = "ERWARTETE TORE Ø",
                        value = if (!hasMatches) "—" else String.format("%.2f", avgXg),
                        subLabel = if (!hasMatches) "Import/Log starten" else "Post-Match Schätzung",
                        accent = TactixAnalytics,
                        icon = Icons.Filled.Insights,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.ANALYTICS) }
                    )
                    KpiTile(
                        label = "TRAINING HEUTE",
                        value = "$doneToday/${data.drills.size}",
                        subLabel = "Fokus: Heel-to-Heel",
                        accent = TactixMarket,
                        icon = Icons.Filled.FitnessCenter,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.TRAINING) }
                    )
                }
            }
        }

        // Low-Latency AI Quick-Tip Card (gemini-3.5-flash-lite)
        item {
            TactixCard(borderColor = TactixPrimary.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Low-Latency KI",
                                tint = TactixPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "KICK Schnell-Analyse",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "gemini-3.5-flash-lite · Low-Latency",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TactixTextMuted
                                )
                            }
                        }
                        Button(
                            onClick = onRequestQuickTip,
                            enabled = quickTipState !is QuickTipUiState.Loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TactixPrimary,
                                contentColor = TactixOnPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("quick_tip_button")
                        ) {
                            Text("Abrufen", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AnimatedVisibility(visible = quickTipState !is QuickTipUiState.Idle) {
                        when (quickTipState) {
                            is QuickTipUiState.Loading -> Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = TactixPrimary
                                )
                                Text(
                                    text = "Warte auf Low-Latency-Antwort…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TactixTextSecondary
                                )
                            }
                            is QuickTipUiState.Streaming -> Text(
                                text = quickTipState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            is QuickTipUiState.Success -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = quickTipState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                StatusBadge(
                                    label = "LATENZ: ${quickTipState.latencyMs} ms · LIVE GEMINI",
                                    accent = TactixPrimary
                                )
                            }
                            is QuickTipUiState.Error -> Text(
                                text = "Fehler: ${quickTipState.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TactixWarning
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Quick Modules Grid (access all 12 screens directly)
        item {
            SectionHeader(title = "Cockpit-Module", badge = "12 SCREENS", badgeColor = TactixSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickRouteChip("Vergleich", Icons.Filled.CompareArrows, TactixPrimary, { onNavigate(Routes.PLAYER_COMPARE) }, Modifier.weight(1f))
                    QuickRouteChip("Taktik-Lab", Icons.Filled.GridView, TactixSecondary, { onNavigate(Routes.FORMATION) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickRouteChip("Training", Icons.Filled.FitnessCenter, TactixMarket, { onNavigate(Routes.TRAINING) }, Modifier.weight(1f))
                    QuickRouteChip("Marktradar", Icons.Filled.ShowChart, TactixAnalytics, { onNavigate(Routes.MARKET) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickRouteChip("Match-Analyse", Icons.Filled.SportsSoccer, TactixSecondary, { onNavigate(Routes.MATCH_ANALYSIS) }, Modifier.weight(1f))
                    QuickRouteChip("Wissenszentrum", Icons.Filled.Hub, TactixPrimary, { onNavigate(Routes.KNOWLEDGE) }, Modifier.weight(1f))
                }
            }
        }

        // Recent Matches Preview
        item {
            SectionHeader(
                title = "Letzte Matches",
                badge = activeMode.labelDe,
                badgeColor = modeAccent,
                actionLabel = "Alle",
                onActionClick = { onNavigate(Routes.MATCH_ANALYSIS) }
            )
        }

        if (data.matches.isEmpty()) {
            item {
                TactixCard(borderColor = modeAccent.copy(alpha = 0.35f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Noch keine echten Matches im Modus ${activeMode.labelDe}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Importiere ein Gameplay-Video im Vision Lab, erfasse ein Match manuell oder wechsle oben auf DEMO.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickRouteChip("Vision-Import", Icons.Filled.SportsSoccer, TactixPrimary, { onNavigate(Routes.VISION) }, Modifier.weight(1f))
                            QuickRouteChip("Zu DEMO", Icons.Filled.Insights, TactixMarket, { onSelectDataMode(DataSourceMode.DEMO) }, Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            items(data.matches.take(3), key = { it.id }) { match ->
            TactixCard(onClick = { onNavigate(Routes.MATCH_ANALYSIS) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = match.opponentLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${match.mode} · ${match.observedAt.take(10)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TactixTextMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${match.goalsFor}:${match.goalsAgainst}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (match.goalsFor > match.goalsAgainst) TactixPrimary
                                else if (match.goalsFor == match.goalsAgainst) TactixMarket
                                else TactixWarning
                            )
                            VerificationBadge(match.verificationStatus)
                        }
                    }
                    Text(
                        text = match.tacticalNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = TactixTextSecondary
                    )
                    ConfidenceMeter("Daten-Konfidenz", match.confidence, TactixSecondary)
                }
            }
            }
        }

        // KICK CTA Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(Routes.COACH) }
                    .testTag("open_coach_card"),
                shape = RoundedCornerShape(14.dp),
                color = TactixSurface,
                border = BorderStroke(1.dp, TactixAnalytics.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_kick_avatar),
                        contentDescription = "KICK AI Coach Avatar",
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "KICK AI Coach & Bildstudio",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = TactixAnalytics,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Carbon / Neon / Helium / Flash-Lite + Nano Banana 3 (1K–4K)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
    }
}
