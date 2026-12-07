package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.PrivacyLockStore
import com.example.ui.theme.*
import java.text.DecimalFormat

/**
 * Full-screen App Lock overlay supporting both a sleek standard PIN screen
 * and a fully functional Calculator Disguise screen with Real & Decoy PIN unlock.
 */
@Composable
fun PrivacyLockOverlay(
    calculatorDisguise: Boolean,
    onVerifyPin: (String) -> PrivacyLockStore.PinCheckResult,
    onUnlockedReal: () -> Unit,
    onUnlockedDecoy: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        if (calculatorDisguise) {
            CalculatorDisguiseScreen(
                onVerifyPin = onVerifyPin,
                onUnlockedReal = onUnlockedReal,
                onUnlockedDecoy = onUnlockedDecoy
            )
        } else {
            StandardPinLockScreen(
                onVerifyPin = onVerifyPin,
                onUnlockedReal = onUnlockedReal,
                onUnlockedDecoy = onUnlockedDecoy
            )
        }
    }
}

@Composable
private fun StandardPinLockScreen(
    onVerifyPin: (String) -> PrivacyLockStore.PinCheckResult,
    onUnlockedReal: () -> Unit,
    onUnlockedDecoy: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val trySubmit = {
        when (onVerifyPin(entered)) {
            PrivacyLockStore.PinCheckResult.REAL_UNLOCK -> {
                entered = ""
                errorMsg = null
                onUnlockedReal()
            }
            PrivacyLockStore.PinCheckResult.DECOY_UNLOCK -> {
                entered = ""
                errorMsg = null
                onUnlockedDecoy()
            }
            PrivacyLockStore.PinCheckResult.INVALID -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                errorMsg = "Incorrect PIN. Try again."
                entered = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 420.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 36.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "App locked",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Salam Caller Locked",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your PIN to unlock private calls & @tags",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))

                // PIN Dots indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(26.dp)
                ) {
                    val slots = maxOf(4, entered.length.coerceAtMost(8))
                    for (i in 0 until slots) {
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(if (filled) 15.dp else 12.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        errorMsg != null -> MaterialTheme.colorScheme.error
                                        filled -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMsg ?: " ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        r.forEach { d ->
                            PinKeyCircle(label = d, tag = "lock_key_$d") {
                                if (entered.length < 8) {
                                    errorMsg = null
                                    entered += d
                                    // Instant unlock if entered matches an existing PIN
                                    if (entered.length >= 4) {
                                        when (onVerifyPin(entered)) {
                                            PrivacyLockStore.PinCheckResult.REAL_UNLOCK -> {
                                                entered = ""
                                                onUnlockedReal()
                                            }
                                            PrivacyLockStore.PinCheckResult.DECOY_UNLOCK -> {
                                                entered = ""
                                                onUnlockedDecoy()
                                            }
                                            PrivacyLockStore.PinCheckResult.INVALID -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                errorMsg = null
                            }
                            .testTag("lock_key_back")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    PinKeyCircle(label = "0", tag = "lock_key_0") {
                        if (entered.length < 8) {
                            errorMsg = null
                            entered += "0"
                            if (entered.length >= 4) {
                                when (onVerifyPin(entered)) {
                                    PrivacyLockStore.PinCheckResult.REAL_UNLOCK -> {
                                        entered = ""
                                        onUnlockedReal()
                                    }
                                    PrivacyLockStore.PinCheckResult.DECOY_UNLOCK -> {
                                        entered = ""
                                        onUnlockedDecoy()
                                    }
                                    PrivacyLockStore.PinCheckResult.INVALID -> Unit
                                }
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (entered.length >= 4) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable(enabled = entered.length >= 4) { trySubmit() }
                            .testTag("lock_key_ok")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Unlock",
                                tint = if (entered.length >= 4) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeyCircle(label: String, tag: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Authentic working Calculator disguise.
 * Regular math works completely normally; typing your Real PIN or Decoy PIN
 * and tapping "=" immediately unlocks the real or decoy session.
 */
@Composable
private fun CalculatorDisguiseScreen(
    onVerifyPin: (String) -> PrivacyLockStore.PinCheckResult,
    onUnlockedReal: () -> Unit,
    onUnlockedDecoy: () -> Unit
) {
    var display by remember { mutableStateOf("0") }
    var expression by remember { mutableStateOf("") }
    var storedValue by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }
    var rawTypedDigits by remember { mutableStateOf("") }
    val fmt = remember { DecimalFormat("#.########") }

    fun evaluate(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun formatNum(v: Double): String = when {
        v.isNaN() || v.isInfinite() -> "Error"
        else -> fmt.format(v)
    }

    fun pressDigit(d: String) {
        if (d.all { it.isDigit() }) {
            rawTypedDigits = (rawTypedDigits + d).takeLast(10)
        } else {
            rawTypedDigits = ""
        }
        if (resetOnNextDigit || display == "Error") {
            display = if (d == ".") "0." else d
            resetOnNextDigit = false
        } else if (d == ".") {
            if (!display.contains(".")) display += "."
        } else {
            display = if (display == "0") d else (display + d).take(14)
        }
    }

    fun pressOp(op: String) {
        rawTypedDigits = ""
        val current = display.toDoubleOrNull() ?: 0.0
        if (storedValue != null && pendingOp != null && !resetOnNextDigit) {
            val res = evaluate(storedValue!!, current, pendingOp!!)
            display = formatNum(res)
            storedValue = if (res.isNaN() || res.isInfinite()) null else res
        } else {
            storedValue = current
        }
        pendingOp = op
        expression = "${formatNum(storedValue ?: current)} $op"
        resetOnNextDigit = true
    }

    fun pressEquals() {
        // Check secret PIN or Decoy PIN silently when no arithmetic operator is active
        if (pendingOp == null && rawTypedDigits.length in 4..8) {
            when (onVerifyPin(rawTypedDigits)) {
                PrivacyLockStore.PinCheckResult.REAL_UNLOCK -> {
                    rawTypedDigits = ""
                    onUnlockedReal()
                    return
                }
                PrivacyLockStore.PinCheckResult.DECOY_UNLOCK -> {
                    rawTypedDigits = ""
                    onUnlockedDecoy()
                    return
                }
                PrivacyLockStore.PinCheckResult.INVALID -> Unit
            }
        }
        val current = display.toDoubleOrNull() ?: 0.0
        val a = storedValue
        val op = pendingOp
        if (a != null && op != null) {
            val res = evaluate(a, current, op)
            expression = "${formatNum(a)} $op ${formatNum(current)} ="
            display = formatNum(res)
            storedValue = null
            pendingOp = null
            resetOnNextDigit = true
        }
        rawTypedDigits = ""
    }

    val bg = MaterialTheme.colorScheme.background
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Calculator",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.Rounded.Calculate,
                contentDescription = "Calculator",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = expression,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = display,
                fontSize = if (display.length > 9) 40.sp else 56.sp,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("calc_display")
            )
        }

        val grid = listOf(
            listOf("AC", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("±", "0", ".", "=")
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            grid.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { key ->
                        val isEquals = key == "="
                        val isOp = key in listOf("÷", "×", "−", "+")
                        val isUtil = key in listOf("AC", "⌫", "%")
                        val container = when {
                            isEquals -> MaterialTheme.colorScheme.primary
                            isOp -> MaterialTheme.colorScheme.secondaryContainer
                            isUtil -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        }
                        val content = when {
                            isEquals -> MaterialTheme.colorScheme.onPrimary
                            isOp -> MaterialTheme.colorScheme.onSecondaryContainer
                            isUtil -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = container,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .clickable {
                                    when (key) {
                                        "AC" -> {
                                            display = "0"
                                            expression = ""
                                            storedValue = null
                                            pendingOp = null
                                            resetOnNextDigit = false
                                            rawTypedDigits = ""
                                        }
                                        "⌫" -> {
                                            if (rawTypedDigits.isNotEmpty()) rawTypedDigits = rawTypedDigits.dropLast(1)
                                            display = if (display.length <= 1 || display == "Error") "0" else display.dropLast(1)
                                        }
                                        "%" -> {
                                            rawTypedDigits = ""
                                            val v = display.toDoubleOrNull() ?: 0.0
                                            display = formatNum(v / 100.0)
                                        }
                                        "±" -> {
                                            rawTypedDigits = ""
                                            val v = display.toDoubleOrNull() ?: 0.0
                                            display = formatNum(-v)
                                        }
                                        "÷", "×", "−", "+" -> pressOp(key)
                                        "=" -> pressEquals()
                                        else -> pressDigit(key)
                                    }
                                }
                                .testTag("calc_key_$key")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    fontSize = if (isOp || isEquals) 28.sp else 23.sp,
                                    fontWeight = if (isEquals || isOp) FontWeight.SemiBold else FontWeight.Medium,
                                    color = content
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Smart Privacy, Decoy Calculator Lock & Blocked @Tags management sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecuritySheet(
    config: PrivacyLockStore.PrivacyConfig,
    isDecoySession: Boolean,
    blockedTags: List<String>,
    onSaveRealPin: (String) -> Unit,
    onToggleLockEnabled: (Boolean) -> Unit,
    onDisableAndClearLock: () -> Unit,
    onSaveDecoyPin: (String) -> Unit,
    onClearDecoyPin: () -> Unit,
    onToggleCalculatorDisguise: (Boolean) -> Unit,
    onSelectAutoLockDelay: (Long) -> Unit,
    onToggleHideDirectory: (Boolean) -> Unit,
    onToggleLowDataMode: (Boolean) -> Unit,
    onUnblockTag: (String) -> Unit,
    onLockNow: () -> Unit,
    onDismiss: () -> Unit
) {
    var showRealPinDialog by remember { mutableStateOf(false) }
    var showDecoyPinDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        ev.changes.forEach { it.consume() }
                    }
                }
            },
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Smart Privacy & Decoy Lock",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isDecoySession) "Safe Decoy Mode Active" else "PIN, Calculator disguise & directory shield",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDecoySession) AmberSim2 else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("privacy_close_btn")) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (config.lockEnabled) {
                        FilledTonalButton(
                            onClick = {
                                onDismiss()
                                onLockNow()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("privacy_lock_now_btn")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Now", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "All PINs are stored only as salted SHA-256 hashes on your device. In Calculator Disguise mode, type your PIN and press = to unlock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // App Lock Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("App PIN Lock", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = if (config.hasRealPin) "Protect @tag calls, rooms & chats with a PIN" else "Set a 4–8 digit PIN to enable lock",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.lockEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked && !config.hasRealPin) showRealPinDialog = true
                                        else onToggleLockEnabled(checked)
                                    },
                                    modifier = Modifier.testTag("switch_app_lock")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showRealPinDialog = true },
                                    modifier = Modifier.weight(1f).testTag("btn_set_real_pin")
                                ) {
                                    Text(if (config.hasRealPin) "Change PIN" else "Set Real PIN")
                                }
                                if (config.hasRealPin) {
                                    TextButton(onClick = onDisableAndClearLock) {
                                        Text("Remove", color = CrimsonAlert)
                                    }
                                }
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Calculator Disguise Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = "Shows a real working Calculator. Enter PIN + '=' to open Salam Caller.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.calculatorDisguise,
                                    enabled = config.hasRealPin,
                                    onCheckedChange = onToggleCalculatorDisguise,
                                    modifier = Modifier.testTag("switch_calc_disguise")
                                )
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Decoy PIN (Safe Mode)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = if (config.hasDecoyPin) "Configured • Opens clean empty dialer hiding @tag & history" else "Optional alternate PIN that hides private chats, history & @tag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showDecoyPinDialog = true },
                                    enabled = config.hasRealPin,
                                    modifier = Modifier.weight(1f).testTag("btn_set_decoy_pin")
                                ) {
                                    Text(if (config.hasDecoyPin) "Change Decoy PIN" else "Set Decoy PIN")
                                }
                                if (config.hasDecoyPin) {
                                    TextButton(onClick = onClearDecoyPin) {
                                        Text("Clear", color = CrimsonAlert)
                                    }
                                }
                            }

                            AnimatedVisibility(visible = config.lockEnabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    HorizontalDivider()
                                    Text("Auto-lock after leaving app", style = MaterialTheme.typography.labelLarge)
                                    val delays = listOf(
                                        0L to "Immediately",
                                        60_000L to "1 min",
                                        300_000L to "5 min",
                                        Long.MAX_VALUE to "Manual"
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        delays.forEach { (ms, lbl) ->
                                            FilterChip(
                                                selected = config.autoLockDelayMs == ms,
                                                onClick = { onSelectAutoLockDelay(ms) },
                                                label = { Text(lbl, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Directory Hide & Low-Data Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide @Tag from Public Directory", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = "Others can only call you by scanning your QR code or typing your exact @tag.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.hideFromDirectory,
                                    onCheckedChange = onToggleHideDirectory,
                                    modifier = Modifier.testTag("switch_hide_directory")
                                )
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Low-Data Voice Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = "Saves up to ~65% mobile data on slow 2G/3G/4G networks using silence suppression & compact voice notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = config.lowDataMode,
                                    onCheckedChange = onToggleLowDataMode,
                                    modifier = Modifier.testTag("switch_low_data_mode")
                                )
                            }
                        }
                    }
                }

                // Blocked @Tags section
                item {
                    Text(
                        text = "Blocked @Tags (${blockedTags.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (blockedTags.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = "No blocked @tags. You can block or report unwanted callers directly from the directory or during any @tag call.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(blockedTags, key = { it }) { tag ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Block, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(20.dp))
                                    Text("@$tag", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                }
                                TextButton(onClick = { onUnblockTag(tag) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRealPinDialog) {
        PinSetupDialog(
            title = if (config.hasRealPin) "Change App Lock PIN" else "Set App Lock PIN",
            subtitle = "Enter a 4 to 8 digit PIN to protect Salam Caller.",
            onConfirm = { pin ->
                showRealPinDialog = false
                onSaveRealPin(pin)
            },
            onDismiss = { showRealPinDialog = false }
        )
    }

    if (showDecoyPinDialog) {
        PinSetupDialog(
            title = if (config.hasDecoyPin) "Change Decoy PIN" else "Set Decoy PIN",
            subtitle = "Must be different from your Real PIN. Entering this opens a clean decoy dialer with hidden @tag, rooms & history.",
            onConfirm = { pin ->
                showDecoyPinDialog = false
                onSaveDecoyPin(pin)
            },
            onDismiss = { showDecoyPinDialog = false }
        )
    }
}

@Composable
private fun PinSetupDialog(
    title: String,
    subtitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 8 && it.all(Char::isDigit)) {
                            pin = it
                            err = null
                        }
                    },
                    label = { Text("PIN (4–8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        if (it.length <= 8 && it.all(Char::isDigit)) {
                            confirm = it
                            err = null
                        }
                    },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin.length !in 4..8 -> err = "PIN must be 4 to 8 digits."
                    pin != confirm -> err = "PINs do not match."
                    else -> onConfirm(pin)
                }
            }) { Text("Save PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
