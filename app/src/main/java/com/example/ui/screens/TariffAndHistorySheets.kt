package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor

data class BalanceTransactionItem(
    val id: Long,
    val txType: String,
    val sipUsername: String,
    val sipServer: String,
    val method: String,
    val recipientOrRef: String,
    val amount: String,
    val currency: String,
    val balanceAfter: String,
    val status: String,
    val note: String,
    val createdAtSec: Long
) {
    val isCredit: Boolean
        get() = txType.equals("recharge", ignoreCase = true) ||
            txType.equals("transfer_in", ignoreCase = true) ||
            txType.equals("credit", ignoreCase = true)

    val isTransfer: Boolean
        get() = txType.startsWith("transfer", ignoreCase = true)

    val isRecharge: Boolean
        get() = txType.equals("recharge", ignoreCase = true) ||
            txType.equals("voucher", ignoreCase = true) ||
            txType.equals("credit", ignoreCase = true)
}

data class CallTariffItem(
    val id: Long,
    val sipDomain: String,
    val prefix: String,
    val destination: String,
    val ratePerMin: Double,
    val currency: String,
    val billingPulseSec: Int,
    val notes: String
)

object CallTariffMatcher {
    fun normalizeCandidates(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()
        val digitsOnly = buildString {
            trimmed.forEach { ch ->
                if (ch.isDigit()) append(ch)
            }
        }
        if (digitsOnly.isEmpty()) return emptyList()

        val result = LinkedHashSet<String>()
        result.add(digitsOnly)
        if (digitsOnly.startsWith("00") && digitsOnly.length > 2) {
            result.add(digitsOnly.substring(2))
        }
        // Bangladesh local numbering formats -> E.164 880...
        if (digitsOnly.startsWith("01") && digitsOnly.length >= 3) {
            result.add("880" + digitsOnly.substring(1))
        }
        if (digitsOnly.startsWith("096") && digitsOnly.length >= 4) {
            result.add("880" + digitsOnly.substring(1))
        }
        if (digitsOnly.startsWith("0") && digitsOnly.length > 2 && !digitsOnly.startsWith("00")) {
            result.add("880" + digitsOnly.substring(1))
        }
        return result.toList()
    }

    private fun cleanPrefix(prefix: String): String =
        prefix.trim().removePrefix("+").removePrefix("00").filter { it.isDigit() }

    fun match(
        dialedNumber: String,
        activeSipServer: String,
        tariffs: List<CallTariffItem>
    ): CallTariffItem? {
        if (tariffs.isEmpty()) return null
        val candidates = normalizeCandidates(dialedNumber)
        if (candidates.isEmpty()) return null

        val cleanDomain = activeSipServer.trim().lowercase(Locale.US)
        val domainSpecific = if (cleanDomain.isNotEmpty()) {
            tariffs.filter { it.sipDomain.trim().lowercase(Locale.US) == cleanDomain }
        } else {
            emptyList()
        }
        val wildcard = tariffs.filter {
            val d = it.sipDomain.trim()
            d.isEmpty() || d == "*" || d.equals("all", ignoreCase = true)
        }

        fun bestInPool(pool: List<CallTariffItem>): CallTariffItem? {
            var best: CallTariffItem? = null
            var bestLen = -1
            for (item in pool) {
                val pref = cleanPrefix(item.prefix)
                if (pref.isEmpty()) continue
                for (cand in candidates) {
                    if (cand.startsWith(pref) && pref.length > bestLen) {
                        bestLen = pref.length
                        best = item
                    }
                }
            }
            return best
        }

        return bestInPool(domainSpecific) ?: bestInPool(wildcard)
    }

    fun estimateMinutes(balanceText: String, ratePerMin: Double): Int? {
        if (ratePerMin <= 0.0) return null
        val numeric = balanceText.trim()
            .replace(",", "")
            .filter { it.isDigit() || it == '.' || it == '-' }
            .toDoubleOrNull() ?: return null
        if (numeric < 0.0) return 0
        return floor(numeric / ratePerMin).toInt().coerceAtLeast(0)
    }

    fun formatRate(rate: Double): String {
        return when {
            rate == 0.0 -> "0.00"
            rate < 0.1 -> String.format(Locale.US, "%.4f", rate).trimEnd('0').trimEnd('.')
            else -> String.format(Locale.US, "%.2f", rate)
        }
    }

