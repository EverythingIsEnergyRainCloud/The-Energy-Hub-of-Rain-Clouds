package com.example.data.model

import android.graphics.Bitmap
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AiServiceType(
    val displayName: String,
    val defaultModel: String,
    val badgeCode: String,
    val defaultPrompt: String
) {
    VIDEO_INGESTION(
        "Video Ingestion",
        "gemini-3.8-flash",
        "INGEST",
        "Extract structured timeline observations, visual cues, and core context from incoming video frames and transcript."
    ),
    CONTENT_ANALYSIS(
        "Content Analysis",
        "gemini-3.8-flash",
        "ANALYZE",
        "Identify crucial themes, audience pain points, and high-retention talking points."
    ),
    LLM_SUMMARIZATION(
        "LLM Summarization",
        "gemini-3.8-flash",
        "SUMMARY",
        "Distill complex multi-topic input into a crisp, executive creator digest."
    ),
    TREND_DETECTOR(
        "Trend Radar",
        "gemini-3.8-flash",
        "TRENDS",
        "Detect emerging industry trends, rising keywords, and audience momentum signals."
    ),
    VOICEOVER_GENERATION(
        "Voiceover Polish",
        "gemini-3.8-flash",
        "VOICE",
        "Write a natural, anxiety-free off-screen voiceover narration script with breath pacing."
    ),
    NANOBANANA_PHOTO(
        "NanoBanana Photo",
        "gemini-nano-banana-2.1",
        "IMAGE",
        "Synthesize a vivid studio thumbnail or visual keyframe matching the upstream narrative."
    ),
    VIDEO_CLIP_GEN(
        "Video Clip Director",
        "gemini-3.8-flash",
        "VIDEO",
        "Transform text or keyframes into a 3-scene motion storyboard with captions and camera vectors."
    ),
    GEMINI_NOTEBOOK(
        "Gemini Notebook",
        "gemini-3.8-flash",
        "NOTEBOOK",
        "Synthesize source-grounded study notes, citations, and dual-host audio overview dialogue."
    ),
    CLAUDE_CODE(
        "Claude Code",
        "claude-sonnet-4-20250514",
        "CODE",
        "Generate clean automation scripts, webhook handlers, or structured workflow code."
    ),
    SUNO_MUSIC_PLAYER(
        "Suno Soundtrack",
        "gemini-3.8-flash",
        "MUSIC",
        "Compose mood-matched soundtrack prompts, BPM cues, and harmonic backing track parameters."
    ),
    SESAME_VOICE_AGENT(
        "Sesame Voice Agent",
        "gemini-3.8-flash",
        "SESAME",
        "Transform insights into a warm, emotionally expressive conversational voice co-host dialogue with natural turn-taking cues."
    ),
    VIRTUAL_EXPLORERS(
        "Rain Cloud & Zeus",
        "gemini-3.8-flash",
        "DUO",
        "Have virtual characters Rain Cloud and her dog Zeus explore the incoming website or content resource and discuss key takeaways together."
    ),
    COMMUNITY_PUBLISHER(
        "Community Hub",
        "gemini-3.5-flash-lite",
        "SOCIAL",
        "Generate an engaging community Q&A starter and audience poll from the summarized insights."
    );

    companion object {
        fun fromNameSafe(name: String): AiServiceType =
            entries.firstOrNull { it.name == name } ?: LLM_SUMMARIZATION
    }
}

enum class NodeRunStatus {
    IDLE, RUNNING, COMPLETED, ERROR
}

data class WorkflowNodeData(
    val nodeId: String = "",
    val serviceType: String = AiServiceType.VIDEO_INGESTION.name,
    val label: String = "Video Ingestion",
    val modelName: String = "gemini-3.8-flash",
    val systemInstruction: String = "",
    val temperatureTenths: Long = 7L,
    val posX: Double = 60.0,
    val posY: Double = 80.0
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "nodeId" to nodeId,
        "serviceType" to serviceType,
        "label" to label,
        "modelName" to modelName,
        "systemInstruction" to systemInstruction,
        "temperatureTenths" to temperatureTenths,
        "posX" to posX,
        "posY" to posY
    )

    companion object {
        fun fromMap(map: Map<*, *>): WorkflowNodeData = WorkflowNodeData(
            nodeId = map["nodeId"] as? String ?: "",
            serviceType = map["serviceType"] as? String ?: AiServiceType.LLM_SUMMARIZATION.name,
            label = map["label"] as? String ?: "AI Service",
            modelName = map["modelName"] as? String ?: "gemini-3.8-flash",
            systemInstruction = map["systemInstruction"] as? String ?: "",
            temperatureTenths = (map["temperatureTenths"] as? Number)?.toLong() ?: 7L,
            posX = (map["posX"] as? Number)?.toDouble() ?: 60.0,
            posY = (map["posY"] as? Number)?.toDouble() ?: 80.0
        )
    }
}

