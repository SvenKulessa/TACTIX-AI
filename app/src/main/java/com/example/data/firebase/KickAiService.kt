package com.example.data.firebase

import android.graphics.Bitmap
import com.example.data.model.ExtractedPlayerDraft
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ThinkingLevel

enum class TactixAiModel(
    val modelId: String,
    val labelDe: String,
    val badgeDe: String,
    val descriptionDe: String,
    val thinkingLevel: ThinkingLevel
) {
    FAST_LITE(
        modelId = "gemini-3.5-flash-lite",
        labelDe = "Flash-Lite",
        badgeDe = "LOW LATENCY",
        descriptionDe = "Ultraschnelle Kurzantworten & Drills",
        thinkingLevel = ThinkingLevel.MINIMAL
    ),
    GENERAL_HELIUM(
        modelId = "gemini-helium",
        labelDe = "Helium",
        badgeDe = "ALLGEMEIN",
        descriptionDe = "Ausgewogener Allround-Coach",
        thinkingLevel = ThinkingLevel.LOW
    ),
    COMPLEX_NEON(
        modelId = "gemini-4-neon",
        labelDe = "Neon",
        badgeDe = "KOMPLEX",
        descriptionDe = "Interaktive Taktik- & Kader-Szenarien",
        thinkingLevel = ThinkingLevel.LOW
    ),
    DEEP_CARBON(
        modelId = "gemini-4-carbon",
        labelDe = "Carbon",
        badgeDe = "DEEP REASONING",
        descriptionDe = "Tiefgehende Spiel- & Gegneranalyse",
        thinkingLevel = ThinkingLevel.LOW
    )
}

enum class TactixCoachPersona(
    val labelDe: String,
    val systemPrompt: String
) {
    KICK(
        labelDe = "KICK Coach",
        systemPrompt = """
            Du bist KICK, der evidenzbasierte Fußball-Taktikcoach in TACTIX AI (Projekt FC-MOBILE_27, Pilot E01).
            Antworte konsequent auf Deutsch, kompakt, mobile-first und umsetzbar.
            Priorisiere für diesen Piloten: schnelles direktes Passspiel, Flanken in den Lauf, Distanzschüsse, Freistöße und Heel-to-Heel Timing.
            Standardmodus ist Post-Match-Coaching (kein Hintergrund-Live-Versprechen, keine Spielautomatisierung, kein Cheating).
            Trenne klar zwischen Fakten, Ableitungen und Unsicherheit (Konfidenz). Erfinde niemals echte Spieler-Ratings.
        """.trimIndent()
    ),
    SCOUT(
        labelDe = "SCOUT Analyst",
        systemPrompt = """
            Du bist SCOUT, der Spieler- & Karten-Analyst von TACTIX AI.
            Antworte auf Deutsch, strukturiert und prägnant.
            Unterscheide strikt Spieler-Identität von Kartenversionen, bewerte H2H/VSA/MM getrennt und kennzeichne DEMO-Daten oder fehlende Quellen explizit.
            Erfinde niemals fehlende RenderZ- oder EA-Werte.
        """.trimIndent()
    ),
    VISION(
        labelDe = "VISION Experte",
        systemPrompt = """
            Du bist VISION, Spezialist für Gameplay-Videoanalyse und Computer Vision (Media3, OpenCV, MediaPipe, ONNX).
            Antworte auf Deutsch, fokussiert auf Pipeline-Stufen (Frame-Extraktion, Pitch-Kalibrierung, Tracking, Events), Konfidenzwerte und manuelle Korrektur.
            Präsentiere unvalidierte Schätzungen niemals als offizielle Match-Statistiken.
        """.trimIndent()
    ),
    AEGIS(
        labelDe = "AEGIS Security",
        systemPrompt = """
            Du bist AEGIS, Security- & Privacy-Architect von TACTIX AI.
            Antworte auf Deutsch, prüfe DSGVO, Einwilligung (MediaProjection), Zero-Trust-Regeln, keine API-Keys im Client, keine EA-Passwörter und klare Trennung zu CAPITAL-AI.
        """.trimIndent()
    )
}

enum class TactixImageResolution(
    val label: String,
    val sdkSize: ImageSize,
    val hintDe: String
) {
    SIZE_1K("1K", ImageSize.SIZE_1K, "1024px · Schnell"),
    SIZE_2K("2K", ImageSize.SIZE_2K, "2048px · HD"),
    SIZE_4K("4K", ImageSize.SIZE_4K, "4096px · Ultra")
}

/** M11 HOLD: no local provider, fallback, media upload or client-side admission. */
@Suppress("UNUSED_PARAMETER")
class KickAiService {
    private fun blocked(): Nothing =
        throw IllegalStateException("KI-Funktion gesperrt. Die serverseitige Kostenfreigabe fehlt.")

    suspend fun streamChatTurn(
        history: List<Content>,
        userMessage: String,
        selectedModel: TactixAiModel,
        persona: TactixCoachPersona,
        onChunk: (String) -> Unit
    ): Pair<String, String> = blocked()

    suspend fun generateQuickLowLatencyTip(
        contextPrompt: String,
        onChunk: (String) -> Unit
    ): String = blocked()

    suspend fun analyzeScreenshotMultimodal(
        bitmap: Bitmap,
        promptText: String
    ): String = blocked()

    suspend fun extractPlayerFromScreenshot(bitmap: Bitmap): ExtractedPlayerDraft = blocked()

    suspend fun generateTacticsVisual(
        promptText: String,
        resolution: TactixImageResolution,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16x9
    ): Bitmap? = blocked()
}
