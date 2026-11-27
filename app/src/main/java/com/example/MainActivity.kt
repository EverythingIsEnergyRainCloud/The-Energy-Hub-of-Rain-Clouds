package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.config.configureAppCheck
import com.example.data.accounts.AccountConnectionsManager
import com.example.data.model.CharacterTaskType
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.characters.InteractiveCharacterStageDock
import com.example.ui.screens.CommunityHubScreen
import com.example.ui.screens.CommunityMessagesHistoryDialog
import com.example.ui.screens.ConnectedAccountsSheet
import com.example.ui.screens.FloatingCommunityMilestoneOverlay
import com.example.ui.screens.MediaAndToolsScreen
import com.example.ui.screens.OverloadAgentScreen
import com.example.ui.screens.VirtualExplorerScreen
import com.example.ui.screens.WorkflowCanvasScreen
import com.example.ui.theme.FlowStackTheme
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            FlowStackTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FlowStackRootNavigation()
                }
            }
        }
    }
}

@Composable
fun FlowStackRootNavigation() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            MainStudioShell(
                userId = user.uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Creator",
                onSignedOut = {
                    currentUser = null
                }
            )
        }
    }
}

private data class StudioDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainStudioShell(
    userId: String,
    userName: String,
    onSignedOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val studioViewModel: StudioViewModel = viewModel(
        key = userId,
        factory = StudioViewModel.provideFactory(userId, userName)
    )

    LaunchedEffect(userId) {
        AccountConnectionsManager.ensureInitialized(context)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showConnectedAccountsSheet by rememberSaveable { mutableStateOf(false) }
    var showCommunityMessagesDialog by rememberSaveable { mutableStateOf(false) }
    var requestedMediaLabSubTab by rememberSaveable { mutableIntStateOf(-1) }

    val explorerDialogue by studioViewModel.explorerDialogue.collectAsStateWithLifecycle()
    val stageCast by studioViewModel.stageCast.collectAsStateWithLifecycle()
    val djGrooveActive by studioViewModel.djGrooveActive.collectAsStateWithLifecycle()
    val activeUiZone by studioViewModel.activeUiZone.collectAsStateWithLifecycle()
    val floatingCommunityMessage by studioViewModel.floatingCommunityMessage.collectAsStateWithLifecycle()
    val communityMessageHistory by studioViewModel.communityMessageHistory.collectAsStateWithLifecycle()
    val unreadCommunityCount = remember(communityMessageHistory) {
        communityMessageHistory.count { !it.isRead }
    }

    if (selectedTab != 0) {
        BackHandler {
            selectedTab = 0
            studioViewModel.onWorkspaceTabSelected(0)
        }
    }

    val destinations = remember {
        listOf(
            StudioDestination(R.string.nav_canvas, Icons.Filled.AccountTree, Icons.Outlined.AccountTree, "nav_stacker"),
            StudioDestination(R.string.nav_agent, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_overload"),
            StudioDestination(R.string.nav_medialab, Icons.Filled.AutoAwesomeMotion, Icons.Outlined.AutoAwesomeMotion, "nav_medialab"),
            StudioDestination(R.string.nav_explorer, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explorer"),
            StudioDestination(R.string.nav_community, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_community")
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "${stringResource(R.string.app_name)} • $userName",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showCommunityMessagesDialog = true },
                            modifier = Modifier.testTag("community_messages_inbox_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCommunityCount > 0) {
                                        Badge { Text(unreadCommunityCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = "Community milestone messages"
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                requestedMediaLabSubTab = 5
                                selectedTab = 2
                                studioViewModel.onWorkspaceTabSelected(2)
                            },
                            modifier = Modifier.testTag("top_research_vault_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmarks,
                                contentDescription = stringResource(R.string.research_vault)
                            )
                        }
                        IconButton(
                            onClick = { showConnectedAccountsSheet = true },
                            modifier = Modifier.testTag("connected_accounts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ManageAccounts,
                                contentDescription = stringResource(R.string.connected_accounts)
                            )
                        }
                        IconButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEachIndexed { idx, dest ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = idx
                                    studioViewModel.onWorkspaceTabSelected(idx)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(Modifier.weight(0.2f))
                        destinations.forEachIndexed { idx, dest ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = idx
                                    studioViewModel.onWorkspaceTabSelected(idx)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        val openVaultShortcut = {
                            requestedMediaLabSubTab = 5
                            selectedTab = 2
                            studioViewModel.onWorkspaceTabSelected(2)
                        }
                        val jumpToTaskChainShortcut = {
                            selectedTab = 0
                            studioViewModel.onWorkspaceTabSelected(0)
                        }
                        when (selectedTab) {
                            0 -> WorkflowCanvasScreen(
                                viewModel = studioViewModel,
                                onOpenAccountsSheet = { showConnectedAccountsSheet = true },
                                onOpenResearchVault = openVaultShortcut
                            )
                            1 -> OverloadAgentScreen(
                                viewModel = studioViewModel,
                                onNavigateToCommunity = {
                                    selectedTab = 4
                                    studioViewModel.onWorkspaceTabSelected(4)
                                },
                                onOpenAccountsSheet = { showConnectedAccountsSheet = true },
                                onOpenResearchVault = openVaultShortcut,
                                onJumpToTaskChain = jumpToTaskChainShortcut
                            )
                            2 -> MediaAndToolsScreen(
                                viewModel = studioViewModel,
                                initialSubTab = requestedMediaLabSubTab,
                                onConsumedInitialSubTab = { requestedMediaLabSubTab = -1 },
                                onOpenAccountsSheet = { showConnectedAccountsSheet = true },
                                onJumpToTaskChain = jumpToTaskChainShortcut
                            )
                            3 -> VirtualExplorerScreen(
                                viewModel = studioViewModel,
                                onJumpToPlatformTab = { targetTab ->
                                    selectedTab = targetTab
                                    studioViewModel.onWorkspaceTabSelected(targetTab)
                                },
                                onOpenAccountsSheet = { showConnectedAccountsSheet = true },
                                onOpenResearchVault = openVaultShortcut
                            )
                            4 -> CommunityHubScreen(
                                viewModel = studioViewModel,
                                onGoCreateDigest = {
                                    selectedTab = 1
                                    studioViewModel.onWorkspaceTabSelected(1)
                                }
                            )
                        }
                    }

                    // Interactive Compose Character Stage Dock at the base of non-Explorer tabs
                    // Rain Cloud, Zeus, DJ Shortleaf & Hot Springs neighbors walk, groove, and point upward at the active UI!
                    if (selectedTab != 3) {
                        val latestLine = explorerDialogue.lastOrNull()
                        InteractiveCharacterStageDock(
                            cast = stageCast,
                            djGrooveActive = djGrooveActive,
                            speakingCharacterId = latestLine?.characterId,
                            activeUiZoneTitle = activeUiZone.zoneTitle,
                            latestDialogueSpeaker = latestLine?.speaker ?: "Rain Cloud & Zeus",
                            latestDialogueSnippet = latestLine?.text ?: "Tap any character or hit Crew Chat to inspect this UI together!",
                            isHeroMode = false,
                            onTapCharacter = { id -> studioViewModel.tapCharacterOnStage(id) },
                            onDragCharacter = { id, delta -> studioViewModel.dragCharacterOnStage(id, delta) },
                            onShuffleTownCrew = { studioViewModel.shuffleHotSpringsTownCrew() },
                            onToggleDjGroove = { studioViewModel.toggleDjPorchGroove() },
                            onInspectCurrentUiWithCrew = {
                                studioViewModel.inspectTabWithExplorers(
                                    tabIndex = selectedTab,
                                    jumpToExplorerTab = false
                                )
                            },
                            onOpenFullExplorerWorld = {
                                selectedTab = 3
                                studioViewModel.onWorkspaceTabSelected(3)
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        FloatingCommunityMilestoneOverlay(
            notification = floatingCommunityMessage,
            onOpenMilestone = { msg ->
                studioViewModel.dismissFloatingCommunityMessage(markRead = true)
                studioViewModel.selectCharacterTaskMode(CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER)
                selectedTab = 3
                studioViewModel.onWorkspaceTabSelected(3)
            },
            onDismiss = { studioViewModel.dismissFloatingCommunityMessage(markRead = true) },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (showConnectedAccountsSheet) {
            ConnectedAccountsSheet(
                viewModel = studioViewModel,
                onDismiss = { showConnectedAccountsSheet = false }
            )
        }

        if (showCommunityMessagesDialog) {
            CommunityMessagesHistoryDialog(
                messages = communityMessageHistory,
                onDismiss = { showCommunityMessagesDialog = false },
                onMarkAllRead = { studioViewModel.markAllCommunityMessagesRead() },
                onSelectMessage = { msg ->
                    studioViewModel.markCommunityMessageRead(msg.id)
                    showCommunityMessagesDialog = false
                    studioViewModel.selectCharacterTaskMode(CharacterTaskType.REGENERATIVE_COMMUNITY_BUILDER)
                    selectedTab = 3
                    studioViewModel.onWorkspaceTabSelected(3)
                }
            )
        }
    }
}
