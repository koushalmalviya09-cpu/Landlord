package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.MaintenanceCategory
import com.example.data.MaintenancePriority
import com.example.data.MaintenanceRequest
import com.example.data.MaintenanceStatus
import com.example.data.UnitListing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeystoneCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalKeystoneColors
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.FormatUtils

@Composable
fun MaintenanceScreen(
    requests: List<MaintenanceRequest>,
    onOpenAddRequest: () -> Unit,
    onUpdateStatus: (String, MaintenanceStatus) -> Unit,
) {
    val extras = LocalKeystoneColors.current
    var statusFilter by remember { mutableStateOf("ALL") }

    val filtered = remember(requests, statusFilter) {
        if (statusFilter == "ALL") requests else requests.filter { it.status == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = onOpenAddRequest,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_maintenance_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Submit Maintenance Request")
            }
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ALL" to "All (${requests.size})", "OPEN" to "Open", "IN_PROGRESS" to "In Progress", "RESOLVED" to "Resolved").forEach { (key, label) ->
                    FilterChip(selected = statusFilter == key, onClick = { statusFilter = key }, label = { Text(label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Build,
                    title = "No repair tickets here",
                    subtitle = "Track plumbing, HVAC, electrical, and appliance maintenance with vendor estimates.",
                    primaryActionLabel = "Create Ticket",
                    onPrimaryAction = onOpenAddRequest,
                )
            }
        } else {
            items(filtered, key = { it.id }) { req ->
                val priority = MaintenancePriority.fromKey(req.priority)
                val status = MaintenanceStatus.fromKey(req.status)
                val priorityBg = when (priority) {
                    MaintenancePriority.URGENT, MaintenancePriority.HIGH -> extras.overdueBg
                    MaintenancePriority.MEDIUM -> extras.pendingBg
                    MaintenancePriority.LOW -> extras.paidBg
                }
                val priorityFg = when (priority) {
                    MaintenancePriority.URGENT, MaintenancePriority.HIGH -> extras.overdue
                    MaintenancePriority.MEDIUM -> extras.pending
                    MaintenancePriority.LOW -> extras.paid
                }
                KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(label = priority.label, containerColor = priorityBg, contentColor = priorityFg)
                                StatusPill(
                                    label = MaintenanceCategory.fromKey(req.category).label,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                label = status.label,
                                containerColor = when (status) {
                                    MaintenanceStatus.RESOLVED -> extras.paidBg
                                    MaintenanceStatus.IN_PROGRESS -> extras.pendingBg
                                    MaintenanceStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = when (status) {
                                    MaintenanceStatus.RESOLVED -> extras.paid
                                    MaintenanceStatus.IN_PROGRESS -> extras.pending
                                    MaintenanceStatus.OPEN -> MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }
                        Text(req.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            req.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "${req.propertyName} • Unit ${req.unitNumber}${if (req.vendorName.isNotBlank()) " • ${req.vendorName}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (req.estimatedCost > 0) {
                                Text(
                                    FormatUtils.moneyWhole(req.estimatedCost),
                                    style = MoneyStyleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (status != MaintenanceStatus.RESOLVED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (status == MaintenanceStatus.OPEN) {
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(req.id, MaintenanceStatus.IN_PROGRESS) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Start Work")
                                    }
                                }
                                Button(
                                    onClick = { onUpdateStatus(req.id, MaintenanceStatus.RESOLVED) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Mark Resolved")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun AddMaintenanceDialog(
    units: List<UnitListing>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, MaintenanceCategory, MaintenancePriority, Double) -> Unit,
) {
    var selectedUnit by remember { mutableStateOf(units.firstOrNull()) }
    var propertyName by remember { mutableStateOf(selectedUnit?.propertyName ?: "") }
    var unitNumber by remember { mutableStateOf(selectedUnit?.unitNumber ?: "") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MaintenanceCategory.PLUMBING) }
    var priority by remember { mutableStateOf(MaintenancePriority.MEDIUM) }
    var estimatedCost by remember { mutableStateOf("0") }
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
                    Text("New Repair Ticket", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                if (units.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        units.forEach { u ->
                            FilterChip(
                                selected = selectedUnit?.id == u.id,
                                onClick = {
                                    selectedUnit = u
                                    propertyName = u.propertyName
                                    unitNumber = u.unitNumber
                                },
                                label = { Text("${u.propertyName.take(12)} • ${u.unitNumber}") },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(value = propertyName, onValueChange = { propertyName = it }, label = { Text("Property Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = unitNumber, onValueChange = { unitNumber = it }, label = { Text("Unit #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Issue Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaintenanceCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaintenancePriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                OutlinedTextField(
                    value = estimatedCost,
                    onValueChange = { estimatedCost = it },
                    label = { Text("Estimated Cost ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        if (title.isBlank() || description.isBlank()) {
                            error = "Please provide a title and description."
                        } else {
                            onSave(
                                selectedUnit?.propertyId ?: "",
                                propertyName.ifBlank { "General Property" },
                                unitNumber.ifBlank { "Common" },
                                selectedUnit?.tenantName ?: "",
                                title, description, category, priority,
                                estimatedCost.toDoubleOrNull() ?: 0.0,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_maintenance_button"),
                ) {
                    Text("Submit Request")
                }
            }
        }
    }
}
