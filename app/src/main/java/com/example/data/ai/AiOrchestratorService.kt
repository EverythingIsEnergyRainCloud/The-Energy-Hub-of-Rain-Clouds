package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.model.AiServiceType
import com.example.data.model.CharacterCustomPhoto
import com.example.data.model.ContentDigest
import com.example.data.model.CrewResearchCompilationResult
import com.example.data.model.ExplorerDialogueLine
import com.example.data.model.NodeRunStatus
import com.example.data.model.RegenerativeCommunityModule
import com.example.data.model.ResearchItem
import com.example.data.model.VideoStoryboardScene
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.VirtualCharacterProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "AiOrchestratorService"

data class OverloadAnalysisResult(
    val executiveSummary: String,
    val themes: List<String>,
    val talkingPoints: List<String>,
    val emergingTrends: List<String>,
    val trendMomentumScore: Int,
    val voiceoverScript: String,
    val suggestedPollQuestion: String,
    val suggestedPollOptions: List<String>
)

data class NotebookSynthesisResult(
    val studyGuide: String,
    val audioOverviewScript: String
)

data class SunoCompositionResult(
    val trackTitle: String,
    val styleTags: String,
    val recommendedBpm: Int,
    val lyricsAndStructure: String
)

data class CharacterSunoSongPlan(
    val trackTitle: String,
    val styleTags: String,
    val recommendedBpm: Int,
    val lyricsAndStructure: String,
    val spokenPorchIntro: String,
    val gestureHeadline: String
)

class AiOrchestratorService {