data class WorkflowEdgeData(
    val edgeId: String = "",
    val fromNodeId: String = "",
    val toNodeId: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "edgeId" to edgeId,
        "fromNodeId" to fromNodeId,
        "toNodeId" to toNodeId
    )

    companion object {
        fun fromMap(map: Map<*, *>): WorkflowEdgeData = WorkflowEdgeData(
            edgeId = map["edgeId"] as? String ?: "",
            fromNodeId = map["fromNodeId"] as? String ?: "",
            toNodeId = map["toNodeId"] as? String ?: ""
        )
    }
}

@IgnoreExtraProperties
data class Workflow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val name: String = "",
    val description: String = "",
    val automationTrigger: String = "MANUAL",
    val nodes: List<Map<String, Any>> = emptyList(),
    val edges: List<Map<String, Any>> = emptyList(),
    val runCount: Long = 0L,
    val lastOutputPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedNodes(): List<WorkflowNodeData> = nodes.map { WorkflowNodeData.fromMap(it) }
    fun parsedEdges(): List<WorkflowEdgeData> = edges.map { WorkflowEdgeData.fromMap(it) }
}

@IgnoreExtraProperties
data class ContentDigest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val sourceTitle: String = "",
    val durationLabel: String = "",
    val executiveSummary: String = "",
    val themes: List<String> = emptyList(),
    val talkingPoints: List<String> = emptyList(),
    val emergingTrends: List<String> = emptyList(),
    val trendMomentumScore: Long = 0L,
    val voiceoverScript: String = "",
    val visibility: String = "community",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class QaItem(
    @DocumentId val id: String = "",
    val digestId: String = "",
    val digestTitle: String = "",
    val askerId: String = "",
    val askerName: String = "",
    val creatorId: String = "",
    val question: String = "",
    val answer: String = "",
    val answeredBy: String = "",
    val status: String = "open",
    val upvoteCount: Long = 0L,
    val visibility: String = "community",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val digestId: String = "",
    val digestTitle: String = "",
    val userId: String = "",
    val authorName: String = "",
    val isCreatorPost: Boolean = false,
    val topicTag: String = "Key Takeaway",
    val body: String = "",
    val likesCount: Long = 0L,
    val visibility: String = "community",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Poll(
    @DocumentId val id: String = "",
    val digestId: String = "",
    val digestTitle: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val count0: Long = 0L,
    val count1: Long = 0L,
    val count2: Long = 0L,
    val count3: Long = 0L,
    val totalVotes: Long = 0L,
    val isClosed: Boolean = false,
    val visibility: String = "community",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun countForOption(index: Int): Long = when (index) {
        0 -> count0
        1 -> count1
        2 -> count2
        3 -> count3
        else -> 0L
    }
}

@IgnoreExtraProperties
data class NotebookEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourcesText: String = "",
    val studyGuide: String = "",
    val audioOverviewScript: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class VideoStoryboardScene(
    val index: Int,
    val caption: String,
    val visualPrompt: String,
    val motionType: String, // ZOOM_IN, PAN_RIGHT, ZOOM_OUT
    val narration: String,
    val bitmap: Bitmap? = null
)

data class SunoTrackItem(
    val id: String,
    val title: String,
    val styleTags: String,
    val bpm: Int,
    val lyricsOrNotes: String,
    val audioSourcePathOrUrl: String,
    val isLocalFile: Boolean,
    val visualUri: String = ""
)

@IgnoreExtraProperties
data class ResearchItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceType: String = "YOUTUBE_VIDEO",
    val urlOrUri: String = "",
    val notesOrTranscript: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class YouTubeVideoItem(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val description: String,
    val publishedAt: String,
    val thumbnailUrl: String
) {
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
}

data class SesameChatTurn(
    val id: String,
    val speaker: String,
    val isUser: Boolean,
    val message: String
)

data class ExplorerDialogueLine(
    val id: String,
    val speaker: String,
    val isZeus: Boolean,
    val gestureCue: String,
    val text: String,
    val characterId: String = if (isZeus) "zeus" else "rain_cloud",
    val roleBadge: String = if (isZeus) "60lb Co-Explorer" else "5'7\" Creator"
)

data class ExplorerPortalStop(
    val id: String,
    val title: String,
    val category: String,
    val urlOrWorkspaceKey: String,
    val isExternalWebsite: Boolean,
    val description: String
)

enum class CharacterTaskType(
    val displayLabel: String,
    val shortBadge: String,
    val promptDirective: String
) {
    ANALYZE_VIDEO(
        displayLabel = "Analyze Video & Takeaways",
        shortBadge = "Video Analysis",
        promptDirective = "Break down the assigned video or media content into concrete takeaways, standout moments, and practical creator insights."
    ),
    COMPILE_RESEARCH_SOURCES(
        displayLabel = "Compile Saved Links & Files",
        shortBadge = "Research Compile",
        promptDirective = "Synthesize the assigned saved video links, transcripts, and research files into a cohesive, source-grounded research brief."
    ),
    MECHANICS_AND_FREEDOM_CHECK(
        displayLabel = "Hands-On Reality & Freedom Check",
        shortBadge = "Real-World & Rights",
        promptDirective = "Skip partisan politics completely; evaluate how practical, hands-on, self-reliant, and respectful of individual rights and creator freedom this content really is."
    ),
    SCOUT_TRENDS_AND_HOOKS(
        displayLabel = "Scout Trends & Story Hooks",
        shortBadge = "Trends & Hooks",
        promptDirective = "Sniff out emerging audience trends, high-retention opening hooks, and memorable voiceover angles."
    ),
    JAM_SESSION_CURATOR(
        displayLabel = "Soundtrack & Jam Session Vibe",
        shortBadge = "Jam Session",
        promptDirective = "Design a musical rhythm, Suno soundtrack direction, BPM groove, and porch jammin' session vibe matching this content."
    ),
    WORKFLOW_CODE_TINKER(
        displayLabel = "Workflow & Automation Blueprint",
        shortBadge = "Pipeline Tinker",
        promptDirective = "Map how to automate or wire this content into a clean AI node stack or script."
    )
}

data class CharacterTaskAssignment(
    val id: String,
    val characterId: String,
    val taskType: CharacterTaskType,
    val contentTitle: String,
    val contentSourceType: String, // YOUTUBE_VIDEO, GOOGLE_PHOTO_VIDEO, RESEARCH_VAULT, SUNO_TRACK, WEB_PORTAL
    val contentUrlOrUri: String,
    val contentNotes: String,
    val attachedVaultItemIds: List<String> = emptyList(),
    val isRunning: Boolean = false,
    val resultSummary: String = "",
    val gestureHeadline: String = "",
    val errorMessage: String? = null
)

data class CrewResearchCompilationResult(
    val title: String,
    val executiveSynthesis: String,
    val crossSourceConnections: List<String>,
    val actionableNextSteps: List<String>,
    val crewDialogue: List<ExplorerDialogueLine>,
    val sourceCount: Int
)

data class ServiceSubscriptionQuota(
    val serviceKey: String,
    val serviceName: String,
    val tierName: String,
    val usedUnits: Int,
    val limitUnits: Int,
    val unitLabel: String,
    val resetWindowLabel: String,
    val isConnected: Boolean,
    val liveTelemetryNote: String = ""
) {
    val remainingUnits: Int get() = (limitUnits - usedUnits).coerceAtLeast(0)
    val usageFraction: Float
        get() = if (limitUnits <= 0) 0f else (usedUnits.toFloat() / limitUnits.toFloat()).coerceIn(0f, 1f)
}

@IgnoreExtraProperties
data class ServiceConnectionSyncDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val geminiTier: String = "Firebase AI Logic • Spark/Blaze",
    val geminiUsed: Long = 0L,
    val geminiLimit: Long = 1500L,
    val youtubeChannelTitle: String = "",
    val youtubeTier: String = "YouTube Data v3 Standard",
    val youtubeUsed: Long = 0L,
    val youtubeLimit: Long = 10000L,
    val claudeLabel: String = "",
    val claudeTier: String = "Claude API / Pro",
    val claudeUsed: Long = 0L,
    val claudeLimit: Long = 1000L,
    val sunoHandle: String = "",
    val sunoTier: String = "Suno Pro (2,500 Credits)",
    val sunoUsed: Long = 0L,
    val sunoLimit: Long = 2500L,
    val sesameHandle: String = "",
    val sesameTier: String = "Sesame Studio Preview",
    val sesameUsed: Long = 0L,
    val sesameLimit: Long = 500L,
    val connectedProviders: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)
