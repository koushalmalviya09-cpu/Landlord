package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.AutomationRule
import com.example.data.AutomationTrigger
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.data.PortalRole
import com.example.data.UnitListing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeystoneCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalKeystoneColors

data class ChatThreadSummary(
    val threadId: String,
    val title: String,
    val propertyName: String,
    val unitNumber: String,
    val lastMessage: String,
    val messageCount: Int,
)

@Composable
fun MessagesScreen(
    role: PortalRole,
    senderName: String,
    units: List<UnitListing>,
    messages: List<ChatMessage>,
    automations: List<AutomationRule>,
    selectedThreadId: String?,
    onSelectThread: (String?) -> Unit,
    onSendMessage: (String, String, String, String, String) -> Unit,
    onToggleAutomation: (String, Boolean) -> Unit,
    onBroadcastAutomation: (AutomationRule) -> Unit,
    onAddAutomationRule: (String, AutomationTrigger, Int, String) -> Unit,
) {
    var tab by remember { mutableStateOf("CHAT") }
    var showAddRule by remember { mutableStateOf(false) }

    val threads = remember(messages, units) {
        val byThread = messages.groupBy { it.threadId }.toMutableMap()
        // Include occupied units as startable conversations
        val summaries = mutableMapOf<String, ChatThreadSummary>()
        byThread.forEach { (tid, list) ->
            val last = list.last()
            summaries[tid] = ChatThreadSummary(
                threadId = tid,
                title = last.threadTitle,
                propertyName = last.propertyName,
                unitNumber = last.unitNumber,
                lastMessage = last.body,
                messageCount = list.size,
            )
        }
        units.filter { it.tenantName.isNotBlank() }.forEach { u ->
            if (!summaries.containsKey(u.id)) {
                summaries[u.id] = ChatThreadSummary(
                    threadId = u.id,
                    title = u.tenantName,
                    propertyName = u.propertyName,
                    unitNumber = u.unitNumber,
                    lastMessage = "Start a conversation…",
                    messageCount = 0,
                )
            }
        }
        summaries.values.toList()
    }

    val activeThread = threads.firstOrNull { it.threadId == selectedThreadId }

    if (activeThread != null) {
        BackHandler { onSelectThread(null) }
        ThreadConversationView(
            thread = activeThread,
            messages = messages.filter { it.threadId == activeThread.threadId },
            role = role,
            onBack = { onSelectThread(null) },
            onSend = { body ->
                onSendMessage(
                    activeThread.threadId,
                    activeThread.title,
                    activeThread.propertyName,
                    activeThread.unitNumber,
                    body,
                )
            },
            senderName = senderName,
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = tab == "CHAT",
                onClick = { tab = "CHAT" },
                label = { Text("Direct Chat (${threads.size})") },
            )
            FilterChip(
                selected = tab == "AUTOMATIONS",
                onClick = { tab = "AUTOMATIONS" },
                label = { Text("Auto Messages (${automations.size})") },
            )
        }

        if (tab == "CHAT") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (threads.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = "No conversations yet",
                            subtitle = "Assign a tenant to a unit to start direct landlord–tenant chat and receive automated receipts.",
                        )
                    }
                } else {
                    items(threads, key = { it.threadId }) { thread ->
                        KeystoneCard(
                            onClick = { onSelectThread(thread.threadId) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = thread.title.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(thread.title, style = MaterialTheme.typography.titleSmall)
                                        if (thread.unitNumber.isNotBlank()) {
                                            Text(
                                                "Unit ${thread.unitNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        thread.lastMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Button(
                        onClick = { showAddRule = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_automation_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Automated Template")
                    }
                }
                if (automations.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Campaign,
                            title = "Automate reminders & renewals",
                            subtitle = "Create reusable templates using {tenant}, {unit}, {rent}, and {leaseEnd} to notify all occupied tenants in one tap.",
                            primaryActionLabel = "Create First Rule",
                            onPrimaryAction = { showAddRule = true },
                        )
                    }
                } else {
                    items(automations, key = { it.id }) { rule ->
                        KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${AutomationTrigger.fromKey(rule.triggerType).label} • ${rule.sentCount} sent",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { onToggleAutomation(rule.id, it) },
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = rule.templateBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                                Button(
                                    onClick = { onBroadcastAutomation(rule) },
                                    enabled = rule.enabled,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Send to Occupied Tenants Now")
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showAddRule) {
        AddAutomationRuleDialog(
            onDismiss = { showAddRule = false },
            onSave = { title, trigger, days, body ->
                onAddAutomationRule(title, trigger, days, body)
                showAddRule = false
            },
        )
    }
}

@Composable
private fun ThreadConversationView(
    thread: ChatThreadSummary,
    messages: List<ChatMessage>,
    role: PortalRole,
    senderName: String,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
) {
    val extras = LocalKeystoneColors.current
    var draft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to chats")
                }
                Column {
                    Text(thread.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${thread.propertyName}${if (thread.unitNumber.isNotBlank()) " • Unit ${thread.unitNumber}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderRole == role.name
                val isSystem = msg.senderRole == "SYSTEM"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isSystem) Alignment.Center else if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isSystem -> extras.pendingBg
                            isMine -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.widthIn(max = 300.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (msg.messageType != MessageType.CHAT.name) {
                                StatusPill(
                                    label = MessageType.fromKey(msg.messageType).label,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    contentColor = if (isSystem) extras.pending else MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Text(
                                    text = msg.senderName.ifBlank { senderName },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = msg.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isSystem -> MaterialTheme.colorScheme.onSurface
                                    isMine -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Write a message as ${role.label.lowercase()}…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f).testTag("chat_message_input"),
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSend(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("send_chat_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAutomationRuleDialog(
    onDismiss: () -> Unit,
    onSave: (String, AutomationTrigger, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(AutomationTrigger.PAYMENT_REMINDER) }
    var daysOffset by remember { mutableStateOf("5") }
    var body by remember { mutableStateOf("Hi {tenant}, reminder that {rent} rent for {property} Unit {unit} is due on the {dueDay}th.") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Automated Message", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Rule Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutomationTrigger.entries.forEach { t ->
                        FilterChip(
                            selected = trigger == t,
                            onClick = {
                                trigger = t
                                if (t == AutomationTrigger.LEASE_RENEWAL) {
                                    daysOffset = "60"
                                    body = "Hi {tenant}, your lease for {property} Unit {unit} ends on {leaseEnd}. Reply to renew!"
                                }
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = daysOffset,
                    onValueChange = { daysOffset = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Days before due/end (negative = overdue)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Template ({tenant}, {unit}, {rent}, {leaseEnd})") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        if (title.isBlank() || body.isBlank()) error = "Please fill in a rule name and template."
                        else onSave(title, trigger, daysOffset.toIntOrNull()?.coerceIn(-30, 120) ?: 5, body)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Save Automation Rule")
                }
            }
        }
    }
}
