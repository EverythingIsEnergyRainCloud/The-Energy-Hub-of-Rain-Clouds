package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.AiServiceType
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class FlowStackRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun workflowCrudAndCrossUserIsolation_enforcesZeroTrustRules() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val repo = FlowStackRepository(firestore)

        val nodes = listOf(
            WorkflowNodeData(
                nodeId = "node_1",
                serviceType = AiServiceType.VIDEO_INGESTION.name,
                label = "Video Ingest",
                modelName = "gemini-3.8-flash",
                systemInstruction = "Extract key timeline moments",
                temperatureTenths = 7L,
                posX = 40.0,
                posY = 60.0
            ),
            WorkflowNodeData(
                nodeId = "node_2",
                serviceType = AiServiceType.LLM_SUMMARIZATION.name,
                label = "Executive Summary",
                modelName = "gemini-3.8-flash",
                systemInstruction = "Summarize clearly",
                temperatureTenths = 5L,
                posX = 280.0,
                posY = 180.0
            )
        )
        val edges = listOf(
            WorkflowEdgeData(edgeId = "edge_1", fromNodeId = "node_1", toNodeId = "node_2")
        )

        val wfId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createWorkflow(
                authorName = "Alice",
                name = "Creator Video Pipeline",
                description = "Stacks video ingestion and LLM summary",
                automationTrigger = "MANUAL",
                nodes = nodes,
                edges = edges
            )
        }
        assertTrue(wfId.isNotEmpty())

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeUserWorkflows(aliceUid).first { list -> list.any { it.id == wfId } }
        }
        assertTrue(emitted.any { it.id == wfId })

        // Cross-user access must fail with PERMISSION_DENIED
        signInTestUser("bob_${UUID.randomUUID()}@test.com")
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { repo.getWorkflowById(wfId) }
            fail("Expected PERMISSION_DENIED when Bob reads Alice's workflow")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun communityDigestQaForumAndAtomicPollVote_succeedsAndBlocksDoubleVoting() = runBlocking {
        val aliceUid = signInTestUser("creator_${UUID.randomUUID()}@test.com")
        val repo = FlowStackRepository(firestore)

        val digestId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createContentDigest(
                authorName = "Creator Alice",
                sourceTitle = "2-Hour AI Architecture Deep Dive",
                durationLabel = "2h 04m",
                executiveSummary = "Key insights on multi-agent orchestration and off-screen voiceovers.",
                themes = listOf("Agentic Workflows", "Creator Productivity"),
                talkingPoints = listOf("Visual stacking cuts editing time by 60%"),
                emergingTrends = listOf("Async Voiceover Loops"),
                trendMomentumScore = 91,
                voiceoverScript = "Hey everyone, here is what stood out from today's session.",
                visibility = "community"
            )
        }

        // Switch to community member Bob
        val bobUid = signInTestUser("member_${UUID.randomUUID()}@test.com")

        val qaId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.askQuestion(
                digestId = digestId,
                digestTitle = "2-Hour AI Architecture Deep Dive",
                creatorId = aliceUid,
                askerName = "Bob",
                question = "How many nodes do you recommend per stack?"
            )
        }
        assertTrue(qaId.isNotEmpty())

        val postId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createForumPost(
                digestId = digestId,
                digestTitle = "2-Hour AI Architecture Deep Dive",
                authorName = "Bob",
                isCreatorPost = false,
                topicTag = "Trend Debate",
                body = "Async voiceover workflows completely solved live-stream burnout for me!"
            )
        }
        assertTrue(postId.isNotEmpty())

        // Alice creates an audience poll linked to the digest
        signInTestUser("pollcreator_${UUID.randomUUID()}@test.com")
        val pollId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.createPoll(
                digestId = digestId,
                digestTitle = "2-Hour AI Architecture Deep Dive",
                creatorName = "Alice",
                question = "Which AI stack template should we build next?",
                options = listOf("Podcast Overload Agent", "Blog-to-Reel Generator")
            )
        }

        val polls = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePollsForDigest(digestId, bobUid).first { list -> list.any { it.id == pollId } }
        }
        val createdPoll = polls.first { it.id == pollId }

        // Cast atomic vote
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.castAtomicPollVote(createdPoll, optionIndex = 1)
        }

        // Second vote by same user must fail with PERMISSION_DENIED
        val updatedPoll = createdPoll.copy(count1 = 1L, totalVotes = 1L)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.castAtomicPollVote(updatedPoll, optionIndex = 0)
            }
            fail("Expected double vote to be rejected by security rules")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun researchVaultAndServiceConnectionQuotaSync_enforcesOwnerOnlyRules() = runBlocking {
        val aliceUid = signInTestUser("vault_alice_${UUID.randomUUID()}@test.com")
        val repo = FlowStackRepository(firestore)

        val itemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.saveResearchItem(
                existingId = null,
                title = "Charz Garage & Creator Freedom Research Video",
                sourceType = "YOUTUBE_VIDEO",
                urlOrUri = "https://www.youtube.com/watch?v=zjkBMFhNj_g",
                notesOrTranscript = "Saved video link for crew research compilation.",
                tags = listOf("youtube", "research")
            )
        }
        assertTrue(itemId.isNotEmpty())

        val syncPayload = mapOf(
            "geminiTier" to "Spark / Blaze Active",
            "geminiUsed" to 12L,
            "geminiLimit" to 1500L,
            "youtubeChannelTitle" to "Rainy Clouds Channel",
            "youtubeTier" to "YouTube Data v3 (10k/day)",
            "youtubeUsed" to 210L,
            "youtubeLimit" to 10000L,
            "claudeLabel" to "Claude Pro",
            "claudeTier" to "Anthropic Tier 2",
            "claudeUsed" to 9L,
            "claudeLimit" to 1000L,
            "sunoHandle" to "@charzjam",
            "sunoTier" to "Suno Pro (2,500 Credits)",
            "sunoUsed" to 50L,
            "sunoLimit" to 2500L,
            "sesameHandle" to "@maya",
            "sesameTier" to "Sesame Voice Studio",
            "sesameUsed" to 5L,
            "sesameLimit" to 500L,
            "connectedProviders" to listOf("Gemini", "YouTube", "Claude", "Suno")
        )
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.upsertServiceConnectionSync(syncPayload)
        }

        val syncedDoc = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeServiceConnectionSync(aliceUid).first { it != null }
        }
        assertNotNull(syncedDoc)
        assertEquals(210L, syncedDoc!!.youtubeUsed)

        // Bob must be blocked from reading Alice's service_connections doc
        signInTestUser("vault_bob_${UUID.randomUUID()}@test.com")
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeServiceConnectionSync(aliceUid).first()
            }
            fail("Expected PERMISSION_DENIED when Bob reads Alice's service_connections")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull(fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }
    }

    @Test
    fun unauthenticatedCaller_rejectedWithPermissionDenied() = runBlocking {
        assumeEmulatorRunning()
        auth.signOut()
        val repo = FlowStackRepository(firestore)

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observeCommunityDigests("unauth").first()
            }
            fail("Expected unauthenticated community query to fail")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected wrapped FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3500L
    }
}
