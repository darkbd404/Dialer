package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.RingtoneControlState
import com.example.SelectedSoundConfig
import com.example.SoundPresetItem
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSettingsSheet(
    presets: List<SoundPresetItem>,
    controls: RingtoneControlState,
    selectedRingtone: SelectedSoundConfig,
    selectedNotification: SelectedSoundConfig,
    previewingKey: String,
    onSelectPreset: (kind: String, item: SoundPresetItem) -> Unit,
    onSelectSilent: (kind: String) -> Unit,
    onPickSystemSound: (kind: String) -> Unit,
    onPreviewPreset: (SoundPresetItem) -> Unit,
    onPreviewSelected: (kind: String) -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeKind by remember { mutableStateOf("ringtone") }
    val isLockedOrMaint = controls.adminLocked || controls.maintenanceMode
    val currentSelection = if (activeKind == "notification") selectedNotification else selectedRingtone

    val filteredPresets = remember(presets, activeKind) {
        presets.filter { p ->
            p.isEnabled && (p.soundType.equals(activeKind, ignoreCase = true) ||
                p.soundType.equals("both", ignoreCase = true))
        }.ifEmpty { presets.filter { it.isEnabled } }
    }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ringtones & Notification Sounds",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Choose built-in, admin-curated, or phone audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        onStopPreview()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_sound_settings_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close sound settings")
                }
            }

            if (isLockedOrMaint) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberSim2.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberSim2.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = AmberSim2
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = controls.maintenanceMessage.ifBlank {
                                if (controls.maintenanceMode) {
                                    "Notification & Ringtone customization is temporarily under admin maintenance."
                                } else {
                                    "Admin has locked custom sound changes. Default sound profile is active."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ringtone" to "Call Ringtone",
                    "notification" to "Notification Tone"
                ).forEach { (kindKey, label) ->
                    val selected = activeKind == kindKey
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onStopPreview()
                                activeKind = kindKey
                            }
                            .testTag("sound_tab_$kindKey"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) GoogleBlue else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Active sound banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EmeraldCall.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (currentSelection.mode == "silent") Icons.Rounded.NotificationsOff else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = if (currentSelection.mode == "silent") CrimsonAlert else EmeraldCall
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active: ${currentSelection.title.ifBlank { currentSelection.code }}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sourceLabel = when (currentSelection.mode) {
                            "system" -> "Phone System Audio"
                            "silent" -> "Muted / Vibration Only"
                            else -> if (currentSelection.url.isNotBlank()) "Admin Online Audio" else "Built-in Tone (${currentSelection.code})"
                        }
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val activePreview = previewingKey == "selected_$activeKind"
                    FilledTonalIconButton(
                        onClick = {
                            if (activePreview) onStopPreview() else onPreviewSelected(activeKind)
                        },
                        enabled = currentSelection.mode != "silent",
                        modifier = Modifier.testTag("preview_active_sound_btn")
                    ) {
                        Icon(
                            imageVector = if (activePreview) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (activePreview) "Stop sound" else "Preview active sound"
                        )
                    }
                }
            }

            if (!isLockedOrMaint) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onStopPreview()
                            onPickSystemSound(activeKind)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pick_phone_sound_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Phone Sound", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onStopPreview()
                            onSelectSilent(activeKind)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("select_silent_sound_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Silent", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "CURATED PRESETS (${filteredPresets.size})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredPresets, key = { "${it.id}_${it.presetCode}" }) { item ->
                    val isSelected = currentSelection.mode == "preset" &&
                        currentSelection.code.equals(item.presetCode, ignoreCase = true) &&
                        currentSelection.url == item.soundUrl
                    val isPreviewing = previewingKey == "preset_${item.id}_${item.presetCode}"
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .then(
                                if (isSelected) Modifier.border(2.dp, GoogleBlue, RoundedCornerShape(16.dp))
                                else Modifier
                            )
                            .clickable(enabled = !isLockedOrMaint) {
                                onSelectPreset(activeKind, item)
                            }
                            .testTag("sound_preset_card_${item.presetCode}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) GoogleBlue.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPreviewing) onStopPreview() else onPreviewPreset(item)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("preview_preset_${item.presetCode}")
                            ) {
                                Icon(
                                    imageVector = if (isPreviewing) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircle,
                                    contentDescription = if (isPreviewing) "Stop preview" else "Preview ${item.title}",
                                    tint = if (isPreviewing) CrimsonAlert else GoogleBlue,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(if (item.soundUrl.isNotBlank()) "Audio URL" else "Synth (${item.presetCode})")
                                        if (item.isDefault) append(" • Admin Default")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = GoogleBlue
                                )
                            } else if (!isLockedOrMaint) {
                                Icon(
                                    Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Select",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
