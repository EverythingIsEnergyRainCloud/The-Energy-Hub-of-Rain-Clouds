package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.ai.AiOrchestratorService
import com.example.data.ai.OverloadAnalysisResult
import com.example.data.model.AiServiceType
import com.example.data.model.ContentDigest
import com.example.data.model.ExplorerDialogueLine
import com.example.data.model.ExplorerPortalStop
import com.example.data.model.ForumPost
import com.example.data.model.NodeRunStatus
import com.example.data.model.NotebookEntry
import com.example.data.model.Poll
import com.example.data.model.QaItem
import com.example.data.model.SesameChatTurn
import com.example.data.model.SunoTrackItem
import com.example.data.model.VideoStoryboardScene
import com.example.data.model.Workflow
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.example.data.repository.FlowStackRepository
import com.example.media.SunoStemSynthesizer
import com.example.media.VideoClipEncoder
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.CharacterPose
import com.example.ui.characters.CharacterStageInstance
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.UiAnchorZone
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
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
    val currentUserName: String
) : ViewModel() {

    // --- 1. VISUAL WORKFLOW BUILDER STATE ---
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

    private val _sunoTracks = MutableStateFlow<List<SunoTrackItem>>(emptyList())
    val sunoTracks: StateFlow<List<SunoTrackItem>> = _sunoTracks.asStateFlow()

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

    private val _explorerDialogue = MutableStateFlow(defaultInitialExplorerDialogue())
    val explorerDialogue: StateFlow<List<ExplorerDialogueLine>> = _explorerDialogue.asStateFlow()

    private val _explorerTaskState = MutableStateFlow<TaskUiState>(TaskUiState.Idle)
    val explorerTaskState: StateFlow<TaskUiState> = _explorerTaskState.asStateFlow()

    private val _explorerPostcardBitmap = MutableStateFlow<Bitmap?>(null)
    val explorerPostcardBitmap: StateFlow<Bitmap?> = _explorerPostcardBitmap.asStateFlow()

    // --- 3C. COMPOSE CHARACTER RENDERING STAGE & HOT SPRINGS CREW STATE ---
    private val _stageCast = MutableStateFlow(HotSpringsTownCast.buildInitialStageCast())
    val stageCast: StateFlow<List<CharacterStageInstance>> = _stageCast.asStateFlow()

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
            "Explorers" to _explorerTaskState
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
                _sunoTracks.update { listOf(item) + it }
                _sunoTaskState.value = TaskUiState.Success("Composed '${comp.trackTitle}' (${comp.recommendedBpm} BPM).")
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
        _sunoTracks.update { listOf(item) + it }
        _stageCast.update { cast ->
            HotSpringsTownCast.applyActivityMood(
                currentCast = cast,
                rainMood = CharacterMood.GROOVING,
                zeusMood = CharacterMood.GROOVING,
                reason = "Loaded '${item.title}' into Suno player"
            )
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

    // --- 6. RAIN CLOUD & ZEUS VIRTUAL EXPLORER ACTIONS ---
    fun updateExplorerWardrobe(newRainOutfit: String, newZeusGear: String) {
        _rainOutfit.value = newRainOutfit
        _zeusGear.value = newZeusGear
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
            val sunoInfo = _sunoTracks.value.firstOrNull()?.let { "Latest Suno track: '${it.title}' (${it.bpm} BPM, ${it.styleTags})" } ?: "Suno Music Player ready"
            val sesameLast = _sesameTurns.value.lastOrNull()?.message?.take(200).orEmpty()
            "Media Lab Suite: NanoBanana 2.1 Photo & Short Video Clip Encoder (${_storyboardScenes.value.size} storyboard scenes), Gemini Notebook ($nbCount saved notebooks), Claude Code workbench, $sunoInfo, and Sesame Voice Co-Host ('$sesameLast')."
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
                    currentUserName = userName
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
                gestureCue = "adjusts indigo wide-brim hat & points cyan reticle at portal",
                text = "Alright Zeus, size-9 sneakers laced and our Quartz & Pine porch crew is gathered! Which website or FlowStack workspace should we scout first?",
                characterId = "rain_cloud",
                roleBadge = "5'7\" • Creator"
            ),
            ExplorerDialogueLine(
                id = "init_2",
                speaker = "Zeus",
                isZeus = true,
                gestureCue = "perks one ear up, wags white-tipped tail & taps med-lg paw",
                text = "Collar translator loud and clear, Rain Cloud! One ear perked for trends and paws ready to boop any UI card we inspect!",
                characterId = "zeus",
                roleBadge = "60lb Hound"
            ),
            ExplorerDialogueLine(
                id = "init_3",
                speaker = "DJ Shortleaf",
                isZeus = false,
                gestureCue = "cues warm 92-BPM Ouachita pine lo-fi vinyl on the porch deck",
                text = "Got the twilight Hot Springs vinyl spinning smooth behind y'all—pick any page or workflow node and we'll break down the rhythm together.",
                characterId = "dj_shortleaf",
                roleBadge = "Porch DJ"
            ),
            ExplorerDialogueLine(
                id = "init_4",
                speaker = "Maeve",
                isZeus = false,
                gestureCue = "lifts steaming Bathhouse Row sassafras tea mason jar",
                text = "And if a big ol' website tries giving you content overload, me and Ranger Boone'll help distill it nice and clear.",
                characterId = "maeve_herbalist",
                roleBadge = "Herbalist"
            )
        )
    }
}