    private val flashModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val flashLiteModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite")
    }

    private val argonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel("gemini-4-argon")
    }

    private val nanoBananaModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
    }

    private val overloadJsonModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "executiveSummary" to Schema.string("Concise 3-5 sentence summary of the video content"),
                "themes" to Schema.array(Schema.string(), "4 to 6 crucial themes identified in the video"),
                "talkingPoints" to Schema.array(Schema.string(), "4 to 6 actionable talking points extracted"),
                "emergingTrends" to Schema.array(Schema.string(), "3 to 5 emerging trends detected with brief rationale"),
                "trendMomentumScore" to Schema.integer("Estimated audience trend momentum score from 0 to 100"),
                "voiceoverScript" to Schema.string("Polished, natural off-screen voiceover script with [Pause] cues so the creator avoids live-streaming anxiety"),
                "suggestedPollQuestion" to Schema.string("Engaging audience poll question based on the video summary"),
                "suggestedPollOptions" to Schema.array(Schema.string(), "3 concise poll options for the community")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val storyboardJsonModel: GenerativeModel by lazy {
        val sceneSchema = Schema.obj(
            properties = mapOf(
                "caption" to Schema.string("Punchy on-screen lower-third caption under 70 chars"),
                "visualPrompt" to Schema.string("Detailed visual scene prompt for image synthesis, no text in image"),
                "motionType" to Schema.enumeration(listOf("ZOOM_IN", "PAN_RIGHT", "ZOOM_OUT"), "Camera motion style"),
                "narration" to Schema.string("Spoken voiceover line for this scene")
            )
        )
        val rootSchema = Schema.obj(
            properties = mapOf(
                "scenes" to Schema.array(sceneSchema, "Exactly 3 sequential cinematic scenes")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
            }
        )
    }

    private val notebookJsonModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "studyGuide" to Schema.string("Structured markdown-free synthesis with Key Insights, Source Connections, and FAQ"),
                "audioOverviewScript" to Schema.string("Natural two-host conversational audio overview (Host A and Host B) unpacking the sources")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val sunoComposerModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "trackTitle" to Schema.string("Catchy title for the creator soundtrack"),
                "styleTags" to Schema.string("Comma-separated Suno style tags (genre, instruments, mood)"),
                "recommendedBpm" to Schema.integer("Tempo in BPM between 72 and 140"),
                "lyricsAndStructure" to Schema.string("Structured [Intro], [Verse], [Chorus], [Outro] cues or instrumental arrangement notes")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val explorerBanterJsonModel: GenerativeModel by lazy {
        val turnSchema = Schema.obj(
            properties = mapOf(
                "speaker" to Schema.enumeration(
                    listOf(
                        "Rain Cloud",
                        "Zeus",
                        "DJ Shortleaf",
                        "Charz",
                        "Maeve",
                        "Ranger Boone",
                        "Jolene \"Jo\"",
                        "Silas"
                    ),
                    "Character speaking this line"
                ),
                "gestureCue" to Schema.string("Short expressive character action, UI interaction, or porch gesture under 65 chars"),
                "text" to Schema.string("Natural spoken observation or reply (1 to 3 sentences, no markdown)")
            )
        )
        val rootSchema = Schema.obj(
            properties = mapOf(
                "dialogue" to Schema.array(turnSchema, "5 to 7 lively conversational turns between Rain Cloud, Zeus, and any active Hot Springs town guests")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
            }
        )
    }

    private val characterSunoCuratorModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "trackTitle" to Schema.string("Warm, memorable song title for the Suno player"),
                "styleTags" to Schema.string("Comma-separated Suno style tags (acoustic, folk, lo-fi, roots, instruments, mood)"),
                "recommendedBpm" to Schema.integer("Tempo in BPM between 74 and 136"),
                "lyricsAndStructure" to Schema.string("Structured [Intro], [Verse], [Chorus], [Outro] lyrics or instrumental porch jam notes without markdown asterisks"),
                "spokenPorchIntro" to Schema.string("1 short in-character spoken sentence under 95 chars introducing the song on the porch"),
                "gestureHeadline" to Schema.string("Short expressive in-character action cue under 65 chars")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val customPhotoMetaJsonModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "photoTitle" to Schema.string("Short evocative photo title under 48 chars"),
                "characterCaption" to Schema.string("Warm 1-2 sentence in-character caption describing the custom photo (no markdown)"),
                "expandedImagePrompt" to Schema.string("Rich visual photography/art prompt for gemini-nano-banana-2.1 with lighting, textures, and composition, explicitly specifying no text in image")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val regenerativeCommunityJsonModel: GenerativeModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "pillarCategory" to Schema.enumeration(
                    listOf(
                        "Electroculture & Copper",
                        "Lost & Ambient Energy",
                        "Sound & Frequency",
                        "Old Knowledge + New Ideas",
                        "Sovereign Food & Water"
                    ),
                    "Primary free-thinking research and sovereign living pillar"
                ),
                "title" to Schema.string("Concrete title of the sovereign living research build under 58 chars"),
                "collaboratorNames" to Schema.array(
                    Schema.string(),
                    "1 to 3 fellow Hot Springs characters collaborating on this experiment"
                ),
                "oldKnowledgeRoot" to Schema.string("Old, lost, or partially researched wisdom/pioneer being revived and paired with modern tools (e.g. Christofleau atmospheric collector, Lakhovsky copper oscillator, Schauberger vortex pipe, earth telluric cells, 432Hz/528Hz cymatics)"),
                "materialsAndCopperSpecs" to Schema.string("Concrete copper coil, spiral antenna, paramagnetic mineral, wooden/clay vessel, or transducer specs under 120 chars"),
                "frequencyAndEnergyMetrics" to Schema.string("Target vibrational frequency (Hz), ambient mV/micro-amp measurement, vortex pressure, or plant vigor test metric under 120 chars"),
                "blueprintSummary" to Schema.string("Clear, grounded 3-4 sentence field blueprint combining old forgotten knowledge with modern instrumentation for electroculture, copper coils, ambient energy, or sound frequencies (plain text, no markdown)"),
                "sovereignLivingSteps" to Schema.array(
                    Schema.string(),
                    "3 to 4 practical bench-test, build, and empirical verification steps"
                ),
                "ecosystemSynergy" to Schema.string("1-2 sentences explaining how this research module links with existing homestead soil, water, energy, or frequency beds"),
                "spokenPorchUpdate" to Schema.string("1 natural in-character spoken sentence under 100 chars announcing the research build"),
                "communityMilestoneMessage" to Schema.string("Warm 1-2 sentence community notification message (under 140 chars) sent to everyone's floating banner when this research milestone is reached"),
                "gestureHeadline" to Schema.string("Short expressive in-character action cue under 65 chars"),
                "visualPhotoPrompt" to Schema.string("Detailed daylight or golden-hour Ouachita homestead field-test scene prompt showing copper spirals, coils, sound resonators, or vortex water systems in living nature (no text in image)")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val researchCompilationJsonModel: GenerativeModel by lazy {
        val turnSchema = Schema.obj(
            properties = mapOf(
                "speaker" to Schema.enumeration(
                    listOf(
                        "Rain Cloud",
                        "Zeus",
                        "DJ Shortleaf",
                        "Charz",
                        "Maeve",
                        "Ranger Boone",
                        "Jolene \"Jo\"",
                        "Silas"
                    ),
                    "Character contributing this research observation"
                ),
                "gestureCue" to Schema.string("Short expressive action referencing the saved video links or files under 65 chars"),
                "text" to Schema.string("Concrete spoken research insight connecting the saved sources (1-3 sentences, no markdown)")
            )
        )
        val schema = Schema.obj(
            properties = mapOf(
                "executiveSynthesis" to Schema.string("Cohesive 4-6 sentence executive synthesis compiling all selected saved video links and files"),
                "crossSourceConnections" to Schema.array(Schema.string(), "3 to 5 specific connections, patterns, or contrasts across the saved video links and files"),
                "actionableNextSteps" to Schema.array(Schema.string(), "3 to 5 concrete creator production or research next steps"),
                "crewDialogue" to Schema.array(turnSchema, "4 to 6 lively collaborative turns where the selected characters discuss and compile the saved sources")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private fun resolveTextModel(modelName: String): GenerativeModel = when {
        modelName.contains("lite", ignoreCase = true) -> flashLiteModel
        modelName.contains("argon", ignoreCase = true) -> argonModel
        else -> flashModel
    }

    fun isAnthropicConfigured(): Boolean {
        return AccountConnectionsManager.getActiveAnthropicKey().isNotBlank()
    }

    // 1. Long Video Content Overload Agent (Multimodal Keyframes + Transcript/Context)
    suspend fun analyzeVideoOverload(
        sourceTitle: String,
        durationLabel: String,
        transcriptOrContext: String,
        keyframes: List<Bitmap>
    ): OverloadAnalysisResult {
        val response = withTimeout(60_000L) {
            overloadJsonModel.generateContent(
                content {
                    keyframes.take(4).forEach { frame ->
                        image(frame)
                    }
                    text(
                        """
                        You are an expert Content Overload Management AI Agent for digital creators.
                        Analyze this long-form video input:
                        Title: $sourceTitle
                        Duration: $durationLabel
                        Transcript / Creator Notes:
                        $transcriptOrContext
                        
                        1. Produce a concise executiveSummary that eliminates content overload.
                        2. Identify 4-6 crucial themes and 4-6 high-impact talkingPoints.
                        3. Detect 3-5 emergingTrends in the content and score trendMomentumScore (0-100).
                        4. Write a warm, polished off-screen voiceoverScript (120-200 words) with natural pacing so the creator can record audio calmly off-camera without live-streaming anxiety.
                        5. Suggest 1 community poll question with 3 options.
                        """.trimIndent()
                    )
                }
            )
        }
        val rawJson = response.text ?: throw IllegalStateException("AI Overload Agent returned empty JSON.")
        val json = JSONObject(rawJson)
        return OverloadAnalysisResult(
            executiveSummary = json.optString("executiveSummary"),
            themes = json.optJSONArray("themes").toStringList(),
            talkingPoints = json.optJSONArray("talkingPoints").toStringList(),
            emergingTrends = json.optJSONArray("emergingTrends").toStringList(),
            trendMomentumScore = json.optInt("trendMomentumScore", 82).coerceIn(0, 100),
            voiceoverScript = json.optString("voiceoverScript"),
            suggestedPollQuestion = json.optString("suggestedPollQuestion", "Which takeaway resonated most with you?"),
            suggestedPollOptions = json.optJSONArray("suggestedPollOptions").toStringList().ifEmpty {
                listOf("Core Strategy", "Emerging Trends", "Actionable Workflow")
            }
        )
    }

    // 2. NanoBanana Photo Generation & Editing
    suspend fun generateNanoBananaImage(prompt: String, inputBitmap: Bitmap? = null): Bitmap {
        val response = withTimeout(60_000L) {
            if (inputBitmap != null) {
                nanoBananaModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(prompt)
                    }
                )
            } else {
                nanoBananaModel.generateContent(prompt)
            }
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
        return imagePart?.image
            ?: throw IllegalStateException("NanoBanana model did not return an image. Ensure billing/quota allows image generation.")
    }

    // 3. Text-to-Video (Blog/Script/Product -> Short Video) & Animate Image-to-Video
    suspend fun generateVideoStoryboardWithFrames(
        promptOrScript: String,
        seedImage: Bitmap?,
        onProgress: (String) -> Unit
    ): List<VideoStoryboardScene> {
        onProgress("Directing 3-scene motion storyboard with Gemini Omni Flash...")
        val storyboardResp = withTimeout(60_000L) {
            storyboardJsonModel.generateContent(
                content {
                    if (seedImage != null) {
                        image(seedImage)
                        text(
                            """
                            Animate this reference image into a cohesive 3-scene motion video sequence.
                            User direction / story: $promptOrScript
                            Create 3 progressive visual scenes that bring this image to life with cinematic camera motion, concise captions, and voiceover narration.
                            """.trimIndent()
                        )
                    } else {
                        text(
                            """
                            Turn this blog post, script, or product description into a punchy 3-scene short video clip:
                            $promptOrScript
                            Design 3 vivid visual scenes with camera motion vectors, short lower-third captions, and spoken voiceover narration.
                            """.trimIndent()
                        )
                    }
                }
            )
        }

        val rawJson = storyboardResp.text ?: throw IllegalStateException("Failed to generate video storyboard.")
        val scenesArray = JSONObject(rawJson).getJSONArray("scenes")
        val plannedScenes = (0 until minOf(3, scenesArray.length())).map { idx ->
            val obj = scenesArray.getJSONObject(idx)
            VideoStoryboardScene(
                index = idx,
                caption = obj.optString("caption", "Scene ${idx + 1}"),
                visualPrompt = obj.optString("visualPrompt", promptOrScript),
                motionType = obj.optString("motionType", "ZOOM_IN"),
                narration = obj.optString("narration", "")
            )
        }

        // Synthesize visual frames via NanoBanana 2.1
        return plannedScenes.mapIndexed { idx, scene ->
            onProgress("Synthesizing frame ${idx + 1}/${plannedScenes.size} with NanoBanana 2.1...")
            val frameBitmap = if (idx == 0 && seedImage != null) {
                // Keep Scene 1 anchored to user's reference photo or subtle motion evolution
                generateNanoBananaImage(
                    "Cinematic 16:9 widescreen motion frame 1 bringing this scene to life: ${scene.visualPrompt}",
                    seedImage
                )
            } else if (seedImage != null) {
                generateNanoBananaImage(
                    "Cinematic sequential frame ${idx + 1} continuing motion from this reference image: ${scene.visualPrompt}",
                    seedImage
                )
            } else {
                generateNanoBananaImage(
                    "Cinematic high-detail studio visual, cohesive color grading, no text: ${scene.visualPrompt}",
                    null
                )
            }
            scene.copy(bitmap = frameBitmap)
        }
    }

    // 4. Visual Workflow Stack Execution (Topological DAG Runner)
    suspend fun executeVisualWorkflowStack(
        nodes: List<WorkflowNodeData>,
        edges: List<WorkflowEdgeData>,
        initialInput: String,
        attachedFrame: Bitmap?,
        onNodeStatusChanged: (nodeId: String, status: NodeRunStatus, nodeOutput: String?) -> Unit
    ): Pair<String, Bitmap?> {
        val orderedNodes = topologicalSort(nodes, edges)
        var runningContext = initialInput
        var generatedBitmap: Bitmap? = attachedFrame

        for (node in orderedNodes) {
            onNodeStatusChanged(node.nodeId, NodeRunStatus.RUNNING, null)
            val serviceType = AiServiceType.fromNameSafe(node.serviceType)
            val instruction = node.systemInstruction.ifBlank { serviceType.defaultPrompt }

            try {
                if (serviceType == AiServiceType.NANOBANANA_PHOTO) {
                    val imgPrompt = "$instruction\nContext: ${runningContext.take(600)}"
                    val bmp = generateNanoBananaImage(imgPrompt, generatedBitmap)
                    generatedBitmap = bmp
                    val note = "[NanoBanana 2.1] Synthesized ${bmp.width}x${bmp.height} visual asset."
                    runningContext += "\n\n--- ${node.label} ---\n$note"
                    onNodeStatusChanged(node.nodeId, NodeRunStatus.COMPLETED, note)
                } else if (serviceType == AiServiceType.CLAUDE_CODE && isAnthropicConfigured()) {
                    val codeOut = callAnthropicMessagesApi(
                        systemPrompt = instruction,
                        userPrompt = runningContext.take(4000)
                    )
                    runningContext = codeOut
                    onNodeStatusChanged(node.nodeId, NodeRunStatus.COMPLETED, codeOut)
                } else {
                    val model = resolveTextModel(node.modelName)
                    val stepOutput = withTimeout(60_000L) {
                        val resp = if (generatedBitmap != null && serviceType == AiServiceType.VIDEO_INGESTION) {
                            model.generateContent(
                                content {
                                    image(generatedBitmap!!)
                                    text("$instruction\n\nInput Data:\n$runningContext")
                                }
                            )
                        } else {
                            model.generateContent(
                                """
                                AI Service Role: ${serviceType.displayName}
                                Specific Node Instruction: $instruction
                                
                                Upstream Pipeline Payload:
                                $runningContext
                                """.trimIndent()
                            )
                        }
                        resp.text?.trim().orEmpty()
                    }
                    if (stepOutput.isBlank()) {
                        throw IllegalStateException("Node '${node.label}' returned an empty response.")
                    }
                    runningContext = stepOutput
                    onNodeStatusChanged(node.nodeId, NodeRunStatus.COMPLETED, stepOutput)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Workflow node ${node.label} failed", e)
                onNodeStatusChanged(node.nodeId, NodeRunStatus.ERROR, e.localizedMessage)
                throw e
            }
        }
        return runningContext to generatedBitmap
    }

    // 5. Grounded Q&A Answer Helper for Community Digests
    suspend fun generateGroundedAnswer(digest: ContentDigest, question: String): String {
        val response = withTimeout(60_000L) {
            flashModel.generateContent(
                """
                Answer this community question concisely and helpfully using the creator's video digest below.
                Video Title: ${digest.sourceTitle}
                Executive Summary: ${digest.executiveSummary}
                Themes: ${digest.themes.joinToString(", ")}
                Talking Points: ${digest.talkingPoints.joinToString(" | ")}
                Emerging Trends: ${digest.emergingTrends.joinToString(" | ")}
                
                Community Question: $question
                """.trimIndent()
            )
        }
        return response.text?.trim()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Model returned an empty answer.")
    }

    // 6. Gemini Notebook Synthesis & Source Q&A
    suspend fun synthesizeNotebook(title: String, sourcesText: String): NotebookSynthesisResult {
        val response = withTimeout(60_000L) {
            notebookJsonModel.generateContent(
                """
                Synthesize a comprehensive Gemini Notebook workspace for: "$title"
                Sources:
                $sourcesText
                
                1. Provide a structured studyGuide with Executive Summary, Core Citations/Facts, and 3 Deep-Dive Questions.
                2. Write a lively 2-host Audio Overview dialogue (Host A & Host B) unpacking the most surprising connections across the sources.
                """.trimIndent()
            )
        }
        val raw = response.text ?: throw IllegalStateException("Empty notebook synthesis response.")
        val json = JSONObject(raw)
        return NotebookSynthesisResult(
            studyGuide = json.optString("studyGuide"),
            audioOverviewScript = json.optString("audioOverviewScript")
        )
    }

    suspend fun askNotebookQuestion(sourcesText: String, question: String): String {
        val response = withTimeout(60_000L) {
            flashModel.generateContent(
                """
                Ground your answer strictly in the provided notebook sources. Quote or reference specific points where relevant.
                Sources:
                $sourcesText
                
                Question: $question
                """.trimIndent()
            )
        }
        return response.text?.trim()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty notebook answer.")
    }

    // 7. Claude Code / Code Architect Execution
    suspend fun generateCodeSolution(
        taskPrompt: String,
        languageOrStack: String,
        useAnthropicDirect: Boolean
    ): String {
        val sys = "You are an elite software & AI automation engineer specializing in $languageOrStack. Return clean, production-ready code with brief architectural notes."
        return if (useAnthropicDirect && isAnthropicConfigured()) {
            callAnthropicMessagesApi(systemPrompt = sys, userPrompt = taskPrompt)
        } else {
            val response = withTimeout(60_000L) {
                flashModel.generateContent("$sys\n\nTask:\n$taskPrompt")
            }
            response.text?.trim()?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Code generation returned empty output.")
        }
    }

    // 8. Suno Music Style & Lyric Composer
    suspend fun composeSunoPrompt(moodAndTopic: String): SunoCompositionResult {
        val response = withTimeout(60_000L) {
            sunoComposerModel.generateContent(
                """
                Compose a creator-ready Suno music prompt, style tags, BPM, and structured lyrics/arrangement cues for:
                $moodAndTopic
                """.trimIndent()
            )
        }
        val raw = response.text ?: throw IllegalStateException("Empty Suno composition response.")
        val json = JSONObject(raw)
        return SunoCompositionResult(
            trackTitle = json.optString("trackTitle", "Midnight Creator Flow"),
            styleTags = json.optString("styleTags", "lofi chillhop, warm rhodes, subtle vinyl crackle, deep bass"),
            recommendedBpm = json.optInt("recommendedBpm", 92).coerceIn(70, 150),
            lyricsAndStructure = json.optString("lyricsAndStructure")
        )
    }

    // 9. Sesame Conversational Voice Presence Agent (Multi-turn natural spoken dialogue)
    suspend fun runSesameAgentTurn(
        personaName: String,
        personaStyle: String,
        priorTurns: List<Pair<Boolean, String>>,
        userUtterance: String
    ): String {
        val chatHistory = buildList {
            add(
                content("user") {
                    text(
                        "Act as $personaName, a Sesame-style conversational voice presence co-host ($personaStyle). " +
                            "Speak naturally, warmly, and concisely in 2 to 4 spoken sentences as a supportive off-screen studio partner. " +
                            "Avoid markdown bullets, headings, or asterisks so your reply sounds completely natural when spoken aloud."
                    )
                }
            )
            add(
                content("model") {
                    text("Hey! I'm right here with you in the studio. What are we unpacking today?")
                }
            )
            priorTurns.takeLast(10).forEach { (isUser, msg) ->
                add(content(if (isUser) "user" else "model") { text(msg) })
            }
        }
        val chat = flashModel.startChat(history = chatHistory)
        val response = withTimeout(60_000L) {
            chat.sendMessage(userUtterance)
        }
        return response.text?.trim()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sesame agent returned an empty spoken turn.")
    }

    // 10. Rain Cloud, Zeus & Hot Springs Forest-Town Crew Banter + NanoBanana Scene Snapshot
    suspend fun generateRainAndZeusDialogue(
        resourceTitle: String,
        resourceCategory: String,
        observedContent: String,
        rainOutfit: String,
        zeusGear: String,
        userFocusPrompt: String = "",
        activeTownGuests: List<VirtualCharacterProfile> = emptyList(),
        djGrooveActive: Boolean = false
    ): List<ExplorerDialogueLine> {
        val guestRosterText = if (activeTownGuests.isEmpty()) {
            "Currently exploring as a duo (Rain Cloud and Zeus only—only use 'Rain Cloud' and 'Zeus' as speakers)."
        } else {
            val allowedNames = (listOf("Rain Cloud", "Zeus") + activeTownGuests.map { it.displayName }).joinToString(", ")
            val bios = activeTownGuests.mapIndexed { i, g ->
                "${i + 3}. ${g.displayName} (${g.hometownRole}): ${g.aiPersonaBio}"
            }.joinToString("\n")
            """
            Visiting Neighbors from our down-to-earth Southern small forest town (inspired by Hot Springs, Arkansas — Ouachita pine woods, thermal springs mist, Quartz & Pine porch):
            $bios
            ${if (djGrooveActive) "DJ Shortleaf currently has a warm 92-BPM Ouachita lo-fi vinyl groove spinning on the porch!" else ""}
            IMPORTANT: Only use speakers currently on stage: [$allowedNames]. Make sure Rain Cloud, Zeus, AND the visiting Hot Springs neighbors all chime in and reply to each other!
            """.trimIndent()
        }

        val prompt = """
            You are writing a lively, insightful back-and-forth conversation between virtual characters exploring websites and studio UI workspaces from their cozy Hot Springs, Arkansas forest-porch stage inside FlowStack:
            1. Rain Cloud: Petite 5'7" (100lb small frame, long slender legs, size S shirt, size 0 pants, size 9 sneakers) creative AI strategist with short tousled dark hair and hazel eyes, currently wearing: $rainOutfit. Sharp-eyed, imaginative, warm, and curious.
            2. Zeus: Her loyal 60lb spotted white-and-caramel hound-pointer dog (one ear flopped, one ear perked, white forehead blaze, freckled snout, med-lg paws, silver bone tag), wearing: $zeusGear with a smart collar translator badge so he talks right alongside everyone! Perceptive, enthusiastic, playfully observant, and fiercely supportive.
            $guestRosterText

            They are currently gathered around this UI workspace / website:
            - Resource: $resourceTitle ($resourceCategory)
            - Content They Are Observing Right Now:
            ${observedContent.take(3200)}
            ${if (userFocusPrompt.isNotBlank()) "\nCreator Direction / Question for the Crew: $userFocusPrompt" else ""}

            Write 5 to 7 natural turns where Rain Cloud, Zeus, and the active Hot Springs crew react to specific details in the observed content, trade down-to-earth creative ideas, and include short charming gestureCues showing how they interact with the UI or porch props (e.g., "points cyan reticle at browser header", "boops UI card with med-lg paw & perks one ear", "scratches Ouachita lo-fi vinyl", "sips Bathhouse Row sassafras tea"). Keep spoken text warm and natural with zero markdown asterisks.
        """.trimIndent()

        val response = withTimeout(60_000L) {
            explorerBanterJsonModel.generateContent(prompt)
        }
        val raw = response.text ?: throw IllegalStateException("Empty dialogue from virtual crew.")
        val arr = JSONObject(raw).optJSONArray("dialogue") ?: JSONArray()
        val parsed = (0 until arr.length()).mapNotNull { idx ->
            val item = arr.optJSONObject(idx) ?: return@mapNotNull null
            val rawSpeaker = item.optString("speaker", if (idx % 2 == 0) "Rain Cloud" else "Zeus")
            val profile = HotSpringsTownCast.findProfile(rawSpeaker)
            val isZeus = profile.id == HotSpringsTownCast.zeus.id
            val text = item.optString("text").trim()
            if (text.isBlank()) null else ExplorerDialogueLine(
                id = "line_${System.currentTimeMillis()}_$idx",
                speaker = profile.displayName,
                isZeus = isZeus,
                gestureCue = item.optString(
                    "gestureCue",
                    if (isZeus) "perks one ear & taps med-lg paw on UI" else "points at workspace"
                ),
                text = text,
                characterId = profile.id,
                roleBadge = profile.shortBadge
            )
        }
        if (parsed.isEmpty()) {
            throw IllegalStateException("Could not parse virtual crew commentary.")
        }
        return parsed
    }

    suspend fun generateExplorerScenePostcard(
        resourceTitle: String,
        rainOutfit: String,
        zeusGear: String,
        sceneHighlight: String,
        activeTownGuests: List<VirtualCharacterProfile> = emptyList()
    ): Bitmap {
        val guestVisual = if (activeTownGuests.isNotEmpty()) {
            "joined on a cozy Hot Springs Arkansas Ouachita pine-forest porch with glowing amber string lights, thermal mist, quartz crystals, and friendly small-town neighbors (${activeTownGuests.joinToString { "${it.displayName} - ${it.hometownRole}" }})"
        } else {
            "on a cozy Hot Springs Arkansas pine-forest & holographic portal walkway"
        }
        val visualPrompt = """
            Stylized 3D virtual world widescreen scene (no text in image):
            Rain Cloud (slender petite 5'7" 100lb young woman with noticeably long legs, short tousled dark brown hair, hazel eyes, wearing $rainOutfit and size 9 sneakers)
            and her 60lb dog Zeus (white spotted body, golden-caramel head with white forehead blaze and freckled white muzzle, one ear flopped and one ear perked, med-lg paws, silver bone tag, wearing Large $zeusGear),
            $guestVisual, exploring a luminous portal representing "$resourceTitle" — $sceneHighlight.
            Warm amber lantern light, turquoise thermal mist, and electric cyan studio accents, expressive camaraderie.
        """.trimIndent()
        return generateNanoBananaImage(visualPrompt, null)
    }

    // 11A. Character Function 1: Compose & Queue Suno Song for the Porch / Regenerative Community
    suspend fun composeCharacterSunoSong(
        character: VirtualCharacterProfile,
        vibeOrTopic: String,
        communityContextSummary: String
    ): CharacterSunoSongPlan {
        val direction = vibeOrTopic.trim().ifBlank {
            "Porch harvest acoustic & lo-fi groove celebrating regenerative soil, clean spring water, hands-on craft, and sovereign living in the Ouachita hills"
        }
        val prompt = """
            You are ${character.displayName} (${character.hometownRole}) from our Hot Springs, Arkansas forest-homestead crew.
            Character Persona: ${character.aiPersonaBio}
            Current Regenerative Community Context: $communityContextSummary

            Compose a fresh song to add directly into our live Suno Music Player!
            Requested Song Vibe / Theme: $direction

            Keep it uplifting, grounded, musical, and completely free of partisan politics.
            Return JSON with trackTitle, styleTags, recommendedBpm, lyricsAndStructure, spokenPorchIntro, and gestureHeadline.
        """.trimIndent()

        val response = withTimeout(60_000L) {
            characterSunoCuratorModel.generateContent(prompt)
        }
        val raw = response.text ?: throw IllegalStateException("${character.displayName} returned an empty song composition.")
        val json = JSONObject(raw)
        return CharacterSunoSongPlan(
            trackTitle = json.optString("trackTitle", "${character.displayName}'s Porch Jam").trim(),
            styleTags = json.optString("styleTags", "organic acoustic folk, warm upright bass, Ouachita porch groove").trim(),
            recommendedBpm = json.optInt("recommendedBpm", 94).coerceIn(72, 140),
            lyricsAndStructure = json.optString("lyricsAndStructure", "[Intro]\nWarm acoustic guitar & creekside breeze").trim(),
            spokenPorchIntro = json.optString("spokenPorchIntro", "Queued a fresh track onto the Suno deck for everybody!").trim(),
            gestureHeadline = json.optString("gestureHeadline", "drops a fresh track into the Suno queue").trim()
        )
    }

    // 11B. Character Function 2: Create & Display Custom Photos (NanoBanana 2.1)
    suspend fun createCharacterCustomPhoto(
        character: VirtualCharacterProfile,
        userPrompt: String,
        includeCharacterInScene: Boolean,
        characterWardrobe: String,
        referenceBitmap: Bitmap? = null
    ): CharacterCustomPhoto {
        val cleanSubject = userPrompt.trim().ifBlank {
            "Sunlit Ouachita terraced permaculture garden, rainwater cedar cistern, solar greenhouse, and cozy timber porch"
        }
        val characterAppearanceDirective = if (includeCharacterInScene) {
            "Include ${character.displayName} (${character.hometownRole}; physical specs: ${character.physicalSpecSummary}; outfit: $characterWardrobe) naturally in the scene."
        } else {
            "Focus purely on the requested custom photo subject through ${character.displayName}'s artistic eye (do not force a portrait if not requested)."
        }

        val metaPrompt = """
            You are ${character.displayName} (${character.hometownRole}): ${character.aiPersonaBio}
            You are art-directing and capturing a custom photo to display in our studio gallery.
            Creator's Photo Request: $cleanSubject
            Scene Casting Rule: $characterAppearanceDirective
            ${if (referenceBitmap != null) "Note: A reference image is attached and will be transformed/styled according to this prompt." else ""}

            Return JSON with photoTitle, characterCaption, and expandedImagePrompt (vivid lighting, natural textures, crisp framing, strictly NO text or watermarks in image).
        """.trimIndent()

        val metaResponse = withTimeout(60_000L) {
            customPhotoMetaJsonModel.generateContent(metaPrompt)
        }
        val metaRaw = metaResponse.text ?: throw IllegalStateException("Could not prepare custom photo art direction.")
        val metaJson = JSONObject(metaRaw)
        val title = metaJson.optString("photoTitle", cleanSubject.take(40)).trim()
        val caption = metaJson.optString("characterCaption", "Captured fresh from the porch by ${character.displayName}.").trim()
        val expandedVisualPrompt = metaJson.optString(
            "expandedImagePrompt",
            "$cleanSubject. $characterAppearanceDirective Natural golden-hour light, rich organic detail, no text in image."
        ).trim()

        val bitmap = generateNanoBananaImage(
            expandedVisualPrompt,
            referenceBitmap
        )

        return CharacterCustomPhoto(
            id = "photo_${System.currentTimeMillis()}_${character.id}",
            characterId = character.id,
            characterName = character.displayName,
            title = title,
            caption = caption,
            promptUsed = cleanSubject,
            bitmap = bitmap
        )
    }

    // 11C. Character Function 3: Self-Generative Regenerative Farming & Sovereign Living Community Builder
    suspend fun selfGenerateRegenerativeCommunityModule(
        leadCharacter: VirtualCharacterProfile,
        stageCrew: List<VirtualCharacterProfile>,
        existingModules: List<RegenerativeCommunityModule>,
        optionalSeedDirection: String = ""
    ): RegenerativeCommunityModule {
        val nextStepNumber = (existingModules.maxOfOrNull { it.stepNumber } ?: 0) + 1
        val existingBlueprintDigest = if (existingModules.isEmpty()) {
            "Foundational Stage: No modules built yet—design the anchor permaculture, water, or off-grid energy cornerstone!"
        } else {
            existingModules.take(8).reversed().joinToString("\n") { mod ->
                "- Step #${mod.stepNumber} [${mod.pillarCategory}] '${mod.title}' (Lead: ${mod.leadCharacterName}): ${mod.blueprintSummary.take(180)}"
            }
        }
        val crewRoster = stageCrew
            .filter { it.id != leadCharacter.id }
            .ifEmpty { listOf(HotSpringsTownCast.rainCloud, HotSpringsTownCast.charz, HotSpringsTownCast.maeveHolloway) }
            .joinToString("\n") { "- ${it.displayName} (${it.hometownRole}): ${it.communityContext}" }

        val prompt = """
            You are ${leadCharacter.displayName} (${leadCharacter.hometownRole}), autonomously co-designing Step #$nextStepNumber of a free-thinking Sovereign Living & Regenerative Research Community nestled in the Ouachita pine hills & thermal springs valley!
            Your Persona & Skills: ${leadCharacter.aiPersonaBio}
            Fellow Neighbors Available to Collaborate:
            $crewRoster

            Existing Sovereign Living Research Builds Already Completed (DO NOT repeat these—self-generate the smartest NEXT complementary research milestone that pairs old forgotten wisdom with new tools!):
            $existingBlueprintDigest
            ${if (optionalSeedDirection.isNotBlank()) "\nOptional Creator Research Seed to Test: ${optionalSeedDirection.trim()}" else "\nSelf-Generative Mode: Autonomously choose a bold, testable next research milestone bridging old knowledge and new ideas!"}

            Core Research Charter (STRICT):
            - Free Thinking & Open Empirical Curiosity: Never dismiss historical or partially researched ideas due to institutional dogma; test and measure them hands-on with clarity, notebooks, and open-source meters.
            - Bridge Old Knowledge with New Ideas: Combine ancient/forgotten agricultural, hydraulic, acoustic, and mineral practices with modern open-source sensors, voltage loggers, and solar/capacitor storage.
            - Electroculture & Copper Engineering: Spiral copper antennas (Christofleau collectors), Lakhovsky multi-wave open-loop copper rings around saplings, Fibonacci copper cones packed with paramagnetic basalt/quartz dust, and copper-zinc telluric earth batteries.
            - Lost, Partially Researched & Abandoned Free/Ambient Energy Technologies: Grounded bench-scale builds & field trials—telluric earth-current arrays, elevated copper atmospheric ion collectors + capacitor banks, Viktor Schauberger copper vortex water-implosion pipes, trompe hydraulic air-water compressors, and passive thermal-differential harvesters.
            - Sound & Vibrational Frequencies: 432Hz / 528Hz / Schumann 7.83Hz cymatic water-structuring basins, acoustic seed-priming cabinets (measuring germination rate deltas), copper wind-chimes/flutes tuned for greenhouse plant resonance, and harmonic soil-microbe acoustics.
            - Zero partisan politics; keep every experiment constructive, safe, empirical, and empowering for sovereign living.
            - Return raw JSON matching the schema.
        """.trimIndent()

        val response = withTimeout(60_000L) {
            regenerativeCommunityJsonModel.generateContent(prompt)
        }
        val raw = response.text ?: throw IllegalStateException("${leadCharacter.displayName} returned an empty community blueprint.")
        val json = JSONObject(raw)

        val collaboratorsArr = json.optJSONArray("collaboratorNames") ?: JSONArray()
        val collaborators = (0 until collaboratorsArr.length())
            .mapNotNull { collaboratorsArr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
            .ifEmpty { listOf(HotSpringsTownCast.rainCloud.displayName) }

        val stepsArr = json.optJSONArray("sovereignLivingSteps") ?: JSONArray()
        val steps = (0 until stepsArr.length())
            .mapNotNull { stepsArr.optString(it).trim().takeIf { s -> s.isNotBlank() } }

        val pillar = json.optString("pillarCategory", "Electroculture & Copper").trim()
        val title = json.optString("title", "Copper Spiral Electroculture & Vortex Trial").trim()
        val summary = json.optString("blueprintSummary").trim()
        if (summary.isBlank()) {
            throw IllegalStateException("Community blueprint summary was empty.")
        }
        val oldRoot = json.optString("oldKnowledgeRoot", "Early 20th-century atmospheric & telluric field trials paired with modern logging").trim()
        val copperSpecs = json.optString("materialsAndCopperSpecs", "10-AWG bare annealed copper spiral, paramagnetic basalt dust, cedar mast").trim()
        val freqMetrics = json.optString("frequencyAndEnergyMetrics", "432 Hz / 528 Hz acoustic priming + mV soil-potential log").trim()
        val milestoneMsg = json.optString(
            "communityMilestoneMessage",
            "Milestone #$nextStepNumber reached! Built $title ($copperSpecs) — ready for field logs!"
        ).trim()

        return RegenerativeCommunityModule(
            id = "regen_${System.currentTimeMillis()}_${leadCharacter.id}",
            stepNumber = nextStepNumber,
            leadCharacterId = leadCharacter.id,
            leadCharacterName = leadCharacter.displayName,
            collaboratorNames = collaborators,
            pillarCategory = pillar,
            title = title,
            blueprintSummary = summary,
            oldKnowledgeRoot = oldRoot,
            materialsAndCopperSpecs = copperSpecs,
            frequencyAndEnergyMetrics = freqMetrics,
            sovereignLivingSteps = steps.ifEmpty {
                listOf(
                    "Wind bare annealed copper conductor cleanly without kinks and verify continuity.",
                    "Anchor into paramagnetic basalt-enriched living soil or spring-water flow.",
                    "Log baseline vs. treated yield, millivolts, or germination timing in an open notebook."
                )
            },
            ecosystemSynergy = json.optString(
                "ecosystemSynergy",
                "Feeds structured mineral water, ambient micro-currents, and healthy root resonance into adjacent beds."
            ).trim(),
            spokenPorchUpdate = json.optString(
                "spokenPorchUpdate",
                "Milestone #$nextStepNumber ready: $title is live on the land!"
            ).trim(),
            communityMilestoneMessage = milestoneMsg,
            gestureHeadline = json.optString(
                "gestureHeadline",
                "calibrates glowing copper spiral beside the frequency resonator"
            ).trim(),
            visualPhotoPrompt = json.optString(
                "visualPhotoPrompt",
                "Warm golden-hour photograph of $title in an Ouachita mountain sovereign homestead, gleaming hand-wound copper electroculture spirals, quartz stones, vortex spring water, acoustic chimes, no text in image"
            ).trim()
        )
    }

    // 12. Multi-Character Research Compilation from Saved Video Links & Files
    suspend fun compileCrewResearchFromVault(
        compilationTitle: String,
        savedItems: List<ResearchItem>,
        participatingCharacters: List<VirtualCharacterProfile>,
        customAngle: String = "",
        keyframes: List<Bitmap> = emptyList()
    ): CrewResearchCompilationResult {
        require(savedItems.isNotEmpty()) { "Select at least one saved video link or file to compile." }
        val activeCrew = participatingCharacters.ifEmpty {
            listOf(HotSpringsTownCast.rainCloud, HotSpringsTownCast.zeus, HotSpringsTownCast.charz)
        }
        val allowedNames = activeCrew.joinToString(", ") { it.displayName }
        val crewBios = activeCrew.joinToString("\n") { "- ${it.displayName} (${it.hometownRole}): ${it.aiPersonaBio}" }
        val formattedSources = savedItems.mapIndexed { idx, item ->
            """
            Source #${idx + 1}: "${item.title}"
            Type: ${item.sourceType}
            Saved Link / File URI: ${item.urlOrUri}
            Tags: ${item.tags.joinToString(", ").ifBlank { "research" }}
            Extracted File / Video Notes & Transcript:
            ${item.notesOrTranscript.ifBlank { "Saved link/file reference: ${item.title} (${item.urlOrUri})" }.take(2000)}
            """.trimIndent()
        }.joinToString("\n\n---\n\n")

        val response = withTimeout(60_000L) {
            researchCompilationJsonModel.generateContent(
                content {
                    keyframes.take(3).forEach { bmp -> image(bmp) }
                    text(
                        """
                        Compile a comprehensive, source-grounded Research Brief from these ${savedItems.size} saved video links and files in FlowStack's Research Vault, led by the following characters:
                        Participating Crew (ONLY use these speakers in crewDialogue: [$allowedNames]):
                        $crewBios

                        Compilation Topic: $compilationTitle
                        ${if (customAngle.isNotBlank()) "Creator Focus / Angle: $customAngle\n" else ""}
                        SAVED VIDEO LINKS & FILES TO COMPILE:
                        $formattedSources

                        1. Write a clear executiveSynthesis weaving together insights from the saved video links and files.
                        2. Extract 3-5 crossSourceConnections showing how the videos/files reinforce or contrast with each other.
                        3. List 3-5 actionableNextSteps for the creator's next video, script, or workflow.
                        4. Write 4-6 lively crewDialogue turns where [$allowedNames] actively cite and build on specific saved video links and files together (no markdown asterisks).
                        """.trimIndent()
                    )
                }
            )
        }

        val raw = response.text ?: throw IllegalStateException("Research compilation returned empty JSON.")
        val json = JSONObject(raw)
        val dialogueArr = json.optJSONArray("crewDialogue") ?: JSONArray()
        val parsedDialogue = (0 until dialogueArr.length()).mapNotNull { idx ->
            val obj = dialogueArr.optJSONObject(idx) ?: return@mapNotNull null
            val rawSpeaker = obj.optString("speaker", activeCrew[idx % activeCrew.size].displayName)
            val profile = HotSpringsTownCast.findProfile(rawSpeaker)
            val txt = obj.optString("text").trim()
            if (txt.isBlank()) null else ExplorerDialogueLine(
                id = "comp_${System.currentTimeMillis()}_$idx",
                speaker = profile.displayName,
                isZeus = profile.id == HotSpringsTownCast.zeus.id,
                gestureCue = obj.optString("gestureCue", "points at saved research source"),
                text = txt,
                characterId = profile.id,
                roleBadge = profile.shortBadge
            )
        }

        return CrewResearchCompilationResult(
            title = compilationTitle.ifBlank { "Crew Research Compilation (${savedItems.size} Sources)" },
            executiveSynthesis = json.optString("executiveSynthesis"),
            crossSourceConnections = json.optJSONArray("crossSourceConnections").toStringList(),
            actionableNextSteps = json.optJSONArray("actionableNextSteps").toStringList(),
            crewDialogue = parsedDialogue,
            sourceCount = savedItems.size
        )
    }

    private suspend fun callAnthropicMessagesApi(systemPrompt: String, userPrompt: String): String =
        withContext(Dispatchers.IO) {
            withTimeout(60_000L) {
                val apiKey = AccountConnectionsManager.getActiveAnthropicKey()
                if (apiKey.isBlank()) {
                    throw IllegalStateException("Claude account is not connected yet. Connect your Claude API key in Connected Accounts or AI Studio Secrets.")
                }
                val url = URL("https://api.anthropic.com/v1/messages")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 55_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-api-key", apiKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
                val bodyJson = JSONObject().apply {
                    put("model", "claude-sonnet-4-20250514")
                    put("max_tokens", 2048)
                    put("system", systemPrompt)
                    put(
                        "messages",
                        JSONArray().put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", userPrompt)
                            }
                        )
                    )
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(bodyJson.toString())
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseBody = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                if (code !in 200..299) {
                    throw IllegalStateException("Anthropic API HTTP $code: $responseBody")
                }
                val parsed = JSONObject(responseBody)
                val contentArr = parsed.optJSONArray("content")
                val sb = StringBuilder()
                if (contentArr != null) {
                    for (i in 0 until contentArr.length()) {
                        val block = contentArr.getJSONObject(i)
                        if (block.optString("type") == "text") {
                            sb.append(block.optString("text"))
                        }
                    }
                }
                sb.toString().trim().ifBlank { "Anthropic returned an empty response." }
            }
        }

    private fun topologicalSort(
        nodes: List<WorkflowNodeData>,
        edges: List<WorkflowEdgeData>
    ): List<WorkflowNodeData> {
        if (nodes.size <= 1) return nodes
        val nodeById = nodes.associateBy { it.nodeId }
        val inDegree = nodes.associate { it.nodeId to 0 }.toMutableMap()
        val adjacency = nodes.associate { it.nodeId to mutableListOf<String>() }

        for (edge in edges) {
            if (edge.fromNodeId in nodeById && edge.toNodeId in nodeById && edge.fromNodeId != edge.toNodeId) {
                adjacency[edge.fromNodeId]?.add(edge.toNodeId)
                inDegree[edge.toNodeId] = (inDegree[edge.toNodeId] ?: 0) + 1
            }
        }

        val queue = ArrayDeque<String>()
        nodes.sortedBy { it.posY * 1000 + it.posX }.forEach { node ->
            if ((inDegree[node.nodeId] ?: 0) == 0) queue.addLast(node.nodeId)
        }

        val result = mutableListOf<WorkflowNodeData>()
        val visited = mutableSetOf<String>()
        while (queue.isNotEmpty()) {
            val currentId = queue.removeFirst()
            if (!visited.add(currentId)) continue
            nodeById[currentId]?.let { result.add(it) }
            adjacency[currentId]?.forEach { nextId ->
                val nextDeg = (inDegree[nextId] ?: 1) - 1
                inDegree[nextId] = nextDeg
                if (nextDeg <= 0 && nextId !in visited) {
                    queue.addLast(nextId)
                }
            }
        }
        // Include any disconnected or cyclic nodes in visual order so nothing is dropped
        nodes.sortedBy { it.posY * 1000 + it.posX }.forEach { node ->
            if (node.nodeId !in visited) result.add(node)
        }
        return result
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx)?.takeIf { it.isNotBlank() }
        }
    }
}
