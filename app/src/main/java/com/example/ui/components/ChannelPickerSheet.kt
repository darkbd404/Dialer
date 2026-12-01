package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.IPDialFeatureStore
import com.example.SimDisplayInfo
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelPickerSheet(
    targetNumber: String,
    simSlots: List<SimDisplayInfo>,
    rememberedChannel: String,
    sipRegistered: Boolean,
    sipServer: String,
    balanceText: String,
    balanceCurrency: String,
    onSelectChannel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Choose Calling Channel",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = targetNumber,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            val sim1 = simSlots.getOrNull(0) ?: SimDisplayInfo(0, "SIM 1", "Ready", false)
            val sim2 = simSlots.getOrNull(1) ?: SimDisplayInfo(1, "SIM 2", "Ready", false)

            ChannelOptionCard(
                title = "SIM 1 Slot",
                subtitle = "${sim1.carrier} • Cellular Voice",
                badgeText = if (rememberedChannel == IPDialFeatureStore.CHANNEL_SIM1) "Last Used" else null,
                accentColor = CobaltPrimary,
                icon = Icons.Rounded.SimCard,
                testTag = "channel_sim1_button",
                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIM1) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            ChannelOptionCard(
                title = "SIM 2 Slot",
                subtitle = "${sim2.carrier} • Cellular Voice",
                badgeText = if (rememberedChannel == IPDialFeatureStore.CHANNEL_SIM2) "Last Used" else null,
                accentColor = AmberSim2,
                icon = Icons.Rounded.SimCard,
                testTag = "channel_sim2_button",
                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIM2) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            val sipSubtitle = when {
                sipRegistered && balanceText.isNotBlank() ->
                    "Online ($sipServer) • Bal: $balanceText $balanceCurrency".trim()
                sipRegistered ->
                    "Online ($sipServer) • VoIP HD"
                sipServer.isNotBlank() ->
                    "Offline ($sipServer) • Tap to configure"
                else ->
                    "Not configured • Tap to set up SIP"
            }

            ChannelOptionCard(
                title = "SIP / VoIP Call",
                subtitle = sipSubtitle,
                badgeText = when {
                    rememberedChannel == IPDialFeatureStore.CHANNEL_SIP -> "Last Used"
                    sipRegistered -> "Online"
                    else -> "Offline"
                },
                accentColor = if (sipRegistered) EmeraldCall else CyanSip,
                icon = Icons.Rounded.Public,
                testTag = "channel_sip_button",
                onClick = { onSelectChannel(IPDialFeatureStore.CHANNEL_SIP) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun ChannelOptionCard(
    title: String,
    subtitle: String,
    badgeText: String?,
    accentColor: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Icon(
                imageVector = Icons.Rounded.PhoneInTalk,
                contentDescription = "Dial",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
