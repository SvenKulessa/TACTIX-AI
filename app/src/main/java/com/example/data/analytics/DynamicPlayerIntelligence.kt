package com.example.data.analytics

import com.example.data.model.MatchEntity
import com.example.data.model.PlayerCardEntity
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Externe Leistungsanalyse (E08 — Universe 7 Soccer).
 * - Unveränderliche EA-Basisattribute: keine Schreibzugriffe auf PlayerCardEntity-Werte.
 * - Keine erfundenen Live-Metriken: fehlende Beobachtungen liefern null.
 * - Keine psychologischen/mentalen Rückschlüsse: matchup_pressure_indicator nutzt ausschließlich beobachtbare Match-Ereignisse.
 */
data class BayesianEstimate(
    val mean: Double,
    val lower90: Double,
    val upper90: Double,
    val sampleSize: Int,
    val effectivePriorWeight: Double,
    val uncertaintyNoteDe: String
)

data class MatchupPressureIndicator(
    val score0to100: Double,
    val statusLabel: String,
    val sampleSize: Int,
    val evidenceSummaryDe: String
)

data class ChemistryEdge(
    val fromPlayerId: String,
    val toPlayerId: String,
    val strength: Double
)

data class ChemistryNetworkSummary(
    val scorePct: Double,
    val activePlayers: Int,
    val edgeCount: Int,
    val edges: List<ChemistryEdge>,
    val noteDe: String
)

object DynamicPlayerIntelligence {

    /** Exponentiell gewichteter gleitender Durchschnitt (EWMA). Liefert null bei leerer Liste. */
    fun computeEwmaForm(valuesChronological: List<Double>, alpha: Double = 0.35): Double? {
        if (valuesChronological.isEmpty()) return null
        val a = alpha.coerceIn(0.05, 0.95)
        var ema = valuesChronological.first()
        for (i in 1 until valuesChronological.size) {
            ema = a * valuesChronological[i] + (1.0 - a) * ema
        }
        return ema
    }

    /** Quellen-Aktualitätsgewicht über exponentiellen Zerfall. */
    fun freshnessWeight(ageDays: Double, halfLifeDays: Double = 14.0): Double {
        if (ageDays < 0.0) return 1.0
        val hl = halfLifeDays.coerceAtLeast(1.0)
        return exp(-0.693147 * ageDays / hl).coerceIn(0.05, 1.0)
    }

    /**
     * Bayesian Shrinkage mit 90%-Unsicherheitsintervall (z = 1.645).
     * Zieht kleine Stichproben ehrlich in Richtung Prior und liefert null bei 0 Beobachtungen.
     */
    fun computeBayesianEstimate(
        observations: List<Double>,
        priorMean: Double,
        priorStrength: Double = 3.0,
        clampMin: Double = 0.0,
        clampMax: Double = 100.0
    ): BayesianEstimate? {
        if (observations.isEmpty()) return null
        val n = observations.size
        val k = priorStrength.coerceAtLeast(0.5)
        val sumObs = observations.sum()
        val posteriorMean = (k * priorMean + sumObs) / (k + n)

        val sampleVar = if (n >= 2) {
            observations.sumOf { (it - (sumObs / n)) * (it - (sumObs / n)) } / (n - 1)
        } else {
            // Konservative Mindeststreuung bei Einzelbeobachtung
            ((clampMax - clampMin) * 0.12).let { it * it }
        }
        val effectiveVar = ((k * ((clampMax - clampMin) * 0.10).let { it * it }) + (n * sampleVar)) / (k + n)
        val se = sqrt(effectiveVar / (k + n))
        val margin = 1.645 * se

        val clampedMean = posteriorMean.coerceIn(clampMin, clampMax)
        val lower = (clampedMean - margin).coerceIn(clampMin, clampMax)
        val upper = (clampedMean + margin).coerceIn(clampMin, clampMax)
        val note = if (n < 3) "Kleine Stichprobe (n=$n) — starke Prior-Glättung aktiv."
        else "n=$n Beobachtungen · 90%-Intervall nach Bayesian Shrinkage."

        return BayesianEstimate(
            mean = clampedMean,
            lower90 = lower,
            upper90 = upper,
            sampleSize = n,
            effectivePriorWeight = k / (k + n),
            uncertaintyNoteDe = note
        )
    }

    /**
     * Experimenteller Proxy: matchup_pressure_indicator (umbenannt aus opponent_fear).
     * Basiert ausschließlich auf beobachtbaren Match-Metriken (Gegentore, Defensivfehler, Ballbesitzdefizit).
     */
    fun computeMatchupPressureIndicator(matches: List<MatchEntity>): MatchupPressureIndicator? {
        if (matches.isEmpty()) return null
        val pressureValues = matches.map { m ->
            val concededPressure = (m.goalsAgainst * 18.0).coerceAtMost(45.0)
            val errorPressure = (m.defensiveErrors * 10.0).coerceAtMost(35.0)
            val possessionDeficit = ((50 - m.possessionPct).coerceAtLeast(0) * 0.8).coerceAtMost(20.0)
            (concededPressure + errorPressure + possessionDeficit).coerceIn(0.0, 100.0)
        }
        val ewma = computeEwmaForm(pressureValues, alpha = 0.40) ?: return null
        val status = when {
            ewma < 30.0 -> "NIEDRIG"
            ewma < 60.0 -> "MODERAT"
            else -> "HOCH"
        }
        return MatchupPressureIndicator(
            score0to100 = ewma,
            statusLabel = status,
            sampleSize = matches.size,
            evidenceSummaryDe = "Nur beobachtbare Werte (Gegentore, Abwehrfehler, Ballbesitz-Defizit) · EXPERIMENTELLER PROXY."
        )
    }

    /** Graphbasiertes Teamchemie-Netzwerk aus der aktiven Startelf (unveränderliche Basiskarten). */
    fun computeChemistryNetwork(squadPlayers: List<PlayerCardEntity>): ChemistryNetworkSummary? {
        if (squadPlayers.size < 2) return null
        val ordered = squadPlayers.sortedBy { it.squadSlotIndex }
        val edges = mutableListOf<ChemistryEdge>()
        var totalWeight = 0.0
        for (i in ordered.indices) {
            for (j in i + 1 until ordered.size) {
                val a = ordered[i]
                val b = ordered[j]
                val slotDist = kotlin.math.abs(a.squadSlotIndex - b.squadSlotIndex)
                if (slotDist <= 2) {
                    val sameProgram = if (a.programEvent == b.programEvent && a.programEvent.isNotBlank()) 0.25 else 0.0
                    val ovrSynergy = (1.0 - kotlin.math.abs(a.effectiveOvr - b.effectiveOvr) / 25.0).coerceIn(0.3, 1.0)
                    val strength = (0.55 * ovrSynergy + 0.20 + sameProgram).coerceIn(0.2, 1.0)
                    edges.add(ChemistryEdge(a.id, b.id, strength))
                    totalWeight += strength
                }
            }
        }
        if (edges.isEmpty()) return null
        val scorePct = ((totalWeight / edges.size) * 100.0).coerceIn(0.0, 100.0)
        return ChemistryNetworkSummary(
            scorePct = scorePct,
            activePlayers = ordered.size,
            edgeCount = edges.size,
            edges = edges,
            noteDe = "Graph-Kanten aus Nachbar-Slots, OVR-Balance & identischem Programm-Event (externe Modell-Schätzung)."
        )
    }
}
