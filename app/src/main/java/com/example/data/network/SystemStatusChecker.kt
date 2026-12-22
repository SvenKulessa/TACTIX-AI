package com.example.data.network

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProbeState(val labelDe: String) {
    REACHABLE("ERREICHBAR"),
    CONFIGURED("KONFIGURIERT"),
    PENDING("PENDING"),
    UNREACHABLE("NICHT ERREICHBAR"),
    NOT_PROVEN("NOT_PROVEN")
}

data class ConnectionProbeResult(
    val id: String,
    val serviceName: String,
    val target: String,
    val state: ProbeState,
    val httpCode: Int?,
    val latencyMs: Long?,
    val detail: String,
    val checkedAt: String
)

/**
 * Führt tatsächliche lokale SDK- und HTTP-Verbindungsprüfungen durch.
 * Keine erfundenen Erfolgsstatus, keine Client-Secrets.
 */
object SystemStatusChecker {
    private const val GITHUB_API_URL = "https://api.github.com/repos/SvenKulessa/TACTIX-AI"
    private const val RENDER_HEALTH_URL = "https://fc-mobile-27.onrender.com/health"
    private const val RENDER_SERVICE_ID = "srv-dcl4fqk0916s73comia0"
    private const val DRIVE_FOLDER_ID = "1k6JbImsYcgnYzBwjhtdNlETbgbSk258b"

    suspend fun runAllProbes(context: Context): List<ConnectionProbeResult> = coroutineScope {
        val checkedAt = SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date())
        val githubDeferred = async(Dispatchers.IO) { probeHttp("github", "GitHub (Source of Truth)", "SvenKulessa/TACTIX-AI", GITHUB_API_URL, "application/vnd.github+json", checkedAt) }
        val renderDeferred = async(Dispatchers.IO) { probeHttp("render", "Render Backend", "$RENDER_SERVICE_ID · /health", RENDER_HEALTH_URL, "application/json", checkedAt) }
        val driveDeferred = async(Dispatchers.IO) { checkDrivePrivacy(checkedAt) }

        val firebaseProbe = checkFirebaseLocal(context, checkedAt)
        val firestoreProbe = checkFirestoreLocal(context, checkedAt)

