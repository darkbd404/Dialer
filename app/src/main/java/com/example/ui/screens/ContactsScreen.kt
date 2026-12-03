package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.DialerUiState
import com.example.IPDialContactReader
import com.example.IPDialFeatureStore
import com.example.featureMaintenanceMessage
import com.example.featureTitle
import com.example.isFeatureEnabled
import com.example.isFeatureMaint
import com.example.ui.theme.*
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    state: DialerUiState,
    onQueryChange: (String) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onCallContact: (String) -> Unit,
    onCallContactWithChannel: (String, String) -> Unit,
    onMessageContact: (String) -> Unit,
    onEditContact: (IPDialContactReader.ContactItem, String, String) -> Boolean,
    onShowStatusMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var channelFilter by remember { mutableStateOf("ALL") }
    var selectedContact by remember { mutableStateOf<IPDialContactReader.ContactItem?>(null) }
    var editingContact by remember { mutableStateOf<IPDialContactReader.ContactItem?>(null) }
    val showCreateEdit = state.isFeatureEnabled("contact_create")
    val createEditMaint = state.isFeatureMaint("contact_create")

    val sim1Name = state.simSlots.getOrNull(0)?.displayTitle ?: "SIM 1"
    val sim2Name = state.simSlots.getOrNull(1)?.displayTitle ?: "SIM 2"

    val q = state.contactsQuery.trim()
    val filtered = remember(state.contacts, q, channelFilter) {
        state.contacts.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.name.contains(q, ignoreCase = true) ||
                item.number.replace(" ", "").contains(q.replace(" ", ""), ignoreCase = true)
            val matchesChannel = when (channelFilter) {
                "SIM1" -> item.lastChannel == IPDialFeatureStore.CHANNEL_SIM1
                "SIM2" -> item.lastChannel == IPDialFeatureStore.CHANNEL_SIM2
                "SIP" -> item.lastChannel == IPDialFeatureStore.CHANNEL_SIP
                else -> true
            }
            matchesQuery && matchesChannel
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { item ->
            val label = item.name.ifBlank { item.number }
            val first = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (first.isLetter()) first.toString() else "#"
        }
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
            Text(
                text = state.featureTitle("tab_contacts", "Contacts"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (state.hasContactsPermission) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${filtered.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!state.hasContactsPermission) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Allow Contacts Access",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Search your address book, see last-used $sim1Name, $sim2Name, or SIP channels, and dial in one tap.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onRequestContactsPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("grant_contacts_button"),
                        shape = CircleShape
                    ) {
                        Text("Grant Contacts Permission")
                    }
                }
            }
            return
        }

        // Google Phone Pill Search Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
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
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.contactsQuery.isEmpty()) {
                        Text(
                            text = "Search contacts & numbers",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    BasicTextField(
                        value = state.contactsQuery,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contacts_search_input")
                    )
                }
                if (state.contactsQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val filters = listOf(
            "ALL" to "All",
            "SIM1" to sim1Name,
            "SIM2" to sim2Name,
            "SIP" to "SIP"
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { (code, label) ->
                FilterChip(
                    selected = channelFilter == code,
                    onClick = { channelFilter = code },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = CircleShape
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Pixel "Create new contact" Row (Admin Controlled)
        if (showCreateEdit) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (createEditMaint) {
                            onShowStatusMessage(
                                state.featureMaintenanceMessage("contact_create", "Create & Edit Contacts")
                            )
                        } else {
                            try {
                                val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                                    type = ContactsContract.RawContacts.CONTENT_TYPE
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAddAlt1,
                    contentDescription = null,
                    tint = if (createEditMaint) AmberSim2 else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (createEditMaint) "Create contact (Maintenance)" else "Create new contact",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (createEditMaint) AmberSim2 else MaterialTheme.colorScheme.primary
                )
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
                        imageVector = Icons.Rounded.PersonSearch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (q.isEmpty()) "No contacts found" else "No matches for \"$q\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                grouped.forEach { (letter, itemsInGroup) ->
                    item(key = "hdr_$letter") {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 6.dp)
                        )
                    }
                    item(key = "grp_$letter") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column {
                                itemsInGroup.forEachIndexed { idx, contact ->
                                    ContactRow(
                                        contact = contact,
                                        simSlots = state.simSlots,
                                        showEditButton = showCreateEdit,
                                        onRowClick = { selectedContact = contact },
                                        onEditClick = {
                                            if (createEditMaint) {
                                                onShowStatusMessage(
                                                    state.featureMaintenanceMessage("contact_create", "Create & Edit Contacts")
                                                )
                                            } else {
                                                editingContact = contact
                                            }
                                        },
                                        onQuickCall = { onCallContact(contact.number) }
                                    )
                                    if (idx < itemsInGroup.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 68.dp),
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
        }
    }

    selectedContact?.let { contact ->
        ModalBottomSheet(
            onDismissRequest = { selectedContact = null },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                val sheetTitle = contact.name.ifBlank { contact.number }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ContactAvatar(name = sheetTitle, sizeDp = 50)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sheetTitle, style = MaterialTheme.typography.titleLarge)
                        if (contact.name.isNotBlank() && contact.number.isNotBlank()) {
                            Text(
                                text = contact.number,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (contact.lastChannel.isNotBlank()) {
                        ChannelChipSmall(channel = contact.lastChannel, simSlots = state.simSlots)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                ContactActionRow(
                    icon = Icons.Rounded.SimCard,
                    tint = CobaltPrimary,
                    label = "Call via $sim1Name",
                    onClick = {
                        selectedContact = null
                        onCallContactWithChannel(contact.number, IPDialFeatureStore.CHANNEL_SIM1)
                    }
                )
                ContactActionRow(
                    icon = Icons.Rounded.SimCard,
                    tint = AmberSim2,
                    label = "Call via $sim2Name",
                    onClick = {
                        selectedContact = null
                        onCallContactWithChannel(contact.number, IPDialFeatureStore.CHANNEL_SIM2)
                    }
                )
                ContactActionRow(
                    icon = Icons.Rounded.Public,
                    tint = CyanSip,
                    label = "Call via SIP / VoIP",
                    onClick = {
                        selectedContact = null
                        onCallContactWithChannel(contact.number, IPDialFeatureStore.CHANNEL_SIP)
                    }
                )
                ContactActionRow(
                    icon = Icons.Rounded.Sms,
                    tint = MaterialTheme.colorScheme.primary,
                    label = "Send Message (SIM / SIP)",
                    onClick = {
                        selectedContact = null
                        onMessageContact(contact.number)
                    }
                )
                if (showCreateEdit) {
                    ContactActionRow(
                        icon = Icons.Rounded.Edit,
                        tint = if (createEditMaint) AmberSim2 else IndigoAccent,
                        label = if (createEditMaint) "Edit Contact (Maintenance)" else "Edit Contact Name / Number",
                        onClick = {
                            selectedContact = null
                            if (createEditMaint) {
                                onShowStatusMessage(
                                    state.featureMaintenanceMessage("contact_create", "Create & Edit Contacts")
                                )
                            } else {
                                editingContact = contact
                            }
                        }
                    )
                }
                ContactActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "Copy Phone Number",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Phone", contact.number))
                        selectedContact = null
                    }
                )
            }
        }
    }

    editingContact?.let { contact ->
        EditContactDialog(
            contact = contact,
            hasWritePermission = state.hasWriteContactsPermission,
            onDismiss = { editingContact = null },
            onSave = { newName, newNumber ->
                val saved = onEditContact(contact, newName, newNumber)
                if (saved) {
                    editingContact = null
                }
            },
            onOpenSystemEditor = {
                editingContact = null
                try {
                    context.startActivity(IPDialContactReader.createSystemEditIntent(contact))
                } catch (_: Exception) {}
            },
            onRequestWritePermission = onRequestContactsPermission
        )
    }
}

@Composable
private fun ContactRow(
    contact: IPDialContactReader.ContactItem,
    simSlots: List<com.example.SimDisplayInfo>,
    showEditButton: Boolean,
    onRowClick: () -> Unit,
    onEditClick: () -> Unit,
    onQuickCall: () -> Unit
) {
    val displayTitle = contact.name.ifBlank { contact.number }
    val showNumberSub = contact.name.isNotBlank() && contact.number.isNotBlank() &&
        !contact.name.equals(contact.number, ignoreCase = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRowClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContactAvatar(name = displayTitle, sizeDp = 42)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (!showNumberSub) JetBrainsMonoFontFamily else PlusJakartaFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (contact.lastChannel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    ChannelChipSmall(channel = contact.lastChannel, simSlots = simSlots)
                }
            }
            if (showNumberSub) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contact.number,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        if (showEditButton) {
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${contact.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(2.dp))
        IconButton(
            onClick = onQuickCall,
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
                    contentDescription = "Call ${contact.name}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EditContactDialog(
    contact: IPDialContactReader.ContactItem,
    hasWritePermission: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onOpenSystemEditor: () -> Unit,
    onRequestWritePermission: () -> Unit
) {
    var name by remember(contact) { mutableStateOf(contact.name) }
    var number by remember(contact) { mutableStateOf(contact.number) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_contact_name_input")
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Phone / SIP Number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_contact_number_input")
                )
                if (!hasWritePermission) {
                    TextButton(onClick = onRequestWritePermission) {
                        Text("Grant Contacts Write Permission")
                    }
                }
                TextButton(onClick = onOpenSystemEditor) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open System Contact Editor")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, number) },
                modifier = Modifier.testTag("save_contact_edit_button")
            ) {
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

@Composable
private fun ContactAvatar(name: String, sizeDp: Int) {
    val palette = listOf(CobaltPrimary, EmeraldCall, CyanSip, IndigoAccent, AmberSim2, RoseAccent)
    val color = palette[name.hashCode().absoluteValue % palette.size]
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun ContactActionRow(
    icon: ImageVector,
    tint: Color,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
