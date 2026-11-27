package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.ContentDigest
import com.example.data.model.ForumPost
import com.example.data.model.NotebookEntry
import com.example.data.model.Poll
import com.example.data.model.QaItem
import com.example.data.model.ResearchItem
import com.example.data.model.Workflow
import com.example.data.model.WorkflowEdgeData
import com.example.data.model.WorkflowNodeData
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FlowStackRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before writing to Firestore.")
    }

    // --- 1. WORKFLOWS ---
    fun observeUserWorkflows(userId: String): Flow<List<Workflow>> =
        db.collection("workflows")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Workflow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, userId, OperationType.LIST, "workflows")
                throw err
            }

    suspend fun createWorkflow(
        authorName: String,
        name: String,
        description: String,
        automationTrigger: String,
        nodes: List<WorkflowNodeData>,
        edges: List<WorkflowEdgeData>,
        lastOutputPreview: String = ""
    ): String {
        val uid = requireUserId()
        val docRef = db.collection("workflows").document()
        val payload = mapOf(
            "userId" to uid,
            "authorName" to authorName.take(80).ifBlank { "Creator" },
            "name" to name.take(100).ifBlank { "Untitled AI Stack" },
            "description" to description.take(500),
            "automationTrigger" to automationTrigger,
            "nodes" to nodes.take(15).map { it.toFirestoreMap() },
            "edges" to edges.take(25).map { it.toFirestoreMap() },
            "runCount" to 0L,
            "lastOutputPreview" to lastOutputPreview.take(2000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateWorkflow(
        workflowId: String,
        name: String,
        description: String,
        automationTrigger: String,
        nodes: List<WorkflowNodeData>,
        edges: List<WorkflowEdgeData>,
        runCount: Long,
        lastOutputPreview: String
    ) {
        requireUserId()
        require(workflowId.isNotBlank()) { "Workflow ID must not be blank" }
        val docRef = db.collection("workflows").document(workflowId)
        val updates = mapOf(
            "name" to name.take(100).ifBlank { "Untitled AI Stack" },
            "description" to description.take(500),
            "automationTrigger" to automationTrigger,
            "nodes" to nodes.take(15).map { it.toFirestoreMap() },
            "edges" to edges.take(25).map { it.toFirestoreMap() },
            "runCount" to runCount,
            "lastOutputPreview" to lastOutputPreview.take(2000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun getWorkflowById(workflowId: String): Workflow? {
        val docRef = db.collection("workflows").document(workflowId)
        try {
            return docRef.get().await()
                .toObject(Workflow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    suspend fun deleteWorkflow(workflowId: String) {
        requireUserId()
        val docRef = db.collection("workflows").document(workflowId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- 2. CONTENT DIGESTS ---
    fun observeUserDigests(userId: String): Flow<List<ContentDigest>> =
        db.collection("content_digests")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ContentDigest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, userId, OperationType.LIST, "content_digests")
                throw err
            }

    fun observeCommunityDigests(currentUserId: String): Flow<List<ContentDigest>> =
        db.collection("content_digests")
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snap ->
                snap.toObjects(ContentDigest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, currentUserId, OperationType.LIST, "content_digests")
                throw err
            }

    suspend fun createContentDigest(
        authorName: String,
        sourceTitle: String,
        durationLabel: String,
        executiveSummary: String,
        themes: List<String>,
        talkingPoints: List<String>,
        emergingTrends: List<String>,
        trendMomentumScore: Int,
        voiceoverScript: String,
        visibility: String
    ): String {
        val uid = requireUserId()
        val docRef = db.collection("content_digests").document()
        val safeVisibility = if (visibility == "private") "private" else "community"
        val payload = mapOf(
            "userId" to uid,
            "authorName" to authorName.take(80).ifBlank { "Creator" },
            "sourceTitle" to sourceTitle.take(140).ifBlank { "Video Insight Digest" },
            "durationLabel" to durationLabel.take(60).ifBlank { "12m 00s" },
            "executiveSummary" to executiveSummary.take(3000).ifBlank { "Summary generated." },
            "themes" to themes.take(10).map { it.take(120) },
            "talkingPoints" to talkingPoints.take(10).map { it.take(300) },
            "emergingTrends" to emergingTrends.take(8).map { it.take(240) },
            "trendMomentumScore" to trendMomentumScore.coerceIn(0, 100).toLong(),
            "voiceoverScript" to voiceoverScript.take(4000),
            "visibility" to safeVisibility,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateDigestVoiceoverOrVisibility(
        digestId: String,
        voiceoverScript: String,
        visibility: String
    ) {
        requireUserId()
        val docRef = db.collection("content_digests").document(digestId)
        val safeVisibility = if (visibility == "private") "private" else "community"
        val updates = mapOf(
            "voiceoverScript" to voiceoverScript.take(4000),
            "visibility" to safeVisibility,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun getDigestById(digestId: String): ContentDigest? {
        val docRef = db.collection("content_digests").document(digestId)
        try {
            return docRef.get().await()
                .toObject(ContentDigest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    // --- 3. COMMUNITY Q&A MODULE ---
    fun observeQaForDigest(digestId: String, currentUserId: String): Flow<List<QaItem>> =
        db.collection("qa_items")
            .whereEqualTo("digestId", digestId)
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snap ->
                snap.toObjects(QaItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<QaItem> { it.upvoteCount }.thenByDescending { it.createdAt?.seconds ?: 0L })
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, currentUserId, OperationType.LIST, "qa_items")
                throw err
            }

    suspend fun askQuestion(
        digestId: String,
        digestTitle: String,
        creatorId: String,
        askerName: String,
        question: String
    ): String {
        val uid = requireUserId()
        val docRef = db.collection("qa_items").document()
        val payload = mapOf(
            "digestId" to digestId,
            "digestTitle" to digestTitle.take(140).ifBlank { "Digest" },
            "askerId" to uid,
            "askerName" to askerName.take(80).ifBlank { "Community Member" },
            "creatorId" to creatorId,
            "question" to question.trim().take(600),
            "answer" to "",
            "answeredBy" to "",
            "status" to "open",
            "upvoteCount" to 0L,
            "visibility" to "community",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun answerQuestion(qaId: String, answer: String, answeredBy: String) {
        requireUserId()
        val docRef = db.collection("qa_items").document(qaId)
        val updates = mapOf(
            "answer" to answer.trim().take(2000),
            "answeredBy" to answeredBy.take(80).ifBlank { "Creator" },
            "status" to "answered",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun upvoteQuestion(qaItem: QaItem) {
        requireUserId()
        if (qaItem.status != "open") return
        val docRef = db.collection("qa_items").document(qaItem.id)
        val updates = mapOf(
            "upvoteCount" to (qaItem.upvoteCount + 1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- 4. DISCUSSION FORUMS ---
    fun observeForumPosts(digestId: String, currentUserId: String): Flow<List<ForumPost>> =
        db.collection("forum_posts")
            .whereEqualTo("digestId", digestId)
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snap ->
                snap.toObjects(ForumPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, currentUserId, OperationType.LIST, "forum_posts")
                throw err
            }

    suspend fun createForumPost(
        digestId: String,
        digestTitle: String,
        authorName: String,
        isCreatorPost: Boolean,
        topicTag: String,
        body: String
    ): String {
        val uid = requireUserId()
        val docRef = db.collection("forum_posts").document()
        val payload = mapOf(
            "digestId" to digestId,
            "digestTitle" to digestTitle.take(140).ifBlank { "Digest" },
            "userId" to uid,
            "authorName" to authorName.take(80).ifBlank { "Community Member" },
            "isCreatorPost" to isCreatorPost,
            "topicTag" to topicTag.take(40).ifBlank { "Discussion" },
            "body" to body.trim().take(1500),
            "likesCount" to 0L,
            "visibility" to "community",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun likeForumPost(post: ForumPost) {
        requireUserId()
        val docRef = db.collection("forum_posts").document(post.id)
        val updates = mapOf(
            "likesCount" to (post.likesCount + 1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- 5. AUDIENCE POLLS ---
    fun observePollsForDigest(digestId: String, currentUserId: String): Flow<List<Poll>> =
        db.collection("polls")
            .whereEqualTo("digestId", digestId)
            .whereEqualTo("visibility", "community")
            .snapshots()
            .map { snap ->
                snap.toObjects(Poll::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, currentUserId, OperationType.LIST, "polls")
                throw err
            }

    suspend fun createPoll(
        digestId: String,
        digestTitle: String,
        creatorName: String,
        question: String,
        options: List<String>
    ): String {
        val uid = requireUserId()
        val cleanOptions = options.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(4)
        require(cleanOptions.size >= 2) { "A poll requires at least 2 options." }
        val docRef = db.collection("polls").document()
        val payload = mapOf(
            "digestId" to digestId,
            "digestTitle" to digestTitle.take(140).ifBlank { "Digest" },
            "creatorId" to uid,
            "creatorName" to creatorName.take(80).ifBlank { "Creator" },
            "question" to question.trim().take(300),
            "options" to cleanOptions,
            "count0" to 0L,
            "count1" to 0L,
            "count2" to 0L,
            "count3" to 0L,
            "totalVotes" to 0L,
            "isClosed" to false,
            "visibility" to "community",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun castAtomicPollVote(poll: Poll, optionIndex: Int) {
        val uid = requireUserId()
        require(!poll.isClosed) { "This poll is already closed." }
        require(optionIndex in poll.options.indices) { "Invalid option index." }

        val pollRef = db.collection("polls").document(poll.id)
        val voteRef = pollRef.collection("votes").document(uid)

        val countField = when (optionIndex) {
            0 -> "count0"
            1 -> "count1"
            2 -> "count2"
            3 -> "count3"
            else -> error("Unsupported option index")
        }
        val nextOptionCount = poll.countForOption(optionIndex) + 1L

        val batch = db.batch()
        batch.set(
            voteRef,
            mapOf(
                "pollId" to poll.id,
                "userId" to uid,
                "optionIndex" to optionIndex.toLong(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            pollRef,
            mapOf(
                countField to nextOptionCount,
                "totalVotes" to (poll.totalVotes + 1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, pollRef.path)
            throw e
        }
    }

    suspend fun getUserPollVoteIndex(pollId: String, userId: String): Int? {
        val voteRef = db.collection("polls").document(pollId).collection("votes").document(userId)
        try {
            val snap = voteRef.get().await()
            if (!snap.exists()) return null
            return snap.getLong("optionIndex")?.toInt()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, voteRef.path)
            return null
        }
    }

    // --- 6. GEMINI NOTEBOOKS ---
    fun observeUserNotebooks(userId: String): Flow<List<NotebookEntry>> =
        db.collection("notebooks")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(NotebookEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, userId, OperationType.LIST, "notebooks")
                throw err
            }

    suspend fun saveNotebookEntry(
        existingId: String?,
        title: String,
        sourcesText: String,
        studyGuide: String,
        audioOverviewScript: String
    ): String {
        val uid = requireUserId()
        if (existingId.isNullOrBlank()) {
            val docRef = db.collection("notebooks").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.take(140).ifBlank { "Untitled Notebook" },
                "sourcesText" to sourcesText.take(15000).ifBlank { "No sources added." },
                "studyGuide" to studyGuide.take(8000),
                "audioOverviewScript" to audioOverviewScript.take(6000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
                return docRef.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }
        } else {
            val docRef = db.collection("notebooks").document(existingId)
            val updates = mapOf(
                "title" to title.take(140).ifBlank { "Untitled Notebook" },
                "sourcesText" to sourcesText.take(15000).ifBlank { "No sources added." },
                "studyGuide" to studyGuide.take(8000),
                "audioOverviewScript" to audioOverviewScript.take(6000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(updates).await()
                return existingId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun deleteNotebookEntry(notebookId: String) {
        requireUserId()
        val docRef = db.collection("notebooks").document(notebookId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- 7. RESEARCH VAULT (SAVED VIDEO LINKS & FILES) ---
    fun observeUserResearchItems(userId: String): Flow<List<ResearchItem>> =
        db.collection("research_items")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ResearchItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, userId, OperationType.LIST, "research_items")
                throw err
            }

    suspend fun saveResearchItem(
        existingId: String?,
        title: String,
        sourceType: String,
        urlOrUri: String,
        notesOrTranscript: String,
        tags: List<String>
    ): String {
        val uid = requireUserId()
        val allowedTypes = setOf(
            "YOUTUBE_VIDEO", "VIDEO_LINK", "GOOGLE_PHOTO_VIDEO",
            "SUNO_TRACK", "FILE_OR_NOTE", "WEB_PORTAL"
        )
        val safeType = if (sourceType in allowedTypes) sourceType else "VIDEO_LINK"
        val cleanTags = tags.map { it.trim().take(50) }.filter { it.isNotBlank() }.distinct().take(8)
        val safeTitle = title.trim().take(160).ifBlank { "Saved Research Source" }
        val safeUrl = urlOrUri.trim().take(1200).ifBlank { "note://local" }
        val safeNotes = notesOrTranscript.trim().take(8000)

        if (existingId.isNullOrBlank()) {
            val docRef = db.collection("research_items").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "sourceType" to safeType,
                "urlOrUri" to safeUrl,
                "notesOrTranscript" to safeNotes,
                "tags" to cleanTags,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(payload).await()
                return docRef.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }
        } else {
            val docRef = db.collection("research_items").document(existingId)
            val updates = mapOf(
                "title" to safeTitle,
                "sourceType" to safeType,
                "urlOrUri" to safeUrl,
                "notesOrTranscript" to safeNotes,
                "tags" to cleanTags,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(updates).await()
                return existingId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                throw e
            }
        }
    }

    suspend fun deleteResearchItem(itemId: String) {
        requireUserId()
        val docRef = db.collection("research_items").document(itemId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- 8. CLOUD-SYNCED SERVICE CONNECTIONS, SUBSCRIPTIONS & QUOTAS ---
    fun observeServiceConnectionSync(userId: String): Flow<com.example.data.model.ServiceConnectionSyncDoc?> =
        db.collection("service_connections")
            .document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        com.example.data.model.ServiceConnectionSyncDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { err ->
                logFlowErrorIfSignedIn(err, userId, OperationType.GET, "service_connections/$userId")
                throw err
            }

    suspend fun upsertServiceConnectionSync(payloadWithoutTimestamp: Map<String, Any>) {
        val uid = requireUserId()
        val docRef = db.collection("service_connections").document(uid)
        val fullPayload = payloadWithoutTimestamp.toMutableMap().apply {
            put("userId", uid)
            put("updatedAt", FieldValue.serverTimestamp())
        }
        try {
            docRef.set(fullPayload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    private fun logFlowErrorIfSignedIn(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val exceptionToLog = firestoreError ?: (error as? Exception)
        val currentUid = try {
            Firebase.auth.currentUser?.uid
        } catch (_: Exception) {
            null
        }
        if (exceptionToLog != null && currentUid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
