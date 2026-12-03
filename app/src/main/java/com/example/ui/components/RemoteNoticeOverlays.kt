package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.DialerUiState
import com.example.ui.theme.AmberSim2
import com.example.ui.theme.EmeraldCall
import com.example.ui.theme.GoogleBlue
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun rememberLiveEpochMillis(): Long {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    return nowMs
}

@Composable
private fun AnimatedStatusOrb(
    icon: ImageVector,
    accentColor: Color,
    size: Dp = 96.dp,
    spinIcon: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "status_orb")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val bobOffset by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob_offset"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.12f))
        )

        Canvas(
            modifier = Modifier
                .size(size * 0.86f)
                .rotate(orbitAngle)
        ) {
            drawArc(
                color = accentColor.copy(alpha = 0.65f),
                startAngle = 0f,
                sweepAngle = 115f,
                useCenter = false,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor.copy(alpha = 0.28f),
                startAngle = 180f,
                sweepAngle = 95f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Box(
            modifier = Modifier
                .size(size * 0.68f)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .size(size * 0.36f)
                    .then(
                        if (spinIcon) Modifier.rotate(orbitAngle * 0.6f)
                        else Modifier.offset(y = bobOffset.dp)
                    )
            )
        }
    }
}

@Composable
private fun LiveClockAndCountdownCard(
    untilTimestampSec: Long,
    accentColor: Color,
    etaLabel: String,
    countdownTitle: String
) {
    val nowMs = rememberLiveEpochMillis()
    val nowSec = nowMs / 1000L
    val dateStr = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date(nowMs))
    }
    val timeStr = remember(nowSec) {
        SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMs))
    }
    val remainingSec = (untilTimestampSec - nowSec).coerceAtLeast(0L)
    val hasActiveCountdown = untilTimestampSec > 0L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = accentColor.copy(alpha = 0.08f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$dateStr • $timeStr",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = accentColor
                )
            }

            if (hasActiveCountdown) {
                val days = remainingSec / 86_400L
                val hours = (remainingSec % 86_400L) / 3600L
                val mins = (remainingSec % 3600L) / 60L
                val secs = remainingSec % 60L

                Text(
                    text = if (remainingSec > 0L) countdownTitle else "Scheduled time reached — refreshing soon",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CountdownUnitTile(days, "DAYS", accentColor, Modifier.weight(1f))
                    CountdownUnitTile(hours, "HRS", accentColor, Modifier.weight(1f))
                    CountdownUnitTile(mins, "MIN", accentColor, Modifier.weight(1f))
                    CountdownUnitTile(secs, "SEC", accentColor, Modifier.weight(1f))
                }
            } else if (etaLabel.isNotBlank()) {
                Text(
                    text = "Estimated finish: $etaLabel",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CountdownUnitTile(
    value: Long,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedContent(
                targetState = String.format(Locale.US, "%02d", value),
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
                label = "countdown_$unit"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = accentColor
                )
            }
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RemotePushBannersColumn(
    state: DialerUiState,
    onRetryMaintenance: () -> Unit,
    onDismissMaintenanceBanner: () -> Unit,
    onUpdateNow: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenAdminNotificationLink: () -> Unit,
    onDismissAdminNotification: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visible = state.maintenanceActive && !state.maintenanceBlocking && !state.maintenanceBannerDismissed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            MaintenanceBannerCard(
                title = state.maintenanceTitle.ifBlank { "App Maintenance" },
                message = state.maintenanceMessage,
                eta = state.maintenanceEta,
                untilTs = state.maintenanceUntilTs,
                isChecking = state.isCheckingRemoteStatus,
                onRefresh = onRetryMaintenance,
                onDismiss = onDismissMaintenanceBanner
            )
        }

        AnimatedVisibility(
            visible = state.updateAvailable && !state.updateBannerDismissed && !state.maintenanceBlocking,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            UpdateBannerCard(
                versionName = state.updateVersionName,
                title = state.updateTitle.ifBlank { "New Update Available" },
                message = state.updateMessage,
                untilTs = state.updateUntilTs,
                isForce = state.updateForce,
                isDownloadingUpdate = state.isDownloadingUpdate,
                downloadStatus = state.updateDownloadStatus,
                onUpdateNow = onUpdateNow,
                onDismiss = onDismissUpdateBanner
            )
        }

        AnimatedVisibility(
            visible = state.adminNotifActive && !state.adminNotifDismissed && !state.maintenanceBlocking,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            AdminNotificationBannerCard(
                title = state.adminNotifTitle.ifBlank { "Announcement" },
                message = state.adminNotifMessage,
                hasActionUrl = state.adminNotifUrl.isNotBlank(),
                onOpenLink = onOpenAdminNotificationLink,
                onDismiss = onDismissAdminNotification
            )
        }
    }
}