    fun parseTariffsJson(rawJson: String): List<CallTariffItem> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val arr = if (rawJson.trim().startsWith("[")) {
                JSONArray(rawJson)
            } else {
                val obj = JSONObject(rawJson)
                obj.optJSONArray("tariffs")
                    ?: obj.optJSONArray("call_tariffs")
                    ?: obj.optJSONArray("items")
                    ?: JSONArray()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val prefix = o.optString("prefix", "").trim()
                    val dest = o.optString("destination", "").trim()
                    if (prefix.isEmpty() && dest.isEmpty()) continue
                    val rate = o.optDouble("rate_per_min", Double.NaN).takeIf { !it.isNaN() }
                        ?: o.optString("rate_per_min", "0").toDoubleOrNull()
                        ?: 0.0
                    add(
                        CallTariffItem(
                            id = o.optLong("id", i.toLong() + 1L),
                            sipDomain = o.optString("sip_domain", "*").ifBlank { "*" },
                            prefix = prefix,
                            destination = dest.ifBlank { "Prefix $prefix" },
                            ratePerMin = rate.coerceAtLeast(0.0),
                            currency = o.optString("currency", "BDT").ifBlank { "BDT" },
                            billingPulseSec = o.optInt("billing_pulse_sec", 60).coerceIn(1, 3600),
                            notes = o.optString("notes", "").trim()
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseHistoryJson(rawJson: String): Triple<List<BalanceTransactionItem>, Double, Double> {
        if (rawJson.isBlank()) return Triple(emptyList(), 0.0, 0.0)
        return try {
            val root = if (rawJson.trim().startsWith("{")) JSONObject(rawJson) else null
            val arr = root?.optJSONArray("transactions")
                ?: root?.optJSONArray("history")
                ?: root?.optJSONArray("items")
                ?: JSONArray(rawJson)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val rawTs = o.optLong("created_at", 0L)
                    val secTs = if (rawTs > 10_000_000_000L) rawTs / 1000L else rawTs
                    add(
                        BalanceTransactionItem(
                            id = o.optLong("id", i.toLong() + 1L),
                            txType = o.optString("tx_type", o.optString("type", "recharge")).trim(),
                            sipUsername = o.optString("sip_username", "").trim(),
                            sipServer = o.optString("sip_server", "").trim(),
                            method = o.optString("method", "").trim(),
                            recipientOrRef = o.optString("recipient_or_ref", "").trim(),
                            amount = o.optString("amount", "0").trim(),
                            currency = o.optString("currency", "BDT").ifBlank { "BDT" },
                            balanceAfter = o.optString("balance_after", "").trim(),
                            status = o.optString("status", "completed").ifBlank { "completed" },
                            note = o.optString("note", "").trim(),
                            createdAtSec = secTs
                        )
                    )
                }
            }
            val summary = root?.optJSONObject("summary")
            val totalRec = summary?.optDouble("total_recharged", Double.NaN)?.takeIf { !it.isNaN() }
                ?: root?.optDouble("total_recharged", Double.NaN)?.takeIf { !it.isNaN() }
                ?: list.filter { it.isRecharge && !it.status.equals("failed", true) && !it.status.equals("rejected", true) }
                    .sumOf { it.amount.replace(",", "").toDoubleOrNull() ?: 0.0 }
            val totalTr = summary?.optDouble("total_transferred", Double.NaN)?.takeIf { !it.isNaN() }
                ?: root?.optDouble("total_transferred", Double.NaN)?.takeIf { !it.isNaN() }
                ?: list.filter { it.txType.equals("transfer", true) || it.txType.equals("transfer_out", true) }
                    .filter { !it.status.equals("failed", true) && !it.status.equals("rejected", true) }
                    .sumOf { it.amount.replace(",", "").toDoubleOrNull() ?: 0.0 }
            Triple(list, totalRec, totalTr)
        } catch (_: Exception) {
            Triple(emptyList(), 0.0, 0.0)
        }
    }
}

private fun formatEpochDateTime(epochSec: Long): String {
    if (epochSec <= 0L) return "Recent"
    return try {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(epochSec * 1000L))
    } catch (_: Exception) {
        "Recent"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallTariffSheet(
    tariffs: List<CallTariffItem>,
    activeSipServer: String,
    currentBalance: String,
    balanceCurrency: String,
    initialQuery: String = "",
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var showOnlyActiveProvider by remember(activeSipServer) { mutableStateOf(false) }

    val matchedItem = remember(query, activeSipServer, tariffs) {
        if (query.any { it.isDigit() }) {
            CallTariffMatcher.match(query, activeSipServer, tariffs)
        } else null
    }

    val filteredTariffs = remember(query, activeSipServer, tariffs, showOnlyActiveProvider) {
        val cleanDomain = activeSipServer.trim().lowercase(Locale.US)
        val base = if (showOnlyActiveProvider && cleanDomain.isNotEmpty()) {
            tariffs.filter {
                val d = it.sipDomain.trim().lowercase(Locale.US)
                d == cleanDomain || d == "*" || d.isEmpty()
            }
        } else {
            tariffs
        }
        val q = query.trim().lowercase(Locale.US)
        val qDigits = q.filter { it.isDigit() }.removePrefix("00")
        val list = if (q.isEmpty()) {
            base
        } else {
            base.filter { item ->
                val pref = item.prefix.filter { it.isDigit() }
                item.destination.lowercase(Locale.US).contains(q) ||
                    item.sipDomain.lowercase(Locale.US).contains(q) ||
                    item.prefix.lowercase(Locale.US).contains(q) ||
                    item.notes.lowercase(Locale.US).contains(q) ||
                    (qDigits.isNotEmpty() && (pref.startsWith(qDigits) || qDigits.startsWith(pref)))
            }
        }
        list.sortedWith(
            compareByDescending<CallTariffItem> {
                cleanDomain.isNotEmpty() && it.sipDomain.trim().lowercase(Locale.US) == cleanDomain
            }.thenBy { it.destination.lowercase(Locale.US) }.thenBy { it.prefix }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("call_tariff_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Call Tariff & Rates",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activeSipServer.isNotBlank()) {
                            "Provider: $activeSipServer"
                        } else {
                            "Per-minute call rates by SIP provider"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tariff_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh call tariffs",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Enter phone number, country, or prefix") },
                placeholder = { Text("e.g. 01711..., +880, +966, UK") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tariff_search_input")
            )

            if (activeSipServer.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !showOnlyActiveProvider,
                        onClick = { showOnlyActiveProvider = false },
                        label = { Text("All Rates (${tariffs.size})") },
                        modifier = Modifier.testTag("tariff_filter_all")
                    )
                    FilterChip(
                        selected = showOnlyActiveProvider,
                        onClick = { showOnlyActiveProvider = true },
                        label = { Text("My Provider") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("tariff_filter_provider")
                    )
                }
            }

            if (matchedItem != null) {
                val estMins = CallTariffMatcher.estimateMinutes(currentBalance, matchedItem.ratePerMin)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tariff_live_match_card")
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "MATCHED RATE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = if (matchedItem.sipDomain == "*") "All SIP" else matchedItem.sipDomain,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = matchedItem.destination,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Prefix +${matchedItem.prefix.removePrefix("+")} • Pulse ${matchedItem.billingPulseSec}s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${CallTariffMatcher.formatRate(matchedItem.ratePerMin)} ${matchedItem.currency}/min",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (estMins != null && currentBalance.isNotBlank()) {
                                    Text(
                                        text = "~$estMins min left (${currentBalance} ${balanceCurrency.ifBlank { matchedItem.currency }})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredTariffs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PriceChange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (tariffs.isEmpty()) "No Call Tariffs Yet" else "No Matching Prefix",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (tariffs.isEmpty()) {
                                "Your administrator configures SIP provider per-minute call rates from Admin Panel -> Call Tariffs."
                            } else {
                                "Try searching another country code, prefix, or operator name."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTariffs, key = { "${it.id}_${it.sipDomain}_${it.prefix}" }) { item ->
                        val isExactProvider = activeSipServer.isNotBlank() &&
                            item.sipDomain.trim().equals(activeSipServer.trim(), ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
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
                                        .background(
                                            if (isExactProvider) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+${item.prefix.removePrefix("+").take(3)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = if (isExactProvider) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.destination,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val domainLabel = if (item.sipDomain == "*") "All Providers" else item.sipDomain
                                    Text(
                                        text = "+${item.prefix.removePrefix("+")} • $domainLabel • ${item.billingPulseSec}s pulse",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.notes.isNotBlank()) {
                                        Text(
                                            text = item.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CallTariffMatcher.formatRate(item.ratePerMin),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${item.currency}/min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferRechargeHistorySheet(
    items: List<BalanceTransactionItem>,
    totalRecharged: Double,
    totalTransferred: Double,
    currency: String,
    isLoading: Boolean,
    onRefresh: (filter: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFilter by remember { mutableStateOf("all") } // all | transfer | recharge
    val displayCurrency = currency.ifBlank {
        items.firstOrNull()?.currency?.ifBlank { "BDT" } ?: "BDT"
    }

    val visibleItems = remember(items, selectedFilter) {
        when (selectedFilter) {
            "transfer" -> items.filter { it.isTransfer }
            "recharge" -> items.filter { it.isRecharge }
            else -> items
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("tx_history_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Transfer & Recharge History",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Synced account recharge & balance transfer ledger",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onRefresh(selectedFilter) },
                    enabled = !isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tx_history_refresh_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh history",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TOTAL RECHARGED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = String.format(Locale.US, "+%.2f %s", totalRecharged, displayCurrency),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TOTAL TRANSFERRED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = String.format(Locale.US, "-%.2f %s", totalTransferred, displayCurrency),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "all",
                    onClick = { selectedFilter = "all" },
                    label = { Text("All (${items.size})") },
                    modifier = Modifier.testTag("tx_filter_all")
                )
                FilterChip(
                    selected = selectedFilter == "transfer",
                    onClick = { selectedFilter = "transfer" },
                    label = { Text("Transfers (${items.count { it.isTransfer }})") },
                    modifier = Modifier.testTag("tx_filter_transfers")
                )
                FilterChip(
                    selected = selectedFilter == "recharge",
                    onClick = { selectedFilter = "recharge" },
                    label = { Text("Recharges (${items.count { it.isRecharge }})") },
                    modifier = Modifier.testTag("tx_filter_recharges")
                )
            }

            if (isLoading && items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (visibleItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No Transactions Found",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Your balance transfers, recharges, and past admin-recorded credits for this SIP account will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(visibleItems, key = { "${it.id}_${it.txType}_${it.createdAtSec}" }) { tx ->
                        val statusLower = tx.status.lowercase(Locale.US)
                        val (statusContainer, statusContent) = when (statusLower) {
                            "approved", "completed", "success" ->
                                MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            "failed", "rejected", "cancelled" ->
                                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            else ->
                                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        }
                        val typeTitle = when (tx.txType.lowercase(Locale.US)) {
                            "transfer_in" -> "Balance Received"
                            "transfer", "transfer_out" -> "Balance Transfer"
                            "voucher" -> "Voucher Recharge"
                            else -> "Account Recharge"
                        }
                        val amountPrefix = if (tx.isCredit) "+" else "-"
                        val iconVec = when {
                            tx.txType.equals("transfer_in", true) -> Icons.Rounded.CallReceived
                            tx.isTransfer -> Icons.Rounded.CurrencyExchange
                            else -> Icons.Rounded.AddCard
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (tx.isCredit) MaterialTheme.colorScheme.secondaryContainer
                                                else MaterialTheme.colorScheme.primaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = iconVec,
                                            contentDescription = typeTitle,
                                            tint = if (tx.isCredit) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = typeTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatEpochDateTime(tx.createdAtSec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$amountPrefix${tx.amount} ${tx.currency}".trim(),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = if (tx.isCredit) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = statusContainer
                                        ) {
                                            Text(
                                                text = tx.status.replaceFirstChar { it.uppercaseChar() },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = statusContent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val details = buildList {
                                    if (tx.method.isNotBlank()) add("Method: ${tx.method}")
                                    if (tx.recipientOrRef.isNotBlank()) {
                                        val refLabel = if (tx.txType.equals("transfer_in", true)) "From"
                                        else if (tx.isTransfer) "To"
                                        else "Ref/TrxID"
                                        add("$refLabel: ${tx.recipientOrRef}")
                                    }
                                    if (tx.balanceAfter.isNotBlank()) add("Bal after: ${tx.balanceAfter} ${tx.currency}")
                                }
                                if (details.isNotEmpty()) {
                                    Text(
                                        text = details.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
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
