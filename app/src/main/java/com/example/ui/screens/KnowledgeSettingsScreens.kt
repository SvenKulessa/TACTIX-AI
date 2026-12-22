package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.currentFirebaseUserOrNull
import com.example.data.firebase.isGoogleSignInConfigured
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutGoogle
import com.example.data.local.DemoSeedData
import com.example.data.model.ConsentSettingsEntity
import com.example.data.model.DataSourceMode
import com.example.data.network.ConnectionProbeResult
import com.example.data.network.ProbeState
import com.example.ui.CloudSyncUiState
import com.example.ui.CockpitData
import com.example.ui.components.DataModeSwitcher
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
import com.example.ui.theme.TactixTextMuted
import com.example.ui.theme.TactixTextSecondary
import com.example.ui.theme.TactixWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeCenterScreen(
    probeResults: List<ConnectionProbeResult>,
    isProbing: Boolean,
    onRunProbes: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Wissenszentrum",
            subtitle = "Systemstatus · Orchestra · Notion · Drive",
            badge = "E02",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Live-Systemstatus & Infrastruktur", badge = "EHRLICH", badgeColor = TactixSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onRunProbes,
                    enabled = !isProbing,
                    colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_connection_probes_btn")
                ) {
                    if (isProbing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TactixOnPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Prüfe GitHub, Render & Firebase…")
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verbindungen jetzt prüfen")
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(res.serviceName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                                StatusBadge(res.state.labelDe, badgeColor)
                            }
                            Text(res.target, style = MaterialTheme.typography.labelSmall, color = TactixSecondary)
                            val metaParts = buildList {
                                if (res.httpCode != null) add("HTTP ${res.httpCode}")
                                if (res.latencyMs != null && res.latencyMs > 0) add("${res.latencyMs} ms")
                                add("Stand ${res.checkedAt}")
                            }.joinToString(" · ")
                            Text(metaParts, style = MaterialTheme.typography.labelSmall, color = TactixPrimary)
                            Text(res.detail, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                        }
                    }
                }
            } else {
                items(DemoSeedData.infrastructureItems, key = { it.name }) { item ->
                    TactixCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                VerificationBadge(item.status)
                            }
                            Text("${item.target} · ${item.role}", style = MaterialTheme.typography.labelSmall, color = TactixSecondary)
                            Text(item.note, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                        }
                    }
                }
            }

            item {
                SectionHeader("AI Orchestra (10 Agenten)", badge = "HANDOFF QUEUE", badgeColor = TactixAnalytics)
            }
            items(DemoSeedData.orchestraAgents, key = { it.code }) { agent ->
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${agent.code} — ${agent.roleDe}", style = MaterialTheme.typography.titleMedium, color = TactixPrimary)
                            StatusBadge(agent.domain, TactixAnalytics)
                        }
                        Text("Skills: ${agent.skills}", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        Text("Reviewer: ${agent.reviewer} · Advisor: ${agent.advisor}", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                    }
                }
            }

            item {
                SectionHeader("Handoff-Queue (E02)")
            }
            items(DemoSeedData.handoffTasks, key = { it.taskId }) { task ->
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${task.taskId}: ${task.fromAgent} → ${task.toAgent}", style = MaterialTheme.typography.labelMedium, color = TactixSecondary)
                            VerificationBadge(task.status)
                        }
                        Text(task.objective, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text("Akzeptanz: ${task.acceptanceCriteria}", style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
                    }
                }
            }

            item {
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Notion & Google Drive Struktur")
                        Text("Notion-Bereiche:", style = MaterialTheme.typography.labelSmall, color = TactixPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DemoSeedData.notionSections.forEach { StatusBadge(it, TactixSecondary) }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Drive-Ordner (FC-MOBILE_27, privat):", style = MaterialTheme.typography.labelSmall, color = TactixMarket)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DemoSeedData.driveFolders.forEach { StatusBadge(it, TactixMarket) }
                        }
                    }
                }
            }

            item {
                TactixCard(borderColor = TactixMarket.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionHeader("Monetarisierungs-Hypothesen", badge = "NICHT VALIDIERT", badgeColor = TactixMarket)
                        Text("• Free: Basis-Squad & Training", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        Text("• Pro (Hypothese): 4,99 € / Monat", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        Text("• Einzel-Analyse-Pack (Hypothese): 2,99 €", style = MaterialTheme.typography.bodySmall, color = TactixTextSecondary)
                        Text("Zusatzbudget E01: 0 € — keine bezahlten Dienste ohne Freigabe.", style = MaterialTheme.typography.labelSmall, color = TactixTextMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsPrivacyScreen(
    data: CockpitData,
    currentUserEmail: String?,
    cloudSyncState: CloudSyncUiState,
    onSelectDataMode: (DataSourceMode) -> Unit,
    onUpdateConsents: (ConsentSettingsEntity) -> Unit,
    onResetDemo: () -> Unit,
    onAuthChanged: (String?) -> Unit,
    onSyncSquadCloud: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val googleSignInConfigured = remember(context) { isGoogleSignInConfigured(context) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(TactixBackground)) {
        SubScreenTopBar(
            title = "Datenschutz & Settings",
            subtitle = "Zero-Trust · Datenmodus · Cloud Sync",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Safe Data Mode Switcher
            item {
                TactixCard(borderColor = TactixSecondary.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Datenquelle (Sicherer Wechsel)", badge = data.activeMode.labelDe, badgeColor = TactixSecondary)
                        DataModeSwitcher(activeMode = data.activeMode, onSelectMode = onSelectDataMode)
                        Text(
                            text = data.activeMode.hintDe,
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                    }
                }
            }

            // Firebase Auth + Isolated Firestore Cloud Sync
            item {
                TactixCard(borderColor = if (currentUserEmail != null) TactixPrimary.copy(alpha = 0.55f) else TactixOutline) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CloudDone, contentDescription = null, tint = if (currentUserEmail != null) TactixPrimary else TactixTextMuted)
                            Text("Firebase Cloud-Sync (aifinancial-500208)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        }
                        Text(
                            "Dedizierte isolierte Firestore-DB. Zugriff ausschließlich nach Google Sign-In (Credential Manager, kein Anonymous Auth).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )

                        if (currentUserEmail == null) {
                            if (!googleSignInConfigured) {
                                Text(
                                    "Google Sign-In deaktiviert: Firebase-/OAuth-Konfiguration fehlt (Fail-Closed).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TactixWarning,
                                    modifier = Modifier.testTag("google_sign_in_disabled_notice")
                                )
                            }
                            Button(
                                onClick = {
                                    authError = null
                                    isSigningIn = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            val user = currentFirebaseUserOrNull(context)
                                            onAuthChanged(user?.uid)
                                        },
                                        onAuthError = { msg ->
                                            isSigningIn = false
                                            authError = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = { isSigningIn = false }
                                    )
                                },
                                enabled = !isSigningIn && googleSignInConfigured,
                                colors = ButtonDefaults.buttonColors(containerColor = TactixPrimary, contentColor = TactixOnPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_sign_in_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TactixOnPrimary)
                                } else {
                                    Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mit Google anmelden")
                                }
                            }
                        } else {
                            StatusBadge("ANGEMELDET: $currentUserEmail", TactixPrimary)
                            when (cloudSyncState) {
                                is CloudSyncUiState.Ready -> Text(
                                    "Cloud-Snapshots in Firestore: ${cloudSyncState.squads.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TactixSecondary
                                )
                                is CloudSyncUiState.Error -> Text(
                                    "Sync-Fehler: ${cloudSyncState.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TactixWarning
                                )
                                else -> Unit
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSyncSquadCloud,
                                    colors = ButtonDefaults.buttonColors(containerColor = TactixSecondary, contentColor = TactixBackground),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Squad sichern")
                                }
                                OutlinedButton(
                                    onClick = {
                                        signOutGoogle(credentialManager, scope) {
                                            onAuthChanged(null)
                                        }
                                    },
                                    border = BorderStroke(1.dp, TactixWarning),
                                    modifier = Modifier.height(48.dp).testTag("google_sign_out_button")
                                ) {
                                    Icon(Icons.Filled.Logout, contentDescription = "Abmelden", tint = TactixWarning, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (authError != null) {
                            Text("Auth-Hinweis: $authError", style = MaterialTheme.typography.bodySmall, color = TactixWarning)
                        }
                    }
                }
            }

            // Explicit Consent Switches
            item {
                val c = data.consents
                TactixCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Einwilligungen & Sicherheit")
                        ConsentRow(
                            title = "MediaProjection-Aufnahme erlauben",
                            subtitle = "Nur nach expliziter System-Freigabe. Kein verdecktes Mitschneiden.",
                            checked = c.mediaProjectionConsent,
                            onChange = { onUpdateConsents(c.copy(mediaProjectionConsent = it)) }
                        )
                        ConsentRow(
                            title = "Experimentelles Live-Coaching",
                            subtitle = "Standardmäßig AUS (Post-Match-Default). Erst nach Regelprüfung nutzen.",
                            checked = c.liveCoachExperimentalEnabled,
                            onChange = { onUpdateConsents(c.copy(liveCoachExperimentalEnabled = it)) }
                        )
                        ConsentRow(
                            title = "Lokale Verarbeitung bevorzugen",
                            subtitle = "Videos & Kader bleiben primär auf dem Gerät (Room SQLite).",
                            checked = c.localOnlyProcessing,
                            onChange = { onUpdateConsents(c.copy(localOnlyProcessing = it)) }
                        )
                        ConsentRow(
                            title = "Optionale Telemetrie",
                            subtitle = "Standardmäßig deaktiviert (Privacy by Default).",
                            checked = c.telemetryEnabled,
                            onChange = { onUpdateConsents(c.copy(telemetryEnabled = it)) }
                        )
                    }
                }
            }

            // EA Account & Zero-Password Policy
            item {
                TactixCard(borderColor = TactixWarning.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = TactixWarning)
                            Text("EA-Konto Integration", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                            VerificationBadge("NOT_PROVEN")
                        }
                        Text(
                            "Es wird niemals ein EA-Passwort abgefragt oder gespeichert. Aktiver Fallback: Manueller Import, Screenshot-KI oder lokale Snapshots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TactixTextSecondary
                        )
                        Text(
                            "Unabhängigkeit: FC-MOBILE_27 (TACTIX AI) ist strikt getrennt von CAPITAL-AI. Keine API-Keys in APK oder GitHub.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TactixTextMuted
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onResetDemo,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TactixOutline),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_demo_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = TactixTextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lokale DEMO-Daten zurücksetzen", color = TactixTextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ConsentRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TactixTextMuted)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