@Composable
private fun AdminNotificationBannerCard(
    title: String,
    message: String,
    hasActionUrl: Boolean,
    onOpenLink: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("admin_notification_banner"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 2.dp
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
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Announcement",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hasActionUrl) {
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = onOpenLink,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Open")
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss notification",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun MaintenanceBannerCard(
    title: String,
    message: String,
    eta: String,
    untilTs: Long,
    isChecking: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val nowMs = rememberLiveEpochMillis()
    val remaining = if (untilTs > 0L) (untilTs - (nowMs / 1000L)).coerceAtLeast(0L) else 0L
    val liveCounterText = if (untilTs > 0L && remaining > 0L) {
        val h = remaining / 3600L
        val m = (remaining % 3600L) / 60L
        val s = remaining % 60L
        String.format(Locale.US, "%02d:%02d:%02d left", h, m, s)
    } else if (eta.isNotBlank()) {
        "ETA: $eta"
    } else {
        SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("maintenance_banner"),
        shape = RoundedCornerShape(20.dp),
        color = AmberSim2.copy(alpha = 0.14f),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedStatusOrb(icon = Icons.Rounded.Engineering, accentColor = AmberSim2, size = 44.dp, spinIcon = true)

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (message.isNotBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = liveCounterText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = AmberSim2
                )
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isChecking,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Check Maintenance Status",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss maintenance notice",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UpdateBannerCard(
    versionName: String,
    title: String,
    message: String,
    untilTs: Long,
    isForce: Boolean,
    isDownloadingUpdate: Boolean,
    downloadStatus: String,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val nowMs = rememberLiveEpochMillis()
    val remaining = if (untilTs > 0L) (untilTs - (nowMs / 1000L)).coerceAtLeast(0L) else 0L
    val liveText = if (untilTs > 0L && remaining > 0L) {
        val h = remaining / 3600L
        val m = (remaining % 3600L) / 60L
        val s = remaining % 60L
        String.format(Locale.US, "Update timer %02d:%02d:%02d", h, m, s)
    } else ""

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("update_banner"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedStatusOrb(icon = Icons.Rounded.SystemUpdate, accentColor = GoogleBlue, size = 44.dp, spinIcon = isDownloadingUpdate)

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (versionName.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = GoogleBlue.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "v$versionName",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoogleBlue,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val displayMsg = if (isDownloadingUpdate && downloadStatus.isNotBlank()) downloadStatus else message
                if (displayMsg.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = displayMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (liveText.isNotBlank()) {
                    Text(
                        text = liveText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = GoogleBlue
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onUpdateNow,
                enabled = !isDownloadingUpdate,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("update_banner_button")
            ) {
                Text(
                    if (isDownloadingUpdate) "Downloading..." else "Update Now",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            if (!isForce && !isDownloadingUpdate) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss update banner",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun BlockingMaintenanceScreen(
    state: DialerUiState,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("blocking_maintenance_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AmberSim2.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedStatusOrb(
                    icon = Icons.Rounded.Engineering,
                    accentColor = AmberSim2,
                    size = 108.dp,
                    spinIcon = true
                )

                Text(
                    text = state.maintenanceTitle.ifBlank { "App Under Maintenance" },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = state.maintenanceMessage.ifBlank {
                        "We are currently performing scheduled maintenance to improve Salam Caller. Please try again shortly."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                LiveClockAndCountdownCard(
                    untilTimestampSec = state.maintenanceUntilTs,
                    accentColor = AmberSim2,
                    etaLabel = state.maintenanceEta,
                    countdownTitle = "Maintenance Ends In"
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onRetry,
                    enabled = !state.isCheckingRemoteStatus,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(52.dp)
                        .widthIn(min = 190.dp)
                        .testTag("maintenance_retry_button")
                ) {
                    if (state.isCheckingRemoteStatus) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Checking...")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check Again")
                    }
                }
            }
        }
    }
}

@Composable
fun MaintenanceNoticeDialog(
    state: DialerUiState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("maintenance_dialog"),
        icon = {
            AnimatedStatusOrb(
                icon = Icons.Rounded.Engineering,
                accentColor = AmberSim2,
                size = 76.dp,
                spinIcon = true
            )
        },
        title = {
            Text(
                text = state.maintenanceTitle.ifBlank { "App Maintenance" },
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = state.maintenanceMessage.ifBlank {
                        "App maintenance work is currently running. Some services may be temporarily interrupted."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                LiveClockAndCountdownCard(
                    untilTimestampSec = state.maintenanceUntilTs,
                    accentColor = AmberSim2,
                    etaLabel = state.maintenanceEta,
                    countdownTitle = "Maintenance Countdown"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier.testTag("maintenance_dialog_ok")
            ) {
                Text("OK, Got It")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onRetry,
                enabled = !state.isCheckingRemoteStatus
            ) {
                Text(if (state.isCheckingRemoteStatus) "Checking..." else "Refresh")
            }
        }
    )
}

@Composable
fun AppUpdateDialog(
    state: DialerUiState,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (!state.updateForce && !state.isDownloadingUpdate) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !state.updateForce && !state.isDownloadingUpdate,
            dismissOnClickOutside = !state.updateForce && !state.isDownloadingUpdate
        ),
        modifier = Modifier.testTag("update_dialog"),
        icon = {
            AnimatedStatusOrb(
                icon = Icons.Rounded.SystemUpdate,
                accentColor = EmeraldCall,
                size = 78.dp,
                spinIcon = state.isDownloadingUpdate
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.updateTitle.ifBlank { "New Update Available" },
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
                if (state.updateVersionName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Version ${state.updateVersionName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = state.updateMessage.ifBlank {
                        "A new version of Salam Caller is ready. Tap Update Now to download and install inside the app."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (state.isDownloadingUpdate) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GoogleBlue.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.updateDownloadStatus.ifBlank { "Downloading update..." },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = GoogleBlue
                            )
                            if (state.updateDownloadProgress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { state.updateDownloadProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = EmeraldCall
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = EmeraldCall
                                )
                            }
                        }
                    }
                } else if (state.updateDownloadError.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.updateDownloadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                LiveClockAndCountdownCard(
                    untilTimestampSec = state.updateUntilTs,
                    accentColor = GoogleBlue,
                    etaLabel = if (state.updateVersionName.isNotBlank()) "Release v${state.updateVersionName}" else "",
                    countdownTitle = "Update Deadline / Countdown"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                enabled = !state.isDownloadingUpdate,
                shape = CircleShape,
                modifier = Modifier.testTag("update_now_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    when {
                        state.isDownloadingUpdate -> "Downloading..."
                        state.updateDownloadError.isNotBlank() -> "Retry Install"
                        else -> "Update Now"
                    }
                )
            }
        },
        dismissButton = if (!state.updateForce && !state.isDownloadingUpdate) {
            {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("update_later_button")
                ) {
                    Text("Later")
                }
            }
        } else null
    )
}
