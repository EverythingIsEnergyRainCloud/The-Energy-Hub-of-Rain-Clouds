package com.example.ui.characters

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalAmber
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HotSpringsStageBackdrop(
    djGrooveActive: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "hotsprings_atmosphere")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mist_phase"
    )
    val vinylSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (djGrooveActive) 1800 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinyl_spin"
    )

    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = R.drawable.img_hotsprings_forest_stage_1794351228759),
            contentDescription = "Hot Springs Arkansas Ouachita pine forest and Quartz & Pine DJ porch stage",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Atmospheric Pine Mist, Fireflies & Live DJ Spectrum Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft vignette for crisp character sprite contrast
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x590B0F1A),
                        Color(0x330B0F1A),
                        Color(0xD90B0F1A)
                    )
                )
            )

            // Rising Hot Springs Thermal Mist Plumes
            for (i in 0..4) {
                val baseX = w * (0.15f + i * 0.14f) + sin(phase + i) * 14f
                val baseY = h * 0.68f - ((phase / (2f * PI.toFloat()) + i * 0.2f) % 1f) * (h * 0.32f)
                drawCircle(
                    color = Color(0x284DD0E1),
                    radius = 22.dp.toPx() + (i % 2) * 8.dp.toPx(),
                    center = Offset(baseX, baseY)
                )
            }

            // Twinkling Ouachita Forest Fireflies
            val fireflySeeds = listOf(
                0.10f to 0.28f,
                0.24f to 0.18f,
                0.42f to 0.32f,
                0.58f to 0.22f,
                0.73f to 0.16f,
                0.90f to 0.30f
            )
            fireflySeeds.forEachIndexed { idx, (fx, fy) ->
                val pulse = (0.35f + 0.65f * ((sin(phase * 1.5f + idx * 1.3f) + 1f) / 2f))
                val cx = w * fx + cos(phase + idx) * 6f
                val cy = h * fy + sin(phase + idx) * 5f
                drawCircle(
                    color = SignalAmber.copy(alpha = 0.26f * pulse),
                    radius = 7.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = pulse),
                    radius = 2.4.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }

            // DJ Porch Live Equalizer Bars on the right side when DJ Groove is active
            if (djGrooveActive) {
                val barCount = 7
                val eqStartX = w * 0.72f
                val eqBaseY = h * 0.56f
                val barWidth = 4.dp.toPx()
                val gap = 3.dp.toPx()
                for (b in 0 until barCount) {
                    val amp = 0.25f + 0.75f * ((sin(phase * 3f + b * 0.9f) + 1f) / 2f)
                    val barH = (22.dp.toPx() * amp).coerceAtLeast(5.dp.toPx())
                    drawRoundRect(
                        color = if (b % 2 == 0) ElectricCyan.copy(alpha = 0.82f) else SignalAmber.copy(alpha = 0.82f),
                        topLeft = Offset(eqStartX + b * (barWidth + gap), eqBaseY - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }

        // Decorative Corner Assets: Ouachita Pine + Arkansas Quartz + Spinning Vinyl on DJ Porch
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_decor_pine_sprig),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Image(
                painter = painterResource(id = R.drawable.ic_decor_quartz_cluster),
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
        }

        Image(
            painter = painterResource(id = R.drawable.ic_decor_vinyl_platter),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp)
                .size(if (djGrooveActive) 30.dp else 24.dp)
                .graphicsLayer { rotationZ = vinylSpin }
        )
    }
}

