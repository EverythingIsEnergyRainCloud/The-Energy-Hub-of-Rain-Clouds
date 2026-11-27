package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CharacterCustomPhoto
import com.example.data.model.RegenerativeCommunityModule
import com.example.ui.characters.CharacterAvatarMedallion
import com.example.ui.characters.CharacterMood
import com.example.ui.characters.HotSpringsTownCast
import com.example.ui.characters.VirtualCharacterProfile
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SignalAmber

@Composable
fun CharacterCustomPhotoGallerySection(
    photos: List<CharacterCustomPhoto>,
    isGeneratingPhoto: Boolean,
    onSpeakPhotoCaption: (VirtualCharacterProfile, String) -> Unit
) {
    var expandedPhoto by remember { mutableStateOf<CharacterCustomPhoto?>(null) }

    if (photos.isEmpty() && !isGeneratingPhoto) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(28.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Custom Photo Gallery Ready",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Describe any scene or pick a reference image above—your character's custom photos will appear right here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    if (photos.isNotEmpty()) {
        val hero = photos.first()
        val heroProfile = HotSpringsTownCast.findProfile(hero.characterId)
        val heroAccent = Color(heroProfile.primaryAccentArgb)

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.testTag("character_custom_photo_gallery")
        ) {
            Text(
                text = "DISPLAYED CUSTOM PHOTOS (${photos.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MintSuccess
            )

            // Featured Latest Custom Photo Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, heroAccent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable { expandedPhoto = hero }
                    .testTag("featured_custom_photo_card")
            ) {
                Column {
                    Image(
                        bitmap = hero.bitmap.asImageBitmap(),
                        contentDescription = "Custom photo ${hero.title} created by ${hero.characterName}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                CharacterAvatarMedallion(
                                    profile = heroProfile,
                                    size = 28.dp,
                                    mood = CharacterMood.HAPPY,
                                    isHighlighted = true
                                )
                                Column {
                                    Text(
                                        text = hero.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Created by ${hero.characterName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroAccent
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSpeakPhotoCaption(heroProfile, hero.caption) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Speak ${hero.characterName} photo caption",
                                    tint = heroAccent
                                )
                            }
                        }
                        Text(
                            text = hero.caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Horizontal Strip of Previously Created Custom Photos
            if (photos.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(photos.drop(1), key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .width(156.dp)
                                .clickable { expandedPhoto = item }
                                .testTag("gallery_thumb_${item.id}")
                        ) {
                            Column {
                                Image(
                                    bitmap = item.bitmap.asImageBitmap(),
                                    contentDescription = "${item.title} by ${item.characterName}",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = item.characterName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    expandedPhoto?.let { selected ->
        Dialog(onDismissRequest = { expandedPhoto = null }) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = selected.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "By ${selected.characterName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSuccess
                            )
                        }
                        IconButton(
                            onClick = { expandedPhoto = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close full photo view")
                        }
                    }
                    Image(
                        bitmap = selected.bitmap.asImageBitmap(),
                        contentDescription = selected.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.FillWidth
                    )
                    Text(
                        text = selected.caption,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegenerativeCommunityFeedSection(
    modules: List<RegenerativeCommunityModule>,
    isGeneratingPhoto: Boolean,
    onCreateModulePhoto: (String) -> Unit,
    onBroadcastMilestone: (String) -> Unit,
    onSpeakModuleBlueprint: (VirtualCharacterProfile, String) -> Unit
) {
    // Pillar Ecosystem Balance Pills
    val pillarCounts = remember(modules) {
        modules.groupingBy { it.pillarCategory }.eachCount()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Electroculture & Copper" to Icons.Default.AutoFixHigh,
                "Lost & Ambient Energy" to Icons.Default.Bolt,
                "Sound & Frequency" to Icons.Default.GraphicEq,
                "Old Knowledge + New Ideas" to Icons.Default.HistoryEdu,
                "Sovereign Food & Water" to Icons.Default.Eco
            ).forEach { (pillar, icon) ->
                val count = pillarCounts[pillar] ?: 0
                PillarStatBadge(
                    label = pillar,
                    count = count,
                    icon = icon
                )
            }
        }

        modules.forEach { mod ->
            val leadProfile = HotSpringsTownCast.findProfile(mod.leadCharacterId)
            val accent = Color(leadProfile.primaryAccentArgb)

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .testTag("regen_module_card_${mod.stepNumber}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            CharacterAvatarMedallion(
                                profile = leadProfile,
                                size = 40.dp,
                                mood = CharacterMood.HAPPY,
                                isHighlighted = true
                            )
                            Column {
                                Text(
                                    text = "STEP #${mod.stepNumber} • ${mod.pillarCategory.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintSuccess
                                )
                                Text(
                                    text = mod.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Lead: ${mod.leadCharacterName} • With ${mod.collaboratorNames.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                onSpeakModuleBlueprint(
                                    leadProfile,
                                    "${mod.spokenPorchUpdate}. ${mod.blueprintSummary}"
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Speak ${mod.leadCharacterName} community update",
                                tint = accent
                            )
                        }
                    }

                    if (mod.gestureHeadline.isNotBlank()) {
                        Text(
                            text = "*${mod.gestureHeadline}*",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = SignalAmber
                        )
                    }

                    Text(
                        text = mod.blueprintSummary,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (mod.oldKnowledgeRoot.isNotBlank() || mod.materialsAndCopperSpecs.isNotBlank() || mod.frequencyAndEnergyMetrics.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SignalAmber.copy(alpha = 0.10f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "OLD KNOWLEDGE + NEW IDEAS • COPPER & FREQUENCY SPECS",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalAmber
                            )
                            if (mod.oldKnowledgeRoot.isNotBlank()) {
                                Text(
                                    text = "Historical Root: ${mod.oldKnowledgeRoot}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (mod.materialsAndCopperSpecs.isNotBlank()) {
                                Text(
                                    text = "Copper & Hardware: ${mod.materialsAndCopperSpecs}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                            if (mod.frequencyAndEnergyMetrics.isNotBlank()) {
                                Text(
                                    text = "Frequency & Energy Log: ${mod.frequencyAndEnergyMetrics}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MintSuccess
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MintSuccess.copy(alpha = 0.10f),
                                        ElectricCyan.copy(alpha = 0.06f)
                                    )
                                )
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "FIELD TEST & SOVEREIGN STEWARDSHIP STEPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintSuccess
                        )
                        mod.sovereignLivingSteps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Ecosystem Synergy: ${mod.ecosystemSynergy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }

                    if (mod.customPhoto != null) {
                        Image(
                            bitmap = mod.customPhoto.asImageBitmap(),
                            contentDescription = "Custom photo of ${mod.title}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        FilledTonalButton(
                            onClick = { onCreateModulePhoto(mod.id) },
                            enabled = !isGeneratingPhoto,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_module_photo_${mod.stepNumber}")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create & Display Custom Photo of Step #${mod.stepNumber}")
                        }
                    }

                    OutlinedButton(
                        onClick = { onBroadcastMilestone(mod.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("broadcast_milestone_${mod.stepNumber}")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Broadcast Milestone Community Message")
                    }
                }
            }
        }
    }
}

@Composable
private fun PillarStatBadge(
    label: String,
    count: Int,
    icon: ImageVector
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (count > 0) MintSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (count > 0) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$label ($count)",
                style = MaterialTheme.typography.labelSmall,
                color = if (count > 0) MintSuccess else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
