package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.analytics.DynamicPlayerIntelligence
import com.example.data.model.DataSourceMode
import com.example.data.model.PlayerCardEntity
import com.example.data.model.TrainingDrillEntity
import com.example.ui.CockpitData
import com.example.ui.components.AttributeRadarCanvas
import com.example.ui.components.BalanceMatrixRow
import com.example.ui.components.ChemistryNetworkCanvas
import com.example.ui.components.ConfidenceIntervalRow
import com.example.ui.components.ConfidenceMeter
import com.example.ui.components.EventHeatmapCanvas
import com.example.ui.components.NebulaAmbientBackdrop
import com.example.ui.components.QuickRouteChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TactixCard
import com.example.ui.components.TrendLineChart
import com.example.ui.components.VerificationBadge
import com.example.ui.theme.TactixAnalytics
import com.example.ui.theme.TactixBackground
import com.example.ui.theme.TactixMarket
import com.example.ui.theme.TactixPrimary
import com.example.ui.theme.TactixSecondary
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning
import com.example.ui.theme.U7Emerald
import com.example.ui.theme.U7Orange

@Composable
fun AnalyticsHubScreen(
    data: CockpitData,
    onNavigate: (String) -> Unit
) {
    val matchesAsc = data.matches.sortedBy { it.createdAtMillis }
    val passSeries = matchesAsc.map { it.passAccuracyPct.toFloat() }
    val xgSeries = matchesAsc.map { (it.xG * 10).toFloat() }
    val matchLabels = matchesAsc.mapIndexed { idx, _ -> "M${idx + 1}" }

    val avgPace = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.pace }.average().toInt()
    val avgShot = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.shooting }.average().toInt()
    val avgPass = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.passing }.average().toInt()
    val avgDrib = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.dribbling }.average().toInt()
    val avgDef = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.defending }.average().toInt()
    val avgPhy = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.physical }.average().toInt()

    val passEwma = remember(matchesAsc) {
        DynamicPlayerIntelligence.computeEwmaForm(matchesAsc.map { it.passAccuracyPct.toDouble() })
    }
    val passBayes = remember(matchesAsc) {
        DynamicPlayerIntelligence.computeBayesianEstimate(
            observations = matchesAsc.map { it.passAccuracyPct.toDouble() },
            priorMean = 75.0,
            priorStrength = 3.0
        )
    }
    val pressureProxy = remember(matchesAsc) {
        DynamicPlayerIntelligence.computeMatchupPressureIndicator(matchesAsc)
    }
    val chemistry = remember(data.squadPlayers) {
        DynamicPlayerIntelligence.computeChemistryNetwork(data.squadPlayers)
    }
    val radarPool = remember(data.squadPlayers, data.players) {
        if (data.squadPlayers.isNotEmpty()) data.squadPlayers else data.players
    }
    var selectedRadarPlayerId by remember(radarPool) { mutableStateOf(radarPool.firstOrNull()?.id) }
    val selectedRadarPlayer = radarPool.firstOrNull { it.id == selectedRadarPlayerId } ?: radarPool.firstOrNull()
    val teamAvgEntity = remember(data.squadPlayers, avgPace, avgShot, avgPass, avgDrib, avgDef, avgPhy) {
        if (data.squadPlayers.isEmpty()) null else PlayerCardEntity(
            id = "__team_avg__",
            playerIdentityId = "__team_avg__",
            name = "Team-Ø",
            cardVersionLabel = "Kader-Durchschnitt",
            programEvent = "",
            primaryPosition = "XI",
            altPositionsCsv = "",
            baseOvr = data.teamOvr,
            rankLevel = 0,
            trainingLevel = 0,
            pace = avgPace,
            shooting = avgShot,
            passing = avgPass,
            dribbling = avgDrib,
            defending = avgDef,
            physical = avgPhy,
            heightCm = 180,
            age = 25,
            weakFoot = 4,
            skillMoves = 4,
            traitsCsv = "",
            marketPriceMillions = 0.0,
            h2hScore = 0,
            vsaScore = 0,
            mmScore = 0,
            source = "DERIVED",
            observedAt = "",
            dataVersion = "1",
            confidence = 1f,
            verificationStatus = "ABGELEITET",
            isInSquad = false,
            squadSlotIndex = -1
        )
    }

    val activeMode = data.activeMode
    val modeAccent = when (activeMode) {
        DataSourceMode.DEMO -> TactixMarket
        DataSourceMode.OFFLINE -> TactixSecondary
        DataSourceMode.LIVE -> TactixPrimary
    }

    NebulaAmbientBackdrop {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("BI Analytics", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    StatusBadge("${activeMode.labelDe} · U7S_03", modeAccent)
                }
                Text(
                    "Externe Analyse · EWMA, Bayesian Shrinkage, Heatmap & Chemie-Graph",
                    style = MaterialTheme.typography.bodySmall,
                    color = TactixTextSecondary
                )
            }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickRouteChip("Training", Icons.Filled.FitnessCenter, TactixMarket, { onNavigate(Routes.TRAINING) }, Modifier.weight(1f))
                QuickRouteChip("Marktradar", Icons.Filled.ShowChart, TactixAnalytics, { onNavigate(Routes.MARKET) }, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickRouteChip("Matches", Icons.Filled.SportsSoccer, TactixSecondary, { onNavigate(Routes.MATCH_ANALYSIS) }, Modifier.weight(1f))
                QuickRouteChip("Wissen", Icons.Filled.Hub, TactixPrimary, { onNavigate(Routes.KNOWLEDGE) }, Modifier.weight(1f))
            }
        }

        item {
            TactixCard(borderColor = TactixSecondary.copy(alpha = 0.4f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Passquoten-Trend (%)", badge = activeMode.labelDe, badgeColor = modeAccent)
                    if (passSeries.isEmpty()) {
                        Text(
                            "Keine Match-Daten im Modus ${activeMode.labelDe}. Erfasse Matches oder wechsle auf DEMO.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    } else {
                        TrendLineChart(
                            values = passSeries,
                            labels = matchLabels,
                            accent = TactixSecondary,
                            unitSuffix = "%"
                        )
                        Text(
                            "Quelle: ${data.matches.firstOrNull()?.source ?: activeMode.labelDe} · Keine offiziellen EA-Match-Telemetrien.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TactixTextMuted
                        )
                    }
                }
            }
        }

        item {
            TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.4f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Offensiv-Druck (xG × 10)", badge = activeMode.labelDe, badgeColor = modeAccent)
                    if (xgSeries.isEmpty()) {
                        Text(
                            "Noch keine xG-Werte im aktiven Datensatz vorhanden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    } else {
                        TrendLineChart(
                            values = xgSeries,
                            labels = matchLabels,
                            accent = TactixAnalytics
                        )
                    }
                }
            }
        }

        item {
            TactixCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader("Squad-Balance-Matrix (${data.consents.activeFormation})", badge = activeMode.labelDe, badgeColor = modeAccent)
                    if (data.squadPlayers.isEmpty()) {
                        Text(
                            "Keine aufgestellten Spieler im Modus ${activeMode.labelDe}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    } else {
                        BalanceMatrixRow("Tempo", avgPace, accent = TactixPrimary)
                        BalanceMatrixRow("Schuss", avgShot, accent = TactixMarket)
                        BalanceMatrixRow("Passspiel", avgPass, accent = TactixSecondary)
                        BalanceMatrixRow("Dribbling", avgDrib, accent = TactixPrimary)
                        BalanceMatrixRow("Defensive", avgDef, accent = TactixAnalytics)
                        BalanceMatrixRow("Physis", avgPhy, accent = TactixSecondary)
                    }
                }
            }
        }

        item {
            TactixCard(borderColor = TactixPrimary.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Interaktiver Attribut-Radar", badge = "VS TEAM-Ø", badgeColor = TactixPrimary)
                    if (selectedRadarPlayer == null || teamAvgEntity == null) {
                        Text(
                            "Erfasse oder aktiviere Spieler in der Startelf, um ein Radar-Profil gegen den Team-Durchschnitt zu vergleichen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            radarPool.forEach { p ->
                                FilterChip(
                                    selected = p.id == selectedRadarPlayer.id,
                                    onClick = { selectedRadarPlayerId = p.id },
                                    label = { Text("${p.primaryPosition} · ${p.name}", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TactixPrimary.copy(alpha = 0.22f),
                                        selectedLabelColor = TactixPrimary
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("radar_chip_${p.id}")
                                )
                            }
                        }
                        AttributeRadarCanvas(left = selectedRadarPlayer, right = teamAvgEntity)
                        Text(
                            "Tippe oben auf einen Spieler, um TEM/SCH/PAS/DRI/DEF/PHY live gegen den aktuellen Kader-Durchschnitt zu vergleichen.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        item {
            TactixCard(borderColor = TactixPrimary.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Modell-Schätzung & Konfidenzintervall", badge = "EXTERN", badgeColor = TactixPrimary)
                    if (passBayes == null || passEwma == null) {
                        Text(
                            "Keine Beobachtungen im Modus ${activeMode.labelDe} (Wert: null). Keine geschätzten Live-Metriken erzeugt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    } else {
                        ConfidenceIntervalRow(
                            label = "Passquote (Bayesian 90%-Intervall)",
                            mean = passBayes.mean,
                            lower = passBayes.lower90,
                            upper = passBayes.upper90,
                            accent = TactixPrimary,
                            note = passBayes.uncertaintyNoteDe
                        )
                        Text(
                            text = "EWMA-Formtrend (α=0,35): ${String.format("%.1f%%", passEwma)} · EA-Basisattribute bleiben unveränderlich.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TactixTextSecondary
                        )
                    }
                    if (pressureProxy != null) {
                        ConfidenceMeter(
                            label = "Matchup-Pressure-Indikator (${pressureProxy.statusLabel} · PROXY)",
                            confidence = (pressureProxy.score0to100 / 100.0).toFloat(),
                            accent = U7Orange
                        )
                        Text(
                            text = pressureProxy.evidenceSummaryDe,
                            style = MaterialTheme.typography.labelSmall,
                            color = TactixTextMuted
                        )
                    }
                }
            }
        }

        item {
            TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.4f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Event-Heatmap", badge = activeMode.labelDe, badgeColor = modeAccent)
                    if (data.matchEvents.isEmpty()) {
                        Text(
                            "Noch keine räumlichen Match-Events im Modus ${activeMode.labelDe}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    } else {
                        EventHeatmapCanvas(events = data.matchEvents, accent = TactixPrimary)
                    }
                }
            }
        }

        item {
            TactixCard(borderColor = U7Emerald.copy(alpha = 0.4f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Teamchemie-Netzwerk (Graph)", badge = if (chemistry == null) "—" else "${chemistry.edgeCount} KANTEN", badgeColor = U7Emerald)
                    if (chemistry == null) {
                        Text(
                            "Mindestens 2 aufgestellte Spieler benötigt, um Chemie-Kanten zu berechnen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    } else {
                        ChemistryNetworkCanvas(
                            squadPlayers = data.squadPlayers,
                            summary = chemistry,
                            accent = U7Emerald
                        )
                        ConfidenceMeter(
                            label = "Netzwerk-Dichte (${chemistry.activePlayers} Spieler)",
                            confidence = (chemistry.scorePct / 100.0).toFloat(),
                            accent = U7Emerald
                        )
                        Text(chemistry.noteDe, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                    }
                }
            }
        }

        item {
            TactixCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader("Trainingsfortschritt")
                    data.drills.forEach { d ->
                        ConfidenceMeter(
                            label = "${d.focusArea}: ${d.title.take(22)}",
                            confidence = d.currentProgressPct / 100f,
                            accent = if (d.completedToday) TactixPrimary else TactixMarket
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
fun TrainingLabScreen(
    data: CockpitData,
    isSignedIn: Boolean,
    onToggleDrill: (TrainingDrillEntity) -> Unit,
    onSyncDrillCloud: (TrainingDrillEntity) -> Unit,
    onBack: () -> Unit
) {
    val completedCount = data.drills.count { it.completedToday }
    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Training Lab",
            subtitle = "Tagesplan · $completedCount/${data.drills.size} abgeschlossen",
            badge = "KICK PRIO",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                TactixCard(borderColor = TactixPrimary.copy(alpha = 0.4f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pilot-Fokus (FC-MOBILE_27)", style = MaterialTheme.typography.titleMedium, color = TactixPrimary)
                        Text(
                            "Direktpass, Flanken in den Lauf, Distanzschüsse, Freistöße und Heel-to-Heel Separation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                }
            }

            items(data.drills, key = { it.id }) { drill ->
                TactixCard(
                    borderColor = if (drill.completedToday) TactixPrimary.copy(alpha = 0.55f) else TactixSecondary.copy(alpha = 0.25f),
                    onClick = { onToggleDrill(drill) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (drill.completedToday) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = if (drill.completedToday) "Erledigt" else "Offen",
                                    tint = if (drill.completedToday) TactixPrimary else TactixTextMuted,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(drill.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                    Text("${drill.focusArea} · ${drill.durationMinutes} Min · Ziel: ${drill.targetMetric}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                }
                            }
                            if (isSignedIn) {
                                IconButton(onClick = { onSyncDrillCloud(drill) }) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = "Training syncen", tint = TactixSecondary)
                                }
                            }
                        }
                        Text(drill.priorityReason, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                        ConfidenceMeter(
                            label = "Meisterschaft (${drill.totalCompletions}× absolviert)",
                            confidence = drill.currentProgressPct / 100f,
                            accent = if (drill.completedToday) TactixPrimary else TactixMarket
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MarketRadarScreen(
    data: CockpitData,
    onBack: () -> Unit
) {
    val activeMode = data.activeMode
    val sorted = remember(data.marketObservations) {
        data.marketObservations.sortedByDescending { it.valueIndex }
    }
    var onlyWatchlist by remember { mutableStateOf(false) }
    val visible = if (onlyWatchlist) sorted.filter { it.delta24hPct < 0 } else sorted
    val priceSeries = remember(sorted) { sorted.map { it.priceMillions.toFloat() } }
    val priceLabels = remember(sorted) { sorted.map { it.playerName.substringBefore(" ").take(6) } }

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Marktradar",
            subtitle = "Preisbeobachtungen & Value-Index",
            badge = activeMode.labelDe,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TactixCard(borderColor = TactixMarket.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Beobachtete Marktpreise (Mio.)", badge = activeMode.labelDe, badgeColor = if (activeMode == DataSourceMode.DEMO) TactixMarket else TactixPrimary)
                        if (priceSeries.isEmpty()) {
                            Text(
                                "Keine echten Marktbeobachtungen im Modus ${activeMode.labelDe}. Keine simulierten Werte eingeblendet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TactixTextSecondary
                            )
                        } else {
                            TrendLineChart(
                                values = priceSeries,
                                labels = priceLabels,
                                accent = TactixMarket,
                                unitSuffix = "M"
                            )
                        }
                        Text(
                            "Hinweis: Keine ungenehmigten Scraping-Daten. RenderZ nur über erlaubte Zugriffe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextMuted
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(
                        label = if (onlyWatchlist) "FILTER: PREISRÜCKGANG" else "ALLE BEOBACHTUNGEN (${sorted.size})",
                        accent = TactixMarket
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { onlyWatchlist = !onlyWatchlist },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (onlyWatchlist) "Alle zeigen" else "Nur Dips", color = TactixPrimary)
                    }
                }
            }

            items(visible, key = { it.id }) { obs ->
                val isPositive = obs.delta24hPct >= 0
                TactixCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(obs.playerName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                VerificationBadge(obs.verificationStatus)
                            }
                            Text("${obs.cardVersion} · Liquidität: ${obs.liquidityLabel}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                            Text("Value-Index: ${obs.valueIndex}/10 · ${obs.source}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${obs.priceMillions.toInt()}M", style = MaterialTheme.typography.titleLarge, color = TactixMarket, fontWeight = FontWeight.Bold)
                            StatusBadge(
                                label = "${if (isPositive) "+" else ""}${obs.delta24hPct}%",
                                accent = if (isPositive) TactixPrimary else TactixWarning
                            )
                        }
                    }
                }
            }
        }
    }
}