        listOf(
            githubDeferred.await(),
            renderDeferred.await(),
            driveDeferred.await(),
            firebaseProbe,
            firestoreProbe,
            ConnectionProbeResult(
                id = "supabase",
                serviceName = "Supabase (SQL / Analytics)",
                target = "project_ref: null · RLS Pflicht",
                state = ProbeState.NOT_PROVEN,
                httpCode = null,
                latencyMs = null,
                detail = "Bevorzugt für strukturierte Daten & BI; project_ref und Server-Env ausstehend (kein CAPITAL-AI Merge).",
                checkedAt = checkedAt
            ),
            ConnectionProbeResult(
                id = "notion",
                serviceName = "Notion (Wissen & Konzepte)",
                target = "root_page_id: null",
                state = ProbeState.PENDING,
                httpCode = null,
                latencyMs = null,
                detail = "Serverseitiger Sync unter /v1/integrations/notion/sync vorbereitet; Token & Root-Page-ID fehlen.",
                checkedAt = checkedAt
            ),
            ConnectionProbeResult(
                id = "ea_api",
                serviceName = "EA Account API",
                target = "Offizielle autorisierte API",
                state = ProbeState.NOT_PROVEN,
                httpCode = null,
                latencyMs = null,
                detail = "Keine Passwort-Erfassung. Fallback: manueller Import, Screenshot-KI, Video-Metadaten.",
                checkedAt = checkedAt
            )
        )
    }

    private suspend fun checkDrivePrivacy(checkedAt: String): ConnectionProbeResult = withContext(Dispatchers.IO) {
        val url = "https://drive.google.com/drive/folders/$DRIVE_FOLDER_ID"
        val start = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "TACTIX-AI-Android-E03")
            }
            val code = conn.responseCode
            val latency = System.currentTimeMillis() - start
            val location = conn.getHeaderField("Location").orEmpty()
            val isPrivateRedirect = code in 301..303 && location.contains("accounts.google.com")
            if (isPrivateRedirect || code == 401 || code == 403) {
                ConnectionProbeResult(
                    id = "drive",
                    serviceName = "Google Drive (privat)",
                    target = "Ordner: $DRIVE_FOLDER_ID",
                    state = ProbeState.PENDING,
                    httpCode = code,
                    latencyMs = latency,
                    detail = "Privat bestätigt (Login-Redirect). Auth-Zugriff nur über Server /v1/integrations/drive/evidence.",
                    checkedAt = checkedAt
                )
            } else {
                ConnectionProbeResult(
                    id = "drive",
                    serviceName = "Google Drive (privat)",
                    target = "Ordner: $DRIVE_FOLDER_ID",
                    state = ProbeState.NOT_PROVEN,
                    httpCode = code,
                    latencyMs = latency,
                    detail = "HTTP $code — Berechtigungsstatus prüfen; keine Server-OAuth-Credentials im APK.",
                    checkedAt = checkedAt
                )
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            ConnectionProbeResult(
                id = "drive",
                serviceName = "Google Drive (privat)",
                target = "Ordner: $DRIVE_FOLDER_ID",
                state = ProbeState.PENDING,
                httpCode = null,
                latencyMs = latency,
                detail = "Offline/Fehler (${e.javaClass.simpleName}); Ordner nur über Server-Backend erreichbar.",
                checkedAt = checkedAt
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun checkFirebaseLocal(context: Context, checkedAt: String): ConnectionProbeResult {
        val apps = FirebaseApp.getApps(context)
        val siteKey = runCatching { context.getString(R.string.recaptcha_site_key) }.getOrNull().orEmpty()
        return if (apps.isNotEmpty() && siteKey.isNotBlank()) {
            ConnectionProbeResult(
                id = "firebase_ai",
                serviceName = "Firebase AI Logic + App Check",
                target = apps.first().options.projectId ?: "aifinancial-500208",
                state = ProbeState.CONFIGURED,
                httpCode = null,
                latencyMs = 0L,
                detail = "FirebaseApp aktiv, reCAPTCHA-Key vorhanden, kein Client-GEMINI_API_KEY.",
                checkedAt = checkedAt
            )
        } else {
            ConnectionProbeResult(
                id = "firebase_ai",
                serviceName = "Firebase AI Logic + App Check",
                target = "aifinancial-500208",
                state = ProbeState.PENDING,
                httpCode = null,
                latencyMs = null,
                detail = "FirebaseApp oder App-Check-Konfiguration nicht vollständig initialisiert.",
                checkedAt = checkedAt
            )
        }
    }

    private fun checkFirestoreLocal(context: Context, checkedAt: String): ConnectionProbeResult {
        val dbId = runCatching { context.getString(R.string.firestore_database_id) }.getOrNull().orEmpty()
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        return if (dbId.isNotBlank()) {
            ConnectionProbeResult(
                id = "firestore",
                serviceName = "Firebase Firestore (isoliert)",
                target = dbId.take(28) + "…",
                state = if (user != null) ProbeState.REACHABLE else ProbeState.CONFIGURED,
                httpCode = null,
                latencyMs = 0L,
                detail = if (user != null) "Google-Sitzung aktiv (${user.email}); Cloud-Sync entsperrt."
                else "Dedizierte DB + Zero-Trust-Regeln bereit; wartet auf Google Sign-In.",
                checkedAt = checkedAt
            )
        } else {
            ConnectionProbeResult(
                id = "firestore",
                serviceName = "Firebase Firestore (isoliert)",
                target = "unbekannt",
                state = ProbeState.NOT_PROVEN,
                httpCode = null,
                latencyMs = null,
                detail = "firestore_database_id fehlt in Ressourcen.",
                checkedAt = checkedAt
            )
        }
    }

    private suspend fun probeHttp(
        id: String,
        name: String,
        target: String,
        urlString: String,
        acceptHeader: String,
        checkedAt: String
    ): ConnectionProbeResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "TACTIX-AI-Android-E02")
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            val latency = System.currentTimeMillis() - start
            val state = when (code) {
                in 200..299 -> ProbeState.REACHABLE
                401, 403 -> ProbeState.PENDING
                404 -> ProbeState.UNREACHABLE
                else -> ProbeState.UNREACHABLE
            }
            val detail = when (code) {
                in 200..299 -> "HTTP $code in ${latency} ms bestätigt."
                401, 403 -> "HTTP $code — Auth/Rate-Limit erforderlich (privat oder gedrosselt)."
                404 -> "HTTP 404 — Endpoint/Repository unter dieser URL nicht gefunden."
                else -> "HTTP $code nach ${latency} ms."
            }
            ConnectionProbeResult(id, name, target, state, code, latency, detail, checkedAt)
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            ConnectionProbeResult(
                id = id,
                serviceName = name,
                target = target,
                state = ProbeState.UNREACHABLE,
                httpCode = null,
                latencyMs = latency,
                detail = "Verbindungsfehler: ${e.javaClass.simpleName} (${e.localizedMessage?.take(80) ?: "keine Details"}).",
                checkedAt = checkedAt
            )
        } finally {
            conn?.disconnect()
        }
    }
}
