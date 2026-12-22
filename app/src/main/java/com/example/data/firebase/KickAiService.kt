package com.example.data.firebase

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ExtractedPlayerDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "KickAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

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

class KickAiService {

    private fun buildTextModel(
        modelId: String,
        thinking: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelId,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = thinking
            }
            maxOutputTokens = 2048
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private val fastFallbackModelCache = mutableMapOf<TactixCoachPersona, GenerativeModel>()

    private fun getFallbackModel(persona: TactixCoachPersona): GenerativeModel =
        fastFallbackModelCache.getOrPut(persona) {
            buildTextModel(
                modelId = "gemini-3.5-flash-lite",
                thinking = ThinkingLevel.MINIMAL,
                systemInstructionText = persona.systemPrompt
            )
        }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun streamChatTurn(
        history: List<Content>,
        userMessage: String,
        selectedModel: TactixAiModel,
        persona: TactixCoachPersona,
        onChunk: (String) -> Unit
    ): Pair<String, String> {
        val primary = buildTextModel(selectedModel.modelId, selectedModel.thinkingLevel, persona.systemPrompt)
        val fallback = getFallbackModel(persona)

        return try {
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                executeChatStream(primary, history, userMessage, onChunk)
            }
            text to selectedModel.modelId
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ${selectedModel.modelId} timed out; failing over to flash-lite", e)
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                executeChatStream(fallback, history, userMessage, onChunk)
            }
            text to "gemini-3.5-flash-lite (Failover)"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e) || selectedModel == TactixAiModel.FAST_LITE) {
                throw e
            }
            Log.w(TAG, "Primary model ${selectedModel.modelId} transient error; failing over to flash-lite", e)
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                executeChatStream(fallback, history, userMessage, onChunk)
            }
            text to "gemini-3.5-flash-lite (Failover)"
        }
    }

    private suspend fun executeChatStream(
        model: GenerativeModel,
        history: List<Content>,
        userMessage: String,
        onChunk: (String) -> Unit
    ): String {
        val chat = model.startChat(history = history)
        val sb = StringBuilder()
        chat.sendMessageStream(userMessage).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
                onChunk(sb.toString())
            }
        }
        return sb.toString()
    }

    suspend fun generateQuickLowLatencyTip(
        contextPrompt: String,
        onChunk: (String) -> Unit
    ): String {
        val fastModel = getFallbackModel(TactixCoachPersona.KICK)
        return withTimeout(PRIMARY_TIMEOUT_MS) {
            val sb = StringBuilder()
            fastModel.generateContentStream(contextPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun analyzeScreenshotMultimodal(
        bitmap: Bitmap,
        promptText: String
    ): String {
        val primary = buildTextModel(
            modelId = "gemini-4-hydrogen",
            thinking = ThinkingLevel.LOW,
            systemInstructionText = TactixCoachPersona.VISION.systemPrompt
        )
        val fallback = getFallbackModel(TactixCoachPersona.VISION)
        val requestContent = content {
            image(bitmap)
            text(promptText)
        }
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primary.generateContent(requestContent).text.orEmpty()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallback.generateContent(requestContent).text.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallback.generateContent(requestContent).text.orEmpty()
            }
        }
    }

    suspend fun extractPlayerFromScreenshot(bitmap: Bitmap): ExtractedPlayerDraft {
        val playerSchema = Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Sichtbarer Spielername oder 'Unbekannt'"),
                "primaryPosition" to Schema.string(description = "Positionskürzel z.B. ST, LF, RF, ZM, ZDM, IV, LV, RV, TW"),
                "baseOvr" to Schema.integer(description = "Basis-OVR Zahl (50-140)"),
                "rankLevel" to Schema.integer(description = "Rang-Stufe (0-5)"),
                "programEvent" to Schema.string(description = "Kartenevent/Programm oder 'Screenshot'"),
                "pace" to Schema.integer(description = "Tempo/PAC Wert"),
                "shooting" to Schema.integer(description = "Schuss/SHO Wert"),
                "passing" to Schema.integer(description = "Pass/PAS Wert"),
                "dribbling" to Schema.integer(description = "Dribbling/DRI Wert"),
                "defending" to Schema.integer(description = "Defensiv/DEF Wert"),
                "physical" to Schema.integer(description = "Physis/PHY Wert"),
                "confidence" to Schema.double(description = "Erkennungssicherheit 0.0 bis 1.0"),
                "notes" to Schema.string(description = "Kurzer Hinweis zu unlesbaren/unsicheren Feldern auf Deutsch")
            )
        )

        fun buildExtractionModel(modelId: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = playerSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text("Extrahiere FC-Mobile Spielerkarten-Werte aus dem Bild als JSON. Erfinde keine unlesbaren Werte; markiere Unsicherheit im Feld 'notes' und senke 'confidence'.")
            }
        )

        val request = content {
            image(bitmap)
            text("Extrahiere diese Spielerkarte strukturiert als JSON.")
        }

        val jsonText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                buildExtractionModel("gemini-4-hydrogen", ThinkingLevel.LOW)
                    .generateContentStream(request)
                    .collect { sb.append(it.text.orEmpty()) }
                sb.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                buildExtractionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
                    .generateContentStream(request)
                    .collect { sb.append(it.text.orEmpty()) }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val sb = StringBuilder()
                buildExtractionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
                    .generateContentStream(request)
                    .collect { sb.append(it.text.orEmpty()) }
                sb.toString()
            }
        }

        val obj = JSONObject(jsonText)
        return ExtractedPlayerDraft(
            name = obj.optString("name", "Unbekannt"),
            primaryPosition = obj.optString("primaryPosition", "ST"),
            baseOvr = obj.optInt("baseOvr", 100).coerceIn(50, 140),
            rankLevel = obj.optInt("rankLevel", 0).coerceIn(0, 5),
            programEvent = obj.optString("programEvent", "Screenshot"),
            pace = obj.optInt("pace", 80).coerceIn(40, 160),
            shooting = obj.optInt("shooting", 80).coerceIn(40, 160),
            passing = obj.optInt("passing", 80).coerceIn(40, 160),
            dribbling = obj.optInt("dribbling", 80).coerceIn(40, 160),
            defending = obj.optInt("defending", 60).coerceIn(40, 160),
            physical = obj.optInt("physical", 75).coerceIn(40, 160),
            confidence = obj.optDouble("confidence", 0.6).toFloat().coerceIn(0f, 1f),
            notes = obj.optString("notes", "Bitte Werte vor dem Speichern prüfen.")
        )
    }

    suspend fun generateTacticsVisual(
        promptText: String,
        resolution: TactixImageResolution,
        aspectRatio: AspectRatio = AspectRatio.LANDSCAPE_16x9
    ): Bitmap? {
        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-3",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio)
                    .setImageSize(resolution.sdkSize)
                    .build()
            }
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(promptText)
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }
}