@Composable
fun ComposeCharacterSprite(
    instance: CharacterStageInstance,
    djGrooveActive: Boolean,
    isSpeaking: Boolean,
    isHovered: Boolean = false,
    compactScale: Boolean = false,
    modifier: Modifier = Modifier
) {
    val profile = instance.profile
    val mood = instance.mood
    val accent = Color(profile.primaryAccentArgb)
    val garmentColor = Color(profile.garmentColorArgb)
    val animatedMoodColor by animateColorAsState(
        targetValue = Color(mood.auraColorArgb),
        animationSpec = tween(durationMillis = 320),
        label = "mood_color_${profile.id}"
    )

    val hoverScale by animateFloatAsState(
        targetValue = if (isHovered) 1.06f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hover_scale_${profile.id}"
    )

    // Head tilt angle driven by mood (especially expressive on Zeus & Rain Cloud!)
    val targetHeadTiltDeg = when {
        profile.archetype == CharacterRigArchetype.ZEUS_HOUND -> when (mood) {
            CharacterMood.CURIOUS -> 12.5f
            CharacterMood.THINKING -> -9.5f
            CharacterMood.HAPPY -> 4.5f
            CharacterMood.EXCITED -> 7.0f
            CharacterMood.ALERT -> 0f
            CharacterMood.GROOVING -> 5.0f
        }
        profile.archetype == CharacterRigArchetype.RAIN_CLOUD_HUMAN -> when (mood) {
            CharacterMood.CURIOUS -> 4.5f
            CharacterMood.THINKING -> -6.0f
            CharacterMood.EXCITED -> 3.0f
            else -> 0f
        }
        else -> 0f
    }
    val headTiltDeg by animateFloatAsState(
        targetValue = targetHeadTiltDeg,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "head_tilt_${profile.id}"
    )

    val infinite = rememberInfiniteTransition(label = "rig_${profile.id}")
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    mood == CharacterMood.EXCITED -> 720
                    mood == CharacterMood.GROOVING || djGrooveActive || instance.pose == CharacterPose.GROOVING_TO_DJ -> 860
                    instance.pose == CharacterPose.WALKING -> 700
                    mood == CharacterMood.THINKING -> 2250
                    else -> mood.cycleDurationMs
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rig_cycle"
    )

    val bouncePx = when {
        mood == CharacterMood.EXCITED -> -abs(sin(cycle * 2f)) * 6.5f
        mood == CharacterMood.HAPPY && profile.isCoreExplorer -> sin(cycle * 2f) * 3.6f
        mood == CharacterMood.GROOVING || djGrooveActive || instance.pose == CharacterPose.GROOVING_TO_DJ -> sin(cycle * 2f) * 4.5f
        instance.pose == CharacterPose.WALKING -> abs(sin(cycle * 2f)) * -4f
        mood == CharacterMood.THINKING -> sin(cycle) * 1.2f
        else -> sin(cycle) * 2.2f
    }

    val spriteWidth: Dp = if (compactScale) 72.dp else 90.dp
    val spriteHeight: Dp = if (compactScale) 90.dp else 120.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Optional Speech / Reaction Micro-Bubble above Character
        if (instance.activeSpeechBubble.isNotBlank() && !compactScale) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xE6101729),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .widthIn(max = 134.dp)
                    .border(
                        width = if (isSpeaking) 1.5.dp else 0.9.dp,
                        color = if (isSpeaking) accent else animatedMoodColor.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = instance.activeSpeechBubble,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF3F6FF),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .size(width = spriteWidth, height = spriteHeight)
                .graphicsLayer {
                    translationY = bouncePx
                    scaleX = hoverScale
                    scaleY = hoverScale
                }
        ) {
            // 1. Articulated Body, Limbs, Garments, Paws/Shoes, Mood Auras & Floating Particles Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f

                // Mood-Reactive Ground Halo for Rain Cloud & Zeus (+ hover highlight)
                if (profile.isCoreExplorer || isHovered) {
                    val haloAlpha = if (isHovered) 0.42f else 0.24f + 0.10f * ((sin(cycle * 2f) + 1f) / 2f)
                    drawOval(
                        color = animatedMoodColor.copy(alpha = haloAlpha),
                        topLeft = Offset(w * 0.10f, h * 0.87f),
                        size = Size(w * 0.80f, h * 0.12f)
                    )
                }
                drawOval(
                    color = Color.Black.copy(alpha = 0.38f),
                    topLeft = Offset(w * 0.20f, h * 0.91f),
                    size = Size(w * 0.60f, h * 0.07f)
                )

                // Upward UI Interaction Pointer Beam when pointing at active UI elements
                if (instance.pose == CharacterPose.POINTING_AT_UI && mood != CharacterMood.THINKING) {
                    val beamStart = Offset(cx + (if (instance.facingRight) w * 0.24f else -w * 0.24f), h * 0.40f)
                    val beamTop = Offset(cx + (if (instance.facingRight) w * 0.10f else -w * 0.10f), 2f)
                    drawLine(
                        color = animatedMoodColor.copy(alpha = 0.82f),
                        start = beamStart,
                        end = beamTop,
                        strokeWidth = 2.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), phase = -cycle * 8f)
                    )
                    drawCircle(
                        color = animatedMoodColor,
                        radius = 3.5.dp.toPx(),
                        center = beamTop
                    )
                }

                if (profile.archetype == CharacterRigArchetype.ZEUS_HOUND) {
                    drawZeusQuadrupedRig(
                        w = w,
                        h = h,
                        cycle = cycle,
                        pose = instance.pose,
                        mood = mood,
                        djGroove = djGrooveActive,
                        harnessColor = garmentColor,
                        accent = accent,
                        moodColor = animatedMoodColor
                    )
                } else {
                    drawHumanTownRig(
                        archetype = profile.archetype,
                        w = w,
                        h = h,
                        cycle = cycle,
                        pose = instance.pose,
                        mood = mood,
                        djGroove = djGrooveActive,
                        facingRight = instance.facingRight,
                        garmentColor = garmentColor,
                        accent = accent,
                        moodColor = animatedMoodColor
                    )
                }

                // Mood-Specific Floating Visual Effects around Rain Cloud & Zeus
                if (profile.isCoreExplorer) {
                    drawCharacterMoodEffects(
                        w = w,
                        h = h,
                        cycle = cycle,
                        mood = mood,
                        moodColor = animatedMoodColor,
                        isZeus = profile.archetype == CharacterRigArchetype.ZEUS_HOUND
                    )
                }
            }

            // 2. Head Medallion (Custom Portrait Drawable for Rain Cloud & Zeus; Stylized Southern Head for Town Crew)
            val headSize = if (compactScale) 30.dp else 38.dp
            val headTopOffset = if (profile.archetype == CharacterRigArchetype.ZEUS_HOUND) {
                if (compactScale) 16.dp else 22.dp
            } else {
                if (compactScale) 6.dp else 8.dp
            }
            val headXOffset = if (profile.archetype == CharacterRigArchetype.ZEUS_HOUND) {
                if (compactScale) 10.dp else 14.dp
            } else {
                0.dp
            }

            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .offset(x = headXOffset, y = headTopOffset)
                    .graphicsLayer {
                        rotationZ = headTiltDeg + if (mood == CharacterMood.GROOVING) sin(cycle * 2f) * 3.5f else 0f
                    }
            ) {
                CharacterAvatarMedallion(
                    profile = profile,
                    size = headSize,
                    mood = mood,
                    isHighlighted = isSpeaking || isHovered,
                    animPhase = cycle
                )

                // Decorative Hat Asset right on top of Rain Cloud's head
                if (profile.archetype == CharacterRigArchetype.RAIN_CLOUD_HUMAN) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_rain_hat),
                        contentDescription = null,
                        modifier = Modifier
                            .offset(y = (-9).dp)
                            .width(headSize * 1.25f)
                            .height(headSize * 0.62f)
                    )
                }

                // Floating Mood Badge Pill on Core Explorers (Rain Cloud & Zeus)
                if (profile.isCoreExplorer) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xF2101728),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 7.dp, y = (-5).dp)
                            .size(if (compactScale) 16.dp else 19.dp)
                            .border(1.2.dp, animatedMoodColor, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = mood.badgeSymbol,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = animatedMoodColor
                            )
                        }
                    }
                }
            }

            // 3. Decorative Prop Asset Layered on Body
            val propSize = if (compactScale) 15.dp else 20.dp
            when (profile.archetype) {
                CharacterRigArchetype.ZEUS_HOUND -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_zeus_bone_tag),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(x = 12.dp, y = 4.dp)
                            .size(propSize)
                    )
                }
                CharacterRigArchetype.DJ_TURNTABLIST -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_vinyl_platter),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 2.dp, y = 6.dp)
                            .size(propSize)
                            .graphicsLayer { rotationZ = (cycle * 180f / PI.toFloat()) }
                    )
                }
                CharacterRigArchetype.FOREST_HERBALIST -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_mason_tea),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(y = 6.dp)
                            .size(propSize)
                    )
                }
                CharacterRigArchetype.PINE_RANGER -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_pine_sprig),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(y = 4.dp)
                            .size(propSize)
                    )
                }
                CharacterRigArchetype.QUARTZ_TINKERER -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_quartz_cluster),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(y = 5.dp)
                            .size(propSize)
                    )
                }
                CharacterRigArchetype.MECHANIC_OUTDOORSMAN -> {
                    Image(
                        painter = painterResource(id = R.drawable.ic_decor_charz_wrench),
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 2.dp, y = 4.dp)
                            .size(propSize)
                            .graphicsLayer {
                                rotationZ = if (djGrooveActive || mood == CharacterMood.GROOVING) {
                                    sin(cycle * 2f) * 22f
                                } else {
                                    -12f
                                }
                            }
                    )
                }
                else -> Unit
            }
        }

        // Name & Live Mood Tag
        val tagBorderColor = if (profile.isCoreExplorer) animatedMoodColor else accent
        Surface(
            shape = RoundedCornerShape(50),
            color = if (isHovered) Color(0xF2152038) else Color(0xD90E1424),
            modifier = Modifier
                .border(
                    width = if (isSpeaking || isHovered || profile.isCoreExplorer) 1.3.dp else 1.dp,
                    color = tagBorderColor.copy(alpha = if (isSpeaking || isHovered) 0.98f else 0.65f),
                    shape = RoundedCornerShape(50)
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1
                )
                if (profile.isCoreExplorer) {
                    Text(
                        text = if (compactScale) mood.badgeSymbol else "• ${mood.displayLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = animatedMoodColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CharacterAvatarMedallion(
    profile: VirtualCharacterProfile,
    size: Dp,
    mood: CharacterMood = CharacterMood.CURIOUS,
    isHighlighted: Boolean = false,
    animPhase: Float = 0f,
    modifier: Modifier = Modifier
) {
    val accent = Color(profile.primaryAccentArgb)
    val ringColor = if (profile.isCoreExplorer) Color(mood.auraColorArgb) else accent

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        if (profile.portraitDrawableRes != null) {
            Image(
                painter = painterResource(id = profile.portraitDrawableRes),
                contentDescription = "${profile.displayName} avatar (${mood.displayLabel})",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(
                        width = if (isHighlighted) 2.4.dp else 1.7.dp,
                        color = ringColor,
                        shape = CircleShape
                    ),
                contentScale = ContentScale.Crop
            )

            // Mood-expressive visor / aura glint overlay on Rain Cloud's portrait
            if (profile.archetype == CharacterRigArchetype.RAIN_CLOUD_HUMAN) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = this.size.minDimension / 2f
                    when (mood) {
                        CharacterMood.THINKING -> {
                            // Subtle neural-violet pondering halo arc
                            drawArc(
                                color = ringColor.copy(alpha = 0.78f),
                                startAngle = -140f,
                                sweepAngle = 100f,
                                useCenter = false,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        CharacterMood.HAPPY, CharacterMood.EXCITED -> {
                            // Warm golden cheek/sunlight sparkle
                            drawCircle(
                                color = ringColor.copy(alpha = 0.55f),
                                radius = 2.4.dp.toPx(),
                                center = Offset(r * 0.42f, r * 1.18f)
                            )
                            drawCircle(
                                color = ringColor.copy(alpha = 0.55f),
                                radius = 2.4.dp.toPx(),
                                center = Offset(r * 1.58f, r * 1.18f)
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Zeus's signature asymmetric ears that dynamically react to his CharacterMood!
            if (profile.archetype == CharacterRigArchetype.ZEUS_HOUND) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = this.size.minDimension / 2f
                    val perkLift = when (mood) {
                        CharacterMood.CURIOUS -> -3.8.dp.toPx() + sin(animPhase * 2f) * 2.dp.toPx()
                        CharacterMood.EXCITED, CharacterMood.ALERT -> -4.5.dp.toPx() + sin(animPhase * 3f) * 2.5.dp.toPx()
                        CharacterMood.THINKING -> 2.0.dp.toPx()
                        else -> sin(animPhase * 2f) * 2.dp.toPx()
                    }
                    val leftFlopDrop = when (mood) {
                        CharacterMood.EXCITED, CharacterMood.HAPPY -> 0.54f
                        CharacterMood.THINKING -> 0.80f
                        else -> 0.72f
                    }
                    // Left ear flopped forward (lifts slightly when Happy/Excited, droops softly when Thinking)
                    val floppedEar = Path().apply {
                        moveTo(r * 0.35f, r * 0.25f)
                        quadraticTo(0f, r * 0.15f, r * 0.08f, r * leftFlopDrop)
                        quadraticTo(r * 0.28f, r * (leftFlopDrop - 0.07f), r * 0.42f, r * 0.35f)
                        close()
                    }
                    drawPath(floppedEar, color = Color(0xFFB87A3D))

                    // Right ear perked upward!
                    val perkedEar = Path().apply {
                        moveTo(r * 1.52f, r * 0.30f)
                        lineTo(r * 1.94f, -r * 0.22f + perkLift)
                        lineTo(r * 1.88f, r * 0.52f)
                        close()
                    }
                    drawPath(perkedEar, color = Color(0xFF9C622B))
                }
            }
        } else {
            // Custom Stylized Southern Small-Forest-Town Character Portrait Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF1A243B))
                    .border(
                        width = if (isHighlighted) 2.2.dp else 1.5.dp,
                        color = accent,
                        shape = CircleShape
                    )
            ) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f

                val skinColor = when (profile.archetype) {
                    CharacterRigArchetype.DJ_TURNTABLIST -> Color(0xFF8D5524)
                    CharacterRigArchetype.FOREST_HERBALIST -> Color(0xFFE0AC69)
                    CharacterRigArchetype.PINE_RANGER -> Color(0xFFD2996C)
                    CharacterRigArchetype.PORCH_SONGWRITER -> Color(0xFFF1C27D)
                    else -> Color(0xFFE8B88A)
                }

                // Face oval
                drawCircle(
                    color = skinColor,
                    radius = w * 0.32f,
                    center = Offset(cx, cy + h * 0.05f)
                )

                // Hair / Hat / Headphones per Hot Springs Neighbor
                when (profile.archetype) {
                    CharacterRigArchetype.DJ_TURNTABLIST -> {
                        drawArc(
                            color = Color(0xFF2E7D32),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(w * 0.16f, h * 0.10f),
                            size = Size(w * 0.68f, h * 0.45f)
                        )
                        drawArc(
                            color = SignalAmber,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(w * 0.10f, h * 0.12f),
                            size = Size(w * 0.80f, h * 0.65f),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        drawRoundRect(
                            color = ElectricCyan,
                            topLeft = Offset(w * 0.06f, h * 0.40f),
                            size = Size(w * 0.14f, h * 0.24f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = ElectricCyan,
                            topLeft = Offset(w * 0.80f, h * 0.40f),
                            size = Size(w * 0.14f, h * 0.24f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                    CharacterRigArchetype.FOREST_HERBALIST -> {
                        drawArc(
                            color = Color(0xFF6D3B24),
                            startAngle = 165f,
                            sweepAngle = 210f,
                            useCenter = true,
                            topLeft = Offset(w * 0.14f, h * 0.12f),
                            size = Size(w * 0.72f, h * 0.50f)
                        )
                        drawLine(
                            color = Color(0xFF1DE9B6),
                            start = Offset(w * 0.20f, h * 0.34f),
                            end = Offset(w * 0.80f, h * 0.34f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    CharacterRigArchetype.PINE_RANGER -> {
                        drawArc(
                            color = Color(0xFF5D4037),
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(w * 0.26f, h * 0.48f),
                            size = Size(w * 0.48f, h * 0.34f),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color(0xFF8D6E63),
                            topLeft = Offset(w * 0.08f, h * 0.24f),
                            size = Size(w * 0.84f, h * 0.11f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawArc(
                            color = Color(0xFF6D4C41),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(w * 0.24f, h * 0.08f),
                            size = Size(w * 0.52f, h * 0.34f)
                        )
                    }
                    CharacterRigArchetype.PORCH_SONGWRITER -> {
                        drawArc(
                            color = Color(0xFF4E342E),
                            startAngle = 150f,
                            sweepAngle = 240f,
                            useCenter = true,
                            topLeft = Offset(w * 0.12f, h * 0.12f),
                            size = Size(w * 0.76f, h * 0.58f)
                        )
                        drawLine(
                            color = Color(0xFFFF8A65),
                            start = Offset(w * 0.22f, h * 0.32f),
                            end = Offset(w * 0.78f, h * 0.32f),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    CharacterRigArchetype.MECHANIC_OUTDOORSMAN -> {
                        // Wavy dark-brown side locks + slightly receding crown + sunglasses resting on top + full scruffy beard & mustache
                        drawCircle(
                            color = Color(0xFF3B2417),
                            radius = w * 0.14f,
                            center = Offset(w * 0.21f, h * 0.44f)
                        )
                        drawCircle(
                            color = Color(0xFF3B2417),
                            radius = w * 0.14f,
                            center = Offset(w * 0.79f, h * 0.44f)
                        )
                        drawArc(
                            color = Color(0xFF4A2E1E),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(w * 0.24f, h * 0.14f),
                            size = Size(w * 0.52f, h * 0.28f),
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Dark sunglasses pushed up on top of head
                        drawRoundRect(
                            color = Color(0xFF141821),
                            topLeft = Offset(w * 0.27f, h * 0.14f),
                            size = Size(w * 0.20f, h * 0.11f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                        drawRoundRect(
                            color = Color(0xFF141821),
                            topLeft = Offset(w * 0.53f, h * 0.14f),
                            size = Size(w * 0.20f, h * 0.11f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                        // Full scruffy dark-brown beard & mustache
                        drawArc(
                            color = Color(0xFF3A2316),
                            startAngle = 5f,
                            sweepAngle = 170f,
                            useCenter = true,
                            topLeft = Offset(w * 0.22f, h * 0.48f),
                            size = Size(w * 0.56f, h * 0.40f)
                        )
                        drawLine(
                            color = Color(0xFF2B1910),
                            start = Offset(w * 0.35f, h * 0.58f),
                            end = Offset(w * 0.65f, h * 0.58f),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        drawArc(
                            color = Color(0xFF546E7A),
                            startAngle = 175f,
                            sweepAngle = 190f,
                            useCenter = true,
                            topLeft = Offset(w * 0.18f, h * 0.12f),
                            size = Size(w * 0.64f, h * 0.42f)
                        )
                        drawCircle(
                            color = SignalAmber,
                            radius = w * 0.10f,
                            center = Offset(w * 0.38f, h * 0.30f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawCircle(
                            color = ElectricCyan,
                            radius = w * 0.10f,
                            center = Offset(w * 0.62f, h * 0.30f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                }

                // Friendly eyes & warm porch smile
                drawCircle(Color(0xFF111622), radius = w * 0.038f, center = Offset(w * 0.40f, h * 0.50f))
                drawCircle(Color(0xFF111622), radius = w * 0.038f, center = Offset(w * 0.60f, h * 0.50f))
                drawArc(
                    color = Color(0xFF2B1B17),
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.38f, h * 0.55f),
                    size = Size(w * 0.24f, h * 0.14f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawCharacterMoodEffects(
    w: Float,
    h: Float,
    cycle: Float,
    mood: CharacterMood,
    moodColor: Color,
    isZeus: Boolean
) {
    val headAnchorX = if (isZeus) w * 0.68f else w * 0.50f
    val headAnchorY = if (isZeus) h * 0.20f else h * 0.11f

    when (mood) {
        CharacterMood.THINKING -> {
            // Rising 3-bubble thought trail above head
            for (i in 0..2) {
                val floatUp = ((cycle / (2f * PI.toFloat()) + i * 0.33f) % 1f)
                val bx = headAnchorX - w * 0.18f - i * 4.dp.toPx() + sin(cycle + i) * 2.dp.toPx()
                val by = headAnchorY + 6.dp.toPx() - i * 6.dp.toPx() - floatUp * 4.dp.toPx()
                drawCircle(
                    color = moodColor.copy(alpha = 0.85f - floatUp * 0.35f),
                    radius = (1.8f + i * 1.1f).dp.toPx(),
                    center = Offset(bx, by.coerceAtLeast(2.dp.toPx()))
                )
            }
        }
        CharacterMood.CURIOUS -> {
            // Inquisitive radar / scent arcs radiating outward
            val pulse = (sin(cycle * 2f) + 1f) / 2f
            drawArc(
                color = moodColor.copy(alpha = 0.55f + 0.35f * pulse),
                startAngle = -55f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(headAnchorX + w * 0.08f, headAnchorY - 4.dp.toPx()),
                size = Size(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = moodColor.copy(alpha = 0.35f + 0.35f * (1f - pulse)),
                startAngle = -55f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(headAnchorX + w * 0.12f, headAnchorY - 8.dp.toPx()),
                size = Size(20.dp.toPx(), 20.dp.toPx()),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        CharacterMood.HAPPY, CharacterMood.EXCITED -> {
            // Orbiting golden/amber 4-point star sparkles
            val starOffsets = listOf(
                Offset(w * 0.16f, h * 0.22f),
                Offset(w * 0.84f, h * 0.18f),
                Offset(w * 0.22f, h * 0.44f)
            )
            starOffsets.forEachIndexed { idx, base ->
                val twinkle = 0.45f + 0.55f * ((sin(cycle * 3f + idx * 1.7f) + 1f) / 2f)
                val r = (3.5f * twinkle).dp.toPx()
                val cy = base.y + cos(cycle * 2f + idx) * 2.5.dp.toPx()
                drawLine(
                    color = moodColor.copy(alpha = twinkle),
                    start = Offset(base.x - r, cy),
                    end = Offset(base.x + r, cy),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = moodColor.copy(alpha = twinkle),
                    start = Offset(base.x, cy - r),
                    end = Offset(base.x, cy + r),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        CharacterMood.GROOVING -> {
            // Floating musical note stems & note heads
            for (n in 0..1) {
                val lift = ((cycle / (2f * PI.toFloat()) + n * 0.5f) % 1f) * 14.dp.toPx()
                val nx = if (n == 0) w * 0.16f else w * 0.84f
                val ny = (h * 0.36f - lift).coerceAtLeast(6.dp.toPx())
                val col = if (n == 0) moodColor else SignalAmber
                drawCircle(color = col, radius = 2.5.dp.toPx(), center = Offset(nx, ny))
                drawLine(
                    color = col,
                    start = Offset(nx + 2.dp.toPx(), ny),
                    end = Offset(nx + 2.dp.toPx(), ny - 7.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = col,
                    start = Offset(nx + 2.dp.toPx(), ny - 7.dp.toPx()),
                    end = Offset(nx + 5.5.dp.toPx(), ny - 5.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx()
                )
            }
        }
        CharacterMood.ALERT -> {
            // Pulsing attention ring around upper rig
            val pulse = (sin(cycle * 3f) + 1f) / 2f
            drawCircle(
                color = moodColor.copy(alpha = 0.32f + 0.35f * pulse),
                radius = (18f + pulse * 4f).dp.toPx(),
                center = Offset(headAnchorX, headAnchorY + 8.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawHumanTownRig(
    archetype: CharacterRigArchetype,
    w: Float,
    h: Float,
    cycle: Float,
    pose: CharacterPose,
    mood: CharacterMood,
    djGroove: Boolean,
    facingRight: Boolean,
    garmentColor: Color,
    accent: Color,
    moodColor: Color
) {
    val cx = w * 0.5f
    val isRainCloud = archetype == CharacterRigArchetype.RAIN_CLOUD_HUMAN

    // Rain Cloud: petite small frame (100 lbs), Size S top, Size 0 slim pants, noticeably long slender legs (57% ratio), Size 9 kicks!
    val torsoTop = if (isRainCloud) h * 0.36f else h * 0.38f
    val torsoBottom = if (isRainCloud) h * 0.56f else h * 0.64f
    val torsoWidth = if (isRainCloud) w * 0.24f else w * 0.34f
    val hipY = torsoBottom
    val footY = h * 0.92f

    val strideSwing = when {
        pose == CharacterPose.WALKING || (isRainCloud && mood == CharacterMood.EXCITED) -> sin(cycle * 2f) * (w * 0.13f)
        mood == CharacterMood.GROOVING || djGroove || pose == CharacterPose.GROOVING_TO_DJ -> sin(cycle * 2f) * (w * 0.06f)
        else -> 0f
    }

    val isCharz = archetype == CharacterRigArchetype.MECHANIC_OUTDOORSMAN
    val legStroke = when {
        isRainCloud -> 3.8.dp.toPx()
        isCharz -> 5.6.dp.toPx() // Size 34 straight-fit dark indigo denim jeans
        else -> 5.2.dp.toPx()
    }
    val pantColor = when {
        isRainCloud -> Color(0xFF1A2236)
        isCharz -> Color(0xFF1B2838)
        else -> Color(0xFF263238)
    }

    // Left & Right Legs
    val leftFootX = cx - w * 0.08f - strideSwing
    val rightFootX = cx + w * 0.08f + strideSwing
    drawLine(
        color = pantColor,
        start = Offset(cx - torsoWidth * 0.26f, hipY),
        end = Offset(leftFootX, footY),
        strokeWidth = legStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = pantColor,
        start = Offset(cx + torsoWidth * 0.26f, hipY),
        end = Offset(rightFootX, footY),
        strokeWidth = legStroke,
        cap = StrokeCap.Round
    )

    // Shoes (Rain Cloud wears distinct Size 9 electric-cyan / mood-accented high-top kicks!)
    val shoeW = if (isRainCloud) w * 0.16f else w * 0.14f
    val shoeH = if (isRainCloud) h * 0.055f else h * 0.048f
    val shoeColor = if (isRainCloud) {
        if (mood == CharacterMood.EXCITED || mood == CharacterMood.HAPPY) moodColor else ElectricCyan
    } else {
        Color(0xFF5D4037)
    }
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(leftFootX - shoeW * 0.4f, footY - shoeH * 0.6f),
        size = Size(shoeW, shoeH),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(rightFootX - shoeW * 0.4f, footY - shoeH * 0.6f),
        size = Size(shoeW, shoeH),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Torso / Jacket / Flannel / Apron
    drawRoundRect(
        color = garmentColor,
        topLeft = Offset(cx - torsoWidth / 2f, torsoTop),
        size = Size(torsoWidth, torsoBottom - torsoTop),
        cornerRadius = CornerRadius(8f, 8f)
    )

    // Botanical / Plaid / Guitar / Apron Details
    when (archetype) {
        CharacterRigArchetype.RAIN_CLOUD_HUMAN -> {
            drawCircle(moodColor, radius = 2.3.dp.toPx(), center = Offset(cx - torsoWidth * 0.22f, torsoTop + (torsoBottom - torsoTop) * 0.38f))
            drawCircle(Color(0xFFFF7043), radius = 2.0.dp.toPx(), center = Offset(cx + torsoWidth * 0.20f, torsoTop + (torsoBottom - torsoTop) * 0.62f))
            drawCircle(ElectricCyan, radius = 1.9.dp.toPx(), center = Offset(cx, torsoTop + (torsoBottom - torsoTop) * 0.28f))
        }
        CharacterRigArchetype.PORCH_SONGWRITER -> {
            drawOval(
                color = Color(0xFFD88C46),
                topLeft = Offset(cx - w * 0.16f, torsoTop + 4f),
                size = Size(w * 0.32f, (torsoBottom - torsoTop) * 0.85f)
            )
            drawCircle(Color(0xFF2B1B17), radius = 3.dp.toPx(), center = Offset(cx, (torsoTop + torsoBottom) / 2f))
        }
        CharacterRigArchetype.PINE_RANGER -> {
            drawLine(
                color = Color(0xFF3E2723),
                start = Offset(cx - torsoWidth / 2f, (torsoTop + torsoBottom) / 2f),
                end = Offset(cx + torsoWidth / 2f, (torsoTop + torsoBottom) / 2f),
                strokeWidth = 2.dp.toPx()
            )
        }
        CharacterRigArchetype.MECHANIC_OUTDOORSMAN -> {
            // Shirt M: Navy-blue, rust-red & off-white plaid button-up flannel with dual buttoned chest pockets!
            val leftX = cx - torsoWidth / 2f
            val rightX = cx + torsoWidth / 2f
            val tH = torsoBottom - torsoTop
            // Horizontal rust-red & white plaid stripes
            drawLine(
                color = Color(0xFFC84B31),
                start = Offset(leftX + 2f, torsoTop + tH * 0.34f),
                end = Offset(rightX - 2f, torsoTop + tH * 0.34f),
                strokeWidth = 2.1.dp.toPx()
            )
            drawLine(
                color = Color(0xFFC84B31),
                start = Offset(leftX + 2f, torsoTop + tH * 0.70f),
                end = Offset(rightX - 2f, torsoTop + tH * 0.70f),
                strokeWidth = 2.1.dp.toPx()
            )
            drawLine(
                color = Color(0xFFE8EEF5).copy(alpha = 0.75f),
                start = Offset(leftX + 2f, torsoTop + tH * 0.52f),
                end = Offset(rightX - 2f, torsoTop + tH * 0.52f),
                strokeWidth = 1.1.dp.toPx()
            )
            // Vertical plaid lines + center button placket
            drawLine(
                color = Color(0xFFC84B31).copy(alpha = 0.85f),
                start = Offset(cx - torsoWidth * 0.24f, torsoTop + 2f),
                end = Offset(cx - torsoWidth * 0.24f, torsoBottom - 2f),
                strokeWidth = 1.6.dp.toPx()
            )
            drawLine(
                color = Color(0xFFC84B31).copy(alpha = 0.85f),
                start = Offset(cx + torsoWidth * 0.24f, torsoTop + 2f),
                end = Offset(cx + torsoWidth * 0.24f, torsoBottom - 2f),
                strokeWidth = 1.6.dp.toPx()
            )
            drawLine(
                color = Color(0xFFE8EEF5).copy(alpha = 0.7f),
                start = Offset(cx, torsoTop + 2f),
                end = Offset(cx, torsoBottom - 2f),
                strokeWidth = 1.2.dp.toPx()
            )
            // Dual chest pockets
            drawRoundRect(
                color = Color(0xFF1A2B45),
                topLeft = Offset(cx - torsoWidth * 0.38f, torsoTop + tH * 0.26f),
                size = Size(torsoWidth * 0.26f, tH * 0.28f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = Color(0xFF1A2B45),
                topLeft = Offset(cx + torsoWidth * 0.12f, torsoTop + tH * 0.26f),
                size = Size(torsoWidth * 0.26f, tH * 0.28f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        else -> Unit
    }

    // Mood-Driven Articulated Arms
    val shoulderY = torsoTop + 5f
    val dir = if (facingRight) 1f else -1f
    val armWave = sin(cycle * 2f) * 7f

    val backArmEnd = when {
        isRainCloud && mood == CharacterMood.EXCITED -> Offset(cx - dir * (w * 0.30f), torsoTop - h * 0.10f - armWave * 0.5f)
        isRainCloud && mood == CharacterMood.THINKING -> Offset(cx - dir * (w * 0.20f), torsoTop + (torsoBottom - torsoTop) * 0.55f)
        else -> Offset(cx - dir * (w * 0.23f), torsoBottom - 3f - armWave * 0.3f)
    }

    val activeHandEnd = when {
        isRainCloud && mood == CharacterMood.THINKING -> Offset(cx + dir * w * 0.06f, torsoTop - h * 0.05f) // Hand to chin pondering!
        isRainCloud && mood == CharacterMood.EXCITED -> Offset(cx + dir * w * 0.32f, torsoTop - h * 0.11f + armWave * 0.5f) // Celebratory raised arms!
        isRainCloud && mood == CharacterMood.HAPPY -> Offset(cx + dir * w * 0.32f, torsoTop - h * 0.05f + armWave)
        pose == CharacterPose.POINTING_AT_UI -> Offset(cx + dir * w * 0.30f, torsoTop - h * 0.08f)
        pose == CharacterPose.WAVING_OR_PAW_TAP -> Offset(cx + dir * w * 0.32f, torsoTop - h * 0.04f + armWave)
        mood == CharacterMood.GROOVING || pose == CharacterPose.GROOVING_TO_DJ -> Offset(cx + dir * w * 0.28f, shoulderY + armWave)
        else -> Offset(cx + dir * w * 0.24f, torsoBottom - 2f + armWave * 0.3f)
    }

    // Back arm
    drawLine(
        color = if (isRainCloud && mood == CharacterMood.EXCITED) moodColor else garmentColor,
        start = Offset(cx - dir * (torsoWidth / 2f), shoulderY),
        end = backArmEnd,
        strokeWidth = 3.8.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Active gesturing/pointing/pondering arm
    drawLine(
        color = if (isRainCloud) moodColor else accent,
        start = Offset(cx + dir * (torsoWidth / 2f), shoulderY),
        end = activeHandEnd,
        strokeWidth = 3.8.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Glowing holo-tablet in Rain Cloud's off-hand while THINKING
    if (isRainCloud && mood == CharacterMood.THINKING) {
        drawRoundRect(
            color = moodColor.copy(alpha = 0.88f),
            topLeft = Offset(backArmEnd.x - 5.dp.toPx(), backArmEnd.y - 4.dp.toPx()),
            size = Size(10.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}

private fun DrawScope.drawZeusQuadrupedRig(
    w: Float,
    h: Float,
    cycle: Float,
    pose: CharacterPose,
    mood: CharacterMood,
    djGroove: Boolean,
    harnessColor: Color,
    accent: Color,
    moodColor: Color
) {
    // 60lb athletic white-and-caramel spotted hound-pointer quadruped body + LG harness + med-lg paws + white-tipped wagging tail!
    val bodyLeft = w * 0.20f
    val bodyTop = when (mood) {
        CharacterMood.CURIOUS -> h * 0.54f // Playful scout crouch
        CharacterMood.THINKING -> h * 0.55f // Calm attentive settle
        else -> h * 0.52f
    }
    val bodyW = w * 0.50f
    val bodyH = h * 0.22f
    val legBottom = h * 0.92f

    // Mood-Driven Wagging White-Tipped Tail Speed & Amplitude!
    val tailWagFreq = when (mood) {
        CharacterMood.EXCITED -> 5.0f
        CharacterMood.HAPPY -> 4.2f
        CharacterMood.GROOVING -> 3.2f
        CharacterMood.THINKING -> 1.2f
        CharacterMood.ALERT -> 0.8f
        CharacterMood.CURIOUS -> 2.4f
    }
    val tailWagAmp = when (mood) {
        CharacterMood.EXCITED, CharacterMood.HAPPY -> w * 0.15f
        CharacterMood.THINKING, CharacterMood.ALERT -> w * 0.04f
        else -> w * 0.10f
    }
    val wagOffset = sin(cycle * tailWagFreq) * tailWagAmp
    val tailHeightLift = if (mood == CharacterMood.ALERT || mood == CharacterMood.EXCITED) h * 0.16f else h * 0.12f
    val tailTip = Offset(w * 0.10f, bodyTop - tailHeightLift + wagOffset * 0.5f)

    drawLine(
        color = Color(0xFFD7A86E),
        start = Offset(bodyLeft + 4f, bodyTop + bodyH * 0.3f),
        end = tailTip,
        strokeWidth = 4.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White,
        radius = 2.9.dp.toPx(),
        center = tailTip
    )

    // 4 Sturdy Legs + Med-LG Paws
    val step = if (pose == CharacterPose.WALKING || djGroove || mood == CharacterMood.GROOVING || mood == CharacterMood.EXCITED) {
        sin(cycle * 2f) * 5.5f
    } else 0f
    val backPawX = bodyLeft + w * 0.07f - step
    val frontLeftPawX = bodyLeft + bodyW - w * 0.10f + step
    val frontRightRaised = mood == CharacterMood.EXCITED ||
        mood == CharacterMood.HAPPY ||
        mood == CharacterMood.CURIOUS ||
        pose == CharacterPose.POINTING_AT_UI ||
        pose == CharacterPose.WAVING_OR_PAW_TAP

    // Hind leg
    drawLine(
        color = Color(0xFFF5F7FA),
        start = Offset(bodyLeft + w * 0.08f, bodyTop + bodyH * 0.8f),
        end = Offset(backPawX, legBottom),
        strokeWidth = 4.8.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Front supporting leg
    drawLine(
        color = Color(0xFFF5F7FA),
        start = Offset(bodyLeft + bodyW - w * 0.10f, bodyTop + bodyH * 0.8f),
        end = Offset(frontLeftPawX, legBottom),
        strokeWidth = 4.8.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Front interactive med-lg paw (high-five when Excited/Happy, pointer pose when Curious!)
    val activePawEnd = if (frontRightRaised && mood != CharacterMood.THINKING) {
        val pawY = if (mood == CharacterMood.EXCITED) bodyTop - h * 0.11f else bodyTop - h * 0.05f
        Offset(w * 0.85f, pawY + sin(cycle * 2f) * 3f)
    } else {
        Offset(bodyLeft + bodyW - w * 0.02f - step, legBottom)
    }
    drawLine(
        color = Color.White,
        start = Offset(bodyLeft + bodyW - w * 0.04f, bodyTop + bodyH * 0.6f),
        end = activePawEnd,
        strokeWidth = 5.0.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Med-LG Paw Pads
    val pawRadius = 3.8.dp.toPx()
    drawCircle(Color(0xFFE0E6ED), radius = pawRadius, center = Offset(backPawX, legBottom))
    drawCircle(Color(0xFFE0E6ED), radius = pawRadius, center = Offset(frontLeftPawX, legBottom))
    drawCircle(moodColor, radius = pawRadius, center = activePawEnd)

    // Spotted 60lb Hound Torso
    drawRoundRect(
        color = Color(0xFFF8FAFC),
        topLeft = Offset(bodyLeft, bodyTop),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(14f, 14f)
    )
    // Caramel-tan freckled coat spots
    drawCircle(Color(0xFFD2995B), radius = 4.2.dp.toPx(), center = Offset(bodyLeft + bodyW * 0.26f, bodyTop + bodyH * 0.45f))
    drawCircle(Color(0xFFC68B4B), radius = 2.6.dp.toPx(), center = Offset(bodyLeft + bodyW * 0.42f, bodyTop + bodyH * 0.65f))

    // LG Size Explorer Harness with Mood-Reactive Signal Stripe!
    drawRoundRect(
        color = harnessColor,
        topLeft = Offset(bodyLeft + bodyW * 0.52f, bodyTop - 1f),
        size = Size(bodyW * 0.34f, bodyH + 2f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawLine(
        color = moodColor,
        start = Offset(bodyLeft + bodyW * 0.56f, bodyTop + bodyH * 0.5f),
        end = Offset(bodyLeft + bodyW * 0.84f, bodyTop + bodyH * 0.5f),
        strokeWidth = 2.5.dp.toPx()
    )
}
