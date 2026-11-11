package com.example.ui.characters

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.R
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

/**
 * Passive, non-blocking hover tooltip wrapper for virtual characters.
 *
 * IMPORTANT:
 * - Tracks ONLY Mouse / Stylus hover events (`PointerType.Mouse` / `PointerType.Stylus`) so touch
 *   taps, scrolls, and drags NEVER latch hover state.
 * - Uses a non-focusable `Popup(focusable = false, dismissOnClickOutside = false)` so the tooltip
 *   overlay NEVER intercepts or swallows clicks anywhere in the app.
 */
@Composable
fun CharacterHoverTooltipBox(
    profile: VirtualCharacterProfile,
    mood: CharacterMood? = null,
    moodReason: String = "",
    forceVisible: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable (isHovered: Boolean) -> Unit
) {
    var isMouseHovered by remember(profile.id) { mutableStateOf(false) }
    val density = LocalDensity.current
    val spacingPx = with(density) { 10.dp.roundToPx() }
    val marginPx = with(density) { 8.dp.roundToPx() }

    val positionProvider = remember(spacingPx, marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val centeredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                val clampedX = centeredX.coerceIn(
                    marginPx,
                    (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                )
                val aboveY = anchorBounds.top - popupContentSize.height - spacingPx
                val finalY = if (aboveY >= marginPx) {
                    aboveY
                } else {
                    (anchorBounds.bottom + spacingPx).coerceAtMost(
                        (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
                    )
                }
                return IntOffset(clampedX, finalY)
            }
        }
    }

    val showTooltip = isMouseHovered || forceVisible

    Box(
        modifier = modifier
            .semantics {
                val moodDesc = mood?.let { ", Mood: ${it.displayLabel}" }.orEmpty()
                contentDescription = "${profile.displayName}, ${profile.hometownRole}$moodDesc"
            }
            .pointerInput(profile.id) {
                val coroutineCtx = currentCoroutineContext()
                awaitPointerEventScope {
                    while (coroutineCtx.isActive) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pointerType = event.changes.firstOrNull()?.type
                        val isHoverCapablePointer =
                            pointerType == PointerType.Mouse || pointerType == PointerType.Stylus
                        if (!isHoverCapablePointer) {
                            if (isMouseHovered) isMouseHovered = false
                            continue
                        }
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                if (!isMouseHovered) {
                                    isMouseHovered = true
                                }
                            }
                            PointerEventType.Exit, PointerEventType.Release -> {
                                if (isMouseHovered && event.type == PointerEventType.Exit) {
                                    isMouseHovered = false
                                }
                            }
                        }
                    }
                }
            }
    ) {
        content(showTooltip)

        if (showTooltip) {
            Popup(
                popupPositionProvider = positionProvider,
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    clippingEnabled = false
                )
            ) {
                CharacterCommunityTooltipCard(
                    profile = profile,
                    mood = mood,
                    moodReason = moodReason
                )
            }
        }
    }
}

@Composable
fun CharacterCommunityTooltipCard(
    profile: VirtualCharacterProfile,
    mood: CharacterMood? = null,
    moodReason: String = "",
    modifier: Modifier = Modifier
) {
    val accent = Color(profile.primaryAccentArgb)
    val moodColor = mood?.let { Color(it.auraColorArgb) } ?: accent

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(min = 196.dp, max = 276.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFA141C30),
                        Color(0xFA0C111E)
                    )
                )
            )
            .border(1.4.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .testTag("char_tooltip_${profile.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.65f), CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = profile.decorAssetRes),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF4F7FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.char_community_role_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.88f)
                    )
                }

                if (mood != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = moodColor.copy(alpha = 0.18f),
                        modifier = Modifier.border(
                            1.dp,
                            moodColor.copy(alpha = 0.75f),
                            RoundedCornerShape(50)
                        )
                    ) {
                        Text(
                            text = "${mood.badgeSymbol} ${mood.displayLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = moodColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = profile.hometownRole,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent
            )

            if (mood != null && moodReason.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.char_mood_label)}: $moodReason",
                    style = MaterialTheme.typography.labelSmall,
                    color = moodColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(1.dp))

            Text(
                text = profile.communityContext,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD2DCFA),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
