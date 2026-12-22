package com.example

import com.example.data.local.DemoSeedData
import com.example.data.model.DataSourceMode
import com.example.data.model.KnowledgeCategory
import com.example.data.model.SyncStateCode
import com.example.data.network.IntegrationGatewayClient
import com.example.data.network.ProbeState
import com.example.ui.CockpitData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun demoDataIsExplicitlyLabeledAndValid() {
        assertTrue(DemoSeedData.players.isNotEmpty())
        assertTrue(DemoSeedData.players.all { it.verificationStatus == "DEMO" })
        assertTrue(DemoSeedData.matches.all { it.verificationStatus == "DEMO" })
        assertTrue(DemoSeedData.marketObservations.all { it.verificationStatus == "DEMO" })
    }

    @Test
    fun effectiveOvrCombinesBaseAndRank() {
        val striker = DemoSeedData.players.first { it.id == "p_lindner_v2" }
        assertEquals(striker.baseOvr + striker.rankLevel, striker.effectiveOvr)
    }

    @Test
    fun formationsHaveElevenSlots() {
        DemoSeedData.formations.forEach { (_, slots) ->
            assertEquals(11, slots.size)
        }
    }

    @Test
    fun orchestraContainsTenAgents() {
        assertEquals(10, DemoSeedData.orchestraAgents.size)
        assertTrue(DemoSeedData.orchestraAgents.any { it.code == "KICK" })
        assertTrue(DemoSeedData.orchestraAgents.any { it.code == "AEGIS" })
    }

    @Test
    fun defaultConsentsKeepTelemetryAndLiveCoachDisabled() {
        assertEquals(false, DemoSeedData.defaultConsents.telemetryEnabled)
        assertEquals(false, DemoSeedData.defaultConsents.liveCoachExperimentalEnabled)
        assertEquals(false, DemoSeedData.defaultConsents.mediaProjectionConsent)
    }

    @Test
    fun offlineAndLiveModesExcludeSyntheticDemoRecords() {
        val demoPlayer = DemoSeedData.players.first()
        val importedPlayer = demoPlayer.copy(id = "p_real_1", verificationStatus = "IMPORTED")
        val manualMatch = DemoSeedData.matches.first().copy(id = "m_real_1", verificationStatus = "MANUAL")

        val offlineCockpit = CockpitData(
            players = listOf(demoPlayer, importedPlayer),
            matches = listOf(DemoSeedData.matches.first(), manualMatch),
            marketObservations = DemoSeedData.marketObservations,
            consents = DemoSeedData.defaultConsents.copy(dataMode = DataSourceMode.OFFLINE.code)
        ).filteredForActiveMode()

        assertEquals(DataSourceMode.OFFLINE, offlineCockpit.activeMode)
        assertEquals(listOf("p_real_1"), offlineCockpit.players.map { it.id })
        assertEquals(listOf("m_real_1"), offlineCockpit.matches.map { it.id })
        assertTrue(offlineCockpit.marketObservations.isEmpty())

        val liveCockpit = offlineCockpit.copy(
            consents = DemoSeedData.defaultConsents.copy(dataMode = DataSourceMode.LIVE.code)
        ).filteredForActiveMode()
        assertEquals(DataSourceMode.LIVE, liveCockpit.activeMode)
        assertEquals(listOf("p_real_1"), liveCockpit.players.map { it.id })
    }

    @Test
    fun demoModePreservesDemoRecords() {
        val demoCockpit = CockpitData(
            players = DemoSeedData.players,
            matches = DemoSeedData.matches,
            marketObservations = DemoSeedData.marketObservations,
            consents = DemoSeedData.defaultConsents.copy(dataMode = DataSourceMode.DEMO.code)
        ).filteredForActiveMode()

        assertEquals(DemoSeedData.players.size, demoCockpit.players.size)
        assertEquals(DemoSeedData.matches.size, demoCockpit.matches.size)
    }

    @Test
    fun e02InfrastructureIdentifiersAndProbeStatesArePresent() {
        val infraText = DemoSeedData.infrastructureItems.joinToString(" ") { "${it.name} ${it.target} ${it.note}" }
        assertTrue(infraText.contains("SvenKulessa/TACTIX-AI"))
        assertTrue(infraText.contains("srv-dcl4fqk0916s73comia0"))
        assertTrue(infraText.contains("1k6JbImsYcgnYzBwjhtdNlETbgbSk258b"))
        assertEquals(5, ProbeState.entries.size)
    }

    @Test
    fun e03KnowledgeSeedCoversAllRequiredCategoriesWithoutFakeSync() {
        val seededCategories = DemoSeedData.knowledgeEntries.map { it.category }.toSet()
        KnowledgeCategory.entries.forEach { cat ->
            assertTrue("Missing category ${cat.code}", seededCategories.contains(cat.code))
        }
        assertTrue(DemoSeedData.knowledgeEntries.none { it.syncState == SyncStateCode.SYNCED.code })
    }

    @Test
    fun e03IntegrationGatewayMapsHttpErrorsHonestly() {
        assertEquals(SyncStateCode.SYNCED, IntegrationGatewayClient.mapHttpStatusToSyncState(200))
        assertEquals(SyncStateCode.SYNCED, IntegrationGatewayClient.mapHttpStatusToSyncState(202))
        assertEquals(SyncStateCode.AUTH_REQUIRED, IntegrationGatewayClient.mapHttpStatusToSyncState(401))
        assertEquals(SyncStateCode.AUTH_REQUIRED, IntegrationGatewayClient.mapHttpStatusToSyncState(403))
        assertEquals(SyncStateCode.BLOCKED, IntegrationGatewayClient.mapHttpStatusToSyncState(404))
        assertEquals(SyncStateCode.BLOCKED, IntegrationGatewayClient.mapHttpStatusToSyncState(501))
        assertEquals(SyncStateCode.ERROR, IntegrationGatewayClient.mapHttpStatusToSyncState(503))
    }

    @Test
    fun e03AtlasHandoffJsonIncludesGovernanceGuardrails() {
        assertTrue(DemoSeedData.atlasHandoffs.isNotEmpty())
        val firstJson = DemoSeedData.atlasHandoffs.first().toStructuredJson()
        assertTrue(firstJson.contains("\"project\": \"FC-MOBILE_27\""))
        assertTrue(firstJson.contains("\"automatic_chat_transport\": \"NOT_PROVEN\""))
        assertTrue(firstJson.contains("\"phase\": \"E03\""))
    }

    @Test
    fun e04ResolveGoogleClientIdFailsClosedWhenConfigMissing() {
        val missingRes = com.example.data.firebase.resolveGoogleClientId(
            resId = 0,
            hasDefaultApp = true,
            readString = { "should-not-be-read" }
        )
        assertEquals(null, missingRes)

        val missingApp = com.example.data.firebase.resolveGoogleClientId(
            resId = 42,
            hasDefaultApp = false,
            readString = { "should-not-be-read" }
        )
        assertEquals(null, missingApp)

        val blankValue = com.example.data.firebase.resolveGoogleClientId(
            resId = 42,
            hasDefaultApp = true,
            readString = { "   " }
        )
        assertEquals(null, blankValue)

        val throwingLookup = com.example.data.firebase.resolveGoogleClientId(
            resId = 42,
            hasDefaultApp = true,
            readString = { throw IllegalStateException("missing resource") }
        )
        assertEquals(null, throwingLookup)
    }

    @Test
    fun e04ResolveGoogleClientIdPreservesValidProductiveValue() {
        val resolved = com.example.data.firebase.resolveGoogleClientId(
            resId = 42,
            hasDefaultApp = true,
            readString = { "  test-configured-value  " }
        )
        assertEquals("test-configured-value", resolved)
    }
}
