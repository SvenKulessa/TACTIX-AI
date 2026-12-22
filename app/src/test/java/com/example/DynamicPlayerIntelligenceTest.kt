package com.example

import com.example.data.analytics.DynamicPlayerIntelligence
import com.example.data.local.DemoSeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicPlayerIntelligenceTest {

    @Test
    fun missingObservationsReturnNullNeverFakeMetrics() {
        assertNull(DynamicPlayerIntelligence.computeEwmaForm(emptyList()))
        assertNull(DynamicPlayerIntelligence.computeBayesianEstimate(emptyList(), priorMean = 75.0))
        assertNull(DynamicPlayerIntelligence.computeMatchupPressureIndicator(emptyList()))
        assertNull(DynamicPlayerIntelligence.computeChemistryNetwork(emptyList()))
        assertNull(DynamicPlayerIntelligence.computeChemistryNetwork(listOf(DemoSeedData.players.first())))
    }

    @Test
    fun ewmaPrioritizesRecentForm() {
        val improving = DynamicPlayerIntelligence.computeEwmaForm(listOf(60.0, 65.0, 75.0, 88.0), alpha = 0.4)
        assertNotNull(improving)
        assertTrue(improving!! > 72.0)
        assertTrue(improving < 88.0)
    }

    @Test
    fun bayesianShrinkagePullsSmallSampleTowardPriorAndBoundsInterval() {
        val small = DynamicPlayerIntelligence.computeBayesianEstimate(listOf(95.0), priorMean = 75.0, priorStrength = 3.0)
        assertNotNull(small)
        // (3*75 + 95) / 4 = 80.0
        assertEquals(80.0, small!!.mean, 0.01)
        assertTrue(small.lower90 < small.mean)
        assertTrue(small.upper90 > small.mean)
        assertTrue(small.lower90 >= 0.0 && small.upper90 <= 100.0)
        assertTrue(small.effectivePriorWeight > 0.5)
    }

    @Test
    fun freshnessWeightDecaysWithAge() {
        val now = DynamicPlayerIntelligence.freshnessWeight(0.0)
        val twoWeeks = DynamicPlayerIntelligence.freshnessWeight(14.0, halfLifeDays = 14.0)
        val old = DynamicPlayerIntelligence.freshnessWeight(60.0, halfLifeDays = 14.0)
        assertEquals(1.0, now, 0.001)
        assertEquals(0.5, twoWeeks, 0.01)
        assertTrue(old < twoWeeks && old >= 0.05)
    }

    @Test
    fun matchupPressureIndicatorUsesObservableMetricsOnly() {
        val indicator = DynamicPlayerIntelligence.computeMatchupPressureIndicator(DemoSeedData.matches)
        assertNotNull(indicator)
        assertTrue(indicator!!.score0to100 in 0.0..100.0)
        assertTrue(indicator.statusLabel in setOf("NIEDRIG", "MODERAT", "HOCH"))
        assertTrue(indicator.evidenceSummaryDe.contains("EXPERIMENTELLER PROXY"))
    }

    @Test
    fun chemistryNetworkDoesNotMutateBasePlayerCards() {
        val squadBefore = DemoSeedData.players.filter { it.isInSquad }
        val ovrsBefore = squadBefore.map { it.id to it.baseOvr }

        val chemistry = DynamicPlayerIntelligence.computeChemistryNetwork(squadBefore)
        assertNotNull(chemistry)
        assertTrue(chemistry!!.edgeCount > 0)
        assertTrue(chemistry.scorePct in 0.0..100.0)

        val ovrsAfter = squadBefore.map { it.id to it.baseOvr }
        assertEquals(ovrsBefore, ovrsAfter)
    }
}
