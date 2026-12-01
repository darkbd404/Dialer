package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.DialerUiState
import com.example.IPDialFeatureStore
import com.example.SimDisplayInfo
import com.example.SpeedDialSlot
import com.example.ui.theme.EmeraldCall
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun FavoritesScreen(
    state: DialerUiState,
    onDialSpeedSlot: (SpeedDialSlot) -> Unit,
    onSaveSpeedSlot: (slot: Int, name: String, number: String, channel: String) -> Unit
) {
    var editingSlot by remember { mutableStateOf<SpeedDialSlot?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Favorites",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Speed Dial 1–9 • Tap any contact to call immediately",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            items(state.speedDials) { item ->
                SpeedDialCard(
                    item = item,
                    simSlots = state.simSlots,
                    onClick = {
                        if (item.number.isBlank()) editingSlot = item
                        else onDialSpeedSlot(item)
                    },
                    onEditClick = { editingSlot = item }
                )
            }
        }
    }

    editingSlot?.let { slotItem ->
        EditSpeedDialDialog(
            slot = slotItem,
            simSlots = state.simSlots,
            onDismiss = { editingSlot = null },
            onSave = { name, num, ch ->
                onSaveSpeedSlot(slotItem.slot, name, num, ch)
                editingSlot = null
            }
        )
    }
}

@Composable
private fun SpeedDialCard(
    item: SpeedDialSlot,
    simSlots: List<SimDisplayInfo>,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val isAssigned = item.number.isNotBlank()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("speed_dial_slot_${item.slot}"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "#${item.slot}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                if (isAssigned) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.preferredChannel != IPDialFeatureStore.CHANNEL_ASK) {
                            ChannelChipSmall(channel = item.preferredChannel, simSlots = simSlots)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = onEditClick,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit speed dial ${item.slot}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Assign speed dial",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isAssigned) {
                Column {
                    Text(
                        text = item.name.ifBlank { "Speed Dial ${item.slot}" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.number,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(EmeraldCall.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = null,
                                tint = EmeraldCall,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Tap to assign",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditSpeedDialDialog(
    slot: SpeedDialSlot,
    simSlots: List<SimDisplayInfo>,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(slot.name) }
    var number by remember { mutableStateOf(slot.number) }
    var channel by remember { mutableStateOf(slot.preferredChannel) }

    val sim1Name = simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
    val sim2Name = simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Speed Dial #${slot.slot}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Label / Contact Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Phone or SIP Number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Preferred Channel", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        IPDialFeatureStore.CHANNEL_ASK to "Ask",
                        IPDialFeatureStore.CHANNEL_SIM1 to sim1Name,
                        IPDialFeatureStore.CHANNEL_SIM2 to sim2Name,
                        IPDialFeatureStore.CHANNEL_SIP to "SIP"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = channel == code,
                            onClick = { channel = code },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            shape = CircleShape
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, number, channel) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
