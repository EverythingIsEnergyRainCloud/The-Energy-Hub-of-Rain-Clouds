package com.example

import com.example.ui.characters.CharacterMood
import com.example.ui.characters.CharacterPose
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.UiAnchorZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CharacterSystemTest {

    @Test
    fun rainCloudAndZeusSpecsAndHotSpringsCastAreConfigured() {
        val rain = HotSpringsTownCast.rainCloud
        val zeus = HotSpringsTownCast.zeus
        val dj = HotSpringsTownCast.djShortleaf

        assertTrue(rain.physicalSpecSummary.contains("5'7\""))
        assertTrue(rain.physicalSpecSummary.contains("100 lbs"))
        assertTrue(rain.physicalSpecSummary.contains("Size 9"))

        assertTrue(zeus.physicalSpecSummary.contains("60 lbs"))
        assertTrue(zeus.physicalSpecSummary.contains("LG"))
        assertTrue(zeus.physicalSpecSummary.contains("med-lg paws"))

        assertTrue(dj.hometownRole.contains("Hot Springs"))
        assertEquals(5, HotSpringsTownCast.communityPool.size)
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
        assertEquals(7, all.size)
        all.forEach { profile ->
            assertTrue("Display name blank for ${profile.id}", profile.displayName.isNotBlank())
            assertTrue("Community role blank for ${profile.id}", profile.hometownRole.isNotBlank())
            assertTrue("Community context blank for ${profile.id}", profile.communityContext.isNotBlank())
        }
    }

    @Test
    fun applyActivityMoodUpdatesRainCloudAndZeusForThinkingHappyGroovingAndAlert() {
        val base = HotSpringsTownCast.buildInitialStageCast()

        // 1. AI Task Running -> THINKING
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

        // 2. Task Succeeded -> HAPPY & EXCITED
        val completedCast = HotSpringsTownCast.applyActivityMood(
            currentCast = thinkingCast,
            rainMood = CharacterMood.HAPPY,
            zeusMood = CharacterMood.EXCITED,
            reason = "Stacker ready!"
        )
        assertEquals(CharacterMood.HAPPY, completedCast.first { it.profile.id == "rain_cloud" }.mood)
        assertEquals(CharacterMood.EXCITED, completedCast.first { it.profile.id == "zeus" }.mood)
        assertEquals(CharacterPose.WAVING_OR_PAW_TAP, completedCast.first { it.profile.id == "zeus" }.pose)

        // 3. Music Activity -> GROOVING
        val groovingCast = HotSpringsTownCast.applyActivityMood(
            currentCast = completedCast,
            rainMood = CharacterMood.GROOVING,
            zeusMood = CharacterMood.GROOVING,
            reason = "Playing Suno track"
        )
        assertEquals(CharacterMood.GROOVING, groovingCast.first { it.profile.id == "rain_cloud" }.mood)
        assertEquals(CharacterPose.GROOVING_TO_DJ, groovingCast.first { it.profile.id == "rain_cloud" }.pose)

        // 4. Mood cycle wraps through all 6 distinct moods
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
}
