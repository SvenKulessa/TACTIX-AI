package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DemoSeedData
import com.example.data.model.DataSourceMode
import com.example.data.model.PlayerCardEntity
import com.example.ui.CockpitData
import com.example.ui.components.AttributeRadarCanvas
import com.example.ui.components.BalanceMatrixRow
import com.example.ui.components.CinematicEnvironmentBackdrop
import com.example.ui.components.LicenseFreePlayerCrest
import com.example.ui.components.QuickRouteChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalPitchCanvas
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
import com.example.ui.theme.TactixSurfaceVariant
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning

@Composable
fun SquadLabScreen(
    data: CockpitData,
    isSignedIn: Boolean,
    onNavigate: (String) -> Unit,
    onToggleSquad: (PlayerCardEntity, Int) -> Unit,
    onAddManualPlayer: (String, String, Int, Int, String, Int, Int, Int, Int, Int, Int) -> Unit,
    onSyncSquadCloud: () -> Unit,
    onSelectDataMode: (DataSourceMode) -> Unit
) {
    val activeMode = data.activeMode
    val modeAccent = when (activeMode) {
        DataSourceMode.DEMO -> TactixMarket
        DataSourceMode.OFFLINE -> TactixSecondary
        DataSourceMode.LIVE -> TactixPrimary
    }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Kader, 1 = Datenbank
    var posFilter by remember { mutableStateOf("ALLE") }
    var modeFilter by remember { mutableStateOf("H2H") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredPlayers = remember(data.players, selectedTab, posFilter) {
        val base = if (selectedTab == 0) data.squadPlayers else data.players
        if (posFilter == "ALLE") base else base.filter { it.primaryPosition == posFilter }
    }

    CinematicEnvironmentBackdrop(
        backdropResId = R.drawable.img_r3_squad_locker_room,
        backdropAlpha = 0.40f,
        topScrimAlpha = 0.56f,
        bottomScrimAlpha = 0.96f
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Squad Lab", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                            StatusBadge(activeMode.labelDe, modeAccent)
                        }
                        Text(
                            "${data.consents.activeFormation} · Team-OVR ${if (data.squadPlayers.isEmpty()) "—" else data.teamOvr} · ${data.squadPlayers.size}/11 Spieler",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onSyncSquadCloud,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSignedIn) TactixPrimary else TactixOutline),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(48.dp).testTag("squad_cloud_sync_btn")
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = "Cloud Sync", tint = if (isSignedIn) TactixPrimary else TactixTextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync", style = MaterialTheme.typography.labelSmall, color = if (isSignedIn) TactixPrimary else TactixTextSecondary)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickRouteChip("Vergleichen", Icons.Filled.CompareArrows, TactixPrimary, { onNavigate(Routes.PLAYER_COMPARE) }, Modifier.weight(1f))
                    QuickRouteChip("Formation", Icons.Filled.GridView, TactixSecondary, { onNavigate(Routes.FORMATION) }, Modifier.weight(1f))
                }
            }

            // Tab Switcher: Squad vs Player Database
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Startelf (${data.squadPlayers.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixPrimary.copy(alpha = 0.18f), selectedLabelColor = TactixPrimary),
                        modifier = Modifier.height(48.dp).testTag("tab_starting_xi")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Datenbank (${data.players.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixSecondary.copy(alpha = 0.18f), selectedLabelColor = TactixSecondary),
                        modifier = Modifier.height(48.dp).testTag("tab_player_db")
                    )
                }
            }

            // Position & Mode Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALLE", "ST", "LF", "RF", "ZOM", "ZM", "ZDM", "LV", "IV", "RV", "TW").forEach { pos ->
                            FilterChip(
                                selected = posFilter == pos,
                                onClick = { posFilter = pos },
                                label = { Text(pos, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("H2H", "VSA", "MM").forEach { mode ->
                            FilterChip(
                                selected = modeFilter == mode,
                                onClick = { modeFilter = mode },
                                label = { Text("Wertung: $mode", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixAnalytics.copy(alpha = 0.2f), selectedLabelColor = TactixAnalytics),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }
            }

            if (filteredPlayers.isEmpty()) {
                item {
                    TactixCard(borderColor = modeAccent.copy(alpha = 0.4f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Keine Spieler im Modus ${activeMode.labelDe}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Erfasse einen Spieler manuell über (+), importiere eine Karte per Screenshot im Vision Lab oder wechsle zurück auf DEMO.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TactixTextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showAddDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Spieler erfassen", maxLines = 1) }
                                OutlinedButton(
                                    onClick = { onSelectDataMode(DataSourceMode.DEMO) },
                                    border = BorderStroke(1.dp, TactixMarket),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Zu DEMO", color = TactixMarket, maxLines = 1) }
                            }
                        }
                    }
                }
            } else {
                items(filteredPlayers, key = { it.id }) { player ->
                    PlayerCardItem(
                        player = player,
                        modeFilter = modeFilter,
                        onToggleSquad = {
                            val nextSlot = if (player.isInSquad) player.squadSlotIndex else (data.squadPlayers.size.coerceAtMost(10))
                            onToggleSquad(player, nextSlot)
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = TactixPrimary,
            contentColor = TactixOnPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_player_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Spieler manuell erfassen")
        }
        }
    }

    if (showAddDialog) {
        AddPlayerDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, pos, ovr, rank, program, pac, sho, pas, dri, def, phy ->
                onAddManualPlayer(name, pos, ovr, rank, program, pac, sho, pas, dri, def, phy)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PlayerCardItem(
    player: PlayerCardEntity,
    modeFilter: String,
    onToggleSquad: () -> Unit
) {
    val modeScore = when (modeFilter) {
        "VSA" -> player.vsaScore
        "MM" -> player.mmScore
        else -> player.h2hScore
    }
    val tierBorder = when {
        player.effectiveOvr >= 105 -> Color(0xFFEAB308).copy(alpha = 0.48f)
        player.effectiveOvr >= 100 -> Color(0xFFA855F7).copy(alpha = 0.48f)
        player.effectiveOvr >= 95 -> TactixPrimary.copy(alpha = 0.45f)
        else -> TactixOutline
    }
    TactixCard(borderColor = tierBorder) {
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
                    LicenseFreePlayerCrest(
                        position = player.primaryPosition,
                        effectiveOvr = player.effectiveOvr,
                        rankLevel = player.rankLevel
                    )
                    Column {
                        Text(player.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${player.cardVersionLabel} · ${player.programEvent}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            VerificationBadge(player.verificationStatus)
                            Text("Rang ${player.rankLevel} · Lv ${player.trainingLevel}", style = MaterialTheme.typography.labelSmall, color = TactixTextSecondary)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("$modeFilter $modeScore", style = MaterialTheme.typography.labelMedium, color = TactixAnalytics)
                    if (player.marketPriceMillions > 0) {
                        Text("${player.marketPriceMillions.toInt()}M", style = MaterialTheme.typography.labelSmall, color = TactixMarket)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniStat("TEM", player.pace)
                MiniStat("SCH", player.shooting)
                MiniStat("PAS", player.passing)
                MiniStat("DRI", player.dribbling)
                MiniStat("DEF", player.defending)
                MiniStat("PHY", player.physical)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SF ${player.weakFoot}★ · Skill ${player.skillMoves}★ · ${player.heightCm}cm · ${player.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TactixTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onToggleSquad,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = if (player.isInSquad) "Auf Bank" else "Aufstellen",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (player.isInSquad) TactixWarning else TactixPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
        Text("$value", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PlayerComparisonScreen(
    data: CockpitData,
    leftId: String,
    rightId: String,
    onSelectPair: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val left = data.players.find { it.id == leftId } ?: data.players.firstOrNull()
    val right = data.players.find { it.id == rightId } ?: data.players.drop(1).firstOrNull() ?: left

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Spielervergleich",
            subtitle = "Kartenversionen · Effektivwerte · Radar",
            badge = data.activeMode.labelDe,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Spieler A (Mint)")
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.players.forEach { p ->
                        FilterChip(
                            selected = p.id == left?.id,
                            onClick = { onSelectPair(p.id, right?.id ?: p.id) },
                            label = { Text("${p.name} (${p.effectiveOvr})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixPrimary.copy(alpha = 0.2f), selectedLabelColor = TactixPrimary),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader("Spieler B (Blau)")
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.players.forEach { p ->
                        FilterChip(
                            selected = p.id == right?.id,
                            onClick = { onSelectPair(left?.id ?: p.id, p.id) },
                            label = { Text("${p.name} (${p.effectiveOvr})", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixSecondary.copy(alpha = 0.2f), selectedLabelColor = TactixSecondary),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (left != null && right != null) {
                item {
                    TactixCard(borderColor = TactixPrimary.copy(alpha = 0.35f)) {
                        AttributeRadarCanvas(left = left, right = right)
                    }
                }

                item {
                    TactixCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader("Direkter Attribut-Vergleich")
                            CompareRow("Effektiv-OVR", left.effectiveOvr, right.effectiveOvr)
                            CompareRow("Tempo", left.pace, right.pace)
                            CompareRow("Schuss", left.shooting, right.shooting)
                            CompareRow("Passen", left.passing, right.passing)
                            CompareRow("Dribbling", left.dribbling, right.dribbling)
                            CompareRow("Defensiv", left.defending, right.defending)
                            CompareRow("Physis", left.physical, right.physical)
                            CompareRow("H2H Score", left.h2hScore, right.h2hScore)
                            CompareRow("VSA Score", left.vsaScore, right.vsaScore)
                            CompareRow("MM Score", left.mmScore, right.mmScore)
                        }
                    }
                }

                item {
                    TactixCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SectionHeader("Quellen & Provenienz")
                            Text("A: ${left.cardVersionLabel} · ${left.source} · ${left.observedAt}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                            Text("B: ${right.cardVersionLabel} · ${right.source} · ${right.observedAt}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, a: Int, b: Int) {
    val diff = a - b
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$a", style = MaterialTheme.typography.labelMedium, color = if (a >= b) TactixPrimary else TactixTextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
        StatusBadge(
            label = if (diff > 0) "+$diff" else "$diff",
            accent = if (diff > 0) TactixPrimary else if (diff < 0) TactixSecondary else TactixTextMuted
        )
        Text("$b", style = MaterialTheme.typography.labelMedium, color = if (b >= a) TactixSecondary else TactixTextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
    }
}

@Composable
fun FormationLabScreen(
    data: CockpitData,
    onSelectFormation: (String) -> Unit,
    onSaveSnapshot: (String, String) -> Unit,
    onSwapPlayers: (PlayerCardEntity, PlayerCardEntity) -> Unit,
    onBack: () -> Unit
) {
    val active = data.consents.activeFormation
    val activeMode = data.activeMode
    val slots = DemoSeedData.formations[active] ?: DemoSeedData.formations.values.first()
    val playersBySlot = data.squadPlayers.associateBy { it.squadSlotIndex }
    var showLinks by remember { mutableStateOf(true) }
    var selectedSlotIndex by remember { mutableStateOf<Int?>(null) }
    var snapshotName by remember { mutableStateOf("Taktik $active") }

    val handleSlotTap: (Int) -> Unit = { tappedIndex ->
        val current = selectedSlotIndex
        if (current == null) {
            selectedSlotIndex = tappedIndex
        } else if (current == tappedIndex) {
            selectedSlotIndex = null
        } else {
            val first = playersBySlot[current]
            val second = playersBySlot[tappedIndex]
            if (first != null && second != null) {
                onSwapPlayers(first, second)
                selectedSlotIndex = null
            } else {
                selectedSlotIndex = tappedIndex
            }
        }
    }

    val avgPace = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.pace }.average().toInt()
    val avgShot = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.shooting }.average().toInt()
    val avgPass = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.passing }.average().toInt()
    val avgDef = if (data.squadPlayers.isEmpty()) 0 else data.squadPlayers.map { it.defending }.average().toInt()

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Formation & Taktik",
            subtitle = "Slot tippen: Passkorridore · 2. Slot: Tauschen",
            badge = activeMode.labelDe,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DemoSeedData.formations.keys.forEach { formation ->
                        FilterChip(
                            selected = formation == active,
                            onClick = {
                                onSelectFormation(formation)
                                selectedSlotIndex = null
                            },
                            label = { Text(formation) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TactixPrimary.copy(alpha = 0.2f), selectedLabelColor = TactixPrimary),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Passwege anzeigen", style = MaterialTheme.typography.bodyMedium, color = TactixTextSecondary)
                    Switch(checked = showLinks, onCheckedChange = { showLinks = it })
                }
                TacticalPitchCanvas(
                    slots = slots,
                    playersBySlot = playersBySlot,
                    showPassLinks = showLinks,
                    selectedSlotIndex = selectedSlotIndex,
                    onSlotTap = handleSlotTap
                )
            }

            selectedSlotIndex?.let { selIdx ->
                val selSlot = slots.find { it.index == selIdx }
                val selPlayer = playersBySlot[selIdx]
                item {
                    TactixCard(borderColor = TactixMarket.copy(alpha = 0.65f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(selSlot?.label ?: "#$selIdx", TactixMarket)
                                    Text(
                                        text = selPlayer?.name ?: "Unbesetzter Slot",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                TextButton(onClick = { selectedSlotIndex = null }, modifier = Modifier.height(48.dp)) {
                                    Text("Fertig", color = TactixMarket)
                                }
                            }
                            if (selPlayer != null) {
                                Text(
                                    text = "OVR ${selPlayer.effectiveOvr} · TEM ${selPlayer.pace} · PAS ${selPlayer.passing} · DEF ${selPlayer.defending} · ${selPlayer.verificationStatus}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TactixTextSecondary
                                )
                                Text(
                                    text = "Tippe einen zweiten besetzten Slot auf dem Spielfeld oder in der Liste unten, um die Positionen zu tauschen.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TactixTextMuted
                                )
                            } else {
                                Text("Dieser Slot ist aktuell frei. Stelle im Squad Lab einen Spieler auf.", style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                            }
                        }
                    }
                }
            }

            item {
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Team-Balance-Matrix", badge = activeMode.labelDe, badgeColor = if (activeMode == DataSourceMode.DEMO) TactixMarket else TactixPrimary)
                        BalanceMatrixRow("Tempo", avgPace, accent = TactixPrimary)
                        BalanceMatrixRow("Schuss", avgShot, accent = TactixMarket)
                        BalanceMatrixRow("Passspiel", avgPass, accent = TactixSecondary)
                        BalanceMatrixRow("Defensive", avgDef, accent = TactixAnalytics)
                    }
                }
            }

            item {
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Squad-Snapshot sichern")
                        OutlinedTextField(
                            value = snapshotName,
                            onValueChange = { snapshotName = it },
                            label = { Text("Snapshot-Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSaveSnapshot(snapshotName, "Gespeichert aus Formation Lab") },
                            colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_snapshot_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lokal speichern (${data.snapshots.size} vorhanden)")
                        }
                    }
                }
            }

            items(slots, key = { it.index }) { slot ->
                val p = playersBySlot[slot.index]
                val isSelected = slot.index == selectedSlotIndex
                TactixCard(
                    borderColor = if (isSelected) TactixMarket else TactixOutline,
                    onClick = { handleSlotTap(slot.index) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(slot.label, if (isSelected) TactixMarket else TactixSecondary)
                            Text(p?.name ?: "Unbesetzt", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        if (p != null) {
                            Text("OVR ${p.effectiveOvr} · ${p.cardVersionLabel}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPlayerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, String, Int, Int, Int, Int, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pos by remember { mutableStateOf("ST") }
    var ovr by remember { mutableStateOf("104") }
    var rank by remember { mutableStateOf("3") }
    var program by remember { mutableStateOf("Manueller Import") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TactixSurface,
        title = { Text("Spieler manuell erfassen", color = MaterialTheme.colorScheme.onBackground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kein EA-Passwort nötig. Kennzeichnung: MANUELL (100% bestätigt).", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pos, onValueChange = { pos = it.uppercase().take(3) }, label = { Text("Pos") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ovr, onValueChange = { ovr = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("OVR") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rank, onValueChange = { rank = it.filter { c -> c.isDigit() }.take(1) }, label = { Text("Rang") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = program, onValueChange = { program = it }, label = { Text("Event / Programm") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val o = ovr.toIntOrNull() ?: 100
                    onSave(name.ifBlank { "Neuer Spieler" }, pos.ifBlank { "ST" }, o, rank.toIntOrNull() ?: 0, program, o + 12, o + 10, o + 5, o + 11, o - 15, o + 2)
                },
                colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary)
            ) { Text("Speichern") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen", color = TactixTextSecondary) }
        }
    )
}
