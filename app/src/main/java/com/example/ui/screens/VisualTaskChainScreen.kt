package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.model.AiServiceType
import com.example.data.model.NodeRunStatus
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState

private data class LiveWorkflowMonitorItem(
    val id: String,
    val title: String,
    val serviceBadge: String,
    val statusLabel: String,
    val isRunning: Boolean,
    val accent: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualTaskChainPane(
    viewModel: StudioViewModel,
    onEditNode: (WorkflowNodeData) -> Unit,
    onOpenAccountsSheet: () -> Unit,
    onOpenResearchVault: () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        AccountConnectionsManager.ensureInitialized(context)
    }

    val accountsState by AccountConnectionsManager.state.collectAsStateWithLifecycle()
    val quotaSyncState by viewModel.quotaSyncState.collectAsStateWithLifecycle()

    val workflowName by viewModel.workflowName.collectAsStateWithLifecycle()
    val nodes by viewModel.canvasNodes.collectAsStateWithLifecycle()
    val edges by viewModel.canvasEdges.collectAsStateWithLifecycle()
    val nodeStatuses by viewModel.nodeStatuses.collectAsStateWithLifecycle()
    val nodeOutputs by viewModel.nodeOutputs.collectAsStateWithLifecycle()
    val runState by viewModel.workflowRunState.collectAsStateWithLifecycle()
    val outputBitmap by viewModel.workflowOutputBitmap.collectAsStateWithLifecycle()
    val sharedPayload by viewModel.sharedChainPayload.collectAsStateWithLifecycle()
    val savedWorkflowsState by viewModel.savedWorkflows.collectAsStateWithLifecycle()

    // Live cross-service states for the Active AI Workflows Monitor
    val overloadState by viewModel.overloadState.collectAsStateWithLifecycle()
    val latestOverload by viewModel.latestOverloadResult.collectAsStateWithLifecycle()
    val researchTaskState by viewModel.researchTaskState.collectAsStateWithLifecycle()
    val latestCompilation by viewModel.latestCrewCompilation.collectAsStateWithLifecycle()
    val researchItemsState by viewModel.researchItems.collectAsStateWithLifecycle()
    val youtubeVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle()
    val communityModules by viewModel.communityModules.collectAsStateWithLifecycle()
    val communityBuildState by viewModel.communityBuildState.collectAsStateWithLifecycle()
    val isAutoEvolving by viewModel.isAutoEvolvingCommunity.collectAsStateWithLifecycle()
    val characterPhotos by viewModel.characterCustomPhotos.collectAsStateWithLifecycle()
    val sunoTracks by viewModel.sunoTracks.collectAsStateWithLifecycle()

    // Drag-and-drop state: supports BOTH drag-to-reorder AND drag-onto-card-to-chain!
    var draggingNodeId by remember { mutableStateOf<String?>(null) }
    var dragModeIsLinkOntoTarget by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var hoveredTargetNodeId by remember { mutableStateOf<String?>(null) }
    val cardWindowBounds = remember { mutableStateMapOf<String, Rect>() }

    // Dragging a new service chip from palette onto a task card
    var draggingPaletteService by remember { mutableStateOf<AiServiceType?>(null) }
    var paletteDragPointerWindow by remember { mutableStateOf<Offset?>(null) }

    var insertAfterNodeId by remember { mutableStateOf<String?>(null) }

    val activeWorkflowMonitors = remember(
        workflowName, nodes.size, edges.size, runState, overloadState,
        communityModules.size, communityBuildState, isAutoEvolving, characterPhotos.size, sunoTracks.size
    ) {
        buildList {
            add(
                LiveWorkflowMonitorItem(
                    id = "wf_chain",
                    title = workflowName,
                    serviceBadge = "${nodes.size} Tasks • ${edges.size} Links",
                    statusLabel = when (val r = runState) {
                        is TaskUiState.Running -> r.stepMessage
                        is TaskUiState.Success -> "Completed Run"
                        is TaskUiState.Error -> "Needs Attention"
                        TaskUiState.Idle -> "Active Chain Ready"
                    },
                    isRunning = runState is TaskUiState.Running,
                    accent = ElectricCyan
                )
            )
            add(
                LiveWorkflowMonitorItem(
                    id = "wf_overload",
                    title = "Video Overload & Voiceover Agent",
                    serviceBadge = "Gemini Multimodal",
                    statusLabel = when (val o = overloadState) {
                        is TaskUiState.Running -> o.stepMessage
                        is TaskUiState.Success -> "Digest & Script Ready"
                        is TaskUiState.Error -> "Error"
                        TaskUiState.Idle -> "Standby"
                    },
                    isRunning = overloadState is TaskUiState.Running,
                    accent = SignalAmber
                )
            )
            add(
                LiveWorkflowMonitorItem(
                    id = "wf_crew",
                    title = "Crew: Suno • Photos • Regen Community",
                    serviceBadge = "${communityModules.size} Builds • ${characterPhotos.size} Photos • ${sunoTracks.size} Songs",
                    statusLabel = when {
                        communityBuildState is TaskUiState.Running -> (communityBuildState as TaskUiState.Running).stepMessage
                        isAutoEvolving -> "Auto-Evolving Sovereign Community..."
                        else -> "Step #${communityModules.firstOrNull()?.stepNumber ?: 1} Active"
                    },
                    isRunning = communityBuildState is TaskUiState.Running || isAutoEvolving,
                    accent = MintSuccess
                )
            )
        }
    }

    val quotas = remember(accountsState) { accountsState.buildQuotaList() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("visual_task_chain_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Cross-Service Connectivity & Subscription/Quota Sync Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    RoundedCornerShape(20.dp)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SERVICE BRIDGE & SUBSCRIPTION QUOTAS",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = "${accountsState.connectedServiceCount} Services Connected • ${accountsState.lastQuotaSyncLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = { viewModel.syncSubscriptionsAndQuotasNow(context) },
                                enabled = quotaSyncState !is TaskUiState.Running,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("chain_sync_quotas_button")
                            ) {
                                if (quotaSyncState is TaskUiState.Running) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.CloudSync, contentDescription = "Sync quotas", modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("Sync", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onOpenAccountsSheet,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("chain_open_accounts_button")
                            ) {
                                Icon(Icons.Default.ManageAccounts, contentDescription = "Accounts", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Login", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (quotaSyncState is TaskUiState.Success) {
                        Text(
                            text = (quotaSyncState as TaskUiState.Success).summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quotas, key = { it.serviceKey }) { q ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .width(168.dp)
                                    .clickable { onOpenAccountsSheet() }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(q.serviceName, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.weight(1f))
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (q.isConnected) MintSuccess else SignalAmber)
                                        )
                                    }
                                    Text(
                                        text = q.tierName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        maxLines = 1
                                    )
                                    LinearProgressIndicator(
                                        progress = { q.usageFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = if (q.usageFraction > 0.85f) SignalAmber else MintSuccess
                                    )
                                    Text(
                                        text = "${q.remainingUnits} left of ${q.limitUnits} ${q.unitLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Active AI Workflows Telemetry Monitor
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE AI WORKFLOWS",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalAmber
                    )
                    val savedList = (savedWorkflowsState as? DataState.Success)?.data.orEmpty()
                    if (savedList.isNotEmpty()) {
                        Text(
                            text = "${savedList.size} Cloud Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(activeWorkflowMonitors, key = { it.id }) { monitor ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(235.dp)
                                .border(
                                    width = if (monitor.isRunning) 1.6.dp else 1.dp,
                                    color = if (monitor.isRunning) monitor.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(monitor.serviceBadge, style = MaterialTheme.typography.labelSmall, color = monitor.accent)
                                    if (monitor.isRunning) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = monitor.accent)
                                    } else {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = monitor.accent, modifier = Modifier.size(15.dp))
                                    }
                                }
                                Text(monitor.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    text = monitor.statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (monitor.isRunning) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Also show Cloud-Saved Workflows right in the Active Workflows row for 1-tap switching!
                    val savedList = (savedWorkflowsState as? DataState.Success)?.data.orEmpty()
                    items(savedList, key = { "saved_${it.id}" }) { wf ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(210.dp)
                                .clickable { viewModel.loadWorkflowOntoCanvas(wf) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("CLOUD WORKFLOW • ${wf.runCount} runs", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                Text(wf.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text("${wf.nodes.size} chained tasks • Tap to activate", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                            }
                        }
                    }
                }
            }
        }

        // 3. Drag-and-Drop Task Palette & Mode Switcher (Reorder vs Drop-onto-Card Link)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DRAG-AND-DROP TASK CHAINING (${nodes.size}/15 TASKS • ${edges.size} LINKS)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan
                            )
                            Text(
                                text = if (dragModeIsLinkOntoTarget) {
                                    "Link Mode: Drag any task's handle directly onto another task card to chain them!"
                                } else {
                                    "Pipeline Mode: Drag any task's handle up/down to reorder & auto-chain sequence!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !dragModeIsLinkOntoTarget,
                            onClick = { dragModeIsLinkOntoTarget = false },
                            label = { Text("Drag to Reorder & Chain") },
                            leadingIcon = { Icon(Icons.Default.DragIndicator, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("mode_drag_reorder")
                        )
                        FilterChip(
                            selected = dragModeIsLinkOntoTarget,
                            onClick = { dragModeIsLinkOntoTarget = true },
                            label = { Text("Drag Onto Task to Link") },
                            leadingIcon = { Icon(Icons.Default.Cable, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("mode_drag_link")
                        )
                        AssistChip(
                            onClick = { viewModel.autoChainAllTasksSequentially() },
                            label = { Text("Auto-Chain All") },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("auto_chain_all_button")
                        )
                    }

                    Text(
                        text = if (insertAfterNodeId != null) {
                            "TAP OR DRAG A SERVICE BELOW TO INSERT & CHAIN AFTER SELECTED STEP:"
                        } else {
                            "DRAG A SERVICE ONTO ANY TASK CARD (OR TAP TO APPEND TO CHAIN):"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalAmber
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiServiceType.entries) { service ->
                            var chipWindowPos by remember { mutableStateOf(Offset.Zero) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (draggingPaletteService == service) ElectricCyan.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .onGloballyPositioned { coords ->
                                        chipWindowPos = coords.boundsInWindow().topLeft
                                    }
                                    .clickable {
                                        viewModel.dropServiceTypeIntoChain(service, insertAfterNodeId)
                                        insertAfterNodeId = null
                                    }
                                    .pointerInput(service) {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                draggingPaletteService = service
                                                val winPt = chipWindowPos + startOffset
                                                paletteDragPointerWindow = winPt
                                                hoveredTargetNodeId = cardWindowBounds.entries
                                                    .firstOrNull { it.value.contains(winPt) }?.key
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val winPt = chipWindowPos + change.position
                                                paletteDragPointerWindow = winPt
                                                hoveredTargetNodeId = cardWindowBounds.entries
                                                    .firstOrNull { it.value.contains(winPt) }?.key
                                            },
                                            onDragEnd = {
                                                val targetId = hoveredTargetNodeId
                                                viewModel.dropServiceTypeIntoChain(service, targetId)
                                                draggingPaletteService = null
                                                paletteDragPointerWindow = null
                                                hoveredTargetNodeId = null
                                            },
                                            onDragCancel = {
                                                draggingPaletteService = null
                                                paletteDragPointerWindow = null
                                                hoveredTargetNodeId = null
                                            }
                                        )
                                    }
                                    .testTag("chain_palette_${service.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                                    Text(service.displayName, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Interactive Chained Task Cards with Drag-and-Drop & Energy Handoff Connectors
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_chain_list_container"),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                nodes.forEachIndexed { index, node ->
                    val isDraggingThis = draggingNodeId == node.nodeId
                    val isHoveredDropTarget = hoveredTargetNodeId == node.nodeId && !isDraggingThis
                    val status = nodeStatuses[node.nodeId] ?: NodeRunStatus.IDLE
                    val stepOutput = nodeOutputs[node.nodeId]
                    val outgoingEdges = edges.filter { it.fromNodeId == node.nodeId }
                    val incomingEdges = edges.filter { it.toNodeId == node.nodeId }

                    val scaleAnim by animateFloatAsState(
                        targetValue = when {
                            isDraggingThis -> 1.03f
                            isHoveredDropTarget -> 1.02f
                            else -> 1f
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "card_scale"
                    )

                    DraggableTaskChainCard(
                        stepNumber = index + 1,
                        node = node,
                        status = status,
                        stepOutput = stepOutput,
                        incomingEdges = incomingEdges,
                        outgoingEdges = outgoingEdges,
                        allNodes = nodes,
                        isDragging = isDraggingThis,
                        isDropTargetHighlighted = isHoveredDropTarget,
                        isInsertSelected = insertAfterNodeId == node.nodeId,
                        dragTranslationY = if (isDraggingThis) dragOffsetY else 0f,
                        cardScale = scaleAnim,
                        onBoundsChanged = { rect -> cardWindowBounds[node.nodeId] = rect },
                        onDragStart = {
                            draggingNodeId = node.nodeId
                            dragOffsetY = 0f
                        },
                        onDragDelta = { dy, pointerInWindow ->
                            dragOffsetY += dy
                            hoveredTargetNodeId = cardWindowBounds.entries
                                .firstOrNull { it.key != node.nodeId && it.value.contains(pointerInWindow) }
                                ?.key
                            if (!dragModeIsLinkOntoTarget) {
                                // Live slot swap when dragged past neighbor card center
                                val slotThresholdPx = 145f
                                if (dragOffsetY > slotThresholdPx && index < nodes.lastIndex) {
                                    viewModel.reorderAndChainTask(index, index + 1)
                                    dragOffsetY -= slotThresholdPx
                                } else if (dragOffsetY < -slotThresholdPx && index > 0) {
                                    viewModel.reorderAndChainTask(index, index - 1)
                                    dragOffsetY += slotThresholdPx
                                }
                            }
                        },
                        onDragFinish = {
                            val targetId = hoveredTargetNodeId
                            if (dragModeIsLinkOntoTarget && targetId != null && targetId != node.nodeId) {
                                viewModel.chainTaskOntoTarget(node.nodeId, targetId)
                            } else if (!dragModeIsLinkOntoTarget && targetId != null && targetId != node.nodeId) {
                                val targetIdx = nodes.indexOfFirst { it.nodeId == targetId }
                                if (targetIdx >= 0) {
                                    viewModel.reorderAndChainTask(index, targetIdx)
                                }
                            }
                            draggingNodeId = null
                            dragOffsetY = 0f
                            hoveredTargetNodeId = null
                        },
                        onConfigure = { onEditNode(node) },
                        onDelete = { viewModel.deleteCanvasNode(node.nodeId) },
                        onUnlinkEdge = { edgeId -> viewModel.unlinkEdge(edgeId) },
                        onToggleInsertAfter = {
                            insertAfterNodeId = if (insertAfterNodeId == node.nodeId) null else node.nodeId
                        }
                    )

                    // Render Glowing Energy Conduit between chained steps
                    if (index < nodes.lastIndex) {
                        val nextNode = nodes[index + 1]
                        val directEdge = edges.firstOrNull {
                            it.fromNodeId == node.nodeId && it.toNodeId == nextNode.nodeId
                        }
                        TaskHandoffConnector(
                            isLinked = directEdge != null,
                            fromLabel = node.label,
                            toLabel = nextNode.label,
                            onToggleLink = {
                                viewModel.toggleConnectionEdge(node.nodeId, nextNode.nodeId)
                            }
                        )
                    }
                }
            }
        }

        // 5. Cross-Service Input Bridge + Execute Chained Pipeline Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CROSS-SERVICE INPUT BRIDGE & CHAIN RUNNER",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        AssistChip(
                            onClick = onOpenResearchVault,
                            label = { Text("Research Vault") }
                        )
                    }

                    // One-tap pull context from connected services (Overload Digest, Research Vault, YouTube)
                    val vaultItems = (researchItemsState as? DataState.Success)?.data.orEmpty()
                    if (latestOverload != null || vaultItems.isNotEmpty() || youtubeVideos.isNotEmpty() || latestCompilation != null) {
                        Text(
                            text = "PULL LIVE DATA FROM CONNECTED SERVICES:",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            latestOverload?.let { ov ->
                                AssistChip(
                                    onClick = {
                                        viewModel.sendContentIntoWorkflowChain(
                                            "Overload Video Digest",
                                            "${ov.executiveSummary}\nTrends: ${ov.emergingTrends.joinToString()}"
                                        )
                                    },
                                    label = { Text("Use Latest Video Digest") }
                                )
                            }
                            latestCompilation?.let { comp ->
                                AssistChip(
                                    onClick = {
                                        viewModel.sendContentIntoWorkflowChain(
                                            comp.title,
                                            "${comp.executiveSynthesis}\nNext Steps: ${comp.actionableNextSteps.joinToString()}"
                                        )
                                    },
                                    label = { Text("Use Crew Research Brief") }
                                )
                            }
                            vaultItems.take(2).forEach { item ->
                                AssistChip(
                                    onClick = {
                                        viewModel.sendContentIntoWorkflowChain(
                                            "Vault: ${item.title}",
                                            "URL/File: ${item.urlOrUri}\n${item.notesOrTranscript}"
                                        )
                                    },
                                    label = { Text("Vault: ${item.title.take(18)}") }
                                )
                            }
                            youtubeVideos.firstOrNull()?.let { yt ->
                                AssistChip(
                                    onClick = {
                                        viewModel.sendContentIntoWorkflowChain(
                                            "YouTube: ${yt.title}",
                                            "Channel: ${yt.channelTitle} (${yt.watchUrl})\n${yt.description}"
                                        )
                                    },
                                    label = { Text("YT: ${yt.title.take(18)}") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = sharedPayload,
                        onValueChange = { viewModel.updateSharedChainPayload(it) },
                        label = { Text("Root Task Input (passed automatically along your chained tasks)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chain_payload_input")
                    )

                    Button(
                        onClick = { viewModel.executeVisualStack(sharedPayload) },
                        enabled = runState !is TaskUiState.Running && sharedPayload.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("execute_chained_tasks_button")
                    ) {
                        if (runState is TaskUiState.Running) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text((runState as TaskUiState.Running).stepMessage)
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Run ${nodes.size}-Task Chained Workflow")
                        }
                    }

                    if (runState is TaskUiState.Error) {
                        Text(
                            text = (runState as TaskUiState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    outputBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Generated visual workflow output",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraggableTaskChainCard(
    stepNumber: Int,
    node: WorkflowNodeData,
    status: NodeRunStatus,
    stepOutput: String?,
    incomingEdges: List<WorkflowEdgeData>,
    outgoingEdges: List<WorkflowEdgeData>,
    allNodes: List<WorkflowNodeData>,
    isDragging: Boolean,
    isDropTargetHighlighted: Boolean,
    isInsertSelected: Boolean,
    dragTranslationY: Float,
    cardScale: Float,
    onBoundsChanged: (Rect) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float, Offset) -> Unit,
    onDragFinish: () -> Unit,
    onConfigure: () -> Unit,
    onDelete: () -> Unit,
    onUnlinkEdge: (String) -> Unit,
    onToggleInsertAfter: () -> Unit
) {
    val type = AiServiceType.fromNameSafe(node.serviceType)
    val nodeLookup = remember(allNodes) { allNodes.associateBy { it.nodeId } }
    var handleWindowTopLeft by remember { mutableStateOf(Offset.Zero) }

    val borderColor = when {
        isDragging -> SignalAmber
        isDropTargetHighlighted -> ElectricCyan
        status == NodeRunStatus.RUNNING -> ElectricCyan
        status == NodeRunStatus.COMPLETED -> MintSuccess
        status == NodeRunStatus.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDropTargetHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 1f)
            .graphicsLayer {
                translationY = dragTranslationY
                scaleX = cardScale
                scaleY = cardScale
                shadowElevation = if (isDragging) 20f else 2f
            }
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInWindow())
            }
            .border(
                width = if (isDragging || isDropTargetHighlighted) 2.2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("chained_task_card_${node.nodeId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Dedicated 48dp Drag Handle for reliable drag-and-drop inside LazyColumn!
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isDragging) SignalAmber.copy(alpha = 0.25f)
                            else NeuralViolet.copy(alpha = 0.18f)
                        )
                        .onGloballyPositioned { coords ->
                            handleWindowTopLeft = coords.boundsInWindow().topLeft
                        }
                        .pointerInput(node.nodeId) {
                            detectDragGestures(
                                onDragStart = { onDragStart() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val pointerInWindow = handleWindowTopLeft + change.position
                                    onDragDelta(dragAmount.y, pointerInWindow)
                                },
                                onDragEnd = { onDragFinish() },
                                onDragCancel = { onDragFinish() }
                            )
                        }
                        .testTag("drag_handle_${node.nodeId}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = "Drag ${node.label} to reorder or chain",
                        tint = if (isDragging) SignalAmber else ElectricCyan
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NeuralViolet.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "STEP $stepNumber • ${type.badgeCode}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = node.modelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = node.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                when (status) {
                    NodeRunStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    NodeRunStatus.COMPLETED -> Icon(Icons.Default.CheckCircle, contentDescription = "Completed", tint = MintSuccess)
                    else -> {}
                }

                IconButton(onClick = onToggleInsertAfter, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Insert chained step after ${node.label}",
                        tint = if (isInsertSelected) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onConfigure, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = "Configure ${node.label}")
                }
                if (allNodes.size > 1) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove ${node.label}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Text(
                text = node.systemInstruction,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )

            // Active Chained Links Pill Strip
            if (incomingEdges.isNotEmpty() || outgoingEdges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    incomingEdges.forEach { edge ->
                        val fromName = nodeLookup[edge.fromNodeId]?.label ?: "Upstream"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "⬅ Input from $fromName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSuccess,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    outgoingEdges.forEach { edge ->
                        val toName = nodeLookup[edge.toNodeId]?.label ?: "Downstream"
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ElectricCyan.copy(alpha = 0.14f),
                            modifier = Modifier.clickable { onUnlinkEdge(edge.edgeId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Chains to $toName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Icon(
                                    imageVector = Icons.Default.LinkOff,
                                    contentDescription = "Unlink $toName",
                                    tint = SignalAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Step Output Drawer when executed
            AnimatedVisibility(visible = !stepOutput.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("CHAINED STEP OUTPUT", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                        Text(stepOutput.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 6)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskHandoffConnector(
    isLinked: Boolean,
    fromLabel: String,
    toLabel: String,
    onToggleLink: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(24.dp)
                .height(34.dp)
        ) {
            val cx = size.width * 0.5f
            if (isLinked) {
                drawLine(
                    brush = Brush.verticalGradient(listOf(ElectricCyan, MintSuccess)),
                    start = Offset(cx, 0f),
                    end = Offset(cx, size.height),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = MintSuccess, radius = 5f, center = Offset(cx, size.height * 0.5f))
            } else {
                drawLine(
                    color = Color.Gray.copy(alpha = 0.45f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, size.height),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isLinked) ElectricCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.clickable { onToggleLink() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isLinked) Icons.Default.Bolt else Icons.Default.Cable,
                    contentDescription = null,
                    tint = if (isLinked) MintSuccess else SignalAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (isLinked) {
                        "Chained: '$fromLabel' output feeds '$toLabel' (tap to unlink)"
                    } else {
                        "Unlinked • Tap to chain '$fromLabel' -> '$toLabel'"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLinked) MintSuccess else SignalAmber
                )
            }
        }
    }
}
