package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.AccountStatementEntry
import com.example.BlacklistEntry
import com.example.DialerUiState
import com.example.IPDialBalanceManager
import com.example.IPDialChatManager
import com.example.IPDialFeatureStore
import com.example.LiveChatMessage
import com.example.formatTimestampShort
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SipProfileSheet(
    state: DialerUiState,
    onCopyUri: (String) -> Unit,
    onRefreshBalance: () -> Unit,
    onOpenSipEditor: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sipUri = if (state.sipUsername.isNotBlank() && state.sipServer.isNotBlank()) {
        "sip:${state.sipUsername}@${state.sipServer}:${state.sipPort.ifBlank { "5060" }}"
    } else {
        "Not configured"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SIP Profile", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Live VoIP account identity & registration info",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onOpenSipEditor,
                    shape = CircleShape,
                    modifier = Modifier.testTag("sip_profile_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }
            }

            // Hero SIP Identity Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                if (state.sipRegistered) EmeraldCall else GoogleBlue,
                                if (state.sipRegistered) CyanSip else IndigoAccent
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (state.sipRegistered) "ONLINE • ${state.sipTransport}" else state.sipStatusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (state.sipUsername.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onRefreshBalance() }
                                    .testTag("sip_profile_sync_balance")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Refresh balance",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (state.isBalanceSyncing) "Syncing..." else "Sync Bal",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = state.sipAccountName.ifBlank {
                            state.sipUsername.ifBlank { "No Active SIP Account" }
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )

                    Text(
                        text = sipUri,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.9f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "LIVE BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = if (state.balanceText.isNotBlank()) {
                                    "${state.balanceText} ${state.balanceCurrency}".trim()
                                } else {
                                    "Tap Sync Bal"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        if (state.sipUsername.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onCopyUri(sipUri) }
                                    .testTag("sip_profile_copy_uri")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy SIP URI",
                                        tint = GoogleBlue,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Copy URI",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = GoogleBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Key Parameters Grid
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileDetailRow("Username", state.sipUsername.ifBlank { "-" })
                    ProfileDetailRow("Domain / Host", state.sipServer.ifBlank { "-" })
                    ProfileDetailRow("Port / Transport", "${state.sipPort.ifBlank { "5060" }} • ${state.sipTransport}")
                    ProfileDetailRow("Network", state.networkInfo.ifBlank { if (state.networkOnline) "Connected" else "Offline" })
                    ProfileDetailRow("Call Stats", "Connected: ${state.totalConnectedCalls} • Failed: ${state.totalFailedCalls}")
                    if (state.balanceLastSyncTime > 0L) {
                        ProfileDetailRow("Balance Synced", formatTimestampShort(state.balanceLastSyncTime))
                    }
                }
            }

            if (state.sipAccounts.size > 1) {
                Text(
                    text = "SAVED SIP ACCOUNTS (${state.sipAccounts.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                state.sipAccounts.forEach { acct ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSwitchAccount(acct.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (acct.isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (acct.isActive) EmeraldCall else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acct.displayName.ifBlank { acct.username },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${acct.username}@${acct.domain}:${acct.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (acct.balance.isNotBlank()) {
                                Text(
                                    text = "${acct.balance} ${acct.currency}".trim(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldCall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SipRechargeSheet(
    state: DialerUiState,
    onRefreshBalance: () -> Unit,
    onOpenExternalPortal: (String) -> Unit,
    onSubmitVoucherPin: (String) -> Unit,
    onClearResult: () -> Unit,
    onOpenHistory: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0: SIP Portal, 1: Voucher PIN
    var voucherPin by remember { mutableStateOf("") }
    var pageLoadingProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            onClearResult()
            try { webViewRef?.destroy() } catch (_: Exception) {}
            webViewRef = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("SIP Balance Recharge", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (state.sipUsername.isNotBlank()) {
                            "${state.sipUsername}@${state.sipServer}"
                        } else {
                            "SIP server billing portal"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onRefreshBalance,
                    shape = CircleShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("recharge_sync_balance_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isBalanceSyncing) "Syncing" else "Sync Bal")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldCall.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE SIP BALANCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldCall
                    )
                    Text(
                        text = if (state.balanceText.isNotBlank()) {
                            "${state.balanceText} ${state.balanceCurrency}".trim()
                        } else {
                            "Tap Sync Bal"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldCall
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("SIP Portal (#recharge)") },
                    leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("recharge_tab_portal")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Voucher PIN") },
                    leadingIcon = { Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("recharge_tab_voucher")
                )
                if (onOpenHistory != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    AssistChip(
                        onClick = onOpenHistory,
                        label = { Text("History") },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("recharge_open_history_button")
                    )
                }
            }

            if (selectedTab == 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EmeraldCall,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.sipRechargeUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { webViewRef?.reload() },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload portal", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { onOpenExternalPortal(state.sipRechargeUrl) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("recharge_open_browser_button")
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (pageLoadingProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageLoadingProgress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        pageLoadingProgress = newProgress
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        return false
                                    }
                                }
                                loadUrl(state.sipRechargeUrl)
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            if (wv.url.isNullOrBlank()) {
                                wv.loadUrl(state.sipRechargeUrl)
                            }
                        }
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Redeem SIP Server Voucher PIN",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Submit your SIP recharge card PIN directly to your active server (${state.sipServer.ifBlank { "sip.amarip.net" }}). Live balance updates right after approval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = voucherPin,
                            onValueChange = { voucherPin = it },
                            label = { Text("Voucher PIN / Recharge Code") },
                            placeholder = { Text("Enter SIP voucher PIN") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sip_voucher_pin_input")
                        )
                        if (state.sipRechargeResultMessage.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = state.sipRechargeResultMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { selectedTab = 0 },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Use Portal")
                            }
                            Button(
                                onClick = { onSubmitVoucherPin(voucherPin) },
                                enabled = !state.isSipRecharging && voucherPin.trim().isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("submit_sip_voucher_button")
                            ) {
                                if (state.isSipRecharging) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Text("Redeem PIN")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BalanceApiTesterDialog(
    state: DialerUiState,
    onTestApi: (customUrl: String, token: String) -> Unit,
    onSaveApi: (customUrl: String, token: String) -> Unit,
    onSavePersonalKey: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var personalKeyInput by remember(state.userPersonalApiKey) {
        mutableStateOf(state.userPersonalApiKey)
    }
    var includeSipCredsInUrl by remember { mutableStateOf(false) }

    val effectiveKey = remember(state.userPersonalApiKey, state.sipApiAppKey) {
        state.userPersonalApiKey.trim().ifBlank { state.sipApiAppKey.trim() }
    }
    val keySourceLabel = when {
        state.userPersonalApiKey.isNotBlank() -> "Personal Key"
        state.sipApiAppKey.isNotBlank() -> "Admin Synced Key"
        else -> "None"
    }
    val maskedKey = remember(effectiveKey) {
        if (effectiveKey.isBlank()) "Not configured" else IPDialBalanceManager.maskApiKey(effectiveKey)
    }
    val normalizedMode = state.sipApiAccessMode.trim().lowercase()
    val isLocked = !state.sipApiEnabled || normalizedMode == "locked"
    val isMaintenance = !isLocked && (state.sipApiMaintenance || normalizedMode == "maintenance")
    val isPublicFree = !isLocked && !isMaintenance && normalizedMode == "public_free"
    val isPublicLimit = !isLocked && !isMaintenance && normalizedMode == "public_limit"
    val isNoKeyMode = isPublicFree || isPublicLimit

    val accessGateBlock = remember(
        state.sipApiEnabled,
        state.sipApiAccessMode,
        effectiveKey,
        state.sipApiMaintenance,
        state.sipApiMaintenanceMsg
    ) {
        IPDialBalanceManager.checkManagedAccessGate(
            state.sipApiEnabled,
            state.sipApiAccessMode,
            effectiveKey,
            state.sipApiMaintenance,
            state.sipApiMaintenanceMsg
        )
    }
    val isAuthorized = accessGateBlock.isNullOrBlank()

    val (modeLabel, modeColor) = when {
        isLocked -> "Authorities Unavailable" to CrimsonAlert
        isMaintenance -> "Maintenance" to AmberSim2
        isPublicFree -> "Public Free" to EmeraldCall
        isPublicLimit -> {
            val quotaTag = if (state.sipApiGlobalLimit > 0) {
                " (${state.sipApiGlobalUsed}/${state.sipApiGlobalLimit})"
            } else {
                ""
            }
            "Public • Limited$quotaTag" to CyanSip
        }
        effectiveKey.isNotBlank() -> "Protected • Key & Limit" to GoogleBlue
        else -> "Authorities Unavailable" to CrimsonAlert
    }

    val shareableUrl = remember(
        state.sipApiShowUrl,
        state.sipApiAccessMode,
        state.balanceApiTemplate,
        state.sipServer,
        state.sipUsername,
        state.sipPort,
        effectiveKey,
        includeSipCredsInUrl
    ) {
        if (state.sipApiShowUrl) {
            IPDialBalanceManager.buildShareableApiUrl(context, includeSipCredsInUrl)
        } else {
            ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("balance_api_gateway_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = modeColor
                )
                Text("Balance API Gateway")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Balance + Access Mode Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = modeColor.copy(alpha = 0.1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "APP SIP BALANCE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = modeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = modeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = if (state.balanceText.isNotBlank()) {
                                "${state.balanceText} ${state.balanceCurrency}".trim()
                            } else {
                                when {
                                    isAuthorized -> "Tap Check Live Balance below"
                                    isMaintenance -> "API Under Maintenance"
                                    else -> "Authorities Unavailable"
                                }
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = if (state.balanceText.isNotBlank()) EmeraldCall else MaterialTheme.colorScheme.onSurface
                        )
                        if (state.sipUsername.isNotBlank() && state.sipServer.isNotBlank()) {
                            Text(
                                text = "Account: ${state.sipUsername}@${state.sipServer}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isLocked && !isPublicFree && state.sipApiGlobalLimit > 0) {
                            val used = state.sipApiGlobalUsed.coerceAtLeast(0)
                            val limit = state.sipApiGlobalLimit.coerceAtLeast(1)
                            val progress = (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                            val remaining = (limit - used).coerceAtLeast(0)
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Global Quota: $used / $limit",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$remaining left",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (remaining == 0) CrimsonAlert else modeColor
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = if (remaining == 0) CrimsonAlert else modeColor,
                                trackColor = modeColor.copy(alpha = 0.16f)
                            )
                        }
                    }
                }

                // Gateway endpoint visibility (shown ONLY when Admin turns ON sip_api_show_url)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (state.sipApiShowUrl) Icons.Rounded.Public else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (state.sipApiShowUrl) EmeraldCall else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (state.sipApiShowUrl) {
                                    "Third-Party API URL (Enabled by Admin)"
                                } else {
                                    "Endpoint: Protected Admin Gateway (Hidden by Admin)"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (state.sipApiShowUrl && shareableUrl.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = shareableUrl,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                        .testTag("shareable_balance_api_url_text")
                                )
                            }
                            if (state.sipUsername.isNotBlank() && state.sipServer.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { includeSipCredsInUrl = !includeSipCredsInUrl }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = includeSipCredsInUrl,
                                        onCheckedChange = { includeSipCredsInUrl = it },
                                        modifier = Modifier.testTag("include_sip_creds_checkbox")
                                    )
                                    Text(
                                        text = "Include active SIP credentials in URL",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                        as? android.content.ClipboardManager
                                    cm?.setPrimaryClip(
                                        android.content.ClipData.newPlainText("Salam Caller Balance API URL", shareableUrl)
                                    )
                                    android.widget.Toast.makeText(
                                        context,
                                        "API URL copied for third-party use",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("copy_balance_api_url_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy API URL")
                            }
                        }

                        if (!isNoKeyMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Active Key: $maskedKey",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = keySourceLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Text(
                            text = when {
                                isPublicFree ->
                                    "Public Free Unlimited mode — no API key or quota limit required. Regular in-app balance stays active everywhere."
                                isPublicLimit ->
                                    "Public Limited mode — no API key needed (1 check = 1 global quota count). Regular in-app balance stays active everywhere."
                                isMaintenance ->
                                    "API to Balance Check is temporarily paused for maintenance. Regular in-app SIP balance remains active."
                                isLocked ->
                                    "API to Balance Check is locked by Admin. Regular in-app SIP balance remains active everywhere."
                                else ->
                                    "Protected Key & Limit mode applies only to API to Balance Check. Normal in-app SIP balance remains active everywhere."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Optional personal API key override (hidden in public_free and public_limit modes)
                if (!isNoKeyMode && !isLocked && !isMaintenance) {
                    OutlinedTextField(
                        value = personalKeyInput,
                        onValueChange = { personalKeyInput = it },
                        label = { Text("Personal API Key (Optional)") },
                        placeholder = { Text("Enter admin-issued key if separate") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            if (personalKeyInput.isNotEmpty()) {
                                IconButton(onClick = {
                                    personalKeyInput = ""
                                    onSavePersonalKey("")
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear personal key")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personal_api_key_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSavePersonalKey(personalKeyInput.trim()) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("save_personal_api_key_button")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Key")
                        }
                        if (state.userPersonalApiKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    personalKeyInput = ""
                                    onSavePersonalKey("")
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("clear_personal_api_key_button")
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }

                if (!isAuthorized && !state.isTestingBalanceApi) {
                    val bannerBg = if (isMaintenance) AmberSim2.copy(alpha = 0.16f) else MaterialTheme.colorScheme.errorContainer
                    val bannerFg = if (isMaintenance) AmberSim2 else MaterialTheme.colorScheme.onErrorContainer
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bannerBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isMaintenance) Icons.Rounded.Build else Icons.Rounded.GppBad,
                                contentDescription = null,
                                tint = bannerFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = accessGateBlock.orEmpty().ifBlank {
                                    "Authorities Unavailable — Access controlled by Administrator."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isMaintenance) MaterialTheme.colorScheme.onSurface else bannerFg
                            )
                        }
                    }
                }

                if (state.isTestingBalanceApi) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Checking gateway (1 request)...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (state.balanceApiTestResult.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = state.balanceApiTestResult,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (!isNoKeyMode && personalKeyInput.trim() != state.userPersonalApiKey.trim()) {
                            onSavePersonalKey(personalKeyInput.trim())
                        }
                        onTestApi("", "")
                    },
                    enabled = !state.isTestingBalanceApi,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("check_balance_api_button")
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check Live Balance")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlacklistSheet(
    blacklist: List<BlacklistEntry>,
    onAdd: (number: String, label: String) -> Unit,
    onToggle: (number: String, enabled: Boolean) -> Unit,
    onRemove: (number: String) -> Unit,
    onDismiss: () -> Unit
) {
    var numberInput by remember { mutableStateOf("") }
    var labelInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Call Blacklist", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Automatically block incoming and outgoing calls for listed numbers",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = numberInput,
                        onValueChange = { numberInput = it },
                        label = { Text("Phone or SIP Number") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blacklist_number_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it },
                            label = { Text("Reason / Name (Optional)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("blacklist_label_input")
                        )
                        Button(
                            onClick = {
                                if (numberInput.trim().isNotEmpty()) {
                                    onAdd(numberInput, labelInput)
                                    numberInput = ""
                                    labelInput = ""
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("add_blacklist_button")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Block")
                        }
                    }
                }
            }

            if (blacklist.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = EmeraldCall,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("No Blocked Numbers", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Add spam or unwanted numbers above to block calls instantly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(blacklist, key = { it.number }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = if (entry.enabled) CrimsonAlert else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.number,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = entry.label.ifBlank { "Blocked ${formatTimestampShort(entry.createdAt)}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = entry.enabled,
                                    onCheckedChange = { onToggle(entry.number, it) }
                                )
                                IconButton(
                                    onClick = { onRemove(entry.number) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove from blacklist",
                                        tint = CrimsonAlert
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CallForwardingDialog(
    enabled: Boolean,
    mode: String,
    target: String,
    channel: String,
    sim1Title: String,
    sim2Title: String,
    onSave: (enabled: Boolean, mode: String, target: String, channel: String) -> Unit,
    onDismiss: () -> Unit
) {
    var cfEnabled by remember(enabled) { mutableStateOf(enabled) }
    var cfMode by remember(mode) { mutableStateOf(mode.ifBlank { "always" }) }
    var cfTarget by remember(target) { mutableStateOf(target) }
    var cfChannel by remember(channel) { mutableStateOf(channel.ifBlank { IPDialFeatureStore.CHANNEL_SIP }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Call Forwarding") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { cfEnabled = !cfEnabled }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Call Forwarding",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Auto-redirect incoming SIP calls",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = cfEnabled,
                            onCheckedChange = { cfEnabled = it },
                            modifier = Modifier.testTag("call_forwarding_switch")
                        )
                    }
                }

                Text("Forwarding Rule", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cfMode == "always",
                        onClick = { cfMode = "always" },
                        label = { Text("Always Forward") }
                    )
                    FilterChip(
                        selected = cfMode == "busy",
                        onClick = { cfMode = "busy" },
                        label = { Text("When Busy / Missed") }
                    )
                }

                OutlinedTextField(
                    value = cfTarget,
                    onValueChange = { cfTarget = it },
                    label = { Text("Forward To Number or SIP ID") },
                    placeholder = { Text("e.g. 017XXXXXXXX or sip user") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("call_forwarding_target_input")
                )

                Text("Forwarding Outbound Line", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        IPDialFeatureStore.CHANNEL_SIP to "SIP / VoIP",
                        IPDialFeatureStore.CHANNEL_SIM1 to sim1Title,
                        IPDialFeatureStore.CHANNEL_SIM2 to sim2Title
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = cfChannel == code,
                            onClick = { cfChannel = code },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(cfEnabled, cfMode, cfTarget, cfChannel)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_call_forwarding_button")
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountStatementSheet(
    entries: List<AccountStatementEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val filters = listOf("ALL", "RECHARGE", "TRANSFER", "SIP_CALL", "BLOCKED", "FORWARD")
    var selectedFilter by remember { mutableStateOf("ALL") }
    val filtered = remember(entries, selectedFilter) {
        if (selectedFilter == "ALL") entries
        else entries.filter { it.type.equals(selectedFilter, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Account Statement", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${entries.size} recorded SIP & wallet events",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entries.isNotEmpty()) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("clear_statement_button")
                    ) {
                        Text("Clear All", color = CrimsonAlert)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filters.forEach { f ->
                    FilterChip(
                        selected = selectedFilter == f,
                        onClick = { selectedFilter = f },
                        label = { Text(f.replace('_', ' ')) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("No Statement Activity Yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Recharges, balance transfers, SIP calls, and forwarding events appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val (icon, tint) = when (item.type.uppercase()) {
                            "RECHARGE" -> Icons.Rounded.AddCard to EmeraldCall
                            "TRANSFER" -> Icons.Rounded.CurrencyExchange to AmberSim2
                            "BLOCKED" -> Icons.Rounded.Block to CrimsonAlert
                            "FORWARD" -> Icons.Rounded.PhoneForwarded to CyanSip
                            else -> Icons.Rounded.PhoneInTalk to GoogleBlue
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        if (item.peer.isNotBlank()) append(item.peer)
                                        if (item.note.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(item.note)
                                        }
                                        if (isNotEmpty()) append(" • ")
                                        append(formatTimestampShort(item.timestamp))
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    if (item.amount.isNotBlank()) {
                                        Text(
                                            text = "${item.amount} ${item.currency}".trim(),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = if (item.amount.startsWith("+")) EmeraldCall
                                            else if (item.amount.startsWith("-")) CrimsonAlert
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = item.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DynamicToolNoticeDialog(
    title: String,
    body: String,
    isMaintenance: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (isMaintenance) Icons.Rounded.Build else Icons.Rounded.Info,
                contentDescription = null,
                tint = if (isMaintenance) AmberSim2 else GoogleBlue
            )
        },
        title = { Text(title) },
        text = {
            Text(
                text = body.ifBlank {
                    if (isMaintenance) "This service is temporarily under maintenance. Please check back soon."
                    else "Service information"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Button(
                    onClick = {
                        onAction()
                        onDismiss()
                    }
                ) {
                    Text(actionLabel)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = if (!actionLabel.isNullOrBlank() && onAction != null) {
            {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        } else null
    )
}

fun resolveDynamicIcon(name: String): ImageVector {
    return when (name.trim().lowercase()) {
        "globe", "web", "sip" -> Icons.Rounded.Public
        "phone", "call" -> Icons.Rounded.Call
        "wallet", "balance", "money" -> Icons.Rounded.AccountBalanceWallet
        "card", "recharge" -> Icons.Rounded.AddCard
        "shield", "security", "block" -> Icons.Rounded.Security
        "settings", "gear", "tools" -> Icons.Rounded.Build
        "info", "notice" -> Icons.Rounded.Info
        "bell", "alert" -> Icons.Rounded.Notifications
        "download", "update" -> Icons.Rounded.SystemUpdate
        "link", "url" -> Icons.Rounded.Link
        "statement", "receipt" -> Icons.Rounded.ReceiptLong
        "forward" -> Icons.Rounded.PhoneForwarded
        else -> Icons.Rounded.AutoAwesome
    }
}

fun parseDynamicColorHex(hex: String, fallback: Color = GoogleBlue): Color {
    val clean = hex.trim().removePrefix("#")
    return try {
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveChatAdminSheet(
    state: DialerUiState,
    onStartPolling: () -> Unit,
    onStopPolling: () -> Unit,
    onRefreshChat: () -> Unit,
    onClearChatError: () -> Unit,
    onSendMessage: (text: String, attachmentUri: Uri?, onResult: (Boolean) -> Unit) -> Unit,
    onOpenAttachment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var messageInput by remember { mutableStateOf("") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFileName by remember { mutableStateOf("") }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingFileName = IPDialChatManager.resolveDisplayName(context.contentResolver, uri)
            onClearChatError()
        }
    }

    LaunchedEffect(Unit) {
        onStartPolling()
    }
    DisposableEffect(Unit) {
        onDispose {
            onStopPolling()
        }
    }

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 660.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            // Top Messenger Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(GoogleBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SupportAgent,
                        contentDescription = null,
                        tint = GoogleBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Live Chat with Admin",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Surface(
                            shape = CircleShape,
                            color = EmeraldCall.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Private 1-on-1",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldCall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (state.sipUsername.isNotBlank()) {
                            "Private thread • ${state.sipUsername}@${state.sipServer}"
                        } else {
                            "Encrypted direct device-to-admin channel"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefreshChat,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh messages",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close chat"
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            // Isolated Conversation Stream
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.isChatLoading && state.chatMessages.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.chatMessages.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(GoogleBlue.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = GoogleBlue,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Start a Private Support Chat",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Send messages, screenshots, PDFs, or documents directly to Admin. Only your device and Admin can see this conversation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(state.chatMessages, key = { it.id }) { msg ->
                                ChatMessageBubbleItem(
                                    msg = msg,
                                    onOpenAttachment = onOpenAttachment
                                )
                            }
                        }
                    }
                }
            }

            if (state.chatErrorMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CrimsonAlert.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.chatErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearChatError,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Selected Document Preview
            if (pendingUri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoogleBlue.copy(alpha = 0.1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AttachFile,
                            contentDescription = null,
                            tint = GoogleBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pendingFileName.ifBlank { "Selected document" },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                pendingUri = null
                                pendingFileName = ""
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove attachment",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Composer Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { documentPicker.launch(arrayOf("*/*")) },
                    enabled = !state.isChatSending,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_attach_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Attach file or document"
                    )
                }

                OutlinedTextField(
                    value = messageInput,
                    onValueChange = {
                        messageInput = it
                        if (state.chatErrorMessage.isNotBlank()) onClearChatError()
                    },
                    placeholder = { Text("Write message or attach file...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                FilledIconButton(
                    onClick = {
                        val txt = messageInput
                        val uri = pendingUri
                        if (txt.trim().isNotEmpty() || uri != null) {
                            onSendMessage(txt, uri) { success ->
                                if (success) {
                                    messageInput = ""
                                    pendingUri = null
                                    pendingFileName = ""
                                }
                            }
                        }
                    },
                    enabled = !state.isChatSending && (messageInput.trim().isNotEmpty() || pendingUri != null),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    if (state.isChatSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubbleItem(
    msg: LiveChatMessage,
    onOpenAttachment: (String) -> Unit
) {
    val isUser = !msg.senderRole.equals("admin", ignoreCase = true)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) GoogleBlue else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isUser) "You" else msg.senderLabel.ifBlank { "Admin Support" },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isUser) Color.White.copy(alpha = 0.85f) else EmeraldCall
                )

                if (msg.messageText.isNotBlank()) {
                    Text(
                        text = msg.messageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }

                if (msg.hasFile && msg.fileUrl.isNotBlank()) {
                    val mimeLower = msg.fileMime.lowercase()
                    val fileIcon = when {
                        mimeLower.startsWith("image/") -> Icons.Rounded.Image
                        mimeLower.contains("pdf") -> Icons.Rounded.PictureAsPdf
                        else -> Icons.Rounded.Description
                    }
                    val sizeText = when {
                        msg.fileSize >= 1024L * 1024L -> String.format("%.1f MB", msg.fileSize / (1024f * 1024f))
                        msg.fileSize >= 1024L -> "${(msg.fileSize / 1024L)} KB"
                        msg.fileSize > 0L -> "${msg.fileSize} B"
                        else -> "Document"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isUser) Color.White.copy(alpha = 0.18f) else GoogleBlue.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenAttachment(msg.fileUrl) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = fileIcon,
                                contentDescription = "Open attachment",
                                tint = if (isUser) Color.White else GoogleBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.fileName.ifBlank { "Attachment" },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$sizeText • Tap to view/download",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (isUser) Color.White else GoogleBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Text(
                    text = formatTimestampShort(msg.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
