package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ContentDigest
import com.example.data.model.ForumPost
import com.example.data.model.Poll
import com.example.data.model.QaItem
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.StudioViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityHubScreen(
    viewModel: StudioViewModel,
    onGoCreateDigest: () -> Unit
) {
    val digestsState by viewModel.communityDigests.collectAsStateWithLifecycle()
    val selectedDigestId by viewModel.selectedDigestId.collectAsStateWithLifecycle()
    val qaState by viewModel.activeDigestQa.collectAsStateWithLifecycle()
    val forumState by viewModel.activeDigestForum.collectAsStateWithLifecycle()
    val pollsState by viewModel.activeDigestPolls.collectAsStateWithLifecycle()
    val votedMap by viewModel.userVotedPolls.collectAsStateWithLifecycle()
    val actionError by viewModel.communityActionError.collectAsStateWithLifecycle()

    var subTab by rememberSaveable { mutableIntStateOf(0) } // 0: Q&A, 1: Forum, 2: Polls

    val digests = (digestsState as? DataState.Success)?.data.orEmpty()
    val activeDigest = digests.firstOrNull { it.id == selectedDigestId } ?: digests.firstOrNull()

    LaunchedEffect(activeDigest?.id) {
        if (activeDigest != null && selectedDigestId != activeDigest.id) {
            viewModel.selectCommunityDigest(activeDigest.id)
        }
    }

    if (digestsState is DataState.Success && digests.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(44.dp))
                    Text("No Shared Video Digests Yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Run the Content Overload AI Agent on a video or transcript and publish it here to unlock linked Q&A, Discussion Forums, and Audience Polls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onGoCreateDigest, modifier = Modifier.testTag("empty_go_create_digest")) {
                        Text("Create First Video Digest")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("community_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Digest Selector Chips
        if (digests.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SELECT SUMMARIZED VIDEO DIGEST", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(digests, key = { it.id }) { dig ->
                            FilterChip(
                                selected = dig.id == activeDigest?.id,
                                onClick = { viewModel.selectCommunityDigest(dig.id) },
                                label = { Text(dig.sourceTitle.take(28)) }
                            )
                        }
                    }
                }
            }
        }

        // Active Digest Context Header (Integrating AI Summary + Themes + Trends with Community Modules)
        activeDigest?.let { digest ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("By ${digest.authorName} • ${digest.durationLabel}", style = MaterialTheme.typography.labelSmall, color = SignalAmber)
                            Text("Trend Score ${digest.trendMomentumScore}/100", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                        }
                        Text(digest.sourceTitle, style = MaterialTheme.typography.titleLarge)
                        Text(digest.executiveSummary, style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            digest.themes.take(4).forEach { th ->
                                AssistChip(onClick = {}, label = { Text(th) })
                            }
                        }
                    }
                }
            }

            // Module Switcher: Q&A | Discussion Forum | Audience Polls
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        label = { Text("Q&A") },
                        leadingIcon = { Icon(Icons.Default.QuestionAnswer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("community_tab_qa")
                    )
                    FilterChip(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        label = { Text("Forum") },
                        leadingIcon = { Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("community_tab_forum")
                    )
                    FilterChip(
                        selected = subTab == 2,
                        onClick = { subTab = 2 },
                        label = { Text("Polls") },
                        leadingIcon = { Icon(Icons.Default.HowToVote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("community_tab_polls")
                    )
                }
            }

            actionError?.let { err ->
                item {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            when (subTab) {
                0 -> {
                    item {
                        AskQuestionComposer(
                            onAsk = { q -> viewModel.askCommunityQuestion(digest, q) }
                        )
                    }
                    val qaItems = (qaState as? DataState.Success)?.data.orEmpty()
                    items(qaItems, key = { it.id }) { qa ->
                        QaItemCard(
                            qa = qa,
                            canAnswer = qa.status == "open" && (viewModel.currentUserId == digest.userId || viewModel.currentUserId == qa.askerId),
                            onUpvote = { viewModel.upvoteQuestion(qa) },
                            onSubmitAnswer = { ans -> viewModel.answerCommunityQuestion(qa, ans) },
                            onAiGroundedAnswer = { viewModel.answerQuestionWithAiAgent(digest, qa) }
                        )
                    }
                }

                1 -> {
                    item {
                        ForumPostComposer(
                            onPost = { tag, body -> viewModel.postForumDiscussion(digest, tag, body) }
                        )
                    }
                    val posts = (forumState as? DataState.Success)?.data.orEmpty()
                    items(posts, key = { it.id }) { post ->
                        ForumPostCard(
                            post = post,
                            onLike = { viewModel.likeForumPost(post) }
                        )
                    }
                }

                2 -> {
                    item {
                        PollComposerCard(
                            onCreatePoll = { q, opts -> viewModel.createCommunityPoll(digest, q, opts) }
                        )
                    }
                    val polls = (pollsState as? DataState.Success)?.data.orEmpty()
                    items(polls, key = { it.id }) { poll ->
                        PollVoteCard(
                            poll = poll,
                            userVotedOption = votedMap[poll.id],
                            onVote = { idx -> viewModel.voteOnCommunityPoll(poll, idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AskQuestionComposer(onAsk: (String) -> Unit) {
    var question by rememberSaveable { mutableStateOf("") }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ASK ABOUT THIS VIDEO SUMMARY", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text("Ask creator or AI agent about a talking point...") },
                    modifier = Modifier.weight(1f).testTag("qa_question_input")
                )
                Button(
                    onClick = {
                        if (question.trim().length >= 3) {
                            onAsk(question.trim())
                            question = ""
                        }
                    },
                    modifier = Modifier.testTag("qa_submit_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post question")
                }
            }
        }
    }
}

@Composable
private fun QaItemCard(
    qa: QaItem,
    canAnswer: Boolean,
    onUpvote: () -> Unit,
    onSubmitAnswer: (String) -> Unit,
    onAiGroundedAnswer: () -> Unit
) {
    var draftAnswer by rememberSaveable(qa.id) { mutableStateOf("") }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${qa.askerName} • ${qa.status.uppercase()}", style = MaterialTheme.typography.labelSmall, color = if (qa.status == "answered") MintSuccess else SignalAmber)
                AssistChip(
                    onClick = onUpvote,
                    enabled = qa.status == "open",
                    label = { Text("${qa.upvoteCount}") },
                    leadingIcon = { Icon(Icons.Default.ThumbUp, contentDescription = "Upvote", modifier = Modifier.size(14.dp)) }
                )
            }
            Text(qa.question, style = MaterialTheme.typography.titleMedium)

            if (qa.status == "answered" && qa.answer.isNotBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Answered by ${qa.answeredBy}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(qa.answer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (canAnswer) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draftAnswer,
                        onValueChange = { draftAnswer = it },
                        label = { Text("Write creator reply") },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            if (draftAnswer.isNotBlank()) {
                                onSubmitAnswer(draftAnswer)
                                draftAnswer = ""
                            }
                        }
                    ) {
                        Text("Reply")
                    }
                }
                OutlinedButton(onClick = onAiGroundedAnswer, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Answer with AI Grounded in Video Summary")
                }
            }
        }
    }
}

@Composable
private fun ForumPostComposer(onPost: (String, String) -> Unit) {
    var selectedTag by rememberSaveable { mutableStateOf("Key Takeaway") }
    var body by rememberSaveable { mutableStateOf("") }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("START DISCUSSION THREAD", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Key Takeaway", "Trend Debate", "Workflow Tip").forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = tag },
                        label = { Text(tag) }
                    )
                }
            }
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                placeholder = { Text("Share insights or engage with creators & community...") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("forum_body_input")
            )
            Button(
                onClick = {
                    if (body.isNotBlank()) {
                        onPost(selectedTag, body)
                        body = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("forum_post_button")
            ) {
                Text("Post to Discussion Forum")
            }
        }
    }
}

