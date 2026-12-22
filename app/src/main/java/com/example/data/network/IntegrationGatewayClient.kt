package com.example.data.network

import com.example.data.model.SyncStateCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackendSyncResult(
    val syncState: SyncStateCode,
    val httpCode: Int?,
    val latencyMs: Long,
    val detail: String,
    val checkedAt: String
)

/**
 * Authentifizierter HTTP-Client für den Render-Backend-Gateway (OpenAPI 0.3.0-e03).
 * Enthält KEINE API-Keys, Notion-Tokens oder Drive-Credentials im Client.
 * Meldet ehrliche Fehlerzustände (AUTH_REQUIRED, BLOCKED, ERROR) — niemals Fake-Erfolg.
 */
object IntegrationGatewayClient {
    const val DEFAULT_BASE_URL = "https://fc-mobile-27.onrender.com"
    const val DRIVE_FOLDER_ID = "1k6JbImsYcgnYzBwjhtdNlETbgbSk258b"

    fun mapHttpStatusToSyncState(code: Int): SyncStateCode = when (code) {
        in 200..299 -> SyncStateCode.SYNCED
        401, 403 -> SyncStateCode.AUTH_REQUIRED
        404, 501 -> SyncStateCode.BLOCKED
        else -> SyncStateCode.ERROR
    }

    suspend fun probeBackendStatus(
        baseUrl: String = DEFAULT_BASE_URL,
        bearerToken: String? = null
    ): BackendSyncResult = requestEndpoint(
        urlString = "$baseUrl/v1/status",
        method = "GET",
        bearerToken = bearerToken
    )

    suspend fun triggerNotionSync(
        entriesCount: Int,
        baseUrl: String = DEFAULT_BASE_URL,
        bearerToken: String? = null
    ): BackendSyncResult = requestEndpoint(
        urlString = "$baseUrl/v1/integrations/notion/sync",
        method = "POST",
        bearerToken = bearerToken,
        jsonBody = """{"entries_count":$entriesCount,"preserve_manual_edits":true}"""
    )

    suspend fun checkDriveFolderAccess(
        baseUrl: String = DEFAULT_BASE_URL,
        bearerToken: String? = null
    ): BackendSyncResult = requestEndpoint(
        urlString = "$baseUrl/v1/drive/folders/$DRIVE_FOLDER_ID/items",
        method = "GET",
        bearerToken = bearerToken
    )

    private suspend fun requestEndpoint(
        urlString: String,
        method: String,
        bearerToken: String?,
        jsonBody: String? = null
    ): BackendSyncResult = withContext(Dispatchers.IO) {
        val checkedAt = SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date())
        val start = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        try {
            val parsed = URL(urlString)
            require(parsed.protocol == "https" && parsed.host == "fc-mobile-27.onrender.com" && parsed.userInfo == null && (parsed.port == -1 || parsed.port == 443)) { "Nur HTTPS-Endpunkte erlaubt." }
            conn = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = 5000
                readTimeout = 6000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "TACTIX-AI-Android-E03")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val latency = System.currentTimeMillis() - start
            val state = if (parsed.path == "/v1/status" && code in 200..299) SyncStateCode.BLOCKED else mapHttpStatusToSyncState(code)
            val detail = when (state) {
                SyncStateCode.SYNCED -> "HTTP $code in ${latency} ms bestätigt."
                SyncStateCode.AUTH_REQUIRED -> "HTTP $code — Authentifizierung auf dem Server erforderlich (kein Client-Secret)."
                SyncStateCode.BLOCKED -> "HTTP $code — Integrationen nicht verifiziert oder nicht implementiert."
                else -> "HTTP $code nach ${latency} ms."
            }
            BackendSyncResult(state, code, latency, detail, checkedAt)
        } catch (_: SocketTimeoutException) {
            val latency = System.currentTimeMillis() - start
            BackendSyncResult(
                syncState = SyncStateCode.ERROR,
                httpCode = null,
                latencyMs = latency,
                detail = "Zeitüberschreitung nach ${latency} ms — Render-Backend antwortet aktuell nicht.",
                checkedAt = checkedAt
            )
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            BackendSyncResult(
                syncState = SyncStateCode.ERROR,
                httpCode = null,
                latencyMs = latency,
                detail = "Verbindungsfehler: ${e.javaClass.simpleName} (${e.localizedMessage?.take(80) ?: "unbekannt"}).",
                checkedAt = checkedAt
            )
        } finally {
            conn?.disconnect()
        }
    }
}
