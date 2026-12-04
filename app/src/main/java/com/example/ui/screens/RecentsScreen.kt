package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.CallHistoryRecord
import com.example.DialerUiState
import com.example.IPDialContactReader
import com.example.SimDisplayInfo
import com.example.featureMaintenanceMessage
import com.example.featureSubtitle
import com.example.featureTitle
import com.example.formatDurationTimer
import com.example.formatTimestampShort
import com.example.isFeatureEnabled
import com.example.isFeatureMaint
import com.example.ui.theme.*
import kotlin.math.absoluteValue

@Composable
fun RecentsScreen(
    state: DialerUiState,
    onSelectFilter: (String) -> Unit,
    onCallNumber: (String) -> Unit,
    onEditNumber: (String) -> Unit = {},
    onSaveContact: (String, String) -> Boolean = { _, _ -> false },
    onClearHistory: () -> Unit,
    onRequestPermissions: () -> Unit = {},
    onShowStatusMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val sim1Name = state.simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
    val sim2Name = state.simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"
    val filters = remember(sim1Name, sim2Name) {
        listOf("ALL" to "All", "MISSED" to "Missed", "SIM 1" to sim1Name, "SIM 2" to sim2Name, "SIP" to "SIP")
    }

    val filtered = remember(state.history, state.historyFilter) {
        state.history.filter { rec ->
            when (state.historyFilter) {
                "SIM 1" -> rec.channel.equals("SIM 1", ignoreCase = true)
                "SIM 2" -> rec.channel.equals("SIM 2", ignoreCase = true)
                "SIP" -> rec.channel.equals("SIP", ignoreCase = true)
                "MISSED" -> rec.direction.equals("Missed", ignoreCase = true)
                else -> true
            }
        }
    }

    val missedCount = remember(state.history) {
        state.history.count { it.direction.equals("Missed", ignoreCase = true) }
    }

    var expandedRowKey by remember { mutableStateOf<String?>(null) }
    var saveDialogRecord by remember { mutableStateOf<CallHistoryRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.featureTitle("tab_recents", "Recents"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val defaultSub = "${state.history.size} calls" + if (missedCount > 0) " • $missedCount missed" else ""
                Text(
                    text = state.featureSubtitle("tab_recents", defaultSub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.isFeatureEnabled("history_clear") && state.history.isNotEmpty()) {
                val clearMaint = state.isFeatureMaint("history_clear")
                TextButton(
                    onClick = {
                        if (clearMaint) {
                            onShowStatusMessage(state.featureMaintenanceMessage("history_clear", "Clear History"))
                        } else {
                            onClearHistory()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_history_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (clearMaint) "Maint" else "Clear")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.isFeatureEnabled("history_filters")) {
            val filtersMaint = state.isFeatureMaint("history_filters")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = state.historyFilter == key,
                        onClick = {
                            if (filtersMaint) {
                                onShowStatusMessage(
                                    state.featureMaintenanceMessage("history_filters", "Call History Filters")
                                )
                            } else {
                                onSelectFilter(key)
                            }
                        },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        shape = CircleShape
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        if (!state.hasCallLogPermission || !state.hasContactsPermission) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Allow Call Log & Contacts to show caller numbers and names",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onRequestPermissions,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("grant_call_log_button")
                    ) {
                        Text("Allow", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Calls Yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Calls placed via $sim1Name, $sim2Name, or SIP appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { idx, item -> "${item.timestamp}_${item.number}_${item.direction}_$idx" }
                ) { idx, item ->
                    val rowKey = "${item.timestamp}_${item.number}_${item.direction}_$idx"
                    val isExpanded = expandedRowKey == rowKey
                    val isFirst = idx == 0
                    val isLast = idx == filtered.lastIndex
                    val itemShape = RoundedCornerShape(
                        topStart = if (isFirst) 24.dp else 0.dp,
                        topEnd = if (isFirst) 24.dp else 0.dp,
                        bottomStart = if (isLast) 24.dp else 0.dp,
                        bottomEnd = if (isLast) 24.dp else 0.dp
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = itemShape,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column {
                            PixelRecentsRow(
                                record = item,
                                simSlots = state.simSlots,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedRowKey = if (isExpanded) null else rowKey
                                },
                                onCallClick = {
                                    if (IPDialContactReader.isPlaceholderUnknown(item.number)) {
                                        onShowStatusMessage("Phone number unavailable for this call")
                                    } else {
                                        onCallNumber(item.number)
                                    }
                                },
                                onEditClick = {
                                    if (IPDialContactReader.isPlaceholderUnknown(item.number)) {
                                        onShowStatusMessage("Phone number unavailable to edit")
                                    } else {
                                        onEditNumber(item.number)
                                    }
                                },
                                onSaveClick = {
                                    if (IPDialContactReader.isPlaceholderUnknown(item.number)) {
                                        onShowStatusMessage("Phone number unavailable to save")
                                    } else {
                                        saveDialogRecord = item
                                    }
                                },
                                onCopyClick = {
                                    if (!IPDialContactReader.isPlaceholderUnknown(item.number)) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", item.number))
                                        onShowStatusMessage("Number copied")
                                    }
                                }
                            )
                            if (!isLast) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 70.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    saveDialogRecord?.let { rec ->
        val cleanInitialName = IPDialContactReader.sanitizeName(rec.contactName)
        var nameInput by remember(rec) { mutableStateOf(cleanInitialName) }
        var numberInput by remember(rec) { mutableStateOf(rec.number.trim()) }

        AlertDialog(
            onDismissRequest = { saveDialogRecord = null },
            title = { Text("Save to Contacts") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Contact Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = numberInput,
                        onValueChange = { numberInput = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!state.hasWriteContactsPermission) {
                        TextButton(
                            onClick = {
                                saveDialogRecord = null
                                try {
                                    context.startActivity(
                                        IPDialContactReader.createSystemInsertIntent(numberInput, nameInput)
                                    )
                                } catch (_: Exception) {
                                    onRequestPermissions()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open System Contacts Editor")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val saved = onSaveContact(nameInput, numberInput)
                        if (saved) {
                            saveDialogRecord = null
                        } else if (!state.hasWriteContactsPermission) {
                            try {
                                context.startActivity(
                                    IPDialContactReader.createSystemInsertIntent(numberInput, nameInput)
                                )
                                saveDialogRecord = null
                            } catch (_: Exception) {
                                onRequestPermissions()
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_recent_contact_button")
                ) {
                    Text("Save Contact")
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialogRecord = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PixelRecentsRow(
    record: CallHistoryRecord,
    simSlots: List<SimDisplayInfo>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onCallClick: () -> Unit,
    onEditClick: () -> Unit,
    onSaveClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val isMissed = record.direction.equals("Missed", ignoreCase = true)
    val isIncoming = record.direction.equals("Incoming", ignoreCase = true)
    val dirColor = when {
        isMissed -> CrimsonAlert
        isIncoming -> CyanSip
        else -> EmeraldCall
    }
    val dirIcon = when {
        isMissed -> Icons.AutoMirrored.Rounded.CallMissed
        isIncoming -> Icons.AutoMirrored.Rounded.CallReceived
        else -> Icons.AutoMirrored.Rounded.CallMade
    }

    val cleanName = IPDialContactReader.sanitizeName(record.contactName)
    val rawNumber = record.number.trim()
    val hasValidNumber = !IPDialContactReader.isPlaceholderUnknown(rawNumber)
    val hasName = cleanName.isNotBlank() && (!hasValidNumber || !cleanName.equals(rawNumber, ignoreCase = true))
    val primaryTitle = when {
        hasName -> cleanName
        hasValidNumber -> rawNumber
        else -> "Private Number"
    }
    val palette = listOf(CobaltPrimary, EmeraldCall, CyanSip, IndigoAccent, AmberSim2, RoseAccent)
    val avatarColor = palette[primaryTitle.hashCode().absoluteValue % palette.size]
    val initial = primaryTitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isMissed) CrimsonAlert.copy(alpha = 0.14f) else avatarColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isMissed) CrimsonAlert else avatarColor
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (!hasName) JetBrainsMonoFontFamily else PlusJakartaFontFamily
                        ),
                        color = if (isMissed) CrimsonAlert else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ChannelChipSmall(channel = record.channel, simSlots = simSlots)
                }

                if (hasName && hasValidNumber) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = rawNumber,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = dirIcon,
                        contentDescription = record.direction,
                        tint = dirColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val dur = if (record.durationSec > 0) " • ${formatDurationTimer(record.durationSec)}" else ""
                    Text(
                        text = "${record.direction} • ${formatTimestampShort(record.timestamp)}$dur",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onCallClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Call ${record.number}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = isExpanded && hasValidNumber) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onEditClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Edit", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = onSaveClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Save", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = onCopyClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copy", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