@Composable
private fun ForumPostCard(post: ForumPost, onLike: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (post.isCreatorPost) "${post.authorName} (Creator) • ${post.topicTag}" else "${post.authorName} • ${post.topicTag}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (post.isCreatorPost) SignalAmber else ElectricCyan
                )
                AssistChip(
                    onClick = onLike,
                    label = { Text("${post.likesCount}") },
                    leadingIcon = { Icon(Icons.Default.ThumbUp, contentDescription = "Like post", modifier = Modifier.size(14.dp)) }
                )
            }
            Text(post.body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PollComposerCard(onCreatePoll: (String, List<String>) -> Unit) {
    var question by rememberSaveable { mutableStateOf("") }
    var opt1 by rememberSaveable { mutableStateOf("") }
    var opt2 by rememberSaveable { mutableStateOf("") }
    var opt3 by rememberSaveable { mutableStateOf("") }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LAUNCH AUDIENCE FEEDBACK POLL", style = MaterialTheme.typography.labelMedium, color = SignalAmber)
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Poll Question (min 5 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("Option 1") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("Option 2") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("Option 3 (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val opts = listOf(opt1, opt2, opt3).filter { it.isNotBlank() }
                    if (question.trim().length >= 5 && opts.size >= 2) {
                        onCreatePoll(question.trim(), opts)
                        question = ""
                        opt1 = ""
                        opt2 = ""
                        opt3 = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("create_poll_button")
            ) {
                Text("Publish Poll")
            }
        }
    }
}

@Composable
private fun PollVoteCard(
    poll: Poll,
    userVotedOption: Int?,
    onVote: (Int) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("POLL BY ${poll.creatorName.uppercase()} • ${poll.totalVotes} VOTES", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Text(poll.question, style = MaterialTheme.typography.titleMedium)

            poll.options.forEachIndexed { idx, label ->
                val count = poll.countForOption(idx)
                val fraction = if (poll.totalVotes > 0L) count.toFloat() / poll.totalVotes.toFloat() else 0f
                val pct = (fraction * 100).toInt()
                val isSelected = userVotedOption == idx

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !poll.isClosed && userVotedOption == null) { onVote(idx) }
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = if (isSelected) "✓ $label" else label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSelected) MintSuccess else MaterialTheme.colorScheme.onSurface
                        )
                        Text("$pct% ($count)", style = MaterialTheme.typography.labelSmall)
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (isSelected) MintSuccess else ElectricCyan
                    )
                }
            }
        }
    }
}
