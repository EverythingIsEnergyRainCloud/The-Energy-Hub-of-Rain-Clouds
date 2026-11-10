package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.config.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.CommunityHubScreen
import com.example.ui.screens.MediaAndToolsScreen
import com.example.ui.screens.OverloadAgentScreen
import com.example.ui.screens.VirtualExplorerScreen
import com.example.ui.screens.WorkflowCanvasScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FlowStackTheme
import com.example.ui.theme.SignalAmber
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun FlowStackRootNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MainStudioShell(
                userId = user.uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Creator"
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
    userName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val studioViewModel: StudioViewModel = viewModel(
        key = userId,
        factory = StudioViewModel.provideFactory(userId, userName)
    )

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val explorerDialogue by studioViewModel.explorerDialogue.collectAsStateWithLifecycle()

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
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
                            text = "FlowStack • $userName",
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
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
                                onClick = { selectedTab = idx },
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
                                onClick = { selectedTab = idx },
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
                    // Persistent Companion Dock on non-Explorer tabs so Rain Cloud & Zeus accompany the user across all workspaces
                    if (selectedTab != 3) {
                        val latestLine = explorerDialogue.lastOrNull()
                        RainAndZeusCompanionStrip(
                            latestSpeaker = latestLine?.speaker ?: "Rain Cloud & Zeus",
                            latestSnippet = latestLine?.text ?: "Tap to have Rain Cloud & Zeus inspect this workspace together!",
                            onInspectCurrentWorkspace = {
                                studioViewModel.inspectTabWithExplorers(selectedTab) {
                                    selectedTab = 3
                                }
                            },
                            onOpenExplorerWorld = { selectedTab = 3 }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            0 -> WorkflowCanvasScreen(viewModel = studioViewModel)
                            1 -> OverloadAgentScreen(
                                viewModel = studioViewModel,
                                onNavigateToCommunity = { selectedTab = 4 }
                            )
                            2 -> MediaAndToolsScreen(viewModel = studioViewModel)
                            3 -> VirtualExplorerScreen(
                                viewModel = studioViewModel,
                                onJumpToPlatformTab = { targetTab -> selectedTab = targetTab }
                            )
                            4 -> CommunityHubScreen(
                                viewModel = studioViewModel,
                                onGoCreateDigest = { selectedTab = 1 }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RainAndZeusCompanionStrip(
    latestSpeaker: String,
    latestSnippet: String,
    onInspectCurrentWorkspace: () -> Unit,
    onOpenExplorerWorld: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable { onOpenExplorerWorld() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("rain_zeus_companion_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
            Image(
                painter = painterResource(id = R.drawable.img_char_rain_cloud_1794349920532),
                contentDescription = "Rain Cloud companion icon",
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, ElectricCyan, CircleShape),
                contentScale = ContentScale.Crop
            )
            Image(
                painter = painterResource(id = R.drawable.img_char_zeus_1794349924237),
                contentDescription = "Zeus companion icon",
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, SignalAmber, CircleShape),
                contentScale = ContentScale.Crop
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$latestSpeaker • Virtual Co-Explorers",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
                maxLines = 1
            )
            Text(
                text = latestSnippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        FilledTonalButton(
            onClick = onInspectCurrentWorkspace,
            modifier = Modifier.testTag("companion_inspect_tab_button")
        ) {
            Text("Ask Duo")
        }
    }
}
