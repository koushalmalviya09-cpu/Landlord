package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.Property
import com.example.data.PropertyType
import com.example.data.UnitListing
import com.example.data.UnitStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeystoneCard
import com.example.ui.components.PropertyImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalKeystoneColors
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.FormatUtils

@Composable
fun PropertiesScreen(
    properties: List<Property>,
    units: List<UnitListing>,
    onOpenAddProperty: () -> Unit,
    onOpenAddUnit: (Property?) -> Unit,
    onAssignTenant: (UnitListing) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onMessageTenant: (UnitListing) -> Unit,
) {
    val extras = LocalKeystoneColors.current
    var selectedPropertyId by remember { mutableStateOf<String?>(null) }

    val filteredUnits = remember(units, selectedPropertyId) {
        if (selectedPropertyId == null) units else units.filter { it.propertyId == selectedPropertyId }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenAddProperty,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_property_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Property")
                }
                OutlinedButton(
                    onClick = { onOpenAddUnit(properties.firstOrNull { it.id == selectedPropertyId } ?: properties.firstOrNull()) },
                    enabled = properties.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_unit_button"),
                ) {
                    Icon(Icons.Outlined.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Unit")
                }
            }
        }

        if (properties.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Apartment,
                    title = "No properties listed yet",
                    subtitle = "Add your apartments, townhomes, or duplexes to organize unit listings and assign tenants.",
                    primaryActionLabel = "Add First Property",
                    onPrimaryAction = onOpenAddProperty,
                )
            }
        } else {
            item {
                SectionHeader(title = "Portfolio (${properties.size})")
            }

            items(properties, key = { it.id }) { prop ->
                val propUnits = units.filter { it.propertyId == prop.id }
                val occupied = propUnits.count { it.status == UnitStatus.OCCUPIED.name }
                val monthlyGross = propUnits.filter { it.status == UnitStatus.OCCUPIED.name }.sumOf { it.monthlyRent }

                KeystoneCard(
                    onClick = {
                        selectedPropertyId = if (selectedPropertyId == prop.id) null else prop.id
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 8f),
                        ) {
                            PropertyImage(
                                imageKey = prop.imageKey,
                                contentDescription = prop.name,
                                modifier = Modifier.fillMaxSize(),
                            )
                            StatusPill(
                                label = PropertyType.fromKey(prop.propertyType).label,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selectedPropertyId == prop.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                            ) {
                                Text(
                                    text = "$occupied/${prop.totalUnits} occ.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedPropertyId == prop.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prop.name,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${prop.address}, ${prop.city}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteProperty(prop.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete property",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Monthly Rent: ${FormatUtils.moneyWhole(monthlyGross)}",
                                    style = MoneyStyleSmall,
                                    color = extras.paid,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                OutlinedButton(
                                    onClick = { onOpenAddUnit(prop) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Unit", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = if (selectedPropertyId == null) "All Units & Tenants (${filteredUnits.size})"
                    else "Filtered Units (${filteredUnits.size})",
                    actionLabel = if (selectedPropertyId != null) "Show All" else null,
                    onAction = if (selectedPropertyId != null) ({ selectedPropertyId = null }) else null,
                )
            }

            if (filteredUnits.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.MeetingRoom,
                        title = "No unit listings yet",
                        subtitle = "Add individual units with rent, lease dates, and tenant details.",
                        primaryActionLabel = "Add Unit Listing",
                        onPrimaryAction = { onOpenAddUnit(properties.firstOrNull()) },
                    )
                }
            } else {
                items(filteredUnits, key = { it.id }) { unit ->
                    val status = UnitStatus.fromKey(unit.status)
                    KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${unit.propertyName} • Unit ${unit.unitNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${unit.bedrooms} bd • ${unit.bathrooms} ba • ${unit.sqft} sqft",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    label = status.label,
                                    containerColor = when (status) {
                                        UnitStatus.OCCUPIED -> extras.paidBg
                                        UnitStatus.VACANT -> MaterialTheme.colorScheme.primaryContainer
                                        UnitStatus.MAINTENANCE -> extras.pendingBg
                                    },
                                    contentColor = when (status) {
                                        UnitStatus.OCCUPIED -> extras.paid
                                        UnitStatus.VACANT -> MaterialTheme.colorScheme.onPrimaryContainer
                                        UnitStatus.MAINTENANCE -> extras.pending
                                    },
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${FormatUtils.moneyWhole(unit.monthlyRent)} / mo • Due ${unit.dueDay}th",
                                        style = MoneyStyleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (unit.tenantName.isNotBlank()) {
                                            "Tenant: ${unit.tenantName}${if (unit.leaseEnd.isNotBlank()) " • Ends ${unit.leaseEnd}" else ""}"
                                        } else "Available for new tenant",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onAssignTenant(unit) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (unit.tenantName.isBlank()) "Add Tenant" else "Update Tenant")
                                }
                                if (unit.tenantName.isNotBlank()) {
                                    Button(
                                        onClick = { onMessageTenant(unit) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Message")
                                    }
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
fun AddPropertyDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, PropertyType, String, Int, Int?, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var totalUnits by remember { mutableStateOf("4") }
    var purchaseYear by remember { mutableStateOf("2022") }
    var notes by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(PropertyType.APARTMENT) }
    var selectedImage by remember { mutableStateOf("meridian") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Add Rental Property", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Property Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Street Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City, State") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = totalUnits,
                        onValueChange = { totalUnits = it.filter(Char::isDigit) },
                        label = { Text("Units") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = purchaseYear,
                        onValueChange = { purchaseYear = it.filter(Char::isDigit).take(4) },
                        label = { Text("Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Property Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PropertyType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label) },
                        )
                    }
                }
                Text("Cover Photo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("meridian" to "Brick", "harbor" to "Cedar", "parkview" to "Loft").forEach { (key, label) ->
                        Surface(
                            onClick = { selectedImage = key },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (selectedImage == key) 2.dp else 1.dp,
                                color = if (selectedImage == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PropertyImage(
                                    imageKey = key,
                                    contentDescription = label,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
                                )
                                Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        if (name.isBlank() || address.isBlank() || city.isBlank()) {
                            error = "Please enter name, address, and city."
                        } else {
                            onSave(
                                name, address, city, selectedType, selectedImage,
                                totalUnits.toIntOrNull()?.coerceIn(1, 500) ?: 1,
                                purchaseYear.toIntOrNull(), notes,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_property_button"),
                ) {
                    Text("Save Property")
                }
            }
        }
    }
}

@Composable
fun AddUnitDialog(
    properties: List<Property>,
    preselected: Property?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, Double, Int, Double, Double, UnitStatus, String, String, String, String, String, Int) -> Unit,
) {
    var selectedProp by remember { mutableStateOf(preselected ?: properties.firstOrNull()) }
    var unitNumber by remember { mutableStateOf("") }
    var bedrooms by remember { mutableStateOf("2") }
    var bathrooms by remember { mutableStateOf("1.5") }
    var sqft by remember { mutableStateOf("900") }
    var rent by remember { mutableStateOf("") }
    var deposit by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(UnitStatus.VACANT) }
    var tenantName by remember { mutableStateOf("") }
    var tenantEmail by remember { mutableStateOf("") }
    var tenantPhone by remember { mutableStateOf("") }
    var leaseEnd by remember { mutableStateOf("2027-12-31") }
    var dueDay by remember { mutableStateOf("1") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Add Unit Listing", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    properties.forEach { p ->
                        FilterChip(
                            selected = selectedProp?.id == p.id,
                            onClick = { selectedProp = p },
                            label = { Text(p.name) },
                        )
                    }
                }
                OutlinedTextField(value = unitNumber, onValueChange = { unitNumber = it }, label = { Text("Unit # (e.g., 2B)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bedrooms, onValueChange = { bedrooms = it.filter(Char::isDigit) }, label = { Text("Beds") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bathrooms, onValueChange = { bathrooms = it }, label = { Text("Baths") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sqft, onValueChange = { sqft = it.filter(Char::isDigit) }, label = { Text("Sqft") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rent, onValueChange = { rent = it }, label = { Text("Rent ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = deposit, onValueChange = { deposit = it }, label = { Text("Deposit ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnitStatus.entries.forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                OutlinedTextField(value = tenantName, onValueChange = { tenantName = it }, label = { Text("Tenant Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (tenantName.isNotBlank()) {
                    OutlinedTextField(value = tenantEmail, onValueChange = { tenantEmail = it }, label = { Text("Tenant Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tenantPhone, onValueChange = { tenantPhone = it }, label = { Text("Tenant Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = leaseEnd, onValueChange = { leaseEnd = it }, label = { Text("Lease End") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dueDay, onValueChange = { dueDay = it.filter(Char::isDigit).take(2) }, label = { Text("Due Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        val prop = selectedProp
                        val rentVal = rent.toDoubleOrNull()
                        if (prop == null || unitNumber.isBlank() || rentVal == null) {
                            error = "Please choose a property, unit number, and rent."
                        } else {
                            onSave(
                                prop.id, prop.name, unitNumber,
                                bedrooms.toIntOrNull() ?: 1,
                                bathrooms.toDoubleOrNull() ?: 1.0,
                                sqft.toIntOrNull() ?: 0,
                                rentVal,
                                deposit.toDoubleOrNull() ?: rentVal,
                                if (tenantName.isNotBlank()) UnitStatus.OCCUPIED else status,
                                tenantName, tenantEmail, tenantPhone,
                                "", leaseEnd,
                                dueDay.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Save Unit")
                }
            }
        }
    }
}

@Composable
fun AssignTenantDialog(
    unit: UnitListing,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Double, Int) -> Unit,
) {
    var name by remember { mutableStateOf(unit.tenantName) }
    var email by remember { mutableStateOf(unit.tenantEmail) }
    var phone by remember { mutableStateOf(unit.tenantPhone) }
    var leaseStart by remember { mutableStateOf(unit.leaseStart.ifBlank { "2027-01-01" }) }
    var leaseEnd by remember { mutableStateOf(unit.leaseEnd.ifBlank { "2027-12-31" }) }
    var rent by remember { mutableStateOf(if (unit.monthlyRent > 0) unit.monthlyRent.toInt().toString() else "") }
    var dueDay by remember { mutableStateOf(unit.dueDay.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tenant • Unit ${unit.unitNumber}", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = leaseStart, onValueChange = { leaseStart = it }, label = { Text("Lease Start") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = leaseEnd, onValueChange = { leaseEnd = it }, label = { Text("Lease End") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rent, onValueChange = { rent = it }, label = { Text("Monthly Rent ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dueDay, onValueChange = { dueDay = it.filter(Char::isDigit).take(2) }, label = { Text("Due Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        if (name.isBlank()) error = "Please enter the tenant's name."
                        else onSave(
                            unit.id, name, email, phone, leaseStart, leaseEnd,
                            rent.toDoubleOrNull() ?: unit.monthlyRent,
                            dueDay.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Save Tenant Lease")
                }
            }
        }
    }
}
