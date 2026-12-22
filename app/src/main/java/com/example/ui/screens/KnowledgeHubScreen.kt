package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.DemoSeedData
import com.example.data.model.AtlasHandoffEntity
import com.example.data.model.KnowledgeCategory
import com.example.data.model.KnowledgeEntryEntity
import com.example.data.model.SyncStateCode
import com.example.data.network.ConnectionProbeResult
import com.example.data.network.ProbeState
import com.example.ui.KnowledgeSyncUiState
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeHubScreen(
    probeResults: List<ConnectionProbeResult>,
    isProbing: Boolean,
    knowledgeEntries: List<KnowledgeEntryEntity>,
    atlasHandoffs: List<AtlasHandoffEntity>,
    knowledgeSyncState: KnowledgeSyncUiState,
    onRunProbes: () -> Unit,
    onSyncKnowledgeBackend: () -> Unit,
    onAddKnowledgeEntry: (category: String, title: String, summary: String, target: String, owner: String) -> Unit,
    onUpdateHandoffStatus: (AtlasHandoffEntity, String) -> Unit,
    onNotifyCopied: (String) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0=Status, 1=Wissen, 2=Handoffs, 3=Architektur
    var selectedCategory by remember { mutableStateOf("ALLE") }
    var showAddDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val filteredEntries = remember(knowledgeEntries, selectedCategory) {
        if (selectedCategory == "ALLE") knowledgeEntries
        else knowledgeEntries.filter { it.category == selectedCategory }
    }

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Wissenszentrum",
            subtitle = "Audit · Sync · Konzepte · ATLAS Handoffs",
            badge = "E03",
            onBack = onBack,
            trailing = {
                if (activeTab == 1) {
                    IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_knowledge_btn")) {
                        Icon(Icons.Filled.Add, contentDescription = "Wissenseintrag anlegen", tint = TactixPrimary)
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Status", "Wissen (${knowledgeEntries.size})", "Handoffs (${atlasHandoffs.size})", "Architektur").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TactixPrimary.copy(alpha = 0.2f),
                        selectedLabelColor = TactixPrimary
                    ),
                    modifier = Modifier.height(48.dp).testTag("knowledge_tab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        SectionHeader("Live-Systemstatus & Backend-Sync", badge = "EHRLICH", badgeColor = TactixSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRunProbes,
                                enabled = !isProbing,
                                colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("run_connection_probes_btn")
                            ) {
                                if (isProbing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TactixOnPrimary)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Prüfen", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onSyncKnowledgeBackend,
                                enabled = knowledgeSyncState !is KnowledgeSyncUiState.Syncing,
                                border = BorderStroke(1.dp, TactixAnalytics),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sync_knowledge_backend_btn")
                            ) {
                                if (knowledgeSyncState is KnowledgeSyncUiState.Syncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TactixAnalytics)
                                } else {
                                    Icon(Icons.Filled.Sync, contentDescription = null, tint = TactixAnalytics, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Server-Sync", color = TactixAnalytics, maxLines = 1)
                                }
                            }
                        }
                    }

                    if (knowledgeSyncState is KnowledgeSyncUiState.Completed) {
                        item {
                            TactixCard(borderColor = TactixAnalytics.copy(alpha = 0.55f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SectionHeader("Letzter Sync-Versuch (Server)")
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Notion /v1/integrations/notion/sync", style = MaterialTheme.typography.labelSmall, color = TactixSecondary, modifier = Modifier.weight(1f))
                                        SyncStateBadge(knowledgeSyncState.notionResult.syncState.code)
                                    }
                                    Text(knowledgeSyncState.notionResult.detail, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Drive /v1/drive/folders/1k6Jb.../items", style = MaterialTheme.typography.labelSmall, color = TactixSecondary, modifier = Modifier.weight(1f))
                                        SyncStateBadge(knowledgeSyncState.driveResult.syncState.code)
                                    }
                                    Text(knowledgeSyncState.driveResult.detail, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                                }
                            }
                        }
                    }

                    item {
                        TactixCard(borderColor = TactixSecondary.copy(alpha = 0.4f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SectionHeader("Firebase vs. Supabase", badge = "ADR-E03-01", badgeColor = TactixPrimary)
                                Text("• Firebase (aktiv): Gemini AI Logic, App Check, Google Sign-In & leichte Snapshots.", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Text("• Supabase (bevorzugt, NOT_PROVEN): SQL/RLS für Spieler, Matches & Analytics.", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Text("• Kosten-Regel: Kein Dual-Write, Zusatzbudget 0 €, strikt getrennt von CAPITAL-AI.", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                            }
                        }
                    }

                    if (probeResults.isNotEmpty()) {
                        items(probeResults, key = { it.id }) { res ->
                            val badgeColor = when (res.state) {
                                ProbeState.REACHABLE -> TactixPrimary
                                ProbeState.CONFIGURED -> TactixSecondary
                                ProbeState.PENDING -> TactixMarket
                                ProbeState.UNREACHABLE, ProbeState.NOT_PROVEN -> TactixWarning
                            }
                            TactixCard(borderColor = badgeColor.copy(alpha = 0.45f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(res.serviceName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                        StatusBadge(res.state.labelDe, badgeColor)
                                    }
                                    Text(res.target, style = MaterialTheme.typography.labelSmall, color = TactixSecondary)
                                    val meta = buildList {
                                        if (res.httpCode != null) add("HTTP ${res.httpCode}")
                                        if (res.latencyMs != null && res.latencyMs > 0) add("${res.latencyMs} ms")
                                        add("Stand ${res.checkedAt}")
                                    }.joinToString(" · ")
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = TactixPrimary)
                                    Text(res.detail, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                                }
                            }
                        }
                    } else {
                        items(DemoSeedData.infrastructureItems, key = { it.name }) { item ->
                            TactixCard {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                        VerificationBadge(item.status)
                                    }
                                    Text("${item.target} · ${item.role}", style = MaterialTheme.typography.labelSmall, color = TactixSecondary)
                                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategory == "ALLE",
                                onClick = { selectedCategory = "ALLE" },
                                label = { Text("ALLE", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.height(48.dp)
                            )
                            KnowledgeCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat.code,
                                    onClick = { selectedCategory = cat.code },
                                    label = { Text(cat.labelDe, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                    items(filteredEntries, key = { it.id }) { entry ->
                        val catLabel = KnowledgeCategory.entries.firstOrNull { it.code == entry.category }?.labelDe ?: entry.category
                        TactixCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(catLabel, TactixSecondary)
                                        StatusBadge(entry.targetSystem, TactixAnalytics)
                                    }
                                    SyncStateBadge(entry.syncState)
                                }
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${entry.ownerAgent} · ${entry.externalRef}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted, modifier = Modifier.weight(1f))
                                    VerificationBadge(entry.verificationStatus)
                                }
                                Text(entry.syncMessage, style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        TactixCard(borderColor = TactixWarning.copy(alpha = 0.45f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SectionHeader("ATLAS ↔ Fachdomänen Handoffs", badge = "AUTO: NOT_PROVEN", badgeColor = TactixWarning)
                                Text(
                                    "Automatischer Chat-Transport ist nicht nachgewiesen. Kopiere einzelne Handoffs als strukturiertes JSON für manuelle Übergaben.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TactixTextSecondary
                                )
                            }
                        }
                    }
                    items(atlasHandoffs, key = { it.taskId }) { h ->
                        TactixCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${h.taskId}: ${h.fromAgent} → ${h.toAgent}", style = MaterialTheme.typography.labelMedium, color = TactixSecondary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        VerificationBadge(h.status)
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(h.toStructuredJson()))
                                                onNotifyCopied("Handoff ${h.taskId} als JSON kopiert.")
                                            },
                                            modifier = Modifier.testTag("copy_handoff_${h.taskId.lowercase()}")
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "JSON kopieren", tint = TactixPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(h.objective, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text("Blocker: ${h.blockers}", style = MaterialTheme.typography.bodySmall, color = TactixWarning)
                                Text("Akzeptanz: ${h.acceptanceCriteria}", style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("PENDING", "BLOCKED", "DONE").forEach { st ->
                                        FilterChip(
                                            selected = h.status == st,
                                            onClick = { onUpdateHandoffStatus(h, st) },
                                            label = { Text(st, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item { SectionHeader("AI Orchestra (10 Agenten)", badge = "GOVERNANCE", badgeColor = TactixAnalytics) }
                    items(DemoSeedData.orchestraAgents, key = { it.code }) { agent ->
                        TactixCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${agent.code} — ${agent.roleDe}", style = MaterialTheme.typography.titleMedium, color = TactixPrimary)
                                    StatusBadge(agent.domain, TactixAnalytics)
                                }
                                Text("Skills: ${agent.skills}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Text("Reviewer: ${agent.reviewer} · Advisor: ${agent.advisor}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                            }
                        }
                    }
                    item {
                        TactixCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader("Notion & Google Drive Struktur")
                                Text("Notion-Bereiche (root_page_id: DISCOVER_REQUIRED):", style = MaterialTheme.typography.labelSmall, color = TactixPrimary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DemoSeedData.notionSections.forEach { StatusBadge(it, TactixSecondary) }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Drive-Ordner 1k6JbImsYcgnYzBwjhtdNlETbgbSk258b (privat):", style = MaterialTheme.typography.labelSmall, color = TactixMarket)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DemoSeedData.driveFolders.forEach { StatusBadge(it, TactixMarket) }
                                }
                            }
                        }
                    }
                    item {
                        TactixCard(borderColor = TactixMarket.copy(alpha = 0.45f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                SectionHeader("Monetarisierungs-Hypothesen", badge = "0 € BUDGET", badgeColor = TactixMarket)
                                Text("• Free: Basis-Squad & Training", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Text("• Pro (Hypothese): 4,99 € / Monat · Analyse-Pack: 2,99 €", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                                Text("Zusatzbudget E03: 0 € — keine bezahlten Dienste ohne Freigabe.", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var summary by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(KnowledgeCategory.CONCEPT.code) }
        var target by remember { mutableStateOf("NOTION") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = TactixSurface,
            title = { Text("Wissenseintrag erfassen", color = MaterialTheme.colorScheme.onBackground) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titel") }, singleLine = true)
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Zusammenfassung") }, minLines = 2)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KnowledgeCategory.entries.forEach { c ->
                            FilterChip(selected = cat == c.code, onClick = { cat = c.code }, label = { Text(c.labelDe, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.height(48.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NOTION", "DRIVE", "SUPABASE", "LOCAL").forEach { t ->
                            FilterChip(selected = target == t, onClick = { target = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.height(48.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddKnowledgeEntry(cat, title, summary, target, "NEXUS")
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary)
                ) { Text("Speichern") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Abbrechen", color = TactixTextSecondary) }
            }
        )
    }
}

@Composable
private fun SyncStateBadge(syncCode: String) {
    val state = SyncStateCode.entries.firstOrNull { it.code == syncCode } ?: SyncStateCode.LOCAL_ONLY
    val color = when (state) {
        SyncStateCode.SYNCED -> TactixPrimary
        SyncStateCode.LOCAL_ONLY, SyncStateCode.SYNC_PENDING -> TactixSecondary
        SyncStateCode.AUTH_REQUIRED -> TactixMarket
        SyncStateCode.BLOCKED, SyncStateCode.ERROR -> TactixWarning
    }
    StatusBadge(state.labelDe, color)
}
