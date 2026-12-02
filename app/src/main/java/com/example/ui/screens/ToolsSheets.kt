package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.AccountStatementEntry
import com.example.BlacklistEntry
import com.example.DialerUiState
import com.example.IPDialFeatureStore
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

@Composable
fun BalanceRechargeDialog(
    state: DialerUiState,
    onRecharge: (method: String, voucherOrRef: String, amount: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val methods = listOf("Voucher PIN", "bKash / Nagad", "Card / Top-Up")
    var selectedMethod by remember { mutableStateOf(methods.first()) }
    var refInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SIP Balance Recharge") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldCall.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.sipUsername.ifBlank { "No SIP Account" },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.balanceText.isNotBlank()) "${state.balanceText} ${state.balanceCurrency}".trim() else "Balance N/A",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldCall
                        )
                    }
                }

                Text(
                    text = "Recharge Method",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    methods.forEach { m ->
                        FilterChip(
                            selected = selectedMethod == m,
                            onClick = { selectedMethod = m },
                            label = { Text(m) }
                        )
                    }
                }

                OutlinedTextField(
                    value = refInput,
                    onValueChange = { refInput = it },
                    label = {
                        Text(
                            if (selectedMethod == "Voucher PIN") "Voucher PIN / Card Code"
                            else "Transaction ID / Reference"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recharge_ref_input")
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount (${state.balanceCurrency.ifBlank { "Credit" }})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recharge_amount_input")
                )

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recharge_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRecharge(selectedMethod, refInput, amountInput, noteInput)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_balance_recharge_button")
            ) {
                Text("Recharge Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BalanceApiTesterDialog(
    state: DialerUiState,
    onTestApi: (customUrl: String, token: String) -> Unit,
    onSaveApi: (customUrl: String, token: String) -> Unit,
    onDismiss: () -> Unit
) {
    var apiUrlInput by remember(state.balanceApiUrl, state.balanceApiTemplate) {
        mutableStateOf(state.balanceApiUrl.ifBlank { state.balanceApiTemplate })
    }
    var tokenInput by remember(state.balanceApiToken) {
        mutableStateOf(state.balanceApiToken)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("API to Balance Show") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GoogleBlue.copy(alpha = 0.1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "LIVE SIP BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoogleBlue
                        )
                        Text(
                            text = if (state.balanceText.isNotBlank()) {
                                "${state.balanceText} ${state.balanceCurrency}".trim()
                            } else {
                                "Tap Test API below to fetch live balance"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.balanceText.isNotBlank()) EmeraldCall else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Placeholders: {domain} {user} {port} {pass}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = apiUrlInput,
                    onValueChange = { apiUrlInput = it },
                    label = { Text("Balance API Endpoint URL") },
                    placeholder = { Text(state.balanceApiTemplate) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("balance_api_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { apiUrlInput = state.balanceApiTemplate },
                        label = { Text("Use Default API") },
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    if (state.sipServer.isNotBlank() && state.sipUsername.isNotBlank()) {
                        AssistChip(
                            onClick = {
                                val resolved = state.balanceApiTemplate
                                    .replace("{domain}", state.sipServer)
                                    .replace("{user}", state.sipUsername)
                                    .replace("{port}", state.sipPort.ifBlank { "5060" })
                                    .replace("{pass}", state.sipPassword)
                                apiUrlInput = resolved
                            },
                            label = { Text("Fill SIP Params") },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Bearer Token (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("balance_api_token_input")
                )

                if (state.isTestingBalanceApi) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Checking live SIP balance API...", style = MaterialTheme.typography.bodySmall)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onTestApi(apiUrlInput, tokenInput) },
                        enabled = !state.isTestingBalanceApi,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_balance_api_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test API")
                    }
                    Button(
                        onClick = {
                            onSaveApi(apiUrlInput, tokenInput)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_balance_api_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save")
                    }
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
