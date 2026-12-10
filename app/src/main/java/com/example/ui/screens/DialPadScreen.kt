package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.awaitCancellation
import com.example.DialerUiState
import com.example.IPDialFeatureStore
import com.example.SimDisplayInfo
import com.example.featureIcon
import com.example.featureMaintenanceMessage
import com.example.featureSubtitle
import com.example.featureTitle
import com.example.isFeatureEnabled
import com.example.isFeatureMaint
import com.example.ui.components.FeatureIconMapper
import com.example.ui.theme.*
import kotlin.math.absoluteValue

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun DialPadScreen(
    state: DialerUiState,
    onDigitPress: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearNumber: () -> Unit,
    onPasteNumber: (String) -> Unit,
    onNumberCursorChange: (String, Int, Int) -> Unit = { v, _, _ -> onPasteNumber(v) },
    onCallClick: () -> Unit,
    onForceChannelPicker: () -> Unit,
    onSelectSuggestion: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onOpenSipSettings: () -> Unit,
    onOpenCallTariffs: (String) -> Unit = {},
    onStartVideoCall: (String) -> Unit = {},
    onStartScreenShare: (String) -> Unit = {},
    onOpenTagHub: (Int) -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onPasteSalamLink: (String) -> Unit = {},
    onShowStatusMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val showBalanceBar = state.isFeatureEnabled("dialpad_balance_bar")
    val balanceBarMaint = state.isFeatureMaint("dialpad_balance_bar")
    val showQuickActions = state.isFeatureEnabled("dialpad_quick_actions")
    val quickActionsMaint = state.isFeatureMaint("dialpad_quick_actions")

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Pixel SIP Status & Balance Bar (Admin Controlled)
        if (showBalanceBar) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                if (balanceBarMaint) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .clickable {
                                onShowStatusMessage(
                                    state.featureMaintenanceMessage("dialpad_balance_bar", "SIP Status & Balance")
                                )
                            }
                            .testTag("sip_balance_maintenance"),
                        shape = CircleShape,
                        color = AmberSim2.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Engineering,
                                contentDescription = "Maintenance",
                                tint = AmberSim2,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.featureTitle("dialpad_balance_bar", "SIP Status & Balance"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Temporarily under maintenance",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberSim2,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                } else {
                    SipStatusPixelPill(
                        state = state,
                        onRefreshBalance = onRefreshBalance,
                        onOpenSettings = onOpenSipSettings
                    )
                }
            }
        }

        // Suggestions list or Number Stage
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.contactSuggestions.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(state.contactSuggestions) { item ->
                        val displayTitle = item.name.ifBlank { item.number }
                        val showNumSub = item.name.isNotBlank() && item.number.isNotBlank() &&
                            !item.name.equals(item.number, ignoreCase = true)
                        val palette = listOf(CobaltPrimary, EmeraldCall, CyanSip, IndigoAccent, AmberSim2, RoseAccent)
                        val avatarColor = palette[displayTitle.hashCode().absoluteValue % palette.size]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectSuggestion(item.number) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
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
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (showNumSub) {
                                    Text(
                                        text = item.number,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (item.lastChannel.isNotBlank()) {
                                ChannelChipSmall(channel = item.lastChannel, simSlots = state.simSlots)
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            AnimatedVisibility(
                visible = state.rememberedChannelForInput.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Text(
                        text = "Last used: ${channelLabel(state.rememberedChannelForInput, state.simSlots)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            val safeLen = state.dialedNumber.length
            val selStart = state.dialedSelectionStart.coerceIn(0, safeLen)
            val selEnd = state.dialedSelectionEnd.coerceIn(0, safeLen)
            InterceptPlatformTextInput(
                interceptor = { _, _ -> awaitCancellation() }
            ) {
                BasicTextField(
                    value = TextFieldValue(
                        text = state.dialedNumber,
                        selection = TextRange(selStart, selEnd)
                    ),
                    onValueChange = { tfv ->
                        val filtered = tfv.text.filter { it.isDigit() || it in "+*#@.-" }
                        val nextStart = tfv.selection.start.coerceIn(0, filtered.length)
                        val nextEnd = tfv.selection.end.coerceIn(0, filtered.length)
                        onNumberCursorChange(filtered, nextStart, nextEnd)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = when {
                            state.dialedNumber.length > 15 -> 24.sp
                            state.dialedNumber.length > 11 -> 30.sp
                            else -> 36.sp
                        },
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(vertical = 4.dp)
                        .testTag("dialed_number_display")
                )
            }

            // Live SIP Call Tariff pill for dialed number
            val matchedTariff = remember(state.dialedNumber, state.sipServer, state.callTariffs) {
                if (state.dialedNumber.count { it.isDigit() } >= 2 && state.callTariffs.isNotEmpty()) {
                    CallTariffMatcher.match(state.dialedNumber, state.sipServer, state.callTariffs)
                } else null
            }
            AnimatedVisibility(
                visible = matchedTariff != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                matchedTariff?.let { tariff ->
                    val estMins = CallTariffMatcher.estimateMinutes(state.balanceText, tariff.ratePerMin)
                    val rateStr = "${CallTariffMatcher.formatRate(tariff.ratePerMin)} ${tariff.currency}/min"
                    val label = if (estMins != null && state.balanceText.isNotBlank()) {
                        "${tariff.destination} • $rateStr • ~$estMins min left"
                    } else {
                        "${tariff.destination} • $rateStr"
                    }
                    Surface(
                        onClick = { onOpenCallTariffs(state.dialedNumber) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .testTag("dialpad_tariff_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PriceChange,
                                contentDescription = "Call rate",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Pixel Inline Action Pills (Add Contact / Paste / Copy / Rates) - Admin Controlled
            if (showQuickActions) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.dialedNumber.isEmpty()) {
                        if (state.isFeatureEnabled("tag_calling")) {
                            val tagMaint = state.isFeatureMaint("tag_calling")
                            val tagLabel = if (state.myTagHandle.isNotBlank()) "@${state.myTagHandle}"
                            else state.featureTitle("tag_calling", "@Tag Call")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("tag_calling"), Icons.Rounded.AlternateEmail),
                                label = if (tagMaint) "$tagLabel (Maint)" else tagLabel,
                                modifier = Modifier.testTag("dialpad_tag_call_btn"),
                                onClick = {
                                    if (tagMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("tag_calling", "@Tag Calling"))
                                    } else {
                                        onOpenTagHub(0)
                                    }
                                }
                            )
                        }
                        if (state.isFeatureEnabled("qr_scanner")) {
                            val qrMaint = state.isFeatureMaint("qr_scanner")
                            val qrLabel = state.featureTitle("qr_scanner", "Scan QR")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("qr_scanner"), Icons.Rounded.QrCodeScanner),
                                label = if (qrMaint) "$qrLabel (Maint)" else qrLabel,
                                modifier = Modifier.testTag("dialpad_scan_qr_btn"),
                                onClick = {
                                    if (qrMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("qr_scanner", "QR Scanner"))
                                    } else {
                                        onOpenQrScanner()
                                    }
                                }
                            )
                        }
                        if (state.isFeatureEnabled("voice_rooms")) {
                            val roomMaint = state.isFeatureMaint("voice_rooms")
                            val roomLabel = state.featureTitle("voice_rooms", "Secret Room")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("voice_rooms"), Icons.Rounded.LocalFireDepartment),
                                label = if (roomMaint) "$roomLabel (Maint)" else roomLabel,
                                modifier = Modifier.testTag("dialpad_secret_room_btn"),
                                onClick = {
                                    if (roomMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("voice_rooms", "Secret Voice Rooms"))
                                    } else {
                                        onOpenTagHub(2)
                                    }
                                }
                            )
                        }
                        SmallActionPill(
                            icon = FeatureIconMapper.resolve(state.featureIcon("dialpad_quick_actions"), Icons.Rounded.ContentPaste),
                            label = "Paste",
                            onClick = {
                                if (quickActionsMaint) {
                                    onShowStatusMessage(
                                        state.featureMaintenanceMessage("dialpad_quick_actions", "Quick Dialpad Actions")
                                    )
                                } else {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clipText = cm?.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                                    if (!clipText.isNullOrEmpty()) {
                                        if (clipText.startsWith("@") || clipText.contains("salamcaller://", true) || clipText.startsWith("ROOM:", true)) {
                                            onPasteSalamLink(clipText)
                                        } else {
                                            val cleaned = clipText.filter { it.isDigit() || it in "+*#@" }
                                            if (cleaned.isNotEmpty()) onPasteNumber(cleaned)
                                        }
                                    }
                                }
                            }
                        )
                        if (state.callTariffs.isNotEmpty() && state.isFeatureEnabled("call_tariffs")) {
                            val tariffMaint = state.isFeatureMaint("call_tariffs")
                            val tariffLabel = state.featureTitle("call_tariffs", "Call Rates")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("call_tariffs"), Icons.Rounded.PriceChange),
                                label = if (tariffMaint) "$tariffLabel (Maint)" else tariffLabel,
                                modifier = Modifier.testTag("dialpad_rates_button"),
                                onClick = {
                                    if (tariffMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("call_tariffs", "Call Tariffs"))
                                    } else {
                                        onOpenCallTariffs("")
                                    }
                                }
                            )
                        }
                    } else {
                        if (state.isFeatureEnabled("sip_video_call")) {
                            val vidMaint = state.isFeatureMaint("sip_video_call")
                            val vidLabel = state.featureTitle("sip_video_call", "Video Call")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("sip_video_call"), Icons.Rounded.Videocam),
                                label = if (vidMaint) "$vidLabel (Maint)" else vidLabel,
                                modifier = Modifier.testTag("dialpad_video_call_btn"),
                                onClick = {
                                    if (vidMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("sip_video_call", "SIP Video Call"))
                                    } else {
                                        onStartVideoCall(state.dialedNumber)
                                    }
                                }
                            )
                        }
                        if (state.isFeatureEnabled("screen_share")) {
                            val scrMaint = state.isFeatureMaint("screen_share")
                            val scrLabel = state.featureTitle("screen_share", "Share Screen")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("screen_share"), Icons.Rounded.ScreenShare),
                                label = if (scrMaint) "$scrLabel (Maint)" else scrLabel,
                                modifier = Modifier.testTag("dialpad_screen_share_btn"),
                                onClick = {
                                    if (scrMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("screen_share", "Screen Sharing"))
                                    } else {
                                        onStartScreenShare(state.dialedNumber)
                                    }
                                }
                            )
                        }
                        SmallActionPill(
                            icon = Icons.Rounded.PersonAddAlt1,
                            label = "Create contact",
                            onClick = {
                                if (quickActionsMaint) {
                                    onShowStatusMessage(
                                        state.featureMaintenanceMessage("dialpad_quick_actions", "Quick Dialpad Actions")
                                    )
                                } else {
                                    try {
                                        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                                            type = ContactsContract.RawContacts.CONTENT_TYPE
                                            putExtra(ContactsContract.Intents.Insert.PHONE, state.dialedNumber)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                        SmallActionPill(
                            icon = Icons.Rounded.ContentCopy,
                            label = "Copy",
                            onClick = {
                                if (quickActionsMaint) {
                                    onShowStatusMessage(
                                        state.featureMaintenanceMessage("dialpad_quick_actions", "Quick Dialpad Actions")
                                    )
                                } else {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", state.dialedNumber))
                                    onShowStatusMessage("Number copied")
                                }
                            }
                        )
                        if (state.callTariffs.isNotEmpty() && matchedTariff == null && state.isFeatureEnabled("call_tariffs")) {
                            val tariffMaint = state.isFeatureMaint("call_tariffs")
                            SmallActionPill(
                                icon = FeatureIconMapper.resolve(state.featureIcon("call_tariffs"), Icons.Rounded.PriceChange),
                                label = if (tariffMaint) "Rates (Maint)" else state.featureTitle("call_tariffs", "Rates"),
                                modifier = Modifier.testTag("dialpad_rates_button"),
                                onClick = {
                                    if (tariffMaint) {
                                        onShowStatusMessage(state.featureMaintenanceMessage("call_tariffs", "Call Tariffs"))
                                    } else {
                                        onOpenCallTariffs(state.dialedNumber)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Authentic Google Phone / Pixel Dialpad Surface Sheet
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val rows = remember {
                    listOf(
                        listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                        listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                        listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                        listOf("*" to "", "0" to "+", "#" to "")
                    )
                }

                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { (digit, sub) ->
                                PixelDialKey(
                                    digit = digit,
                                    subLabel = sub,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDigitPress(digit)
                                    },
                                    onLongClick = if (digit == "0") {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDigitPress("+")
                                        }
                                    } else null
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Pixel Bottom Call Row: Channel Pill + Green Call Pill + Backspace
                Row(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // SIM / Channel Selector Pill
                    if (showQuickActions) {
                        Surface(
                            modifier = Modifier
                                .height(52.dp)
                                .widthIn(min = 84.dp, max = 108.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (quickActionsMaint) {
                                        onShowStatusMessage(
                                            state.featureMaintenanceMessage("dialpad_quick_actions", "Channel Selector")
                                        )
                                    } else {
                                        onForceChannelPicker()
                                    }
                                }
                                .testTag("channel_mode_button"),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapCalls,
                                    contentDescription = "Select channel",
                                    tint = if (quickActionsMaint) AmberSim2 else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = channelLabel(state.defaultChannel, state.simSlots),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(54.dp))
                    }

                    // Google Phone Green Call Pill
                    Surface(
                        modifier = Modifier
                            .height(58.dp)
                            .width(120.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCallClick()
                            }
                            .testTag("call_button"),
                        shape = CircleShape,
                        color = EmeraldCall,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Call",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Backspace Icon Button
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBackspace()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClearNumber()
                                }
                            )
                            .testTag("backspace_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Backspace",
                            tint = if (state.dialedNumber.isNotEmpty())
                                MaterialTheme.colorScheme.onSurface
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SipStatusPixelPill(
    state: DialerUiState,
    onRefreshBalance: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val dotColor = when {
        !state.networkOnline -> CrimsonAlert
        state.sipRegistered -> EmeraldCall
        state.isSipConnecting -> AmberSim2
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onOpenSettings)
            .testTag("sip_balance_card"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                val defaultTitle = if (state.sipUsername.isNotBlank() && state.sipServer.isNotBlank())
                    "${state.sipUsername}@${state.sipServer}"
                else
                    "SIP Account Offline"
                val title = state.featureTitle("dialpad_balance_bar", defaultTitle)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val defaultSub = when {
                    !state.networkOnline -> state.networkOfflineReason.ifBlank { "Offline • No internet connection" }
                    state.sipRegistered -> "Online • ${state.sipTransport}"
                    state.sipUsername.isBlank() -> "Tap to configure SIP"
                    else -> state.sipStatusText
                }
                val sub = state.featureSubtitle("dialpad_balance_bar", defaultSub)
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!state.networkOnline) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val cleanBal = state.balanceText.trim().takeUnless { it.equals("Active", ignoreCase = true) }.orEmpty()
            val balDisplay = when {
                state.isBalanceSyncing -> "Syncing..."
                cleanBal.isNotBlank() -> "$cleanBal ${state.balanceCurrency}".trim()
                state.balanceError != null -> "Check Bal"
                else -> "Balance"
            }

            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onRefreshBalance)
                    .testTag("refresh_balance_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = balDisplay,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh balance",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallActionPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PixelDialKey(
    digit: String,
    subLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "key_scale"
    )

    Surface(
        modifier = modifier
            .height(58.dp)
            .scale(scale)
            .clip(RoundedCornerShape(30.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("dial_key_$digit"),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 27.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subLabel.isNotEmpty()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChannelChipSmall(channel: String, simSlots: List<SimDisplayInfo> = emptyList()) {
    val (label, color) = when {
        channel.contains("SIM1", ignoreCase = true) || channel.contains("SIM 1", ignoreCase = true) ->
            (simSlots.getOrNull(0)?.displayTitle ?: "SIM 1") to CobaltPrimary
        channel.contains("SIM2", ignoreCase = true) || channel.contains("SIM 2", ignoreCase = true) ->
            (simSlots.getOrNull(1)?.displayTitle ?: "SIM 2") to AmberSim2
        channel.contains("P2P", ignoreCase = true) ->
            "Free P2P" to EmeraldCall
        else ->
            "SIP" to CyanSip
    }
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

fun channelLabel(code: String, simSlots: List<SimDisplayInfo> = emptyList()): String = when (code) {
    IPDialFeatureStore.CHANNEL_SIM1 -> simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
    IPDialFeatureStore.CHANNEL_SIM2 -> simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"
    IPDialFeatureStore.CHANNEL_SIP_P2P -> "Free P2P"
    IPDialFeatureStore.CHANNEL_SIP -> "SIP"
    else -> "Ask"
}
