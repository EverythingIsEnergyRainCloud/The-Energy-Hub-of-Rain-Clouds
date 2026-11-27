package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.ai.AiOrchestratorService
import com.example.data.ai.OverloadAnalysisResult
import com.example.data.model.AiServiceType
import com.example.data.model.CharacterCustomPhoto
import com.example.data.model.CharacterTaskType
import com.example.data.model.CommunityMilestoneNotification
import com.example.data.model.ContentDigest
import com.example.data.model.CrewResearchCompilationResult
import com.example.data.model.ExplorerDialogueLine
import com.example.data.model.ExplorerPortalStop
import com.example.data.model.ForumPost
import com.example.data.model.NodeRunStatus
import com.example.data.model.NotebookEntry
import com.example.data.model.Poll
import com.example.data.model.QaItem
import com.example.data.model.RegenerativeCommunityModule
import com.example.data.model.ResearchItem
import com.example.data.model.SesameChatTurn
import com.example.data.model.SunoTrackItem
import com.example.data.model.VideoStoryboardScene
import com.example.data.model.Workflow
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.example.data.model.YouTubeVideoItem
import com.example.data.repository.FlowStackRepository
import com.example.media.SunoLinkParser
import com.example.media.SunoPlayerController
import com.example.media.SunoStemSynthesizer
import com.example.media.VideoClipEncoder
import com.example.media.VideoFrameExtractor
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.CharacterPose
import com.example.ui.characters.CharacterStageInstance
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.UiAnchorZone
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "StudioViewModel"

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface TaskUiState {
    data object Idle : TaskUiState
    data class Running(val stepMessage: String) : TaskUiState
    data class Success(val summary: String) : TaskUiState
    data class Error(val message: String) : TaskUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val repository: FlowStackRepository,
    private val aiService: AiOrchestratorService,
    val currentUserId: String,
    val currentUserName: String,
    private val appContext: Context? = null
) : ViewModel() {

    // --- 1. VISUAL WORKFLOW BUILDER & DRAG-AND-DROP TASK CHAIN STATE ---
    val savedWorkflows: StateFlow<DataState<List<Workflow>>> =
        repository.observeUserWorkflows(currentUserId).toDataStateFlow("Failed to load workflows")

    private val _activeWorkflowId = MutableStateFlow<String?>(null)
    val activeWorkflowId: StateFlow<String?> = _activeWorkflowId.asStateFlow()

    private val _workflowName = MutableStateFlow("Creator Overload & Voiceover Stack")
    val workflowName: StateFlow<String> = _workflowName.asStateFlow()

    private val _workflowDesc = MutableStateFlow("Ingests long videos, extracts themes & trends, writes off-screen narration, and drafts community polls.")
    val workflowDesc: StateFlow<String> = _workflowDesc.asStateFlow()

    private val _automationTrigger = MutableStateFlow("MANUAL")
    val automationTrigger: StateFlow<String> = _automationTrigger.asStateFlow()

    private val _canvasNodes = MutableStateFlow(defaultStarterNodes())
    val canvasNodes: StateFlow<List<WorkflowNodeData>> = _canvasNodes.asStateFlow()

    private val _canvasEdges = MutableStateFlow(defaultStarterEdges())
    val canvasEdges: StateFlow<List<WorkflowEdgeData>> = _canvasEdges.asStateFlow()

    private val _nodeStatuses = MutableStateFlow<Map<String, NodeRunStatus>>(emptyMap())
    val nodeStatuses: StateFlow<Map<String, NodeRunStatus>> = _nodeStatuses.asStateFlow()

    private val _nodeOutputs = MutableStateFlow<Map<String, String>>(emptyMap())
    val nodeOutputs: StateFlow<Map<String, String>> = _nodeOutputs.asStateFlow()

    private val _workflowRunState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val workflowRunState: StateFlow<TaskUiState> = _workflowRunState.asStateFlow()

    private val _workflowOutputBitmap = MutableStateFlow<Bitmap?>(null)
    val workflowOutputBitmap: StateFlow<Bitmap?> = _workflowOutputBitmap.asStateFlow()

    private val _sharedChainPayload = MutableStateFlow(
        "48-minute creator stream discussing multi-LLM workflow automation, burning out from daily live streams, and switching to polished off-screen voiceover videos with interactive community Q&A."
    )
    val sharedChainPayload: StateFlow<String> = _sharedChainPayload.asStateFlow()

    private val _quotaSyncState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val quotaSyncState: StateFlow<TaskUiState> = _quotaSyncState.asStateFlow()

    private var activeRunCount = 0L

    // --- 2. CONTENT OVERLOAD AGENT STATE ---
    private val _overloadState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val overloadState: StateFlow<TaskUiState> = _overloadState.asStateFlow()

    private val _latestOverloadResult = MutableStateFlow<OverloadAnalysisResult?>(null)
    val latestOverloadResult: StateFlow<OverloadAnalysisResult?> = _latestOverloadResult.asStateFlow()

    val myDigests: StateFlow<DataState<List<ContentDigest>>> =
        repository.observeUserDigests(currentUserId).toDataStateFlow("Failed to load your digests")

    // --- 3. MEDIA LAB, GEMINI NOTEBOOK, CLAUDE CODE & SUNO STATE ---
    private val _nanoBananaState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val nanoBananaState: StateFlow<TaskUiState> = _nanoBananaState.asStateFlow()

    private val _generatedPhoto = MutableStateFlow<Bitmap?>(null)
    val generatedPhoto: StateFlow<Bitmap?> = _generatedPhoto.asStateFlow()

    private val _videoGenState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val videoGenState: StateFlow<TaskUiState> = _videoGenState.asStateFlow()

    private val _storyboardScenes = MutableStateFlow<List<VideoStoryboardScene>>(emptyList())
    val storyboardScenes: StateFlow<List<VideoStoryboardScene>> = _storyboardScenes.asStateFlow()

    private val _encodedMp4File = MutableStateFlow<File?>(null)
    val encodedMp4File: StateFlow<File?> = _encodedMp4File.asStateFlow()

    val notebooks: StateFlow<DataState<List<NotebookEntry>>> =
        repository.observeUserNotebooks(currentUserId).toDataStateFlow("Failed to load notebooks")

    private val _notebookTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val notebookTaskState: StateFlow<TaskUiState> = _notebookTaskState.asStateFlow()

    private val _notebookAnswer = MutableStateFlow<String?>(null)
    val notebookAnswer: StateFlow<String?> = _notebookAnswer.asStateFlow()

    private val _codeTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val codeTaskState: StateFlow<TaskUiState> = _codeTaskState.asStateFlow()

    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _sunoTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val sunoTaskState: StateFlow<TaskUiState> = _sunoTaskState.asStateFlow()

    val sunoTracks: StateFlow<List<SunoTrackItem>> = SunoPlayerController.queue
    val sunoCurrentTrackId: StateFlow<String?> = SunoPlayerController.currentTrackId
    val sunoIsPlaying: StateFlow<Boolean> = SunoPlayerController.isPlaying
    val sunoIsShuffleEnabled: StateFlow<Boolean> = SunoPlayerController.isShuffleEnabled
    val sunoIsBackgroundPlayEnabled: StateFlow<Boolean> = SunoPlayerController.isBackgroundPlayEnabled
    val sunoGalleryVisualUris: StateFlow<List<String>> = SunoPlayerController.galleryBackdropUris
    val sunoPlayerError: StateFlow<String?> = SunoPlayerController.playerError

    // --- 3A. RESEARCH VAULT (SAVED VIDEO LINKS & FILES) + YOUTUBE STATE ---
    val researchItems: StateFlow<DataState<List<ResearchItem>>> =
        repository.observeUserResearchItems(currentUserId).toDataStateFlow("Failed to load Research Vault")

    private val _researchTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val researchTaskState: StateFlow<TaskUiState> = _researchTaskState.asStateFlow()

    private val _latestCrewCompilation = MutableStateFlow<CrewResearchCompilationResult?>(null)
    val latestCrewCompilation: StateFlow<CrewResearchCompilationResult?> = _latestCrewCompilation.asStateFlow()

    private val _youtubeVideos = MutableStateFlow<List<YouTubeVideoItem>>(emptyList())
    val youtubeVideos: StateFlow<List<YouTubeVideoItem>> = _youtubeVideos.asStateFlow()

    private val _youtubeFetchState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val youtubeFetchState: StateFlow<TaskUiState> = _youtubeFetchState.asStateFlow()

    private val _sesameTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val sesameTaskState: StateFlow<TaskUiState> = _sesameTaskState.asStateFlow()

    private val _sesameTurns = MutableStateFlow<List<SesameChatTurn>>(
        listOf(
            SesameChatTurn(
                id = "welcome",
                speaker = "Maya (Sesame Co-Host)",
                isUser = false,
                message = "Hey! Ready to riff on your video insights or co-host an off-screen segment together? Tell me what topic we are unpacking today."
            )
        )
    )
    val sesameTurns: StateFlow<List<SesameChatTurn>> = _sesameTurns.asStateFlow()

    // --- 3B. RAIN CLOUD & ZEUS VIRTUAL EXPLORERS STATE ---
    val explorerPortals: List<ExplorerPortalStop> = defaultExplorerPortals()

    private val _activeExplorerStop = MutableStateFlow(explorerPortals.first())
    val activeExplorerStop: StateFlow<ExplorerPortalStop> = _activeExplorerStop.asStateFlow()

    private val _rainOutfit = MutableStateFlow(
        "Indigo tie-dye wide-brim hat, size S teal & amber botanical jacket, size 0 dark slate pants, size 9 cyan high-tops"
    )
    val rainOutfit: StateFlow<String> = _rainOutfit.asStateFlow()

    private val _zeusGear = MutableStateFlow(
        "LG electric-cyan & amber tactical explorer harness, silver bone collar tag, med-lg trail paws"
    )
    val zeusGear: StateFlow<String> = _zeusGear.asStateFlow()

    private val _charzOutfit = MutableStateFlow(
        "Shirt M navy-blue & rust-red plaid button-up flannel, Size 34 dark indigo jeans, sunglasses on head"
    )
    val charzOutfit: StateFlow<String> = _charzOutfit.asStateFlow()

    private val _explorerDialogue = MutableStateFlow(defaultInitialExplorerDialogue())
    val explorerDialogue: StateFlow<List<ExplorerDialogueLine>> = _explorerDialogue.asStateFlow()

    private val _explorerTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val explorerTaskState: StateFlow<TaskUiState> = _explorerTaskState.asStateFlow()

    private val _explorerPostcardBitmap = MutableStateFlow<Bitmap?>(null)
    val explorerPostcardBitmap: StateFlow<Bitmap?> = _explorerPostcardBitmap.asStateFlow()

    // --- 3C. COMPOSE CHARACTER RENDERING STAGE & 3 CORE CHARACTER FUNCTIONS ---
    private val _stageCast = MutableStateFlow(HotSpringsTownCast.buildInitialStageCast())
    val stageCast: StateFlow<List<CharacterStageInstance>> = _stageCast.asStateFlow()

    private val _activeCharacterTaskMode = MutableStateFlow(CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER)
    val activeCharacterTaskMode: StateFlow<CharacterTaskType> = _activeCharacterTaskMode.asStateFlow()

    private val _characterCustomPhotos = MutableStateFlow<List<CharacterCustomPhoto>>(emptyList())
    val characterCustomPhotos: StateFlow<List<CharacterCustomPhoto>> = _characterCustomPhotos.asStateFlow()

    private val _characterPhotoTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val characterPhotoTaskState: StateFlow<TaskUiState> = _characterPhotoTaskState.asStateFlow()

    private val _communityModules = MutableStateFlow(defaultStarterCommunityModules())
    val communityModules: StateFlow<List<RegenerativeCommunityModule>> = _communityModules.asStateFlow()

    private val _communityBuildState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val communityBuildState: StateFlow<TaskUiState> = _communityBuildState.asStateFlow()

    private val _isAutoEvolvingCommunity = MutableStateFlow(false)
    val isAutoEvolvingCommunity: StateFlow<Boolean> = _isAutoEvolvingCommunity.asStateFlow()

    private val _communityMessageHistory = MutableStateFlow(defaultInitialCommunityMessages())
    val communityMessageHistory: StateFlow<List<CommunityMilestoneNotification>> = _communityMessageHistory.asStateFlow()

    private val _floatingCommunityMessage = MutableStateFlow<CommunityMilestoneNotification?>(
        defaultInitialCommunityMessages().firstOrNull()
    )
    val floatingCommunityMessage: StateFlow<CommunityMilestoneNotification?> = _floatingCommunityMessage.asStateFlow()

    private var floatingDismissJob: Job? = null
    private var autoEvolveJob: Job? = null
    private var autoRotationIndex: Int = 0

    private val _djGrooveActive = MutableStateFlow(true)
    val djGrooveActive: StateFlow<Boolean> = _djGrooveActive.asStateFlow()

    private val _activeUiZone = MutableStateFlow(UiAnchorZone.STACKER_CANVAS)
    val activeUiZone: StateFlow<UiAnchorZone> = _activeUiZone.asStateFlow()

    // --- 4. COMMUNITY HUB STATE ---
    val communityDigests: StateFlow<DataState<List<ContentDigest>>> =
        repository.observeCommunityDigests(currentUserId).toDataStateFlow("Failed to load community digests")

    private val _selectedDigestId = MutableStateFlow<String?>(null)
    val selectedDigestId: StateFlow<String?> = _selectedDigestId.asStateFlow()

    val activeDigestQa: StateFlow<DataState<List<QaItem>>> = _selectedDigestId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeQaForDigest(id, currentUserId)
        }
        .toDataStateFlow("Failed to load Q&A")

    val activeDigestForum: StateFlow<DataState<List<ForumPost>>> = _selectedDigestId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observeForumPosts(id, currentUserId)
        }
        .toDataStateFlow("Failed to load forum discussions")

    val activeDigestPolls: StateFlow<DataState<List<Poll>>> = _selectedDigestId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else repository.observePollsForDigest(id, currentUserId)
        }
        .toDataStateFlow("Failed to load polls")

    private val _userVotedPolls = MutableStateFlow<Map<String, Int>>(emptyMap())
    val userVotedPolls: StateFlow<Map<String, Int>> = _userVotedPolls.asStateFlow()

    private val _communityActionError = MutableStateFlow<String?>(null)
    val communityActionError: StateFlow<String?> = _communityActionError.asStateFlow()

    init {
        observeTaskActivityForCharacterMoods()
        observeCloudServiceSync()
    }

    private fun observeCloudServiceSync() {
        val ctx = appContext ?: return
        AccountConnectionsManager.ensureInitialized(ctx)
        viewModelScope.launch {
            repository.observeServiceConnectionSync(currentUserId)
                .catch { e -> Log.w(TAG, "Service connection sync listener warning", e) }
                .collect { cloudDoc ->
                    if (cloudDoc != null) {
                        AccountConnectionsManager.applyCloudSyncSnapshot(ctx, cloudDoc)
                    }
                }
        }
    }

    private fun trackUsageAndPushCloud(serviceKey: String, units: Int = 1) {
        val ctx = appContext ?: return
        AccountConnectionsManager.recordServiceUsage(ctx, serviceKey, units)
        viewModelScope.launch {
            try {
                repository.upsertServiceConnectionSync(AccountConnectionsManager.toCloudSyncPayload())
            } catch (_: Exception) {
            }
        }
    }

    private fun observeTaskActivityForCharacterMoods() {
        val trackedTaskFlows: List<Pair<String, StateFlow<TaskUiState>>> = listOf(
            "Stacker" to _workflowRunState,
            "Overload Agent" to _overloadState,
            "NanoBanana" to _nanoBananaState,
            "Video Gen" to _videoGenState,
            "Notebook" to _notebookTaskState,
            "Code Workbench" to _codeTaskState,
            "Suno Music" to _sunoTaskState,
            "Sesame Voice" to _sesameTaskState,
            "Explorers" to _explorerTaskState,
            "Research Vault" to _researchTaskState,
            "Custom Photo" to _characterPhotoTaskState,
            "Regen Community" to _communityBuildState
        )
        var wasRunningPreviously = false
        viewModelScope.launch {
            combine(trackedTaskFlows.map { (name, flow) -> flow.map { name to it } }) { pairs ->
                pairs.toList()
            }.collect { states ->
                val running = states.firstOrNull { it.second is TaskUiState.Running }
                if (running != null) {
                    wasRunningPreviously = true
                    val msg = (running.second as TaskUiState.Running).stepMessage
                    _stageCast.update { cast ->
                        HotSpringsTownCast.applyActivityMood(
                            currentCast = cast,
                            rainMood = CharacterMood.THINKING,
                            zeusMood = CharacterMood.THINKING,
                            reason = msg,
                            rainBubbleOverride = "Hmm... ${msg.take(54)}",
                            zeusBubbleOverride = "Sniffing out signals for ${running.first}..."
                        )
                    }
                    return@collect
                }

                if (wasRunningPreviously) {
                    wasRunningPreviously = false
                    val errored = states.firstOrNull { it.second is TaskUiState.Error }
                    val succeeded = states.firstOrNull { it.second is TaskUiState.Success }
                    when {
                        errored != null -> {
                            val err = (errored.second as TaskUiState.Error).message
                            _stageCast.update { cast ->
                                HotSpringsTownCast.applyActivityMood(
                                    currentCast = cast,
                                    rainMood = CharacterMood.ALERT,
                                    zeusMood = CharacterMood.ALERT,
                                    reason = "${errored.first}: ${err.take(60)}",
                                    rainBubbleOverride = "Heads up—check ${errored.first}!",
                                    zeusBubbleOverride = "Ears up! Spotted a hiccup."
                                )
                            }
                        }
                        succeeded != null -> {
                            val summary = (succeeded.second as TaskUiState.Success).summary
                            val isMusic = succeeded.first == "Suno Music"
                            val isHighEnergy = succeeded.first in setOf("Stacker", "NanoBanana", "Video Gen")
                            val rainTarget = when {
                                isMusic -> CharacterMood.GROOVING
                                else -> CharacterMood.HAPPY
                            }
                            val zeusTarget = when {
                                isMusic -> CharacterMood.GROOVING
                                isHighEnergy -> CharacterMood.EXCITED
                                else -> CharacterMood.HAPPY
                            }
                            _stageCast.update { cast ->
                                HotSpringsTownCast.applyActivityMood(
                                    currentCast = cast,
                                    rainMood = rainTarget,
                                    zeusMood = zeusTarget,
                                    reason = "${succeeded.first} ready: ${summary.take(52)}",
                                    rainBubbleOverride = if (isMusic) "Loving this fresh Suno stem!" else "Boom! ${succeeded.first} finished!",
                                    zeusBubbleOverride = if (isMusic) "Grooving to the new track!" else "Tail wagging—it's ready!"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun isAnthropicKeyConfigured(): Boolean = aiService.isAnthropicConfigured()

    // --- WORKFLOW BUILDER ACTIONS ---
    fun updateWorkflowMeta(name: String, desc: String, trigger: String) {
        _workflowName.value = name
        _workflowDesc.value = desc
        _automationTrigger.value = trigger
    }

    fun addCanvasNode(type: AiServiceType) {
        val current = _canvasNodes.value
        if (current.size >= 15) return
        val newId = "n_${UUID.randomUUID().toString().take(6)}"
        val offset = (current.size % 5) * 42.0
        val newNode = WorkflowNodeData(
            nodeId = newId,
            serviceType = type.name,
            label = type.displayName,
            modelName = type.defaultModel,
            systemInstruction = type.defaultPrompt,
            temperatureTenths = 7L,
            posX = 48.0 + offset,
            posY = 80.0 + (current.size * 70.0).coerceAtMost(380.0)
        )
        _canvasNodes.value = current + newNode
        notifyCrewUiAction(
            uiLabel = "Added ${type.displayName}",
            anchorX = 0.28f,
            rainQuip = "Nice! Added ${type.displayName} right onto the stack.",
            zeusQuip = "Paws up for ${type.badgeCode}!"
        )
    }

    fun moveCanvasNode(nodeId: String, deltaX: Float, deltaY: Float) {
        _canvasNodes.update { list ->
            list.map { node ->
                if (node.nodeId == nodeId) {
                    node.copy(
                        posX = (node.posX + deltaX).coerceIn(8.0, 900.0),
                        posY = (node.posY + deltaY).coerceIn(8.0, 900.0)
                    )
                } else node
            }
        }
    }

    fun updateNodeConfig(nodeId: String, label: String, modelName: String, instruction: String, tempTenths: Long) {
        _canvasNodes.update { list ->
            list.map { node ->
                if (node.nodeId == nodeId) {
                    node.copy(
                        label = label,
                        modelName = modelName,
                        systemInstruction = instruction,
                        temperatureTenths = tempTenths.coerceIn(0L, 10L)
                    )
                } else node
            }
        }
    }

    fun deleteCanvasNode(nodeId: String) {
        if (_canvasNodes.value.size <= 1) return
        _canvasNodes.update { list -> list.filterNot { it.nodeId == nodeId } }
        _canvasEdges.update { edges -> edges.filterNot { it.fromNodeId == nodeId || it.toNodeId == nodeId } }
    }

    fun toggleConnectionEdge(fromNodeId: String, toNodeId: String) {
        if (fromNodeId == toNodeId) return
        val existing = _canvasEdges.value.firstOrNull { it.fromNodeId == fromNodeId && it.toNodeId == toNodeId }
        if (existing != null) {
            _canvasEdges.update { list -> list.filterNot { it.edgeId == existing.edgeId } }
        } else if (_canvasEdges.value.size < 25) {
            val newEdge = WorkflowEdgeData(
                edgeId = "e_${UUID.randomUUID().toString().take(6)}",
                fromNodeId = fromNodeId,
                toNodeId = toNodeId
            )
            _canvasEdges.update { it + newEdge }
            _stageCast.update { cast ->
                HotSpringsTownCast.applyActivityMood(
                    currentCast = cast,
                    rainMood = CharacterMood.CURIOUS,
                    zeusMood = CharacterMood.CURIOUS,
                    reason = "Tracing new workflow node connection"
                )
            }
        }
    }

    fun updateSharedChainPayload(newPayload: String) {
        _sharedChainPayload.value = newPayload
    }

    fun sendContentIntoWorkflowChain(sourceLabel: String, contentBody: String) {
        val merged = "[$sourceLabel]\n${contentBody.trim()}"
        _sharedChainPayload.value = merged
        notifyCrewUiAction(
            uiLabel = "Piped to Task Chain",
            anchorX = 0.25f,
            rainQuip = "Routed '$sourceLabel' right into our AI Task Chain!",
            zeusQuip = "Scent locked—ready to run the chained pipeline!"
        )
    }

    /**
     * Reorders a task from `fromIndex` to `toIndex` via drag-and-drop AND re-wires sequential handoff edges
     * across the pipeline while preserving any extra branch edges.
     */
    fun reorderAndChainTask(fromIndex: Int, toIndex: Int) {
        val current = _canvasNodes.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)

        // Update 2D canvas coordinates cleanly so 2D graph mode also reflects the new order
        val repositioned = current.mapIndexed { idx, node ->
            node.copy(
                posX = if (idx % 2 == 0) 36.0 else 228.0,
                posY = 36.0 + idx * 92.0
            )
        }
        _canvasNodes.value = repositioned

        // Rebuild primary sequential chain edges between adjacent tasks
        val sequentialEdges = repositioned.zipWithNext { a, b ->
            WorkflowEdgeData(
                edgeId = "e_seq_${a.nodeId}_${b.nodeId}",
                fromNodeId = a.nodeId,
                toNodeId = b.nodeId
            )
        }
        _canvasEdges.value = sequentialEdges.take(25)
        notifyCrewUiAction(
            uiLabel = "Chained ${moved.label}",
            anchorX = 0.34f,
            rainQuip = "Dragged '${moved.label}' into Step ${toIndex + 1} & chained the handoff!",
            zeusQuip = "Links snapped together cleanly!"
        )
    }

    /**
     * Chains `sourceNodeId -> targetNodeId` when dragging one task card onto another task card.
     */
    fun chainTaskOntoTarget(sourceNodeId: String, targetNodeId: String) {
        if (sourceNodeId == targetNodeId) return
        val alreadyExists = _canvasEdges.value.any { it.fromNodeId == sourceNodeId && it.toNodeId == targetNodeId }
        if (alreadyExists) return
        if (_canvasEdges.value.size >= 25) return

        // Avoid immediate 2-node cycle if reverse edge existed
        val cleaned = _canvasEdges.value.filterNot { it.fromNodeId == targetNodeId && it.toNodeId == sourceNodeId }
        val added = WorkflowEdgeData(
            edgeId = "e_${UUID.randomUUID().toString().take(6)}",
            fromNodeId = sourceNodeId,
            toNodeId = targetNodeId
        )
        _canvasEdges.value = cleaned + added
        val srcLabel = _canvasNodes.value.firstOrNull { it.nodeId == sourceNodeId }?.label ?: "Task"
        val dstLabel = _canvasNodes.value.firstOrNull { it.nodeId == targetNodeId }?.label ?: "Task"
        notifyCrewUiAction(
            uiLabel = "Chained $srcLabel -> $dstLabel",
            anchorX = 0.42f,
            rainQuip = "Chained '$srcLabel' straight into '$dstLabel'!",
            zeusQuip = "Data flows right down the chain now!"
        )
    }

    /**
     * Drops a new AI Service task into the chain right after `afterNodeId` (or at the tail) and wires it automatically.
     */
    fun dropServiceTypeIntoChain(type: AiServiceType, afterNodeId: String? = null) {
        val current = _canvasNodes.value.toMutableList()
        if (current.size >= 15) return
        val newId = "n_${UUID.randomUUID().toString().take(6)}"
        val insertIndex = if (afterNodeId != null) {
            val idx = current.indexOfFirst { it.nodeId == afterNodeId }
            if (idx >= 0) idx + 1 else current.size
        } else {
            current.size
        }

        val newNode = WorkflowNodeData(
            nodeId = newId,
            serviceType = type.name,
            label = type.displayName,
            modelName = type.defaultModel,
            systemInstruction = type.defaultPrompt,
            temperatureTenths = 7L,
            posX = if (insertIndex % 2 == 0) 36.0 else 228.0,
            posY = 36.0 + insertIndex * 92.0
        )
        val prevNode = current.getOrNull(insertIndex - 1)
        val nextNode = current.getOrNull(insertIndex)
        current.add(insertIndex, newNode)
        _canvasNodes.value = current

        _canvasEdges.update { existingEdges ->
            val mutable = existingEdges.toMutableList()
            if (prevNode != null && nextNode != null) {
                mutable.removeAll { it.fromNodeId == prevNode.nodeId && it.toNodeId == nextNode.nodeId }
            }
            if (prevNode != null && mutable.size < 25) {
                mutable.add(WorkflowEdgeData("e_${UUID.randomUUID().toString().take(6)}", prevNode.nodeId, newId))
            }
            if (nextNode != null && mutable.size < 25) {
                mutable.add(WorkflowEdgeData("e_${UUID.randomUUID().toString().take(6)}", newId, nextNode.nodeId))
            }
            mutable.take(25)
        }
        notifyCrewUiAction(
            uiLabel = "Chained ${type.displayName}",
            anchorX = 0.36f,
            rainQuip = "Dropped ${type.displayName} into the chain!",
            zeusQuip = "${type.badgeCode} wired & ready!"
        )
    }

    fun autoChainAllTasksSequentially() {
        val nodes = _canvasNodes.value
        if (nodes.size < 2) return
        _canvasEdges.value = nodes.zipWithNext { a, b ->
            WorkflowEdgeData("e_seq_${a.nodeId}_${b.nodeId}", a.nodeId, b.nodeId)
        }.take(25)
    }

    fun unlinkEdge(edgeId: String) {
        _canvasEdges.update { list -> list.filterNot { it.edgeId == edgeId } }
    }

    fun loadWorkflowOntoCanvas(workflow: Workflow) {
        _activeWorkflowId.value = workflow.id
        _workflowName.value = workflow.name
        _workflowDesc.value = workflow.description
        _automationTrigger.value = workflow.automationTrigger
        activeRunCount = workflow.runCount
        val parsedN = workflow.parsedNodes()
        if (parsedN.isNotEmpty()) {
            _canvasNodes.value = parsedN
            _canvasEdges.value = workflow.parsedEdges()
        }
        _nodeStatuses.value = emptyMap()
        _nodeOutputs.value = emptyMap()
    }

    fun resetToNewWorkflowTemplate(presetIndex: Int) {
        _activeWorkflowId.value = null
        activeRunCount = 0L
        _nodeStatuses.value = emptyMap()
        _nodeOutputs.value = emptyMap()
        if (presetIndex == 1) {
            _workflowName.value = "Blog-to-Video & Suno Score Pipeline"
            _workflowDesc.value = "Transforms written posts into NanoBanana visuals, motion scenes, and Suno soundtrack cues."
            val n1 = WorkflowNodeData("n_blog", AiServiceType.LLM_SUMMARIZATION.name, "Hook Distiller", "gemini-3.8-flash", AiServiceType.LLM_SUMMARIZATION.defaultPrompt, 7L, 30.0, 50.0)
            val n2 = WorkflowNodeData("n_vid", AiServiceType.VIDEO_CLIP_GEN.name, "Scene Storyboard", "gemini-3.8-flash", AiServiceType.VIDEO_CLIP_GEN.defaultPrompt, 7L, 250.0, 140.0)
            val n3 = WorkflowNodeData("n_img", AiServiceType.NANOBANANA_PHOTO.name, "NanoBanana Frame", "gemini-nano-banana-2.1", AiServiceType.NANOBANANA_PHOTO.defaultPrompt, 8L, 60.0, 260.0)
            val n4 = WorkflowNodeData("n_mus", AiServiceType.SUNO_MUSIC_PLAYER.name, "Suno Score Cue", "gemini-3.8-flash", AiServiceType.SUNO_MUSIC_PLAYER.defaultPrompt, 7L, 280.0, 310.0)
            _canvasNodes.value = listOf(n1, n2, n3, n4)
            _canvasEdges.value = listOf(
                WorkflowEdgeData("e1", "n_blog", "n_vid"),
                WorkflowEdgeData("e2", "n_vid", "n_img"),
                WorkflowEdgeData("e3", "n_vid", "n_mus")
            )
        } else {
            _workflowName.value = "Creator Overload & Voiceover Stack"
            _workflowDesc.value = "Watches long videos, extracts themes & trends, writes off-screen voiceover, and drafts community Q&A."
            _canvasNodes.value = defaultStarterNodes()
            _canvasEdges.value = defaultStarterEdges()
        }
    }

    fun saveCurrentWorkflowToCloud() {
        viewModelScope.launch {
            try {
                val wfId = _activeWorkflowId.value
                val preview = _nodeOutputs.value.values.lastOrNull().orEmpty()
                if (wfId.isNullOrBlank()) {
                    val createdId = repository.createWorkflow(
                        authorName = currentUserName,
                        name = _workflowName.value,
                        description = _workflowDesc.value,
                        automationTrigger = _automationTrigger.value,
                        nodes = _canvasNodes.value,
                        edges = _canvasEdges.value,
                        lastOutputPreview = preview
                    )
                    _activeWorkflowId.value = createdId
                } else {
                    repository.updateWorkflow(
                        workflowId = wfId,
                        name = _workflowName.value,
                        description = _workflowDesc.value,
                        automationTrigger = _automationTrigger.value,
                        nodes = _canvasNodes.value,
                        edges = _canvasEdges.value,
                        runCount = activeRunCount,
                        lastOutputPreview = preview
                    )
                }
                _workflowRunState.value = TaskUiState.Success("Saved '${_workflowName.value}' to Firestore.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving workflow", e)
                _workflowRunState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to save workflow.")
            }
        }
    }

    fun executeVisualStack(inputPayload: String, optionalBitmap: Bitmap? = null) {
        viewModelScope.launch {
            _workflowRunState.value = TaskUiState.Running("Orchestrating ${_canvasNodes.value.size}-node AI stack...")
            _nodeStatuses.value = _canvasNodes.value.associate { it.nodeId to NodeRunStatus.IDLE }
            _nodeOutputs.value = emptyMap()
            _workflowOutputBitmap.value = null
            try {
                val (finalText, outBmp) = aiService.executeVisualWorkflowStack(
                    nodes = _canvasNodes.value,
                    edges = _canvasEdges.value,
                    initialInput = inputPayload,
                    attachedFrame = optionalBitmap,
                    onNodeStatusChanged = { nodeId, status, out ->
                        _nodeStatuses.update { it + (nodeId to status) }
                        if (!out.isNullOrBlank()) {
                            _nodeOutputs.update { it + (nodeId to out) }
                        }
                    }
                )
                activeRunCount += 1L
                _workflowOutputBitmap.value = outBmp
                _workflowRunState.value = TaskUiState.Success(finalText)
                val claudeNodes = _canvasNodes.value.count { it.modelName.startsWith("claude") && isAnthropicKeyConfigured() }
                val geminiNodes = (_canvasNodes.value.size - claudeNodes).coerceAtLeast(1)
                trackUsageAndPushCloud("gemini", geminiNodes)
                if (claudeNodes > 0) trackUsageAndPushCloud("claude", claudeNodes)

                // Auto-persist run telemetry if already saved
                _activeWorkflowId.value?.let { existingId ->
                    repository.updateWorkflow(
                        workflowId = existingId,
                        name = _workflowName.value,
                        description = _workflowDesc.value,
                        automationTrigger = _automationTrigger.value,
                        nodes = _canvasNodes.value,
                        edges = _canvasEdges.value,
                        runCount = activeRunCount,
                        lastOutputPreview = finalText
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _workflowRunState.value = TaskUiState.Error("Workflow execution timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Visual workflow failed", e)
                _workflowRunState.value = TaskUiState.Error(e.localizedMessage ?: "Workflow execution failed.")
            }
        }
    }

    // --- 2. CONTENT OVERLOAD AGENT ACTIONS ---
    fun runVideoOverloadAgent(
        sourceTitle: String,
        durationLabel: String,
        transcriptOrNotes: String,
        keyframes: List<Bitmap>,
        autoRunWorkflowIfTriggered: Boolean = true
    ) {
        viewModelScope.launch {
            _overloadState.value = TaskUiState.Running("AI Agent scanning video keyframes, themes, and emerging trends...")
            try {
                val analysis = aiService.analyzeVideoOverload(
                    sourceTitle = sourceTitle,
                    durationLabel = durationLabel,
                    transcriptOrContext = transcriptOrNotes,
                    keyframes = keyframes
                )
                _latestOverloadResult.value = analysis
                _overloadState.value = TaskUiState.Success(analysis.executiveSummary)
                trackUsageAndPushCloud("gemini", 1)

                if (autoRunWorkflowIfTriggered && _automationTrigger.value == "ON_VIDEO_PICK") {
                    executeVisualStack(
                        inputPayload = "${analysis.executiveSummary}\nTrends: ${analysis.emergingTrends.joinToString()}",
                        optionalBitmap = keyframes.firstOrNull()
                    )
                }
            } catch (e: TimeoutCancellationException) {
                _overloadState.value = TaskUiState.Error("Video Overload Agent timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Overload agent failed", e)
                _overloadState.value = TaskUiState.Error(e.localizedMessage ?: "Video analysis failed.")
            }
        }
    }

    fun publishOverloadDigest(
        sourceTitle: String,
        durationLabel: String,
        editedVoiceover: String,
        publishToCommunity: Boolean,
        seedSuggestedPoll: Boolean,
        onPublished: (String) -> Unit = {}
    ) {
        val result = _latestOverloadResult.value ?: return
        viewModelScope.launch {
            try {
                val vis = if (publishToCommunity) "community" else "private"
                val digestId = repository.createContentDigest(
                    authorName = currentUserName,
                    sourceTitle = sourceTitle,
                    durationLabel = durationLabel,
                    executiveSummary = result.executiveSummary,
                    themes = result.themes,
                    talkingPoints = result.talkingPoints,
                    emergingTrends = result.emergingTrends,
                    trendMomentumScore = result.trendMomentumScore,
                    voiceoverScript = editedVoiceover,
                    visibility = vis
                )
                if (publishToCommunity) {
                    _selectedDigestId.value = digestId
                    if (seedSuggestedPoll && result.suggestedPollOptions.size >= 2) {
                        repository.createPoll(
                            digestId = digestId,
                            digestTitle = sourceTitle,
                            creatorName = currentUserName,
                            question = result.suggestedPollQuestion,
                            options = result.suggestedPollOptions
                        )
                    }
                }
                _overloadState.value = TaskUiState.Success(
                    if (publishToCommunity) "Published digest & poll to Community Hub!"
                    else "Saved private digest to your library."
                )
                onPublished(digestId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving digest", e)
                _overloadState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to save digest.")
            }
        }
    }

    // --- 3. NANOBANANA & VIDEO GENERATOR ACTIONS ---
    fun generateNanoBananaPhoto(prompt: String, referenceBitmap: Bitmap?) {
        viewModelScope.launch {
            _nanoBananaState.value = TaskUiState.Running("Synthesizing image with NanoBanana 2.1 (30-60s)...")
            try {
                val bmp = aiService.generateNanoBananaImage(prompt, referenceBitmap)
                _generatedPhoto.value = bmp
                _nanoBananaState.value = TaskUiState.Success("Generated ${bmp.width}x${bmp.height} NanoBanana image.")
            } catch (e: TimeoutCancellationException) {
                _nanoBananaState.value = TaskUiState.Error("Image synthesis timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NanoBanana failed", e)
                _nanoBananaState.value = TaskUiState.Error(e.localizedMessage ?: "NanoBanana generation failed.")
            }
        }
    }

    fun generateShortVideoClip(context: Context, scriptOrPrompt: String, seedImage: Bitmap?) {
        viewModelScope.launch {
            _videoGenState.value = TaskUiState.Running("Planning multi-scene video storyboard...")
            _encodedMp4File.value = null
            try {
                val scenes = aiService.generateVideoStoryboardWithFrames(
                    promptOrScript = scriptOrPrompt,
                    seedImage = seedImage,
                    onProgress = { msg -> _videoGenState.value = TaskUiState.Running(msg) }
                )
                _storyboardScenes.value = scenes
                _videoGenState.value = TaskUiState.Running("Encoding H.264 MP4 video clip with Ken Burns motion...")
                val mp4 = VideoClipEncoder.encodeStoryboardToMp4(context.applicationContext, scenes)
                _encodedMp4File.value = mp4
                _videoGenState.value = TaskUiState.Success("Rendered ${scenes.size}-scene MP4 clip (${mp4.length() / 1024} KB).")
            } catch (e: TimeoutCancellationException) {
                _videoGenState.value = TaskUiState.Error("Video generation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video clip generation failed", e)
                _videoGenState.value = TaskUiState.Error(e.localizedMessage ?: "Video clip generation failed.")
            }
        }
    }

    // --- 4. GEMINI NOTEBOOK, CLAUDE CODE & SUNO PLAYER ACTIONS ---
    fun synthesizeAndSaveNotebook(existingId: String?, title: String, sourcesText: String) {
        viewModelScope.launch {
            _notebookTaskState.value = TaskUiState.Running("Gemini Notebook synthesizing study guide & audio overview...")
            try {
                val res = aiService.synthesizeNotebook(title, sourcesText)
                repository.saveNotebookEntry(
                    existingId = existingId,
                    title = title,
                    sourcesText = sourcesText,
                    studyGuide = res.studyGuide,
                    audioOverviewScript = res.audioOverviewScript
                )
                _notebookTaskState.value = TaskUiState.Success("Notebook synthesized and saved.")
            } catch (e: TimeoutCancellationException) {
                _notebookTaskState.value = TaskUiState.Error("Notebook synthesis timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Notebook synthesis failed", e)
                _notebookTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Notebook synthesis failed.")
            }
        }
    }

    fun askNotebookGroundedQuestion(sourcesText: String, question: String) {
        viewModelScope.launch {
            _notebookTaskState.value = TaskUiState.Running("Checking notebook citations...")
            try {
                val ans = aiService.askNotebookQuestion(sourcesText, question)
                _notebookAnswer.value = ans
                _notebookTaskState.value = TaskUiState.Success("Cited answer ready.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _notebookTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to answer question.")
            }
        }
    }

    fun deleteNotebook(id: String) {
        viewModelScope.launch {
            try {
                repository.deleteNotebookEntry(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _notebookTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to delete notebook.")
            }
        }
    }

    fun executeCodeWorkbench(prompt: String, stackLabel: String, preferClaudeApi: Boolean) {
        viewModelScope.launch {
            _codeTaskState.value = TaskUiState.Running(
                if (preferClaudeApi && aiService.isAnthropicConfigured()) "Querying Claude Code (Anthropic Messages API)..."
                else "Generating automation code..."
            )
            try {
                val out = aiService.generateCodeSolution(prompt, stackLabel, preferClaudeApi)
                _codeOutput.value = out
                _codeTaskState.value = TaskUiState.Success("Code ready.")
            } catch (e: TimeoutCancellationException) {
                _codeTaskState.value = TaskUiState.Error("Code request timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code workbench failed", e)
                _codeTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Code generation failed.")
            }
        }
    }

    fun composeAndSynthesizeSunoTrack(context: Context, moodPrompt: String, presetIndex: Int) {
        viewModelScope.launch {
            _sunoTaskState.value = TaskUiState.Running("Composing Suno style tags, lyrics & harmonic backing stem...")
            try {
                val comp = aiService.composeSunoPrompt(moodPrompt)
                val wavFile = SunoStemSynthesizer.synthesizeBackingStemWav(
                    context = context.applicationContext,
                    titleSlug = comp.trackTitle,
                    bpm = comp.recommendedBpm,
                    moodPreset = presetIndex
                )
                val item = SunoTrackItem(
                    id = UUID.randomUUID().toString(),
                    title = comp.trackTitle,
                    styleTags = comp.styleTags,
                    bpm = comp.recommendedBpm,
                    lyricsOrNotes = comp.lyricsAndStructure,
                    audioSourcePathOrUrl = wavFile.absolutePath,
                    isLocalFile = true
                )
                SunoPlayerController.addTracksToTop(listOf(item))
                _sunoTaskState.value = TaskUiState.Success("Composed '${comp.trackTitle}' (${comp.recommendedBpm} BPM).")
                trackUsageAndPushCloud("gemini", 1)
                trackUsageAndPushCloud("suno", 10)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Suno composition failed", e)
                _sunoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Soundtrack generation failed.")
            }
        }
    }

    fun addExternalSunoStreamTrack(title: String, streamUrlOrUri: String, isLocalUri: Boolean) {
        val item = SunoTrackItem(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "Imported Suno Track" },
            styleTags = if (isLocalUri) "Imported Device Audio" else "Suno Direct Audio Stream",
            bpm = 100,
            lyricsOrNotes = "External audio loaded into Suno Music Player.",
            audioSourcePathOrUrl = streamUrlOrUri,
            isLocalFile = isLocalUri
        )
        SunoPlayerController.addTracksToTop(listOf(item))
        _stageCast.update { cast ->
            HotSpringsTownCast.applyActivityMood(
                currentCast = cast,
                rainMood = CharacterMood.GROOVING,
                zeusMood = CharacterMood.GROOVING,
                reason = "Loaded '${item.title}' into Suno player"
            )
        }
    }

    fun addBatchSunoLinks(context: Context, batchLinksInput: String, customTitlePrefix: String = "", autoShufflePlay: Boolean = false) {
        val parsedList = SunoLinkParser.parseBatchInput(batchLinksInput, customTitlePrefix)
        if (parsedList.isEmpty()) {
            _sunoTaskState.value = TaskUiState.Error("Paste one or more valid Suno song links (suno.com/song/...) or audio URLs.")
            return
        }
        viewModelScope.launch {
            _sunoTaskState.value = TaskUiState.Running("Resolving ${parsedList.size} Suno link(s) for porch jam session...")
            try {
                val enriched = parsedList.map { parsed -> SunoLinkParser.enrichSunoLinkOnline(parsed) }
                val backdropUri = SunoPlayerController.galleryBackdropUris.value.firstOrNull().orEmpty()
                val newTracks = enriched.map { link ->
                    SunoTrackItem(
                        id = UUID.randomUUID().toString(),
                        title = link.defaultTitle,
                        styleTags = if (link.sunoSongId != null) "Suno Song • Shuffle & Background Ready" else "Direct Audio Stream",
                        bpm = 96,
                        lyricsOrNotes = "Source: ${link.originalInput}",
                        audioSourcePathOrUrl = link.resolvedStreamUrl,
                        isLocalFile = link.resolvedStreamUrl.startsWith("content://") || link.resolvedStreamUrl.startsWith("/"),
                        visualUri = backdropUri
                    )
                }
                SunoPlayerController.addTracksToTop(newTracks)
                // Invite Charz & DJ Shortleaf into GROOVING jammin' mood!
                _stageCast.update { cast ->
                    val withCharz = HotSpringsTownCast.applySingleCharacterMood(
                        currentCast = cast,
                        characterId = HotSpringsTownCast.charz.id,
                        mood = CharacterMood.GROOVING,
                        reason = "Added ${newTracks.size} Suno track(s) to jam queue",
                        speechBubble = "Dropped my wrench—${newTracks.size} Suno tracks queued for our jammin' session!",
                        targetLabel = "Suno Shuffle Jam"
                    )
                    HotSpringsTownCast.applyActivityMood(
                        currentCast = withCharz,
                        rainMood = CharacterMood.GROOVING,
                        zeusMood = CharacterMood.GROOVING,
                        reason = "Added ${newTracks.size} Suno link(s) to queue"
                    )
                }
                if (autoShufflePlay) {
                    SunoPlayerController.shufflePlayAll(context)
                }
                _sunoTaskState.value = TaskUiState.Success("Added ${newTracks.size} Suno track(s) to queue!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sunoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed adding Suno links.")
            }
        }
    }

    fun sendSesameVoiceTurn(
        personaName: String,
        personaStyle: String,
        userText: String,
        onAgentSpokenReply: (String) -> Unit
    ) {
        if (userText.isBlank()) return
        val userTurn = SesameChatTurn(
            id = UUID.randomUUID().toString(),
            speaker = currentUserName,
            isUser = true,
            message = userText.trim()
        )
        val historySnapshot = _sesameTurns.value.map { it.isUser to it.message }
        _sesameTurns.update { it + userTurn }
        viewModelScope.launch {
            _sesameTaskState.value = TaskUiState.Running("$personaName is responding...")
            try {
                val reply = aiService.runSesameAgentTurn(
                    personaName = personaName,
                    personaStyle = personaStyle,
                    priorTurns = historySnapshot,
                    userUtterance = userText.trim()
                )
                val agentTurn = SesameChatTurn(
                    id = UUID.randomUUID().toString(),
                    speaker = personaName,
                    isUser = false,
                    message = reply
                )
                _sesameTurns.update { it + agentTurn }
                _sesameTaskState.value = TaskUiState.Success(reply)
                onAgentSpokenReply(reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sesame voice agent failed", e)
                _sesameTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Sesame agent failed.")
            }
        }
    }

    fun resetSesameConversation(personaName: String) {
        _sesameTurns.value = listOf(
            SesameChatTurn(
                id = UUID.randomUUID().toString(),
                speaker = personaName,
                isUser = false,
                message = "Fresh session started! Let's brainstorm or co-record an off-screen dialogue whenever you're ready."
            )
        )
    }

    // --- 5. COMMUNITY INTERACTION ACTIONS ---
    fun selectCommunityDigest(digestId: String) {
        _selectedDigestId.value = digestId
        _communityActionError.value = null
        _stageCast.update { cast ->
            HotSpringsTownCast.applyActivityMood(
                currentCast = cast,
                rainMood = CharacterMood.CURIOUS,
                zeusMood = CharacterMood.CURIOUS,
                reason = "Reading shared Community Digest"
            )
        }
    }

    fun askCommunityQuestion(digest: ContentDigest, questionText: String) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                repository.askQuestion(
                    digestId = digest.id,
                    digestTitle = digest.sourceTitle,
                    creatorId = digest.userId,
                    askerName = currentUserName,
                    question = questionText
                )
                _stageCast.update { cast ->
                    HotSpringsTownCast.applyActivityMood(
                        currentCast = cast,
                        rainMood = CharacterMood.CURIOUS,
                        zeusMood = CharacterMood.HAPPY,
                        reason = "Asked a Community Q&A question"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not post question."
            }
        }
    }

    fun answerCommunityQuestion(qa: QaItem, answerText: String) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                repository.answerQuestion(qa.id, answerText, currentUserName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not submit answer."
            }
        }
    }

    fun answerQuestionWithAiAgent(digest: ContentDigest, qa: QaItem) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                val aiAns = aiService.generateGroundedAnswer(digest, qa.question)
                repository.answerQuestion(qa.id, aiAns, "$currentUserName • AI Grounded")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "AI-grounded answer failed."
            }
        }
    }

    fun upvoteQuestion(qa: QaItem) {
        viewModelScope.launch {
            try {
                repository.upvoteQuestion(qa)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not upvote."
            }
        }
    }

    fun postForumDiscussion(digest: ContentDigest, topicTag: String, body: String) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                repository.createForumPost(
                    digestId = digest.id,
                    digestTitle = digest.sourceTitle,
                    authorName = currentUserName,
                    isCreatorPost = digest.userId == currentUserId,
                    topicTag = topicTag,
                    body = body
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not post to forum."
            }
        }
    }

    fun likeForumPost(post: ForumPost) {
        viewModelScope.launch {
            try {
                repository.likeForumPost(post)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not like post."
            }
        }
    }

    fun createCommunityPoll(digest: ContentDigest, question: String, options: List<String>) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                repository.createPoll(
                    digestId = digest.id,
                    digestTitle = digest.sourceTitle,
                    creatorName = currentUserName,
                    question = question,
                    options = options
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Could not create poll."
            }
        }
    }

    fun voteOnCommunityPoll(poll: Poll, optionIndex: Int) {
        viewModelScope.launch {
            _communityActionError.value = null
            try {
                val existingVote = repository.getUserPollVoteIndex(poll.id, currentUserId)
                if (existingVote != null) {
                    _userVotedPolls.update { it + (poll.id to existingVote) }
                    _communityActionError.value = "You already voted on this poll."
                    return@launch
                }
                repository.castAtomicPollVote(poll, optionIndex)
                _userVotedPolls.update { it + (poll.id to optionIndex) }
                _stageCast.update { cast ->
                    HotSpringsTownCast.applyActivityMood(
                        currentCast = cast,
                        rainMood = CharacterMood.HAPPY,
                        zeusMood = CharacterMood.EXCITED,
                        reason = "Voted on Community Poll!"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _communityActionError.value = e.localizedMessage ?: "Vote could not be recorded."
            }
        }
    }

    // --- 6. RAIN CLOUD, ZEUS & CHARZ WARDROBE + SNAPSHOTS ---
    fun updateExplorerWardrobe(newRainOutfit: String, newZeusGear: String) {
        _rainOutfit.value = newRainOutfit
        _zeusGear.value = newZeusGear
    }

    fun updateCharzOutfit(newCharzOutfit: String) {
        _charzOutfit.value = newCharzOutfit
        _stageCast.update { cast ->
            HotSpringsTownCast.applySingleCharacterMood(
                currentCast = cast,
                characterId = HotSpringsTownCast.charz.id,
                mood = CharacterMood.HAPPY,
                reason = "Updated Charz fit ($newCharzOutfit)",
                speechBubble = "Fresh Shirt M & Size 34 jeans ready to roll!",
                targetLabel = "Porch Wardrobe"
            )
        }
    }

    fun buildPlatformWorkspaceSnapshot(workspaceKey: String): String = when (workspaceKey) {
        "WORKSPACE_STACKER" -> {
            val nodeSummary = _canvasNodes.value.joinToString(" -> ") { "${it.label} (${it.modelName})" }
            val latestOut = _nodeOutputs.value.values.lastOrNull()?.take(500) ?: "No stack run output yet."
            "Visual Workflow '${_workflowName.value}' [Trigger: ${_automationTrigger.value}]. Nodes (${_canvasNodes.value.size}): $nodeSummary. Edges: ${_canvasEdges.value.size}. Recent Output: $latestOut"
        }
        "WORKSPACE_OVERLOAD" -> {
            val res = _latestOverloadResult.value
            if (res != null) {
                "Video Overload Summary: ${res.executiveSummary}\nThemes: ${res.themes.joinToString()}\nEmerging Trends (${res.trendMomentumScore}/100): ${res.emergingTrends.joinToString()}\nOff-screen Voiceover Preview: ${res.voiceoverScript.take(350)}"
            } else {
                val savedCount = (myDigests.value as? DataState.Success)?.data?.size ?: 0
                "Content Overload AI Agent Studio ($savedCount saved digests). Designed to watch long videos, surface crucial themes & emerging trends, and craft calm off-screen voiceovers."
            }
        }
        "WORKSPACE_MEDIALAB" -> {
            val nbCount = (notebooks.value as? DataState.Success)?.data?.size ?: 0
            val vaultCount = (researchItems.value as? DataState.Success)?.data?.size ?: 0
            val sunoInfo = sunoTracks.value.firstOrNull()?.let { "Latest Suno track: '${it.title}' (${it.bpm} BPM, ${it.styleTags})" } ?: "Suno Music Player ready"
            val sesameLast = _sesameTurns.value.lastOrNull()?.message?.take(200).orEmpty()
            "Media Lab Suite: Research Vault ($vaultCount saved video links & files), NanoBanana 2.1 Photo & Short Video Clip Encoder (${_storyboardScenes.value.size} storyboard scenes), Gemini Notebook ($nbCount saved notebooks), Claude Code workbench, $sunoInfo, and Sesame Voice Co-Host ('$sesameLast')."
        }
        "WORKSPACE_COMMUNITY" -> {
            val digests = (communityDigests.value as? DataState.Success)?.data.orEmpty()
            val topTitles = digests.take(3).joinToString("; ") { "'${it.sourceTitle}' by ${it.authorName} (Trend ${it.trendMomentumScore}/100)" }
            "Community Interaction Hub (${digests.size} shared video digests): $topTitles. Includes AI-grounded Q&A, Discussion Forums, and one-vote-per-user Audience Polls."
        }
        else -> _activeExplorerStop.value.description
    }

    // --- 6B. INTERACTIVE COMPOSE CHARACTER STAGE & HOT SPRINGS TOWN ACTIONS ---
    fun onWorkspaceTabSelected(tabIndex: Int) {
        val zone = UiAnchorZone.forTab(tabIndex)
        _activeUiZone.value = zone
        _stageCast.update { current ->
            HotSpringsTownCast.directCrewTowardUiZone(
                currentCast = current,
                zone = zone,
                djGrooveActive = _djGrooveActive.value
            )
        }
    }

    fun notifyCrewUiAction(
        uiLabel: String,
        anchorX: Float,
        rainQuip: String,
        zeusQuip: String,
        rainMood: CharacterMood = CharacterMood.CURIOUS,
        zeusMood: CharacterMood = CharacterMood.EXCITED
    ) {
        _stageCast.update { list ->
            list.map { member ->
                when (member.profile.id) {
                    HotSpringsTownCast.rainCloud.id -> member.copy(
                        xFraction = (anchorX - 0.08f).coerceIn(0.08f, 0.85f),
                        facingRight = true,
                        pose = CharacterPose.POINTING_AT_UI,
                        mood = rainMood,
                        moodReason = uiLabel,
                        activeSpeechBubble = rainQuip,
                        targetUiLabel = uiLabel
                    )
                    HotSpringsTownCast.zeus.id -> member.copy(
                        xFraction = (anchorX + 0.09f).coerceIn(0.12f, 0.88f),
                        facingRight = false,
                        pose = CharacterPose.WAVING_OR_PAW_TAP,
                        mood = zeusMood,
                        moodReason = uiLabel,
                        activeSpeechBubble = zeusQuip,
                        targetUiLabel = uiLabel
                    )
                    else -> member
                }
            }
        }
    }

    fun setExplorerMood(mood: CharacterMood, reason: String = "Previewing ${mood.displayLabel} mood") {
        _stageCast.update { cast ->
            HotSpringsTownCast.applyActivityMood(
                currentCast = cast,
                rainMood = mood,
                zeusMood = mood,
                reason = reason
            )
        }
    }

    fun tapCharacterOnStage(characterId: String) {
        _stageCast.update { list ->
            list.map { member ->
                if (member.profile.id == characterId) {
                    val nextCount = member.interactionCount + 1
                    val quips = member.profile.quickTapQuips
                    val nextQuip = quips[nextCount % quips.size]
                    val nextMood = member.mood.nextMood()
                    val nextPose = when (nextMood) {
                        CharacterMood.THINKING -> CharacterPose.IDLE_BREATHE
                        CharacterMood.GROOVING -> CharacterPose.GROOVING_TO_DJ
                        CharacterMood.HAPPY, CharacterMood.EXCITED -> CharacterPose.WAVING_OR_PAW_TAP
                        else -> CharacterPose.POINTING_AT_UI
                    }
                    member.copy(
                        pose = nextPose,
                        mood = nextMood,
                        moodReason = "Tapped ${member.profile.displayName} (${nextMood.displayLabel})",
                        activeSpeechBubble = nextQuip,
                        interactionCount = nextCount
                    )
                } else {
                    member
                }
            }
        }
    }

    fun dragCharacterOnStage(characterId: String, deltaFraction: Float) {
        if (deltaFraction == 0f) return
        _stageCast.update { list ->
            list.map { member ->
                if (member.profile.id == characterId) {
                    val nextX = (member.xFraction + deltaFraction).coerceIn(0.04f, 0.94f)
                    member.copy(
                        xFraction = nextX,
                        facingRight = deltaFraction >= 0f,
                        pose = CharacterPose.WALKING,
                        mood = CharacterMood.CURIOUS,
                        moodReason = "Strolling across the Quartz & Pine porch"
                    )
                } else {
                    member
                }
            }
        }
    }

    fun toggleDjPorchGroove() {
        val nextGroove = !_djGrooveActive.value
        _djGrooveActive.value = nextGroove
        _stageCast.update { list ->
            val withDj = if (nextGroove && list.none { it.profile.id == HotSpringsTownCast.djShortleaf.id }) {
                list + CharacterStageInstance(
                    profile = HotSpringsTownCast.djShortleaf,
                    xFraction = 0.84f,
                    facingRight = false,
                    pose = CharacterPose.GROOVING_TO_DJ,
                    mood = CharacterMood.GROOVING,
                    moodReason = "Spinning 92-BPM Ouachita pine vinyl",
                    activeSpeechBubble = "Quartz & Pine turntables spinning!"
                )
            } else {
                list
            }
            withDj.map { member ->
                if (nextGroove) {
                    member.copy(
                        pose = CharacterPose.GROOVING_TO_DJ,
                        mood = CharacterMood.GROOVING,
                        moodReason = "Grooving to DJ Shortleaf's 92-BPM vinyl",
                        activeSpeechBubble = if (member.profile.id == HotSpringsTownCast.djShortleaf.id) {
                            "Dropping a 92-BPM Ouachita pine groove!"
                        } else {
                            member.activeSpeechBubble
                        }
                    )
                } else {
                    member.copy(
                        pose = CharacterPose.IDLE_BREATHE,
                        mood = CharacterMood.CURIOUS,
                        moodReason = "Paused vinyl groove • Ready to explore"
                    )
                }
            }
        }
    }

    fun shuffleHotSpringsTownCrew() {
        val freshCrew = HotSpringsTownCast.rollRandomTownCrew(
            includeDj = _djGrooveActive.value || kotlin.random.Random.nextBoolean(),
            randomNeighborCount = 2
        )
        _stageCast.value = freshCrew
    }

    fun toggleTownNeighborGuest(characterId: String) {
        val targetProfile = HotSpringsTownCast.communityPool.firstOrNull { it.id == characterId } ?: return
        _stageCast.update { current ->
            val exists = current.any { it.profile.id == characterId }
            if (exists) {
                current.filterNot { it.profile.id == characterId }
            } else {
                val nextX = (0.56f + (current.size % 3) * 0.12f).coerceIn(0.14f, 0.88f)
                current + CharacterStageInstance(
                    profile = targetProfile,
                    xFraction = nextX,
                    facingRight = false,
                    pose = if (_djGrooveActive.value) CharacterPose.GROOVING_TO_DJ else CharacterPose.WAVING_OR_PAW_TAP,
                    activeSpeechBubble = targetProfile.quickTapQuips.first()
                )
            }
        }
    }

    fun sendExplorersToPortal(
        stop: ExplorerPortalStop,
        liveObservedText: String? = null,
        userQuestion: String = ""
    ) {
        _activeExplorerStop.value = stop
        val contextText = when {
            !liveObservedText.isNullOrBlank() -> liveObservedText
            !stop.isExternalWebsite -> buildPlatformWorkspaceSnapshot(stop.urlOrWorkspaceKey)
            else -> "${stop.title} (${stop.urlOrWorkspaceKey}): ${stop.description}"
        }
        val activeGuests = _stageCast.value.map { it.profile }.filter { !it.isCoreExplorer }
        // Walk the cast toward the portal viewport
        _stageCast.update { current ->
            HotSpringsTownCast.directCrewTowardUiZone(
                currentCast = current,
                zone = UiAnchorZone.EXPLORER_PORTAL,
                djGrooveActive = _djGrooveActive.value
            )
        }
        viewModelScope.launch {
            val crewLabel = if (activeGuests.isEmpty()) {
                "Rain Cloud & Zeus"
            } else {
                "Rain Cloud, Zeus & ${activeGuests.joinToString { it.displayName }}"
            }
            _explorerTaskState.value = TaskUiState.Running("$crewLabel are exploring '${stop.title}' and chatting...")
            try {
                val lines = aiService.generateRainAndZeusDialogue(
                    resourceTitle = stop.title,
                    resourceCategory = stop.category,
                    observedContent = contextText,
                    rainOutfit = _rainOutfit.value,
                    zeusGear = _zeusGear.value,
                    userFocusPrompt = userQuestion,
                    activeTownGuests = activeGuests,
                    djGrooveActive = _djGrooveActive.value
                )
                _explorerDialogue.value = lines
                // Sync newest spoken snippets & poses onto the Compose character stage bubbles!
                _stageCast.update { castList ->
                    castList.map { member ->
                        val matchingLine = lines.lastOrNull { it.characterId == member.profile.id }
                        if (matchingLine != null) {
                            member.copy(
                                activeSpeechBubble = matchingLine.text,
                                activeGestureCue = matchingLine.gestureCue,
                                pose = CharacterPose.POINTING_AT_UI
                            )
                        } else {
                            member
                        }
                    }
                }
                _explorerTaskState.value = TaskUiState.Success("Shared ${lines.size} observations from the crew.")
            } catch (e: TimeoutCancellationException) {
                _explorerTaskState.value = TaskUiState.Error("Explorer conversation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Explorer dialogue failed", e)
                _explorerTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Could not generate virtual crew banter.")
            }
        }
    }

    fun inspectTabWithExplorers(tabIndex: Int, jumpToExplorerTab: Boolean = false, onReady: () -> Unit = {}) {
        onWorkspaceTabSelected(tabIndex)
        val workspaceKey = when (tabIndex) {
            0 -> "WORKSPACE_STACKER"
            1 -> "WORKSPACE_OVERLOAD"
            2 -> "WORKSPACE_MEDIALAB"
            else -> "WORKSPACE_COMMUNITY"
        }
        val matchingStop = explorerPortals.firstOrNull { it.urlOrWorkspaceKey == workspaceKey }
            ?: explorerPortals.first()
        sendExplorersToPortal(matchingStop)
        if (jumpToExplorerTab) {
            onReady()
        }
    }

    fun snapRainAndZeusScene(extraHighlight: String = "") {
        val stop = _activeExplorerStop.value
        val latestLine = _explorerDialogue.value.lastOrNull()?.text.orEmpty()
        val activeGuests = _stageCast.value.map { it.profile }.filter { !it.isCoreExplorer }
        viewModelScope.launch {
            _explorerTaskState.value = TaskUiState.Running("Synthesizing NanoBanana 2.1 snapshot at '${stop.title}'...")
            try {
                val bmp = aiService.generateExplorerScenePostcard(
                    resourceTitle = stop.title,
                    rainOutfit = _rainOutfit.value,
                    zeusGear = _zeusGear.value,
                    sceneHighlight = extraHighlight.ifBlank { latestLine.take(220).ifBlank { stop.description } },
                    activeTownGuests = activeGuests
                )
                _explorerPostcardBitmap.value = bmp
                _explorerTaskState.value = TaskUiState.Success("Captured custom crew snapshot!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Explorer postcard failed", e)
                _explorerTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Snapshot synthesis failed.")
            }
        }
    }

    // --- 7. RESEARCH VAULT (SAVE VIDEO LINKS & FILES) + YOUTUBE LINKING + CREW COMPILATION ---
    fun saveItemToResearchVault(
        existingId: String? = null,
        title: String,
        sourceType: String,
        urlOrUri: String,
        notesOrTranscript: String,
        tags: List<String> = emptyList(),
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _researchTaskState.value = TaskUiState.Running("Saving '$title' to Research Vault...")
            try {
                val savedId = repository.saveResearchItem(
                    existingId = existingId,
                    title = title,
                    sourceType = sourceType,
                    urlOrUri = urlOrUri,
                    notesOrTranscript = notesOrTranscript,
                    tags = tags
                )
                _researchTaskState.value = TaskUiState.Success("Saved '$title' to Research Vault.")
                notifyCrewUiAction(
                    uiLabel = "Saved to Research Vault",
                    anchorX = 0.50f,
                    rainQuip = "Pinned '${title.take(26)}' into our Research Vault!",
                    zeusQuip = "Sniffed & stashed that source for crew compilation!"
                )
                onSaved(savedId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving research item", e)
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to save to Research Vault.")
            }
        }
    }

    fun saveYouTubeUrlToVault(
        rawUrl: String,
        customNotes: String = "",
        tags: List<String> = listOf("youtube", "video")
    ) {
        if (rawUrl.isBlank()) return
        viewModelScope.launch {
            _researchTaskState.value = TaskUiState.Running("Resolving YouTube video metadata & saving to Vault...")
            try {
                val resolved = AccountConnectionsManager.fetchYouTubeVideoByUrl(rawUrl.trim()).getOrNull()
                val finalTitle = resolved?.title ?: rawUrl.trim().take(80)
                val finalUrl = resolved?.watchUrl ?: rawUrl.trim()
                val combinedNotes = buildString {
                    if (resolved != null) {
                        append("Channel: ${resolved.channelTitle} | YouTube ID: ${resolved.videoId}")
                        if (resolved.description.isNotBlank()) append("\n${resolved.description}")
                    }
                    if (customNotes.isNotBlank()) {
                        if (isNotEmpty()) append("\n\n")
                        append(customNotes.trim())
                    }
                }
                val sourceType = if (resolved != null || AccountConnectionsManager.extractYouTubeVideoId(rawUrl) != null) {
                    "YOUTUBE_VIDEO"
                } else {
                    "VIDEO_LINK"
                }
                repository.saveResearchItem(
                    existingId = null,
                    title = finalTitle,
                    sourceType = sourceType,
                    urlOrUri = finalUrl,
                    notesOrTranscript = combinedNotes,
                    tags = tags
                )
                _researchTaskState.value = TaskUiState.Success("Saved video link '$finalTitle' to Research Vault!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed saving video link.")
            }
        }
    }

    fun savePickedFilesOrVideosToVault(
        context: Context,
        uris: List<Uri>,
        isFromPhotoVideoPicker: Boolean,
        extraNotes: String = "",
        tags: List<String> = emptyList()
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _researchTaskState.value = TaskUiState.Running("Inspecting & saving ${uris.size} file(s)/video(s) to Research Vault...")
            try {
                val appCtx = context.applicationContext
                var savedCount = 0
                for (uri in uris) {
                    // Persist read permission when granted by OpenDocument
                    if (!isFromPhotoVideoPicker) {
                        try {
                            appCtx.contentResolver.takePersistableUriPermission(
                                uri,
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (_: Exception) {
                        }
                    }
                    val info = VideoFrameExtractor.inspectPickedDocumentOrMediaUri(appCtx, uri)
                    val detectedType = when {
                        isFromPhotoVideoPicker || info.mimeType.startsWith("video/") || info.mimeType.startsWith("image/") ->
                            "GOOGLE_PHOTO_VIDEO"
                        info.mimeType.startsWith("audio/") -> "SUNO_TRACK"
                        else -> "FILE_OR_NOTE"
                    }
                    val mergedNotes = buildString {
                        append(info.extractedTextOrSummary)
                        if (extraNotes.isNotBlank()) {
                            append("\n\nCreator Notes: ")
                            append(extraNotes.trim())
                        }
                    }
                    val autoTags = if (tags.isNotEmpty()) tags else buildList {
                        if (info.mimeType.startsWith("video/")) add("video-file")
                        else if (info.mimeType.startsWith("image/")) add("visual")
                        else add("research-file")
                    }
                    repository.saveResearchItem(
                        existingId = null,
                        title = info.displayName,
                        sourceType = detectedType,
                        urlOrUri = uri.toString(),
                        notesOrTranscript = mergedNotes,
                        tags = autoTags
                    )
                    savedCount++
                }
                _researchTaskState.value = TaskUiState.Success("Saved $savedCount file(s)/video(s) into Research Vault!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving picked files to Research Vault", e)
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed saving files to Research Vault.")
            }
        }
    }

    fun deleteResearchVaultItem(itemId: String) {
        viewModelScope.launch {
            try {
                repository.deleteResearchItem(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Could not delete item.")
            }
        }
    }

    fun compileResearchWithCharacters(
        context: Context,
        compilationTitle: String,
        selectedItemIds: Set<String>,
        participatingCharacterIds: List<String>,
        customAngle: String = ""
    ) {
        val allVault = (researchItems.value as? DataState.Success)?.data.orEmpty()
        val chosenItems = if (selectedItemIds.isNotEmpty()) {
            allVault.filter { it.id in selectedItemIds }
        } else {
            allVault.take(6)
        }
        if (chosenItems.isEmpty()) {
            _researchTaskState.value = TaskUiState.Error("Save or select at least one video link or file in your Research Vault first.")
            return
        }
        val crewProfiles = participatingCharacterIds
            .map { HotSpringsTownCast.findProfile(it) }
            .distinctBy { it.id }
            .ifEmpty {
                listOf(HotSpringsTownCast.rainCloud, HotSpringsTownCast.zeus, HotSpringsTownCast.charz)
            }

        viewModelScope.launch {
            val crewNames = crewProfiles.joinToString { it.displayName }
            _researchTaskState.value = TaskUiState.Running("$crewNames compiling ${chosenItems.size} saved video links & files...")
            crewProfiles.forEach { prof ->
                _stageCast.update { cast ->
                    HotSpringsTownCast.applySingleCharacterMood(
                        currentCast = cast,
                        characterId = prof.id,
                        mood = CharacterMood.THINKING,
                        reason = "Compiling ${chosenItems.size} saved research links & files",
                        speechBubble = "Reviewing ${chosenItems.size} saved sources...",
                        targetLabel = "Research Compilation"
                    )
                }
            }
            try {
                // Extract keyframes from the first saved local/Google Photos video if available!
                val sampleKeyframes = mutableListOf<Bitmap>()
                val firstVideoItem = chosenItems.firstOrNull {
                    it.urlOrUri.startsWith("content://") &&
                        (it.sourceType == "GOOGLE_PHOTO_VIDEO" || it.notesOrTranscript.contains("Video File", ignoreCase = true))
                }
                if (firstVideoItem != null) {
                    try {
                        val extracted = VideoFrameExtractor.extractVideoKeyframes(
                            context.applicationContext,
                            Uri.parse(firstVideoItem.urlOrUri)
                        )
                        sampleKeyframes.addAll(extracted.keyframes.take(3))
                    } catch (_: Exception) {
                    }
                }

                val compiled = aiService.compileCrewResearchFromVault(
                    compilationTitle = compilationTitle.ifBlank { "Crew Research Compilation (${chosenItems.size} Sources)" },
                    savedItems = chosenItems,
                    participatingCharacters = crewProfiles,
                    customAngle = customAngle,
                    keyframes = sampleKeyframes
                )
                _latestCrewCompilation.value = compiled
                if (compiled.crewDialogue.isNotEmpty()) {
                    _explorerDialogue.value = compiled.crewDialogue
                }
                // Update each participating character's live stage bubble & celebratory mood
                _stageCast.update { current ->
                    var updated = current
                    crewProfiles.forEach { prof ->
                        val line = compiled.crewDialogue.lastOrNull { it.characterId == prof.id }
                        updated = HotSpringsTownCast.applySingleCharacterMood(
                            currentCast = updated,
                            characterId = prof.id,
                            mood = if (prof.id == HotSpringsTownCast.zeus.id) CharacterMood.EXCITED else CharacterMood.HAPPY,
                            reason = "Compiled ${chosenItems.size} Research Vault items",
                            speechBubble = line?.text ?: "Compiled ${chosenItems.size} research sources!",
                            targetLabel = compiled.title
                        )
                    }
                    updated
                }
                _researchTaskState.value = TaskUiState.Success("Compiled ${chosenItems.size} saved links & files with $crewNames!")
            } catch (e: TimeoutCancellationException) {
                _researchTaskState.value = TaskUiState.Error("Research compilation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Crew research compilation failed", e)
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Research compilation failed.")
            }
        }
    }

    fun saveCrewCompilationToNotebook() {
        val comp = _latestCrewCompilation.value ?: return
        viewModelScope.launch {
            _researchTaskState.value = TaskUiState.Running("Saving compiled crew research to Gemini Notebook...")
            try {
                val formattedGuide = buildString {
                    appendLine("EXECUTIVE SYNTHESIS (${comp.sourceCount} Saved Video Links & Files)")
                    appendLine(comp.executiveSynthesis)
                    appendLine()
                    appendLine("CROSS-SOURCE CONNECTIONS")
                    comp.crossSourceConnections.forEach { appendLine("• $it") }
                    appendLine()
                    appendLine("ACTIONABLE NEXT STEPS")
                    comp.actionableNextSteps.forEach { appendLine("• $it") }
                }
                val dialogueScript = comp.crewDialogue.joinToString("\n\n") { "${it.speaker}: ${it.text}" }
                repository.saveNotebookEntry(
                    existingId = null,
                    title = comp.title,
                    sourcesText = "Compiled from ${comp.sourceCount} saved Research Vault video links & files.",
                    studyGuide = formattedGuide,
                    audioOverviewScript = dialogueScript
                )
                _researchTaskState.value = TaskUiState.Success("Saved '${comp.title}' into Gemini Notebooks!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed saving notebook.")
            }
        }
    }

    fun refreshLinkedYouTubeVideos(context: Context, overrideAccessToken: String? = null) {
        AccountConnectionsManager.ensureInitialized(context)
        val token = overrideAccessToken ?: AccountConnectionsManager.state.value.youtubeAccessToken
        if (token.isBlank()) {
            _youtubeFetchState.value = TaskUiState.Error("Link your YouTube account in Connected Accounts first, or paste any YouTube URL.")
            return
        }
        viewModelScope.launch {
            _youtubeFetchState.value = TaskUiState.Running("Loading videos & channel stats from YouTube Data API v3...")
            val outcome = AccountConnectionsManager.fetchMyYouTubeAccountVideos(token, contextForQuota = context)
            outcome.fold(
                onSuccess = { (channelTitle, videos) ->
                    _youtubeVideos.value = videos
                    _youtubeFetchState.value = TaskUiState.Success("Loaded ${videos.size} video(s) from '$channelTitle'.")
                    try {
                        repository.upsertServiceConnectionSync(AccountConnectionsManager.toCloudSyncPayload())
                    } catch (_: Exception) {
                    }
                },
                onFailure = { err ->
                    _youtubeFetchState.value = TaskUiState.Error(err.localizedMessage ?: "Could not load YouTube videos.")
                }
            )
        }
    }

    /**
     * Live multi-service subscription & quota synchronization:
     * 1) Queries Anthropic Claude HTTP rate-limit headers if key is connected
     * 2) Queries YouTube Data API v3 channel & quota if OAuth token is active
     * 3) Queries custom accounts (ElevenLabs character quota, GitHub rate limits, Hugging Face PRO, OpenAI)
     * 4) Persists the unified subscription & quota ledger to Cloud Firestore `/service_connections/{uid}`
     */
    fun syncSubscriptionsAndQuotasNow(context: Context) {
        AccountConnectionsManager.ensureInitialized(context)
        viewModelScope.launch {
            _quotaSyncState.value = TaskUiState.Running("Syncing subscriptions, live rate-limit headers & cloud quotas...")
            val summaryNotes = mutableListOf<String>()
            try {
                val claudeKey = AccountConnectionsManager.getActiveAnthropicKey()
                if (claudeKey.isNotBlank()) {
                    AccountConnectionsManager.verifyClaudeApiKeyAndSyncQuota(context, claudeKey)
                        .onSuccess { summaryNotes.add(it) }
                }

                val ytToken = AccountConnectionsManager.state.value.youtubeAccessToken
                if (ytToken.isNotBlank()) {
                    AccountConnectionsManager.fetchMyYouTubeAccountVideos(ytToken, contextForQuota = context)
                        .onSuccess { (ch, vids) ->
                            _youtubeVideos.value = vids
                            summaryNotes.add("YouTube '$ch' (${vids.size} videos)")
                        }
                }

                val customAccounts = AccountConnectionsManager.state.value.otherAccounts
                for (acct in customAccounts) {
                    AccountConnectionsManager.syncCustomAccountSubscription(context, acct)
                        .onSuccess { summaryNotes.add(it) }
                }

                repository.upsertServiceConnectionSync(AccountConnectionsManager.toCloudSyncPayload())
                val detail = if (summaryNotes.isNotEmpty()) {
                    summaryNotes.joinToString(" • ")
                } else {
                    "Synced Gemini, Suno & Sesame subscription quotas to Cloud Firestore!"
                }
                _quotaSyncState.value = TaskUiState.Success(detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Subscription/quota sync failed", e)
                _quotaSyncState.value = TaskUiState.Error(e.localizedMessage ?: "Quota sync encountered an issue.")
            }
        }
    }

    fun resolveSingleYouTubeUrl(rawUrl: String, onResolved: (YouTubeVideoItem) -> Unit) {
        viewModelScope.launch {
            _youtubeFetchState.value = TaskUiState.Running("Fetching YouTube video info...")
            AccountConnectionsManager.fetchYouTubeVideoByUrl(rawUrl).fold(
                onSuccess = { video ->
                    _youtubeVideos.update { existing ->
                        listOf(video) + existing.filterNot { it.videoId == video.videoId }
                    }
                    _youtubeFetchState.value = TaskUiState.Success("Loaded '${video.title}'.")
                    onResolved(video)
                },
                onFailure = { err ->
                    _youtubeFetchState.value = TaskUiState.Error(err.localizedMessage ?: "Invalid YouTube URL.")
                }
            )
        }
    }

    // --- 8. SIMPLIFIED 3-FUNCTION CHARACTER HUB ---
    // Function 1: Adding Songs to the Suno Player
    // Function 2: Creating & Displaying Custom Photos
    // Function 3: Self-Generative Regenerative Farming & Sovereign Living Community Builder

    fun selectCharacterTaskMode(mode: CharacterTaskType) {
        _activeCharacterTaskMode.value = mode
    }

    private fun wardrobeForCharacter(characterId: String): String = when (characterId) {
        HotSpringsTownCast.rainCloud.id -> _rainOutfit.value
        HotSpringsTownCast.zeus.id -> _zeusGear.value
        HotSpringsTownCast.charz.id -> _charzOutfit.value
        else -> HotSpringsTownCast.findProfile(characterId).physicalSpecSummary
    }

    fun characterAddSunoSongsFromLinks(
        context: Context,
        characterId: String,
        batchLinksInput: String,
        customTitlePrefix: String = "",
        autoShufflePlay: Boolean = true
    ) {
        val profile = HotSpringsTownCast.findProfile(characterId)
        val prefix = customTitlePrefix.ifBlank { "${profile.displayName}'s Pick" }
        val parsedList = SunoLinkParser.parseBatchInput(batchLinksInput, prefix)
        if (parsedList.isEmpty()) {
            _sunoTaskState.value = TaskUiState.Error("Paste one or more Suno song URLs (suno.com/song/...) or audio links.")
            return
        }
        viewModelScope.launch {
            _sunoTaskState.value = TaskUiState.Running("${profile.displayName} is adding ${parsedList.size} song(s) to the Suno player...")
            try {
                val enriched = parsedList.map { SunoLinkParser.enrichSunoLinkOnline(it) }
                val backdropUri = SunoPlayerController.galleryBackdropUris.value.firstOrNull().orEmpty()
                val newTracks = enriched.map { link ->
                    SunoTrackItem(
                        id = UUID.randomUUID().toString(),
                        title = link.defaultTitle,
                        styleTags = "Curated by ${profile.displayName} • Suno Player",
                        bpm = 96,
                        lyricsOrNotes = "Added by ${profile.displayName} (${profile.hometownRole}) • ${link.originalInput}",
                        audioSourcePathOrUrl = link.resolvedStreamUrl,
                        isLocalFile = link.resolvedStreamUrl.startsWith("content://") || link.resolvedStreamUrl.startsWith("/"),
                        visualUri = backdropUri
                    )
                }
                SunoPlayerController.addTracksToTop(newTracks)
                _stageCast.update { cast ->
                    HotSpringsTownCast.applySingleCharacterMood(
                        currentCast = cast,
                        characterId = profile.id,
                        mood = CharacterMood.GROOVING,
                        reason = "${profile.displayName} queued ${newTracks.size} Suno track(s)",
                        speechBubble = "Queued ${newTracks.size} song(s) onto the Suno player—let's groove!",
                        targetLabel = "Suno Player"
                    )
                }
                val line = ExplorerDialogueLine(
                    id = "suno_link_${System.currentTimeMillis()}_${profile.id}",
                    speaker = profile.displayName,
                    isZeus = profile.id == HotSpringsTownCast.zeus.id,
                    gestureCue = "queues ${newTracks.size} Suno song(s) onto the porch player",
                    text = "Added ${newTracks.joinToString { "'${it.title}'" }} right to the top of our Suno player!",
                    characterId = profile.id,
                    roleBadge = "${profile.shortBadge} • Suno Player"
                )
                _explorerDialogue.update { (it + line).takeLast(14) }
                if (autoShufflePlay) {
                    SunoPlayerController.playTrack(context.applicationContext, newTracks.first().id)
                }
                _sunoTaskState.value = TaskUiState.Success("${profile.displayName} added ${newTracks.size} song(s) to Suno!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed adding character Suno songs", e)
                _sunoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed adding songs to Suno player.")
            }
        }
    }

    fun characterComposeAndAddSunoSong(
        context: Context,
        characterId: String,
        vibeOrTopic: String,
        autoPlay: Boolean = true
    ) {
        val profile = HotSpringsTownCast.findProfile(characterId)
        val latestCommunityContext = _communityModules.value.take(3).joinToString("; ") { "${it.title} (${it.pillarCategory})" }
        viewModelScope.launch {
            _sunoTaskState.value = TaskUiState.Running("${profile.displayName} is composing & adding a song to the Suno player...")
            _stageCast.update { cast ->
                HotSpringsTownCast.applySingleCharacterMood(
                    currentCast = cast,
                    characterId = profile.id,
                    mood = CharacterMood.THINKING,
                    reason = "Composing Suno song",
                    speechBubble = "Writing a fresh porch & harvest song for the Suno deck...",
                    targetLabel = "Suno Player"
                )
            }
            try {
                val songPlan = aiService.composeCharacterSunoSong(
                    character = profile,
                    vibeOrTopic = vibeOrTopic,
                    communityContextSummary = latestCommunityContext
                )
                val presetIdx = (profile.id.hashCode().and(0x7fffffff)) % 4
                val wavFile = SunoStemSynthesizer.synthesizeBackingStemWav(
                    context = context.applicationContext,
                    titleSlug = songPlan.trackTitle,
                    bpm = songPlan.recommendedBpm,
                    moodPreset = presetIdx
                )
                val newTrack = SunoTrackItem(
                    id = UUID.randomUUID().toString(),
                    title = songPlan.trackTitle,
                    styleTags = "${profile.displayName} • ${songPlan.styleTags}",
                    bpm = songPlan.recommendedBpm,
                    lyricsOrNotes = songPlan.lyricsAndStructure,
                    audioSourcePathOrUrl = wavFile.absolutePath,
                    isLocalFile = true
                )
                SunoPlayerController.addTracksToTop(listOf(newTrack))
                if (autoPlay) {
                    SunoPlayerController.playTrack(context.applicationContext, newTrack.id)
                }
                _stageCast.update { cast ->
                    HotSpringsTownCast.applySingleCharacterMood(
                        currentCast = cast,
                        characterId = profile.id,
                        mood = CharacterMood.GROOVING,
                        reason = "Added '${songPlan.trackTitle}' to Suno player",
                        speechBubble = songPlan.spokenPorchIntro,
                        targetLabel = songPlan.trackTitle
                    )
                }
                val line = ExplorerDialogueLine(
                    id = "suno_comp_${System.currentTimeMillis()}_${profile.id}",
                    speaker = profile.displayName,
                    isZeus = profile.id == HotSpringsTownCast.zeus.id,
                    gestureCue = songPlan.gestureHeadline,
                    text = "${songPlan.spokenPorchIntro} ('${songPlan.trackTitle}' • ${songPlan.recommendedBpm} BPM)",
                    characterId = profile.id,
                    roleBadge = "${profile.shortBadge} • Suno Player"
                )
                _explorerDialogue.update { (it + line).takeLast(14) }
                _sunoTaskState.value = TaskUiState.Success("${profile.displayName} added '${songPlan.trackTitle}' (${songPlan.recommendedBpm} BPM) to Suno!")
                trackUsageAndPushCloud("gemini", 1)
                trackUsageAndPushCloud("suno", 10)
            } catch (e: TimeoutCancellationException) {
                _sunoTaskState.value = TaskUiState.Error("Song composition timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Character Suno composition failed", e)
                _sunoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to compose Suno song.")
            }
        }
    }

    fun characterCreateCustomPhoto(
        characterId: String,
        prompt: String,
        includeCharacterInScene: Boolean = true,
        referenceBitmap: Bitmap? = null
    ) {
        val profile = HotSpringsTownCast.findProfile(characterId)
        val wardrobe = wardrobeForCharacter(profile.id)
        viewModelScope.launch {
            _characterPhotoTaskState.value = TaskUiState.Running(
                "${profile.displayName} is creating your custom NanoBanana 2.1 photo (30–60s)..."
            )
            _stageCast.update { cast ->
                HotSpringsTownCast.applySingleCharacterMood(
                    currentCast = cast,
                    characterId = profile.id,
                    mood = CharacterMood.THINKING,
                    reason = "Framing custom photo",
                    speechBubble = "Framing the light for a custom photo...",
                    targetLabel = "Custom Photo Gallery"
                )
            }
            try {
                val createdPhoto = aiService.createCharacterCustomPhoto(
                    character = profile,
                    userPrompt = prompt,
                    includeCharacterInScene = includeCharacterInScene,
                    characterWardrobe = wardrobe,
                    referenceBitmap = referenceBitmap
                )
                _characterCustomPhotos.update { current -> listOf(createdPhoto) + current }
                _stageCast.update { cast ->
                    HotSpringsTownCast.applySingleCharacterMood(
                        currentCast = cast,
                        characterId = profile.id,
                        mood = CharacterMood.HAPPY,
                        reason = "Created photo '${createdPhoto.title}'",
                        speechBubble = "Developed '${createdPhoto.title}'—check the gallery!",
                        targetLabel = createdPhoto.title
                    )
                }
                val line = ExplorerDialogueLine(
                    id = "photo_${System.currentTimeMillis()}_${profile.id}",
                    speaker = profile.displayName,
                    isZeus = profile.id == HotSpringsTownCast.zeus.id,
                    gestureCue = "pins fresh custom photo '${createdPhoto.title}' to the porch gallery",
                    text = createdPhoto.caption,
                    characterId = profile.id,
                    roleBadge = "${profile.shortBadge} • Custom Photo"
                )
                _explorerDialogue.update { (it + line).takeLast(14) }
                _characterPhotoTaskState.value = TaskUiState.Success("Displayed '${createdPhoto.title}' in Custom Photos!")
                trackUsageAndPushCloud("gemini", 2)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Custom photo timed out", e)
                _characterPhotoTaskState.value = TaskUiState.Error("Custom photo generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom photo generation failed", e)
                _characterPhotoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Custom photo generation failed.")
            }
        }
    }

    fun selfGenerateNextCommunityModule(
        preferredCharacterId: String? = null,
        optionalSeedDirection: String = "",
        alsoCreateCustomPhoto: Boolean = false
    ) {
        if (_communityBuildState.value is TaskUiState.Running) return
        viewModelScope.launch {
            executeSingleCommunityGenerationStep(
                preferredCharacterId = preferredCharacterId,
                optionalSeedDirection = optionalSeedDirection,
                alsoCreateCustomPhoto = alsoCreateCustomPhoto
            )
        }
    }

    fun setAutoEvolveCommunity(enabled: Boolean, autoCreatePhotos: Boolean = false) {
        if (!enabled) {
            _isAutoEvolvingCommunity.value = false
            autoEvolveJob?.cancel()
            autoEvolveJob = null
            return
        }
        if (_isAutoEvolvingCommunity.value && autoEvolveJob?.isActive == true) return
        _isAutoEvolvingCommunity.value = true
        autoEvolveJob = viewModelScope.launch {
            val rotationOrder = listOf(
                HotSpringsTownCast.rainCloud.id,
                HotSpringsTownCast.charz.id,
                HotSpringsTownCast.maeveHolloway.id,
                HotSpringsTownCast.booneWhitaker.id,
                HotSpringsTownCast.silasCreekmore.id,
                HotSpringsTownCast.zeus.id,
                HotSpringsTownCast.djShortleaf.id,
                HotSpringsTownCast.joleneCarver.id
            )
            try {
                while (isActive && _isAutoEvolvingCommunity.value) {
                    val nextLeaderId = rotationOrder[autoRotationIndex % rotationOrder.size]
                    autoRotationIndex++
                    val ok = executeSingleCommunityGenerationStep(
                        preferredCharacterId = nextLeaderId,
                        optionalSeedDirection = "",
                        alsoCreateCustomPhoto = autoCreatePhotos
                    )
                    if (!ok) {
                        // Pause auto-evolution cleanly if an API error/quota limit hits so we never spin on errors
                        _isAutoEvolvingCommunity.value = false
                        break
                    }
                    delay(8_500L)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAutoEvolvingCommunity.value = false
            }
        }
    }

    private suspend fun executeSingleCommunityGenerationStep(
        preferredCharacterId: String?,
        optionalSeedDirection: String,
        alsoCreateCustomPhoto: Boolean
    ): Boolean {
        val leader = if (!preferredCharacterId.isNullOrBlank()) {
            HotSpringsTownCast.findProfile(preferredCharacterId)
        } else {
            val all = HotSpringsTownCast.allCharacters
            all[autoRotationIndex++ % all.size]
        }
        val activeCrew = _stageCast.value.map { it.profile }
        val existing = _communityModules.value

        _communityBuildState.value = TaskUiState.Running(
            "${leader.displayName} is self-generating Step #${(existing.maxOfOrNull { it.stepNumber } ?: 0) + 1} for the Regenerative & Sovereign Community..."
        )
        _stageCast.update { cast ->
            HotSpringsTownCast.applySingleCharacterMood(
                currentCast = cast,
                characterId = leader.id,
                mood = CharacterMood.THINKING,
                reason = "Designing regenerative & sovereign living module",
                speechBubble = "Mapping the next regenerative homestead build...",
                targetLabel = "Regen Community"
            )
        }

        return try {
            var newModule = aiService.selfGenerateRegenerativeCommunityModule(
                leadCharacter = leader,
                stageCrew = activeCrew,
                existingModules = existing,
                optionalSeedDirection = optionalSeedDirection
            )
            if (alsoCreateCustomPhoto) {
                _communityBuildState.value = TaskUiState.Running(
                    "Rendering custom photo for '${newModule.title}' (30–60s)..."
                )
                val bmp = aiService.generateNanoBananaImage(newModule.visualPhotoPrompt, null)
                newModule = newModule.copy(customPhoto = bmp)
                val galleryEntry = CharacterCustomPhoto(
                    id = "photo_regen_${newModule.id}",
                    characterId = leader.id,
                    characterName = leader.displayName,
                    title = newModule.title,
                    caption = "${newModule.pillarCategory}: ${newModule.spokenPorchUpdate}",
                    promptUsed = newModule.visualPhotoPrompt,
                    bitmap = bmp
                )
                _characterCustomPhotos.update { listOf(galleryEntry) + it }
            }

            _communityModules.update { current -> listOf(newModule) + current }
            _stageCast.update { cast ->
                HotSpringsTownCast.applySingleCharacterMood(
                    currentCast = cast,
                    characterId = leader.id,
                    mood = if (leader.id == HotSpringsTownCast.zeus.id) CharacterMood.EXCITED else CharacterMood.HAPPY,
                    reason = "Built Step #${newModule.stepNumber}: ${newModule.title}",
                    speechBubble = newModule.spokenPorchUpdate,
                    targetLabel = newModule.title
                )
            }
            val line = ExplorerDialogueLine(
                id = "regen_turn_${newModule.id}",
                speaker = leader.displayName,
                isZeus = leader.id == HotSpringsTownCast.zeus.id,
                gestureCue = newModule.gestureHeadline,
                text = "${newModule.spokenPorchUpdate} — ${newModule.blueprintSummary}",
                characterId = leader.id,
                roleBadge = "Step #${newModule.stepNumber} • ${newModule.pillarCategory}"
            )
            _explorerDialogue.update { (it + line).takeLast(14) }
            publishMilestoneCommunityMessage(module = newModule, leader = leader)
            _communityBuildState.value = TaskUiState.Success(
                "Step #${newModule.stepNumber} built by ${leader.displayName}: ${newModule.title}"
            )
            trackUsageAndPushCloud("gemini", if (alsoCreateCustomPhoto) 3 else 1)
            true
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Community self-generation timed out", e)
            _communityBuildState.value = TaskUiState.Error("Community blueprint timed out after 60 seconds.")
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Community self-generation failed", e)
            _communityBuildState.value = TaskUiState.Error(e.localizedMessage ?: "Community generation failed.")
            false
        }
    }

    private fun publishMilestoneCommunityMessage(
        module: RegenerativeCommunityModule,
        leader: com.example.ui.characters.VirtualCharacterProfile
    ) {
        val message = CommunityMilestoneNotification(
            id = "cmsg_${System.currentTimeMillis()}_${leader.id}",
            characterId = leader.id,
            characterName = leader.displayName,
            characterRoleBadge = leader.shortBadge,
            milestoneTitle = "Milestone #${module.stepNumber}: ${module.title}",
            experimentDomain = module.pillarCategory,
            communityMessage = module.communityMilestoneMessage.ifBlank { module.spokenPorchUpdate },
            copperAndFrequencySpec = listOf(module.materialsAndCopperSpecs, module.frequencyAndEnergyMetrics)
                .filter { it.isNotBlank() }
                .joinToString(" • "),
            linkedModuleId = module.id,
            stepNumber = module.stepNumber,
            isRead = false
        )
        _communityMessageHistory.update { current -> (listOf(message) + current).take(25) }
        showFloatingCommunityMessage(message)
    }

    fun showFloatingCommunityMessage(notification: CommunityMilestoneNotification) {
        _floatingCommunityMessage.value = notification
        floatingDismissJob?.cancel()
        floatingDismissJob = viewModelScope.launch {
            delay(10_500L)
            if (_floatingCommunityMessage.value?.id == notification.id) {
                _floatingCommunityMessage.value = null
            }
        }
    }

    fun dismissFloatingCommunityMessage(markRead: Boolean = true) {
        floatingDismissJob?.cancel()
        val current = _floatingCommunityMessage.value
        _floatingCommunityMessage.value = null
        if (markRead && current != null) {
            markCommunityMessageRead(current.id)
        }
    }

    fun markCommunityMessageRead(messageId: String) {
        _communityMessageHistory.update { list ->
            list.map { if (it.id == messageId) it.copy(isRead = true) else it }
        }
    }

    fun markAllCommunityMessagesRead() {
        _communityMessageHistory.update { list ->
            list.map { it.copy(isRead = true) }
        }
    }

    fun broadcastModuleMilestoneNotification(moduleId: String) {
        val target = _communityModules.value.firstOrNull { it.id == moduleId } ?: return
        val leader = HotSpringsTownCast.findProfile(target.leadCharacterId)
        publishMilestoneCommunityMessage(target, leader)
    }

    fun createPhotoForCommunityModule(moduleId: String) {
        val target = _communityModules.value.firstOrNull { it.id == moduleId } ?: return
        val leader = HotSpringsTownCast.findProfile(target.leadCharacterId)
        viewModelScope.launch {
            _characterPhotoTaskState.value = TaskUiState.Running(
                "${leader.displayName} is photographing '${target.title}' (30–60s)..."
            )
            try {
                val bmp = aiService.generateNanoBananaImage(target.visualPhotoPrompt, null)
                _communityModules.update { list ->
                    list.map { if (it.id == moduleId) it.copy(customPhoto = bmp) else it }
                }
                val photoItem = CharacterCustomPhoto(
                    id = "photo_mod_${System.currentTimeMillis()}",
                    characterId = leader.id,
                    characterName = leader.displayName,
                    title = target.title,
                    caption = "${target.pillarCategory} • ${target.ecosystemSynergy}",
                    promptUsed = target.visualPhotoPrompt,
                    bitmap = bmp
                )
                _characterCustomPhotos.update { listOf(photoItem) + it }
                _characterPhotoTaskState.value = TaskUiState.Success("Created & displayed photo for '${target.title}'!")
                trackUsageAndPushCloud("gemini", 2)
            } catch (e: TimeoutCancellationException) {
                _characterPhotoTaskState.value = TaskUiState.Error("Photo generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Module photo generation failed", e)
                _characterPhotoTaskState.value = TaskUiState.Error(e.localizedMessage ?: "Failed to create module photo.")
            }
        }
    }

    private fun <T> Flow<T>.toDataStateFlow(fallbackError: String): StateFlow<DataState<T>> =
        this.map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, fallbackError, root)
                emit(DataState.Error(root.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading
            )

    companion object {
        fun provideFactory(userId: String, userName: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StudioViewModel(
                    repository = FlowStackRepository(db),
                    aiService = AiOrchestratorService(),
                    currentUserId = userId,
                    currentUserName = userName,
                    appContext = app.applicationContext
                )
            }
        }

        private fun defaultStarterNodes(): List<WorkflowNodeData> = listOf(
            WorkflowNodeData(
                nodeId = "n_ingest",
                serviceType = AiServiceType.VIDEO_INGESTION.name,
                label = "Long Video Ingest",
                modelName = "gemini-3.8-flash",
                systemInstruction = AiServiceType.VIDEO_INGESTION.defaultPrompt,
                temperatureTenths = 6L,
                posX = 24.0,
                posY = 36.0
            ),
            WorkflowNodeData(
                nodeId = "n_trends",
                serviceType = AiServiceType.TREND_DETECTOR.name,
                label = "Theme & Trend Radar",
                modelName = "gemini-3.8-flash",
                systemInstruction = AiServiceType.TREND_DETECTOR.defaultPrompt,
                temperatureTenths = 7L,
                posX = 220.0,
                posY = 128.0
            ),
            WorkflowNodeData(
                nodeId = "n_voice",
                serviceType = AiServiceType.VOICEOVER_GENERATION.name,
                label = "Off-Screen Voiceover",
                modelName = "gemini-3.8-flash",
                systemInstruction = AiServiceType.VOICEOVER_GENERATION.defaultPrompt,
                temperatureTenths = 7L,
                posX = 48.0,
                posY = 236.0
            ),
            WorkflowNodeData(
                nodeId = "n_social",
                serviceType = AiServiceType.COMMUNITY_PUBLISHER.name,
                label = "Q&A + Poll Seeder",
                modelName = "gemini-3.5-flash-lite",
                systemInstruction = AiServiceType.COMMUNITY_PUBLISHER.defaultPrompt,
                temperatureTenths = 6L,
                posX = 232.0,
                posY = 330.0
            )
        )

        private fun defaultStarterEdges(): List<WorkflowEdgeData> = listOf(
            WorkflowEdgeData("e_1", "n_ingest", "n_trends"),
            WorkflowEdgeData("e_2", "n_trends", "n_voice"),
            WorkflowEdgeData("e_3", "n_voice", "n_social")
        )

        private fun defaultExplorerPortals(): List<ExplorerPortalStop> = listOf(
            ExplorerPortalStop(
                id = "web_android_ai",
                title = "Android AI Hub",
                category = "Live Website",
                urlOrWorkspaceKey = "https://developer.android.com/ai",
                isExternalWebsite = true,
                description = "Official Android developer guides for generative AI, multimodal prompts, and creative app architectures."
            ),
            ExplorerPortalStop(
                id = "web_wiki_genai",
                title = "Generative AI Encyclopedia",
                category = "Live Website",
                urlOrWorkspaceKey = "https://en.m.wikipedia.org/wiki/Generative_artificial_intelligence",
                isExternalWebsite = true,
                description = "Deep reference overview of multimodal models, video synthesis, audio generation, and agentic pipelines."
            ),
            ExplorerPortalStop(
                id = "web_hf_spaces",
                title = "Hugging Face Spaces",
                category = "Live Website",
                urlOrWorkspaceKey = "https://huggingface.co/spaces",
                isExternalWebsite = true,
                description = "Community-built interactive AI demos across vision, music, voice, and LLM workflows."
            ),
            ExplorerPortalStop(
                id = "web_github_kotlin",
                title = "GitHub Trending Kotlin",
                category = "Live Website",
                urlOrWorkspaceKey = "https://github.com/trending/kotlin",
                isExternalWebsite = true,
                description = "Trending open-source Kotlin and Compose tools, libraries, and developer workflows."
            ),
            ExplorerPortalStop(
                id = "plat_stacker",
                title = "My Visual AI Stacker",
                category = "Platform Workspace",
                urlOrWorkspaceKey = "WORKSPACE_STACKER",
                isExternalWebsite = false,
                description = "Inspect the nodes, model parameters, and wires currently arranged on your FlowStack canvas."
            ),
            ExplorerPortalStop(
                id = "plat_overload",
                title = "Video Overload & Trend Radar",
                category = "Platform Workspace",
                urlOrWorkspaceKey = "WORKSPACE_OVERLOAD",
                isExternalWebsite = false,
                description = "Review your latest long-video executive summary, emerging trend score, and off-screen voiceover script."
            ),
            ExplorerPortalStop(
                id = "plat_medialab",
                title = "Media Lab, Notebook & Suno",
                category = "Platform Workspace",
                urlOrWorkspaceKey = "WORKSPACE_MEDIALAB",
                isExternalWebsite = false,
                description = "Explore your NanoBanana scenes, Gemini Notebooks, Claude Code snippets, Suno tracks, and Sesame voice turns."
            ),
            ExplorerPortalStop(
                id = "plat_community",
                title = "Community Q&A, Forums & Polls",
                category = "Platform Workspace",
                urlOrWorkspaceKey = "WORKSPACE_COMMUNITY",
                isExternalWebsite = false,
                description = "Check audience questions, discussion threads, and live poll votes linked to published video digests."
            )
        )

        private fun defaultInitialExplorerDialogue(): List<ExplorerDialogueLine> = listOf(
            ExplorerDialogueLine(
                id = "init_1",
                speaker = "Rain Cloud",
                isZeus = false,
                gestureCue = "unrolls Ouachita contour map on the cedar porch table",
                text = "Welcome to Gathering Energy in the Rainy Clouds! Our crew's tasks are streamlined to three things we love: queueing Suno songs, creating custom photos, and self-generating our regenerative farming & sovereign living community!",
                characterId = "rain_cloud",
                roleBadge = "5'7\" • Creator"
            ),
            ExplorerDialogueLine(
                id = "init_2",
                speaker = "Zeus",
                isZeus = true,
                gestureCue = "perks one ear up, wags white-tipped tail & taps med-lg paw on the soil map",
                text = "Collar translator loud and clear! I've already scouted the south-facing creek ridge for berry guilds and clean spring water!",
                characterId = "zeus",
                roleBadge = "60lb Hound"
            ),
            ExplorerDialogueLine(
                id = "init_3",
                speaker = "Charz",
                isZeus = false,
                gestureCue = "sets 9/16\" wrench beside solar charge controller in Shirt-M plaid flannel",
                text = "Hands-on sovereign living, repairable tools, solar micro-grids, and Suno porch jammin' sessions—no politics, just neighbors building something real together.",
                characterId = "charz_learner",
                roleBadge = "Steward • Shirt M"
            ),
            ExplorerDialogueLine(
                id = "init_4",
                speaker = "Maeve",
                isZeus = false,
                gestureCue = "sets heirloom seed jars & sassafras tea on the porch rail",
                text = "Tap Self-Generate or flip on Auto-Evolve anytime, and we'll keep expanding our living soil, seed bank, and homestead blueprints step by step.",
                characterId = "maeve_herbalist",
                roleBadge = "Herbalist"
            )
        )

        private fun defaultInitialCommunityMessages(): List<CommunityMilestoneNotification> = listOf(
            CommunityMilestoneNotification(
                id = "cmsg_init_1",
                characterId = "silas_tinkerer",
                characterName = "Silas",
                characterRoleBadge = "Quartz Tinker",
                milestoneTitle = "Milestone #2: Telluric Copper-Zinc Earth Battery & 432Hz Basin",
                experimentDomain = "Lost & Ambient Energy",
                communityMessage = "Bench milestone reached! Paired Stubblefield-era copper earth rods with a 432Hz cymatic spring basin — steady 1.8V ambient trickle on the meter!",
                copperAndFrequencySpec = "8-AWG spiral copper + zinc ground plates • 432Hz/528Hz water chime",
                linkedModuleId = "regen_anchor_2",
                stepNumber = 2,
                isRead = false
            )
        )

        private fun defaultStarterCommunityModules(): List<RegenerativeCommunityModule> = listOf(
            RegenerativeCommunityModule(
                id = "regen_anchor_2",
                stepNumber = 2,
                leadCharacterId = "silas_tinkerer",
                leadCharacterName = "Silas",
                collaboratorNames = listOf("Charz", "Maeve", "Rain Cloud"),
                pillarCategory = "Lost & Ambient Energy",
                title = "Telluric Copper-Zinc Earth Battery + 432Hz Cymatic Basin",
                blueprintSummary = "Revives early telluric earth-battery research using paired bare copper coils and zinc ground plates buried in compost-rich mineral clay, bridged into a 432Hz & 528Hz cymatic copper bowl that primes heirloom seeds and spring water.",
                oldKnowledgeRoot = "Nathan Stubblefield telluric earth-battery patents + ancient resonant copper water vessels combined with open-source INA219 voltage logging",
                materialsAndCopperSpecs = "8-AWG annealed bare copper spirals, zinc earth rods, quartz-basalt grit bed, spun copper acoustic basin",
                frequencyAndEnergyMetrics = "1.8V steady ambient telluric potential + 432Hz / 528Hz resonant seed-priming tone",
                sovereignLivingSteps = listOf(
                    "Sink bare 8-AWG copper spiral coils and zinc plates 24 inches apart in damp paramagnetic basalt soil.",
                    "Log open-circuit voltage and micro-amp trickle across rain and dry cycles with an open-source multimeter.",
                    "Mount the spun copper cymatic water bowl over the piezo transducer tuned to 432Hz and 528Hz for 15-minute seed soaks."
                ),
                ecosystemSynergy = "Feeds low-voltage trickle energy to greenhouse telemetry and delivers structured, frequency-primed water into Step #1's electroculture swales.",
                spokenPorchUpdate = "Milestone #2 logged! Telluric copper coils & 432Hz cymatic spring water are buzzing cleanly!",
                communityMilestoneMessage = "Bench milestone reached! Paired Stubblefield copper earth rods with a 432Hz cymatic basin — 1.8V ambient reading on the meter!",
                gestureHeadline = "probes copper earth-coil leads with his brass quartz loupe",
                visualPhotoPrompt = "Golden-hour workshop bench in pine woods with gleaming hand-wound bare copper electroculture spirals, zinc plates in mineral clay, and a glowing water-filled copper singing bowl rippling in geometric cymatic patterns, no text in image"
            ),
            RegenerativeCommunityModule(
                id = "regen_anchor_1",
                stepNumber = 1,
                leadCharacterId = "rain_cloud",
                leadCharacterName = "Rain Cloud",
                collaboratorNames = listOf("Charz", "Maeve", "Ranger Boone", "Zeus"),
                pillarCategory = "Electroculture & Copper",
                title = "Christofleau Copper Sky-Collectors & Keyline Food Forest",
                blueprintSummary = "Pairs 1920s Justin Christofleau atmospheric copper antennas and Lakhovsky open-loop copper rings with passive rainwater keyline swales, channeling atmospheric charge and basalt paramagnetism directly to young orchard roots.",
                oldKnowledgeRoot = "Justin Christofleau & Georges Lakhovsky early-1900s electroculture copper antennas paired with keyline permaculture",
                materialsAndCopperSpecs = "10-AWG bare copper Fibonacci spirals, cedar collector masts, open-loop sapling rings, crushed basalt rock dust",
                frequencyAndEnergyMetrics = "Atmospheric DC potential gradient + root-zone soil moisture & stem vigor control-bed tracking",
                sovereignLivingSteps = listOf(
                    "Wind clockwise bare copper spiral antennas on cedar masts oriented toward the north-south magnetic axis.",
                    "Place open-loop Lakhovsky copper rings 2 inches above topsoil around half the pawpaw & chestnut guilds, keeping an un-coiled control row.",
                    "Compare germination speed, leaf Brix readings, and drought resilience weekly in the open community log."
                ),
                ecosystemSynergy = "Boosts paramagnetic soil conductivity and pairs with Step #2's 432Hz cymatic water and earth-battery field sensors.",
                spokenPorchUpdate = "Step #1 is live: copper Fibonacci sky-collectors standing tall over our keyline food forest!",
                communityMilestoneMessage = "Field milestone #1: Raised the copper Christofleau electroculture spires over the keyline food forest!",
                gestureHeadline = "coils shining 10-AWG copper Fibonacci spiral along the cedar mast",
                visualPhotoPrompt = "Golden-hour photograph of gleaming hand-wound copper electroculture spiral antennas on cedar poles rising through lush terraced permaculture beds in misty pine mountains, no text in image"
            )
        )
    }
}
