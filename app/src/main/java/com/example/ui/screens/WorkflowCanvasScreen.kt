package com.example.ui.screens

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiServiceType
import com.example.data.model.NodeRunStatus
import com.example.data.model.WorkflowNodeData
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.TaskUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkflowCanvasScreen(viewModel: StudioViewModel) {
    val workflowName by viewModel.workflowName.collectAsStateWithLifecycle()
    val workflowDesc by viewModel.workflowDesc.collectAsStateWithLifecycle()
    val automationTrigger by viewModel.automationTrigger.collectAsStateWithLifecycle()
    val nodes by viewModel.canvasNodes.collectAsStateWithLifecycle()
    val edges by viewModel.canvasEdges.collectAsStateWithLifecycle()
    val nodeStatuses by viewModel.nodeStatuses.collectAsStateWithLifecycle()
    val nodeOutputs by viewModel.nodeOutputs.collectAsStateWithLifecycle()
    val runState by viewModel.workflowRunState.collectAsStateWithLifecycle()
    val outputBitmap by viewModel.workflowOutputBitmap.collectAsStateWithLifecycle()
    val savedWorkflowsState by viewModel.savedWorkflows.collectAsStateWithLifecycle()

    var connectSourceNodeId by remember { mutableStateOf<String?>(null) }
    var editingNode by remember { mutableStateOf<WorkflowNodeData?>(null) }
    var testInputPayload by rememberSaveable {
        mutableStateOf(
            "48-minute creator stream discussing multi-LLM workflow automation, burning out from daily live streams, and switching to polished off-screen voiceover videos with interactive community Q&A."
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workflow_canvas_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VISUAL AI STACK ORCHESTRATOR",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = workflowName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        FilledTonalButton(
                            onClick = { viewModel.saveCurrentWorkflowToCloud() },
                            modifier = Modifier.testTag("save_workflow_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = "Save workflow", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Stack")
                        }
                    }

                    OutlinedTextField(
                        value = workflowName,
                        onValueChange = { viewModel.updateWorkflowMeta(it, workflowDesc, automationTrigger) },
                        label = { Text("Stack Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workflow_name_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Automation:", style = MaterialTheme.typography.labelMedium)
                        listOf(
                            "MANUAL" to "Manual Run",
                            "ON_VIDEO_PICK" to "Auto on Video Ingest",
                            "SCHEDULED_DIGEST" to "Daily Batch Digest"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = automationTrigger == key,
                                onClick = { viewModel.updateWorkflowMeta(workflowName, workflowDesc, key) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { viewModel.resetToNewWorkflowTemplate(0) },
                            label = { Text("Preset: Overload + Voiceover") },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = { viewModel.resetToNewWorkflowTemplate(1) },
                            label = { Text("Preset: Blog -> Video + Suno") },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        // Saved Cloud Stacks Carousel
        if (savedWorkflowsState is DataState.Success && (savedWorkflowsState as DataState.Success).data.isNotEmpty()) {
            val savedList = (savedWorkflowsState as DataState.Success).data
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("YOUR CLOUD STACKS (${savedList.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedList, key = { it.id }) { wf ->
                            AssistChip(
                                onClick = { viewModel.loadWorkflowOntoCanvas(wf) },
                                label = { Text("${wf.name} (${wf.nodes.size} nodes • ${wf.runCount} runs)") }
                            )
                        }
                    }
                }
            }
        }

        // Add AI Service Node Palette
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TAP TO DROP AI SERVICE NODES ONTO CANVAS (${nodes.size}/15)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiServiceType.entries) { service ->
                        AssistChip(
                            onClick = { viewModel.addCanvasNode(service) },
                            label = { Text(service.displayName) },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("add_node_${service.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Interactive Drag-and-Drop Visual Graph Canvas
        item {
            val density = LocalDensity.current
            val nodeCardWidthDp = 172.dp
            val nodeCardHeightDp = 96.dp
            val nodeWidthPx = with(density) { nodeCardWidthDp.toPx() }
            val nodeHeightPx = with(density) { nodeCardHeightDp.toPx() }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (connectSourceNodeId != null) {
                            "WIRING MODE: Tap destination node to connect/disconnect wire"
                        } else {
                            "DRAG NODES TO ARRANGE • TAP CABLE ICON TO CONNECT • TAP TUNE TO CONFIGURE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (connectSourceNodeId != null) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(470.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF162038), Color(0xFF0A0E19))
                            )
                        )
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                        .horizontalScroll(rememberScrollState())
                ) {
                    Box(modifier = Modifier.width(680.dp).height(470.dp)) {
                        // Draw Subtle Dot Grid + Glowing Bezier Wires
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 32.dp.toPx()
                            var gx = step
                            while (gx < size.width) {
                                var gy = step
                                while (gy < size.height) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.07f),
                                        radius = 1.5f,
                                        center = Offset(gx, gy)
                                    )
                                    gy += step
                                }
                                gx += step
                            }

                            val nodeMap = nodes.associateBy { it.nodeId }
                            edges.forEach { edge ->
                                val from = nodeMap[edge.fromNodeId]
                                val to = nodeMap[edge.toNodeId]
                                if (from != null && to != null) {
                                    val startX = from.posX.dp.toPx() + nodeWidthPx
                                    val startY = from.posY.dp.toPx() + nodeHeightPx * 0.5f
                                    val endX = to.posX.dp.toPx()
                                    val endY = to.posY.dp.toPx() + nodeHeightPx * 0.5f

                                    val ctrlOffset = kotlin.math.abs(endX - startX).coerceAtLeast(80f) * 0.55f
                                    val path = Path().apply {
                                        moveTo(startX, startY)
                                        cubicTo(
                                            startX + ctrlOffset, startY,
                                            endX - ctrlOffset, endY,
                                            endX, endY
                                        )
                                    }
                                    drawPath(
                                        path = path,
                                        color = ElectricCyan.copy(alpha = 0.25f),
                                        style = Stroke(width = 10f, cap = StrokeCap.Round)
                                    )
                                    drawPath(
                                        path = path,
                                        brush = Brush.horizontalGradient(listOf(ElectricCyan, SignalAmber)),
                                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                                    )
                                    drawCircle(color = ElectricCyan, radius = 6f, center = Offset(startX, startY))
                                    drawCircle(color = SignalAmber, radius = 6f, center = Offset(endX, endY))
                                }
                            }
                        }

                        // Render Draggable Nodes
                        nodes.forEach { node ->
                            val status = nodeStatuses[node.nodeId] ?: NodeRunStatus.IDLE
                            val isConnectSource = connectSourceNodeId == node.nodeId
                            val borderColor = when {
                                isConnectSource -> SignalAmber
                                status == NodeRunStatus.RUNNING -> ElectricCyan
                                status == NodeRunStatus.COMPLETED -> MintSuccess
                                status == NodeRunStatus.ERROR -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outline
                            }
                            val type = AiServiceType.fromNameSafe(node.serviceType)

                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = with(density) { node.posX.dp.roundToPx() },
                                            y = with(density) { node.posY.dp.roundToPx() }
                                        )
                                    }
                                    .width(nodeCardWidthDp)
                                    .height(nodeCardHeightDp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                                    .border(1.8.dp, borderColor, RoundedCornerShape(16.dp))
                                    .clickable {
                                        val src = connectSourceNodeId
                                        if (src != null) {
                                            viewModel.toggleConnectionEdge(src, node.nodeId)
                                            connectSourceNodeId = null
                                        } else {
                                            editingNode = node
                                        }
                                    }
                                    .pointerInput(node.nodeId) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val dxDp = with(density) { dragAmount.x.toDp().value }
                                            val dyDp = with(density) { dragAmount.y.toDp().value }
                                            viewModel.moveCanvasNode(node.nodeId, dxDp, dyDp)
                                        }
                                    }
                                    .padding(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(NeuralViolet.copy(alpha = 0.22f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = type.badgeCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricCyan
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            IconButton(
                                                onClick = {
                                                    connectSourceNodeId =
                                                        if (connectSourceNodeId == node.nodeId) null else node.nodeId
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Cable,
                                                    contentDescription = "Wire from ${node.label}",
                                                    tint = if (isConnectSource) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { editingNode = node },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = "Configure ${node.label}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = node.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = node.modelName.take(18),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (status == NodeRunStatus.RUNNING) {
                                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                        } else if (status == NodeRunStatus.COMPLETED) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Completed",
                                                tint = MintSuccess,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.outline)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stack Input & Execute Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PIPELINE INPUT PAYLOAD", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = testInputPayload,
                        onValueChange = { testInputPayload = it },
                        label = { Text("Source video notes, transcript, or prompt to feed into root nodes") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stack_payload_input")
                    )

                    Button(
                        onClick = { viewModel.executeVisualStack(testInputPayload) },
                        enabled = runState !is TaskUiState.Running && testInputPayload.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_visual_stack_button")
                    ) {
                        if (runState is TaskUiState.Running) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text((runState as TaskUiState.Running).stepMessage)
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Execute ${nodes.size}-Service AI Stack")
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
                            contentDescription = "Generated stack visual output",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (nodeOutputs.isNotEmpty()) {
                        Text("STEP-BY-STEP STACK OUTPUTS", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
                        nodes.forEach { n ->
                            val out = nodeOutputs[n.nodeId]
                            if (!out.isNullOrBlank()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(n.label, style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                                        Text(out, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Node Parameter Configuration Bottom Sheet
    editingNode?.let { node ->
        var editLabel by remember(node.nodeId) { mutableStateOf(node.label) }
        var editModel by remember(node.nodeId) { mutableStateOf(node.modelName) }
        var editPrompt by remember(node.nodeId) { mutableStateOf(node.systemInstruction) }
        var editTemp by remember(node.nodeId) { mutableFloatStateOf(node.temperatureTenths / 10f) }

        ModalBottomSheet(onDismissRequest = { editingNode = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Configure AI Service Node", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = {
                        viewModel.deleteCanvasNode(node.nodeId)
                        editingNode = null
                    }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete node", tint = MaterialTheme.colorScheme.error)
                    }
                }

                OutlinedTextField(
                    value = editLabel,
                    onValueChange = { editLabel = it },
                    label = { Text("Node Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Select AI Model", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val models = listOf(
                        "gemini-3.8-flash",
                        "gemini-3.5-flash-lite",
                        "gemini-4-argon",
                        "gemini-nano-banana-2.1",
                        "claude-sonnet-4-20250514"
                    )
                    models.forEach { m ->
                        FilterChip(
                            selected = editModel == m,
                            onClick = { editModel = m },
                            label = { Text(m) }
                        )
                    }
                }

                Text("Temperature: ${"%.1f".format(editTemp)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = editTemp,
                    onValueChange = { editTemp = it },
                    valueRange = 0f..1f
                )

                OutlinedTextField(
                    value = editPrompt,
                    onValueChange = { editPrompt = it },
                    label = { Text("Node Instruction / Prompt Template") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        viewModel.updateNodeConfig(
                            nodeId = node.nodeId,
                            label = editLabel,
                            modelName = editModel,
                            instruction = editPrompt,
                            tempTenths = (editTemp * 10f).roundToInt().toLong()
                        )
                        editingNode = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply Node Settings")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
