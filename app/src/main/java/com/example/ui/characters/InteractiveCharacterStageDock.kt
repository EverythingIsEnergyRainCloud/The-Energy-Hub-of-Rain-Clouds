package com.example.ui.characters

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.SignalAmber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun InteractiveCharacterStageDock(
    cast: List<CharacterStageInstance>,
    djGrooveActive: Boolean,
    speakingCharacterId: String?,
    activeUiZoneTitle: String,
    latestDialogueSpeaker: String,
    latestDialogueSnippet: String,
    isHeroMode: Boolean = false,
    onTapCharacter: (String) -> Unit,
    onDragCharacter: (String, Float) -> Unit,
    onShuffleTownCrew: () -> Unit,
    onToggleDjGroove: () -> Unit,
    onInspectCurrentUiWithCrew: () -> Unit,
    onSelectMoodOverride: ((CharacterMood) -> Unit)? = null,
    onOpenFullExplorerWorld: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expandedInDock by rememberSaveable { mutableStateOf(true) }
    val showFullRigStage = isHeroMode || expandedInDock

    // Non-blocking 2.4s role/mood tooltip preview when a character is tapped on touchscreen
    var tappedTooltipCharId by remember { mutableStateOf<String?>(null) }
    var tapTooltipNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(tappedTooltipCharId, tapTooltipNonce) {
        if (tappedTooltipCharId != null) {
            delay(2400L)
            tappedTooltipCharId = null
        }
    }

    val rainInstance = cast.firstOrNull { it.profile.id == HotSpringsTownCast.rainCloud.id }
    val zeusInstance = cast.firstOrNull { it.profile.id == HotSpringsTownCast.zeus.id }
    val moodSummary = buildString {
        if (rainInstance != null) append("Rain: ${rainInstance.mood.badgeSymbol} ${rainInstance.mood.displayLabel}")
        if (zeusInstance != null) {
            if (isNotEmpty()) append(" • ")
            append("Zeus: ${zeusInstance.mood.badgeSymbol} ${zeusInstance.mood.displayLabel}")
        }
    }

    Card(
        shape = RoundedCornerShape(if (isHeroMode) 24.dp else 18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (djGrooveActive) NeuralViolet.copy(alpha = 0.65f) else ElectricCyan.copy(alpha = 0.35f),
                shape = RoundedCornerShape(if (isHeroMode) 24.dp else 18.dp)
            )
            .testTag(if (isHeroMode) "hero_character_stage" else "rain_zeus_companion_strip")
    ) {
        Column {
            // Top Control Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC0D1322))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = onOpenFullExplorerWorld != null) {
                            onOpenFullExplorerWorld?.invoke()
                        }
                ) {
                    // Mini Avatars Preview when collapsed (with passive hover tooltips & live mood rings!)
                    if (!showFullRigStage) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            cast.take(4).forEach { member ->
                                CharacterHoverTooltipBox(
                                    profile = member.profile,
                                    mood = member.mood,
                                    moodReason = member.moodReason
                                ) { isHovered ->
                                    CharacterAvatarMedallion(
                                        profile = member.profile,
                                        size = 28.dp,
                                        mood = member.mood,
                                        isHighlighted = member.profile.id == speakingCharacterId || isHovered
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (moodSummary.isNotBlank()) {
                                "$moodSummary • ${cast.size} On Porch"
                            } else {
                                "${stringResource(R.string.char_stage_title)} • ${cast.size} On Porch"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (djGrooveActive) MintSuccess else ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (showFullRigStage) {
                                "${rainInstance?.moodReason ?: activeUiZoneTitle} • $activeUiZoneTitle"
                            } else {
                                "$latestDialogueSpeaker: $latestDialogueSnippet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = onInspectCurrentUiWithCrew,
                        modifier = Modifier.testTag("companion_inspect_tab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.char_inspect_ui))
                    }

                    if (!isHeroMode) {
                        IconButton(
                            onClick = { expandedInDock = !expandedInDock },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_character_dock_button")
                        ) {
                            Icon(
                                imageVector = if (expandedInDock) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = stringResource(
                                    if (expandedInDock) R.string.char_collapse_stage else R.string.char_expand_stage
                                )
                            )
                        }
                    }
                }
            }

            // Animated Compose Character Rendering Stage
            AnimatedVisibility(visible = showFullRigStage) {
                Column {
                    val stageHeight: Dp = if (isHeroMode) 224.dp else 150.dp

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(stageHeight)
                            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                    ) {
                        val containerWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val spriteWidthDp = if (isHeroMode) 90.dp else 72.dp
                        val spriteWidthPx = with(LocalDensity.current) { spriteWidthDp.toPx() }
                        val usableTrackPx = (containerWidthPx - spriteWidthPx).coerceAtLeast(1f)

                        // 1. Hot Springs Forest & Quartz & Pine DJ Porch Decorative Stage
                        HotSpringsStageBackdrop(
                            djGrooveActive = djGrooveActive,
                            modifier = Modifier.fillMaxSize()
                        )

                        // 2. Interactive Articulated Characters (Mood-Reactive, Walk, Point at UI, Groove, Drag & Tap!)
                        cast.forEach { member ->
                            val animatedXFraction by animateFloatAsState(
                                targetValue = member.xFraction.coerceIn(0.04f, 0.94f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "walk_${member.profile.id}"
                            )
                            val xOffsetPx = (animatedXFraction * usableTrackPx).roundToInt()

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .offset { IntOffset(x = xOffsetPx, y = -4) }
                                    .minimumInteractiveComponentSize()
                                    .pointerInput(member.profile.id, usableTrackPx) {
                                        detectHorizontalDragGestures { change, dragAmount ->
                                            change.consume()
                                            val deltaFraction = dragAmount / usableTrackPx
                                            onDragCharacter(member.profile.id, deltaFraction)
                                        }
                                    }
                                    .clickable {
                                        tappedTooltipCharId = member.profile.id
                                        tapTooltipNonce += 1
                                        onTapCharacter(member.profile.id)
                                    }
                                    .testTag("char_sprite_${member.profile.id}")
                            ) {
                                CharacterHoverTooltipBox(
                                    profile = member.profile,
                                    mood = member.mood,
                                    moodReason = member.moodReason,
                                    forceVisible = tappedTooltipCharId == member.profile.id
                                ) { isHovered ->
                                    ComposeCharacterSprite(
                                        instance = member,
                                        djGrooveActive = djGrooveActive,
                                        isSpeaking = member.profile.id == speakingCharacterId,
                                        isHovered = isHovered,
                                        compactScale = !isHeroMode
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Mood Switcher Row in Hero Mode (so users can also preview all moods directly!)
                    if (isHeroMode && onSelectMoodOverride != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0E1525))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "MOOD:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CharacterMood.entries.forEach { moodOption ->
                                val isCurrent = rainInstance?.mood == moodOption
                                FilterChip(
                                    selected = isCurrent,
                                    onClick = { onSelectMoodOverride(moodOption) },
                                    label = {
                                        Text("${moodOption.badgeSymbol} ${moodOption.displayLabel}")
                                    },
                                    modifier = Modifier.testTag("mood_chip_${moodOption.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Bottom Town Controls Strip (Shuffle Hot Springs Locals + DJ Porch Groove + Snippet)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = djGrooveActive,
                            onClick = onToggleDjGroove,
                            label = { Text(stringResource(R.string.char_dj_groove)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Album,
                                    contentDescription = "Toggle DJ Shortleaf vinyl groove",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (djGrooveActive) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            modifier = Modifier.testTag("char_dj_groove_button")
                        )

                        FilterChip(
                            selected = false,
                            onClick = onShuffleTownCrew,
                            label = { Text(stringResource(R.string.char_shuffle_town)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Casino,
                                    contentDescription = "Summon random Hot Springs town neighbors",
                                    modifier = Modifier.size(16.dp),
                                    tint = ElectricCyan
                                )
                            },
                            modifier = Modifier.testTag("char_shuffle_town_button")
                        )

                        Text(
                            text = "$latestDialogueSpeaker: $latestDialogueSnippet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = onOpenFullExplorerWorld != null) {
                                    onOpenFullExplorerWorld?.invoke()
                                }
                        )
                    }
                }
            }
        }
    }
}
