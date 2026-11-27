package com.example

import com.example.data.accounts.AccountConnectionsManager
import com.example.data.accounts.ConnectedAccountsState
import com.example.data.accounts.CustomConnectedAccount
import com.example.data.model.CharacterTaskType
import com.example.data.model.CommunityMilestoneNotification
import com.example.data.model.RegenerativeCommunityModule
import com.example.media.SunoLinkParser
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.CharacterPose
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.UiAnchorZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CharacterSystemTest {

    @Test
    fun characterTasksAreSimplifiedToOnlyThreeCoreFunctions() {
        val modes = CharacterTaskType.entries
        assertEquals(3, modes.size)
        assertEquals(
            listOf(
                CharacterTaskType.ADD_SUNO_SONGS,
                CharacterTaskType.CREATE_CUSTOM_PHOTOS,
                CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER
            ),
            modes
        )

        val module = RegenerativeCommunityModule(
            id = "regen_test_1",
            stepNumber = 1,
            leadCharacterId = HotSpringsTownCast.silasCreekmore.id,
            leadCharacterName = HotSpringsTownCast.silasCreekmore.displayName,
            collaboratorNames = listOf("Rain Cloud", "Charz"),
            pillarCategory = "Electroculture & Copper",
            title = "Christofleau Copper Spiral & 432Hz Cymatic Basin",
            blueprintSummary = "Tests spiral bare copper atmospheric collectors alongside 432Hz water resonance.",
            oldKnowledgeRoot = "Justin Christofleau atmospheric antennas paired with modern voltage logging",
            materialsAndCopperSpecs = "10-AWG bare copper Fibonacci spiral + zinc plate",
            frequencyAndEnergyMetrics = "432Hz cymatic basin + 1.8V earth potential",
            sovereignLivingSteps = listOf("Wind clockwise copper coil", "Measure mV differential"),
            ecosystemSynergy = "Feeds structured spring water to electroculture swales.",
            spokenPorchUpdate = "Copper spiral milestone logged!",
            communityMilestoneMessage = "Milestone #1 reached: Copper spiral & 432Hz basin active!",
            gestureHeadline = "calibrates copper coil",
            visualPhotoPrompt = "Copper electroculture spiral in pine homestead"
        )
        assertEquals("Silas", module.leadCharacterName)
        assertEquals(1, module.stepNumber)
        assertTrue(module.materialsAndCopperSpecs.contains("copper", ignoreCase = true))
        assertTrue(module.frequencyAndEnergyMetrics.contains("432Hz"))

        val notif = CommunityMilestoneNotification(
            id = "cmsg_test_1",
            characterId = module.leadCharacterId,
            characterName = module.leadCharacterName,
            characterRoleBadge = "Quartz Tinker",
            milestoneTitle = "Milestone #1: ${module.title}",
            experimentDomain = module.pillarCategory,
            communityMessage = module.communityMilestoneMessage,
            copperAndFrequencySpec = module.materialsAndCopperSpecs,
            linkedModuleId = module.id,
            stepNumber = module.stepNumber
        )
        assertFalse(notif.isRead)
        assertTrue(notif.communityMessage.contains("432Hz"))
    }

    @Test
    fun rainCloudZeusAndCharzSpecsAndHotSpringsCastAreConfigured() {
        val rain = HotSpringsTownCast.rainCloud
        val zeus = HotSpringsTownCast.zeus
        val dj = HotSpringsTownCast.djShortleaf
        val charz = HotSpringsTownCast.charz

        assertTrue(rain.physicalSpecSummary.contains("5'7\""))
        assertTrue(rain.physicalSpecSummary.contains("100 lbs"))
        assertTrue(rain.physicalSpecSummary.contains("Size 9"))

        assertTrue(zeus.physicalSpecSummary.contains("60 lbs"))
        assertTrue(zeus.physicalSpecSummary.contains("LG"))
        assertTrue(zeus.physicalSpecSummary.contains("med-lg paws"))

        assertTrue(charz.physicalSpecSummary.contains("Shirt M"))
        assertTrue(charz.physicalSpecSummary.contains("Pants 34"))
        assertTrue(
            charz.communityContext.contains("politics", ignoreCase = true) &&
                charz.communityContext.contains("freedom", ignoreCase = true)
        )
        assertTrue(charz.communityContext.contains("jam", ignoreCase = true))

        assertTrue(dj.hometownRole.contains("Hot Springs"))
        assertEquals(6, HotSpringsTownCast.communityPool.size)
    }

    @Test
    fun rollRandomTownCrewAlwaysKeepsRainCloudAndZeusAndAddsNeighbors() {
        val rolled = HotSpringsTownCast.rollRandomTownCrew(
            includeDj = true,
            randomNeighborCount = 2,
            random = Random(42)
        )

        val ids = rolled.map { it.profile.id }
        assertTrue(ids.contains("rain_cloud"))
        assertTrue(ids.contains("zeus"))
        assertTrue(ids.contains("dj_shortleaf"))
        assertEquals(5, rolled.size)
        assertTrue(rolled.all { it.xFraction in 0.04f..0.94f })
    }

    @Test
    fun directCrewTowardUiZoneRepositionsCharactersAndUpdatesWorkspaceMood() {
        val initial = HotSpringsTownCast.buildInitialStageCast()
        val directed = HotSpringsTownCast.directCrewTowardUiZone(
            currentCast = initial,
            zone = UiAnchorZone.COMMUNITY_FORUM,
            djGrooveActive = false
        )

        val rainInst = directed.first { it.profile.id == "rain_cloud" }
        val zeusInst = directed.first { it.profile.id == "zeus" }

        assertEquals(CharacterPose.POINTING_AT_UI, rainInst.pose)
        assertEquals(CharacterPose.POINTING_AT_UI, zeusInst.pose)
        assertEquals(CharacterMood.HAPPY, rainInst.mood)
        assertEquals(UiAnchorZone.COMMUNITY_FORUM.zoneTitle, rainInst.targetUiLabel)
    }

    @Test
    fun everyCharacterProvidesTooltipNameCommunityRoleAndContext() {
        val all = HotSpringsTownCast.allCharacters
        assertEquals(8, all.size)
        all.forEach { profile ->
            assertTrue("Display name blank for ${profile.id}", profile.displayName.isNotBlank())
            assertTrue("Community role blank for ${profile.id}", profile.hometownRole.isNotBlank())
            assertTrue("Community context blank for ${profile.id}", profile.communityContext.isNotBlank())
        }
    }

    @Test
    fun applySingleCharacterMoodBringsCharzOntoStageWithGroovingOrTaskMood() {
        val base = HotSpringsTownCast.buildInitialStageCast()
        val updated = HotSpringsTownCast.applySingleCharacterMood(
            currentCast = base,
            characterId = HotSpringsTownCast.charz.id,
            mood = CharacterMood.GROOVING,
            reason = "Joining porch jammin' session",
            speechBubble = "Dropped my 9/16\" wrench for a good jammin' session!",
            targetLabel = "Suno Shuffle Jam"
        )
        val charzOnStage = updated.firstOrNull { it.profile.id == HotSpringsTownCast.charz.id }
        assertNotNull(charzOnStage)
        assertEquals(CharacterMood.GROOVING, charzOnStage!!.mood)
        assertEquals(CharacterPose.GROOVING_TO_DJ, charzOnStage.pose)
    }

    @Test
    fun applyActivityMoodUpdatesRainCloudAndZeusForThinkingHappyGroovingAndAlert() {
        val base = HotSpringsTownCast.buildInitialStageCast()

        val thinkingCast = HotSpringsTownCast.applyActivityMood(
            currentCast = base,
            rainMood = CharacterMood.THINKING,
            zeusMood = CharacterMood.THINKING,
            reason = "Orchestrating 4-node AI stack...",
            rainBubbleOverride = "Hmm... Orchestrating",
            zeusBubbleOverride = "Sniffing out signals..."
        )
        val rainThinking = thinkingCast.first { it.profile.id == "rain_cloud" }
        val zeusThinking = thinkingCast.first { it.profile.id == "zeus" }
        assertEquals(CharacterMood.THINKING, rainThinking.mood)
        assertEquals(CharacterMood.THINKING, zeusThinking.mood)
        assertEquals(CharacterPose.IDLE_BREATHE, rainThinking.pose)
        assertEquals("Hmm... Orchestrating", rainThinking.activeSpeechBubble)

        val completedCast = HotSpringsTownCast.applyActivityMood(
            currentCast = thinkingCast,
            rainMood = CharacterMood.HAPPY,
            zeusMood = CharacterMood.EXCITED,
            reason = "Stacker ready!"
        )
        assertEquals(CharacterMood.HAPPY, completedCast.first { it.profile.id == "rain_cloud" }.mood)
        assertEquals(CharacterMood.EXCITED, completedCast.first { it.profile.id == "zeus" }.mood)
        assertEquals(CharacterPose.WAVING_OR_PAW_TAP, completedCast.first { it.profile.id == "zeus" }.pose)

        val groovingCast = HotSpringsTownCast.applyActivityMood(
            currentCast = completedCast,
            rainMood = CharacterMood.GROOVING,
            zeusMood = CharacterMood.GROOVING,
            reason = "Playing Suno track"
        )
        assertEquals(CharacterMood.GROOVING, groovingCast.first { it.profile.id == "rain_cloud" }.mood)
        assertEquals(CharacterPose.GROOVING_TO_DJ, groovingCast.first { it.profile.id == "rain_cloud" }.pose)

        var m = CharacterMood.CURIOUS
        val visited = mutableSetOf<CharacterMood>()
        repeat(CharacterMood.entries.size) {
            visited.add(m)
            val next = m.nextMood()
            assertNotEquals(m, next)
            m = next
        }
        assertEquals(CharacterMood.entries.size, visited.size)
        assertEquals(CharacterMood.CURIOUS, m)
    }

    @Test
    fun sunoLinkParserAndYouTubeExtractorAndSubscriptionQuotasWorkEndToEnd() {
        val batch = """
            https://suno.com/song/12345678-1234-1234-1234-123456789abc
            https://cdn1.suno.ai/abcdefab-abcd-abcd-abcd-abcdefabcdef.mp3
        """.trimIndent()
        val parsed = SunoLinkParser.parseBatchInput(batch, customTitlePrefix = "Porch Jam")
        assertEquals(2, parsed.size)
        assertEquals("https://cdn1.suno.ai/12345678-1234-1234-1234-123456789abc.mp3", parsed[0].resolvedStreamUrl)
        assertEquals("Porch Jam", parsed[0].defaultTitle)
        assertEquals("Porch Jam #2", parsed[1].defaultTitle)

        // Shuffle never repeats current index when queue has >1 items
        val nextShuffled = SunoLinkParser.pickNextTrackIndex(queueSize = 4, currentIndex = 2, shuffleEnabled = true, random = Random(7))
        assertNotEquals(2, nextShuffled)
        assertTrue(nextShuffled in 0 until 4)

        // YouTube ID extraction
        assertEquals("aircAruvnKk", AccountConnectionsManager.extractYouTubeVideoId("https://www.youtube.com/watch?v=aircAruvnKk"))
        assertEquals("zjkBMFhNj_g", AccountConnectionsManager.extractYouTubeVideoId("https://youtu.be/zjkBMFhNj_g?si=test"))

        // Subscription & Quota snapshot builder across services
        val sampleState = ConnectedAccountsState(
            youtubeLinked = true,
            youtubeChannelTitle = "Rainy Clouds Studio",
            youtubeUsed = 250,
            youtubeLimit = 10000,
            claudeConnected = true,
            claudeTier = "Claude Pro / Tier 2",
            claudeUsed = 18,
            claudeLimit = 1000,
            sunoConnected = true,
            sunoCreatorHandle = "@charzjam",
            sunoUsed = 120,
            sunoLimit = 2500,
            sesameConnected = true,
            sesameHandle = "@maya_voice",
            otherAccounts = listOf(
                CustomConnectedAccount(
                    id = "custom_1",
                    providerName = "ElevenLabs",
                    handleOrEndpoint = "@voice_studio",
                    maskedCredentialPreview = "xi_...99",
                    rawToken = "secret",
                    subscriptionTier = "Creator Plan",
                    quotaSummary = "14,200 / 100,000 chars"
                )
            )
        )
        assertEquals(6, sampleState.connectedServiceCount)
        val quotas = sampleState.buildQuotaList()
        assertTrue(quotas.size >= 5)
        assertEquals(250, quotas.first { it.serviceKey == "youtube" }.usedUnits)
        assertEquals("Claude Pro / Tier 2", quotas.first { it.serviceKey == "claude" }.tierName)
    }
}
