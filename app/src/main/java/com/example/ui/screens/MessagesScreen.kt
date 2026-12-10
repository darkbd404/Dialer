package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ChatMessageRecord
import com.example.DialerUiState
import com.example.IPDialFeatureStore
import com.example.featureMaintenanceMessage
import com.example.featureSubtitle
import com.example.featureTitle
import com.example.formatTimestampShort
import com.example.isFeatureEnabled
import com.example.isFeatureMaint
import com.example.ui.theme.*
import kotlin.math.absoluteValue

private data class ConversationSummary(
    val threadKey: String,
    val peerNumber: String,
    val peerName: String,
    val lastMessage: ChatMessageRecord,
    val count: Int,
    val unreadCount: Int
)

private fun normalizeConversationKey(raw: String): String {
    val trimmed = raw.trim()
    val digits = trimmed.filter { it.isDigit() }
    return if (digits.length >= 7) digits.takeLast(10) else trimmed.lowercase()
}

@Composable
fun MessagesScreen(
    state: DialerUiState,
    onOpenConversation: (String) -> Unit,
    onCloseConversation: () -> Unit,
    onSelectMessageChannel: (String) -> Unit,
    onSendMessage: (peerNumber: String, body: String, channel: String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onCallNumber: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onOpenSipSettings: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onShowStatusMessage: (String) -> Unit = {},
    onStartP2pChat: () -> Unit = { onOpenConversation("") },
    onRefreshP2pMessages: () -> Unit = {},
    onStartP2pPolling: () -> Unit = {},
    onStopP2pPolling: () -> Unit = {},
    onStartVideoCall: (String) -> Unit = {},
    onStartScreenShare: (String) -> Unit = {},
    onRecordVoiceNote: (String) -> Unit = {},
    onSetMessageFilter: (String) -> Unit = {},
    onRefreshMessages: () -> Unit = {}
) {
    DisposableEffect(Unit) {
        onStartP2pPolling()
        onDispose { onStopP2pPolling() }
    }

    val composeEnabled = state.remoteMessagingEnabled && state.isFeatureEnabled("messages_compose")
    val composeMaint = state.isFeatureMaint("messages_compose")
    val activePeer = state.activeMessagePeer
    if (activePeer != null) {
        BackHandler { onCloseConversation() }
        MessageThreadView(
            state = state,
            initialPeer = activePeer,
            onBack = onCloseConversation,
            onSelectChannel = onSelectMessageChannel,
            onSend = onSendMessage,
            onDeleteThread = onDeleteConversation,
            onCallNumber = onCallNumber,
            onRefreshBalance = onRefreshBalance,
            onRefreshP2p = onRefreshP2pMessages,
            onRequestSmsPermission = onRequestSmsPermission,
            onStartVideoCall = onStartVideoCall,
            onStartScreenShare = onStartScreenShare,
            onRecordVoiceNote = onRecordVoiceNote
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }

    val conversations = remember(state.messages, searchQuery, state.messageFilter) {
        val filteredMsgs = when (state.messageFilter) {
            "SIM" -> state.messages.filter {
                it.channel == IPDialFeatureStore.CHANNEL_SIM1 || it.channel == IPDialFeatureStore.CHANNEL_SIM2
            }
            IPDialFeatureStore.CHANNEL_SIM1 -> state.messages.filter { it.channel == IPDialFeatureStore.CHANNEL_SIM1 }
            IPDialFeatureStore.CHANNEL_SIM2 -> state.messages.filter { it.channel == IPDialFeatureStore.CHANNEL_SIM2 }
            IPDialFeatureStore.CHANNEL_SIP_P2P -> state.messages.filter { it.channel == IPDialFeatureStore.CHANNEL_SIP_P2P }
            IPDialFeatureStore.CHANNEL_SIP -> state.messages.filter { it.channel == IPDialFeatureStore.CHANNEL_SIP }
            else -> state.messages
        }
        val grouped = linkedMapOf<String, MutableList<ChatMessageRecord>>()
        for (msg in filteredMsgs) {
            val trimmed = msg.peerNumber.trim()
            if (trimmed.isEmpty()) continue
            val key = normalizeConversationKey(trimmed)
            grouped.getOrPut(key) { mutableListOf() }.add(msg)
        }
        grouped.entries.mapNotNull { (threadKey, list) ->
            val latest = list.maxByOrNull { it.timestamp } ?: return@mapNotNull null
            val displayPeer = list.firstOrNull { it.peerNumber.startsWith("+") }?.peerNumber
                ?: latest.peerNumber.trim()
            val displayName = list.firstOrNull { it.peerName.isNotBlank() }?.peerName ?: ""
            val q = searchQuery.trim()
            if (q.isNotEmpty()) {
                val match = displayPeer.contains(q, ignoreCase = true) ||
                    displayName.contains(q, ignoreCase = true) ||
                    list.any { it.body.contains(q, ignoreCase = true) }
                if (!match) return@mapNotNull null
            }
            ConversationSummary(
                threadKey = threadKey,
                peerNumber = displayPeer,
                peerName = displayName,
                lastMessage = latest,
                count = list.size,
                unreadCount = list.count { it.isUnread }
            )
        }.sortedByDescending { it.lastMessage.timestamp }
    }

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
                    text = state.featureTitle("tab_messages", "Messages"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val unreadTotal = state.messages.count { it.isUnread }
                val defaultSub = if (conversations.isNotEmpty()) {
                    val unreadPart = if (unreadTotal > 0) " • $unreadTotal unread" else ""
                    "${conversations.size} conversations$unreadPart"
                } else {
                    "SIM 1, SIM 2 SMS, Free P2P & SIP"
                }
                Text(
                    text = state.featureSubtitle("tab_messages", defaultSub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        onRefreshMessages()
                        if (state.sipUsername.isNotBlank()) onRefreshP2pMessages()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("messages_sync_all_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Sync SMS & Messages",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                if (composeEnabled) {
                    FilledTonalButton(
                        onClick = {
                            if (composeMaint) {
                                onShowStatusMessage(
                                    state.featureMaintenanceMessage("messages_compose", "New Message Compose")
                                )
                            } else {
                                onOpenConversation("")
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("new_message_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (composeMaint) "Maint" else "New")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live SIP Balance & Status Strip
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable {
                    if (state.sipUsername.isBlank()) onOpenSipSettings() else onRefreshBalance()
                },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (state.sipRegistered) EmeraldCall else AmberSim2)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.sipUsername.isNotBlank()) {
                            "SIP: ${state.sipUsername}@${state.sipServer}"
                        } else {
                            "SIP Messaging Not Configured"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val bal = if (state.balanceText.isNotBlank()) {
                        "Balance: ${state.balanceText} ${state.balanceCurrency}".trim()
                    } else if (state.sipUsername.isNotBlank()) {
                        "Tap refresh to sync SIP balance"
                    } else {
                        "Tap to configure SIP or use SIM 1 / SIM 2 SMS"
                    }
                    Text(
                        text = bal,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (state.balanceText.isNotBlank()) JetBrainsMonoFontFamily else PlusJakartaFontFamily
                        ),
                        color = if (state.balanceText.isNotBlank()) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (state.sipUsername.isBlank()) {
                            onOpenSipSettings()
                        } else {
                            onRefreshBalance()
                            onRefreshP2pMessages()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("messages_refresh_p2p_btn")
                ) {
                    Icon(
                        imageVector = if (state.sipUsername.isBlank()) Icons.Rounded.Settings else Icons.Rounded.Refresh,
                        contentDescription = "Sync SIP Balance & P2P Messages",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Free SIP-to-SIP App-to-App P2P Messaging Banner
        val clipboardManager = LocalClipboardManager.current
        val mySipHandle = remember(state.sipUsername, state.sipServer) {
            if (state.sipUsername.isBlank()) ""
            else if (state.sipServer.isNotBlank() && !state.sipUsername.contains("@")) {
                "${state.sipUsername}@${state.sipServer}"
            } else {
                state.sipUsername
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, EmeraldCall.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .testTag("free_sip_p2p_card"),
            shape = RoundedCornerShape(20.dp),
            color = EmeraldCall.copy(alpha = 0.08f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(EmeraldCall.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = null,
                        tint = EmeraldCall,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Free SIP P2P Chat",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Surface(
                            shape = CircleShape,
                            color = EmeraldCall.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "FREE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldCall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = if (mySipHandle.isNotBlank()) {
                            "Your ID: ${state.sipUsername} • Salam Caller app users only"
                        } else {
                            "Sign in to SIP • Works only between Salam Caller app users"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (mySipHandle.isNotBlank()) {
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(mySipHandle))
                            onShowStatusMessage("Copied SIP ID: $mySipHandle")
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_sip_p2p_id_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy SIP ID",
                            tint = EmeraldCall,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (composeEnabled) {
                    Button(
                        onClick = {
                            if (composeMaint) {
                                onShowStatusMessage(
                                    state.featureMaintenanceMessage("messages_compose", "Free P2P Chat")
                                )
                            } else if (mySipHandle.isBlank()) {
                                onOpenSipSettings()
                            } else {
                                onStartP2pChat()
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldCall),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("new_p2p_chat_button")
                    ) {
                        Text(
                            text = if (mySipHandle.isBlank()) "Setup" else "Chat",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search pill
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search messages or numbers",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("messages_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!state.hasReadSmsPermission) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onRequestSmsPermission)
                    .testTag("sms_read_permission_banner"),
                shape = RoundedCornerShape(18.dp),
                color = AmberSim2.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = AmberSim2,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show All Phone SIM SMS",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Allow SMS access to display SIM 1 & SIM 2 messages here",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = onRequestSmsPermission,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("grant_read_sms_button")
                    ) {
                        Text("Allow")
                    }
                }
            }
        }

        val sim1ChipName = state.simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
        val sim2ChipName = state.simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"
        val msgFilters = listOf(
            "ALL" to "All",
            "SIM" to "SIM SMS",
            IPDialFeatureStore.CHANNEL_SIM1 to sim1ChipName,
            IPDialFeatureStore.CHANNEL_SIM2 to sim2ChipName,
            IPDialFeatureStore.CHANNEL_SIP_P2P to "Free P2P",
            IPDialFeatureStore.CHANNEL_SIP to "SIP"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(msgFilters, key = { it.first }) { (key, label) ->
                val selected = state.messageFilter == key
                FilterChip(
                    selected = selected,
                    onClick = { onSetMessageFilter(key) },
                    label = { Text(label, maxLines = 1) },
                    shape = CircleShape,
                    modifier = Modifier.testTag("msg_filter_$key")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (searchQuery.isEmpty()) "No messages yet" else "No matching conversations",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (!state.hasReadSmsPermission) {
                            "Allow SMS access above or tap New to send a message"
                        } else {
                            "Tap New to send SMS on SIM 1 / SIM 2 or SIP message"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (composeEnabled) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (composeMaint) {
                                    onShowStatusMessage(
                                        state.featureMaintenanceMessage("messages_compose", "New Message Compose")
                                    )
                                } else {
                                    onOpenConversation(searchQuery.trim())
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start Chat")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(conversations, key = { it.threadKey }) { conv ->
                    ConversationRowCard(
                        summary = conv,
                        simSlots = state.simSlots,
                        onClick = { onOpenConversation(conv.peerNumber) },
                        onDelete = { onDeleteConversation(conv.peerNumber) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    summary: ConversationSummary,
    simSlots: List<com.example.SimDisplayInfo>,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val displayTitle = summary.peerName.ifBlank { summary.peerNumber }
    val palette = listOf(CobaltPrimary, EmeraldCall, CyanSip, IndigoAccent, AmberSim2, RoseAccent)
    val avatarColor = palette[displayTitle.hashCode().absoluteValue % palette.size]

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_${summary.peerNumber}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(avatarColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "#",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = avatarColor
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (summary.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatTimestampShort(summary.lastMessage.timestamp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (summary.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (summary.unreadCount > 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChannelChipSmall(channel = summary.lastMessage.channel, simSlots = simSlots)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = (if (summary.lastMessage.direction == "Outgoing") "You: " else "") + summary.lastMessage.body,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (summary.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (summary.unreadCount > 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (summary.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = summary.unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (summary.count > 1) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${summary.count}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete thread",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MessageThreadView(
    state: DialerUiState,
    initialPeer: String,
    onBack: () -> Unit,
    onSelectChannel: (String) -> Unit,
    onSend: (peerNumber: String, body: String, channel: String) -> Unit,
    onDeleteThread: (String) -> Unit,
    onCallNumber: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onRefreshP2p: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onStartVideoCall: (String) -> Unit = {},
    onStartScreenShare: (String) -> Unit = {},
    onRecordVoiceNote: (String) -> Unit = {}
) {
    var recipient by remember(initialPeer) { mutableStateOf(initialPeer) }
    var messageBody by remember { mutableStateOf("") }
    var showContactPicker by remember { mutableStateOf(false) }

    val cleanPeer = recipient.trim()
    val peerName = remember(cleanPeer, state.contacts) {
        state.contacts.firstOrNull {
            it.number.replace(" ", "") == cleanPeer.replace(" ", "")
        }?.name ?: ""
    }

    val threadMessages = remember(state.messages, cleanPeer) {
        if (cleanPeer.isEmpty()) emptyList()
        else {
            val cleanKey = normalizeConversationKey(cleanPeer)
            state.messages
                .filter {
                    it.peerNumber.equals(cleanPeer, ignoreCase = true) ||
                        normalizeConversationKey(it.peerNumber) == cleanKey
                }
                .sortedBy { it.timestamp }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(threadMessages.size) {
        if (threadMessages.isNotEmpty()) {
            listState.animateScrollToItem(threadMessages.lastIndex)
        }
    }

    val sim1 = state.simSlots.getOrNull(0)
    val sim2 = state.simSlots.getOrNull(1)
    val sim1Label = sim1?.displayTitle ?: "SIM 1"
    val sim2Label = sim2?.displayTitle ?: "SIM 2"
    val sipLabel = if (state.balanceText.isNotBlank()) {
        "SIP (${state.balanceText} ${state.balanceCurrency})".trim()
    } else if (state.sipRegistered) {
        "SIP Online"
    } else {
        "SIP Offline"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Thread Top Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("message_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Messages")
                }

                if (initialPeer.isBlank()) {
                    OutlinedTextField(
                        value = recipient,
                        onValueChange = { recipient = it },
                        placeholder = { Text("SIP ID (e.g. 1002) or number") },
                        singleLine = true,
                        shape = CircleShape,
                        trailingIcon = {
                            IconButton(onClick = { showContactPicker = true }) {
                                Icon(Icons.Rounded.Contacts, contentDescription = "Pick Contact")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_recipient_input")
                    )
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = peerName.ifBlank { cleanPeer },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (peerName.isNotBlank()) {
                            Text(
                                text = cleanPeer,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshP2p,
                        modifier = Modifier.testTag("thread_sync_p2p_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = "Sync incoming P2P messages",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onCallNumber(cleanPeer) }) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call $cleanPeer", tint = EmeraldCall)
                    }
                    IconButton(
                        onClick = { onStartVideoCall(cleanPeer) },
                        modifier = Modifier.testTag("thread_video_call_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Videocam,
                            contentDescription = "SIP video call $cleanPeer",
                            tint = GoogleBlue
                        )
                    }
                    IconButton(
                        onClick = { onStartScreenShare(cleanPeer) },
                        modifier = Modifier.testTag("thread_screen_share_btn")
                    ) {
                        Icon(
                            Icons.Rounded.ScreenShare,
                            contentDescription = "Share screen with $cleanPeer",
                            tint = CyanSip
                        )
                    }
                    IconButton(onClick = { onDeleteThread(cleanPeer) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete conversation", tint = CrimsonAlert)
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (threadMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (cleanPeer.isEmpty()) "Choose a contact or enter a number above"
                            else "Send a message via $sim1Label, $sim2Label, or SIP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(threadMessages, key = { it.id }) { msg ->
                    val isOutgoing = msg.direction.equals("Outgoing", ignoreCase = true)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
                    ) {
                        val isP2pMsg = msg.channel.equals(IPDialFeatureStore.CHANNEL_SIP_P2P, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomStart = if (isOutgoing) 20.dp else 4.dp,
                                bottomEnd = if (isOutgoing) 4.dp else 20.dp
                            ),
                            color = when {
                                isOutgoing && isP2pMsg -> EmeraldCall
                                isOutgoing -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    text = msg.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isOutgoing) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${msg.channelLabel} • ${formatTimestampShort(msg.timestamp)} • ${msg.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOutgoing) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer + SIM 1 / SIM 2 / SIP Selector (Admin Controlled)
        val threadCanCompose = state.remoteMessagingEnabled &&
            state.isFeatureEnabled("messages_compose") &&
            !state.isFeatureMaint("messages_compose")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface
        ) {
            if (!threadCanCompose) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Engineering,
                        contentDescription = null,
                        tint = AmberSim2,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (state.isFeatureMaint("messages_compose")) {
                            state.featureMaintenanceMessage("messages_compose", "Message Composer")
                        } else {
                            "Messaging compose is currently turned off by Admin."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Channel strip (Free SIP P2P / SIM 1 / SIM 2 / SIP with live balance)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            val isP2pSelected = state.messageChannel == IPDialFeatureStore.CHANNEL_SIP_P2P
                            FilterChip(
                                selected = isP2pSelected,
                                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIP_P2P) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Forum,
                                        contentDescription = null,
                                        tint = if (isP2pSelected) EmeraldCall else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Free SIP (P2P)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldCall.copy(alpha = 0.16f),
                                    selectedLabelColor = EmeraldCall
                                ),
                                shape = CircleShape,
                                modifier = Modifier.testTag("msg_channel_sip_p2p")
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.messageChannel == IPDialFeatureStore.CHANNEL_SIM1,
                                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIM1) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SimCard, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(sim1Label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("msg_channel_sim1")
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.messageChannel == IPDialFeatureStore.CHANNEL_SIM2,
                                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIM2) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SimCard, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(sim2Label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("msg_channel_sim2")
                            )
                        }
                        item {
                            FilterChip(
                                selected = state.messageChannel == IPDialFeatureStore.CHANNEL_SIP,
                                onClick = {
                                    onSelectChannel(IPDialFeatureStore.CHANNEL_SIP)
                                    onRefreshBalance()
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(sipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                shape = CircleShape,
                                modifier = Modifier.testTag("msg_channel_sip")
                            )
                        }
                    }

                    if (state.messageChannel == IPDialFeatureStore.CHANNEL_SIP_P2P) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldCall.copy(alpha = 0.10f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = EmeraldCall,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Salam Caller app-to-app only • Instant sound & status-bar alert",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldCall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (state.messageChannel != IPDialFeatureStore.CHANNEL_SIP && !state.hasSmsPermission) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmberSim2.copy(alpha = 0.14f))
                                .clickable(onClick = onRequestSmsPermission)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Grant SMS permission for direct SIM sending",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Allow",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageBody,
                            onValueChange = { messageBody = it },
                            placeholder = {
                                val chName = when (state.messageChannel) {
                                    IPDialFeatureStore.CHANNEL_SIM1 -> sim1Label
                                    IPDialFeatureStore.CHANNEL_SIM2 -> sim2Label
                                    IPDialFeatureStore.CHANNEL_SIP_P2P -> "Free SIP P2P"
                                    else -> "SIP"
                                }
                                Text("Message via $chName...")
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_body_input")
                        )

                        if (state.messageChannel == IPDialFeatureStore.CHANNEL_SIP_P2P &&
                            cleanPeer.isNotEmpty() &&
                            messageBody.isBlank()
                        ) {
                            FilledTonalIconButton(
                                onClick = { onRecordVoiceNote(cleanPeer) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("p2p_voice_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Record Voice Note"
                                )
                            }
                        }

                        FilledIconButton(
                            onClick = {
                                val text = messageBody.trim()
                                if (cleanPeer.isNotEmpty() && text.isNotEmpty()) {
                                    onSend(cleanPeer, text, state.messageChannel)
                                    messageBody = ""
                                }
                            },
                            enabled = cleanPeer.isNotEmpty() && messageBody.isNotBlank() && !state.isSendingMessage,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("send_message_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send Message")
                        }
                    }
                }
            }
        }
    }

    if (showContactPicker) {
        AlertDialog(
            onDismissRequest = { showContactPicker = false },
            title = { Text("Select Contact") },
            text = {
                if (state.contacts.isEmpty()) {
                    Text("No contacts available.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(state.contacts) { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        recipient = contact.number
                                        showContactPicker = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        contact.number,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContactPicker = false }) { Text("Close") }
            }
        )
    }
}
