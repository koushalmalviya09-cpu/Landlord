package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LedgerTransaction
import com.example.data.MaintenanceRequest
import com.example.data.MaintenanceStatus
import com.example.data.PaymentStatus
import com.example.data.PortalRole
import com.example.data.Property
import com.example.data.TransactionKind
import com.example.data.UnitListing
import com.example.data.UnitStatus
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeystoneCard
import com.example.ui.components.MetricChipTile
import com.example.ui.components.MonthlyBarPoint
import com.example.ui.components.OccupancyDonutChart
import com.example.ui.components.RevenueBarChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalKeystoneColors
import com.example.ui.theme.MoneyStyleLarge
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.FormatUtils

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    properties: List<Property>,
    units: List<UnitListing>,
    transactions: List<LedgerTransaction>,
    maintenance: List<MaintenanceRequest>,
    onLoadSample: () -> Unit,
    onAddProperty: () -> Unit,
    onAddTenant: () -> Unit,
    onCollectRent: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenProperties: () -> Unit,
    onSendOverdueAlert: (LedgerTransaction) -> Unit,
    onShowReceipt: (LedgerTransaction) -> Unit,
    onPayRentOnline: (LedgerTransaction) -> Unit,
) {
    val role = PortalRole.fromKey(profile?.activeView ?: PortalRole.LANDLORD.name)
    if (role == PortalRole.TENANT) {
        TenantDashboardContent(
            profile = profile,
            units = units,
            transactions = transactions,
            maintenance = maintenance,
            onPayRentOnline = onPayRentOnline,
            onOpenMaintenance = onOpenMaintenance,
            onShowReceipt = onShowReceipt,
        )
    } else {
        LandlordDashboardContent(
            profile = profile,
            properties = properties,
            units = units,
            transactions = transactions,
            maintenance = maintenance,
            onLoadSample = onLoadSample,
            onAddProperty = onAddProperty,
            onAddTenant = onAddTenant,
            onCollectRent = onCollectRent,
            onOpenMaintenance = onOpenMaintenance,
            onOpenFinance = onOpenFinance,
            onOpenProperties = onOpenProperties,
            onSendOverdueAlert = onSendOverdueAlert,
            onShowReceipt = onShowReceipt,
        )
    }
}

@Composable
private fun LandlordDashboardContent(
    profile: UserProfile?,
    properties: List<Property>,
    units: List<UnitListing>,
    transactions: List<LedgerTransaction>,
    maintenance: List<MaintenanceRequest>,
    onLoadSample: () -> Unit,
    onAddProperty: () -> Unit,
    onAddTenant: () -> Unit,
    onCollectRent: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenProperties: () -> Unit,
    onSendOverdueAlert: (LedgerTransaction) -> Unit,
    onShowReceipt: (LedgerTransaction) -> Unit,
) {
    val extras = LocalKeystoneColors.current

    val paidIncome = remember(transactions) {
        transactions.filter { it.kind == TransactionKind.INCOME.name && it.status == PaymentStatus.PAID.name }
            .sumOf { it.amount }
    }
    val totalExpenses = remember(transactions) {
        transactions.filter { it.kind == TransactionKind.EXPENSE.name }.sumOf { it.amount }
    }
    val netCashFlow = paidIncome - totalExpenses
    val overdueTx = remember(transactions) {
        transactions.filter { it.status == PaymentStatus.OVERDUE.name }
    }
    val occupiedCount = units.count { it.status == UnitStatus.OCCUPIED.name }
    val vacantCount = units.count { it.status == UnitStatus.VACANT.name }
    val mntUnitCount = units.count { it.status == UnitStatus.MAINTENANCE.name }
    val openTickets = maintenance.count { it.status != MaintenanceStatus.RESOLVED.name }

    val chartPoints = remember(transactions) {
        val grouped = transactions.groupBy { it.dateIso.take(7) }.toSortedMap()
        if (grouped.isEmpty()) {
            listOf(
                MonthlyBarPoint("Oct", 0.0, 0.0),
                MonthlyBarPoint("Nov", 0.0, 0.0),
                MonthlyBarPoint("Dec", 0.0, 0.0),
            )
        } else {
            grouped.entries.toList().takeLast(6).map { (ym, list) ->
                val shortMonth = when (ym.takeLast(2)) {
                    "01" -> "Jan"; "02" -> "Feb"; "03" -> "Mar"; "04" -> "Apr"
                    "05" -> "May"; "06" -> "Jun"; "07" -> "Jul"; "08" -> "Aug"
                    "09" -> "Sep"; "10" -> "Oct"; "11" -> "Nov"; "12" -> "Dec"
                    else -> ym.takeLast(2)
                }
                MonthlyBarPoint(
                    label = shortMonth,
                    income = list.filter { it.kind == TransactionKind.INCOME.name && it.status == PaymentStatus.PAID.name }.sumOf { it.amount },
                    expense = list.filter { it.kind == TransactionKind.EXPENSE.name }.sumOf { it.amount },
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Portfolio Revenue Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(listOf(extras.heroStart, extras.heroEnd))
                        )
                        .padding(22.dp),
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "NET OPERATING INCOME",
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.onHero.copy(alpha = 0.78f),
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = extras.onHero.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = "${properties.size} properties",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.onHero,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = FormatUtils.money(netCashFlow),
                            style = MoneyStyleLarge,
                            color = extras.onHero,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Collected Rent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.onHero.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = FormatUtils.moneyWhole(paidIncome),
                                    style = MoneyStyleMedium,
                                    color = extras.onHero,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Expenses",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.onHero.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = FormatUtils.moneyWhole(totalExpenses),
                                    style = MoneyStyleMedium,
                                    color = extras.onHero,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Overdue",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.onHero.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = FormatUtils.moneyWhole(overdueTx.sumOf { it.amount }),
                                    style = MoneyStyleMedium,
                                    color = extras.onHero,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Outlined.Apartment,
                    label = "Property",
                    onClick = onAddProperty,
                    tag = "quick_add_property",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Outlined.PersonAdd,
                    label = "Tenant",
                    onClick = onAddTenant,
                    tag = "quick_add_tenant",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Outlined.Payments,
                    label = "Collect",
                    onClick = onCollectRent,
                    tag = "quick_collect_rent",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Outlined.Build,
                    label = "Repair",
                    onClick = onOpenMaintenance,
                    tag = "quick_maintenance",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Overdue Rent Alert Banner
        if (overdueTx.isNotEmpty()) {
            item {
                val first = overdueTx.first()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extras.overdueBg,
                    border = BorderStroke(1.dp, extras.overdue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Overdue rent",
                                tint = extras.overdue,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${overdueTx.size} overdue rent payment${if (overdueTx.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.titleSmall,
                                color = extras.overdue,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${first.tenantName.ifBlank { first.title }} • ${FormatUtils.money(first.amount)} past due",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onSendOverdueAlert(first) },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.overdue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("send_overdue_alert_button"),
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push & Remind")
                            }
                            OutlinedButton(
                                onClick = onOpenFinance,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("View Ledger")
                            }
                        }
                    }
                }
            }
        }

        // First-launch empty state if no properties yet
        if (properties.isEmpty() && units.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Apartment,
                    title = "Welcome to Keystone, ${profile?.displayName?.substringBefore(" ") ?: "Landlord"}",
                    subtitle = "Add your first rental building to track units, rent payments, expenses, and direct tenant chat—or load a sample portfolio to explore right away.",
                    primaryActionLabel = "Add First Property",
                    onPrimaryAction = onAddProperty,
                    secondaryActionLabel = "Load Sample Portfolio",
                    onSecondaryAction = onLoadSample,
                )
            }
        }

        // Revenue Analytics Card
        item {
            SectionHeader(
                title = "Revenue Analytics",
                actionLabel = "Tax Report",
                onAction = onOpenFinance,
            )
            Spacer(Modifier.height(8.dp))
            KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Income vs. Expenses",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Monthly cash flow from synced ledger entries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    RevenueBarChart(points = chartPoints)
                }
            }
        }

        // Occupancy & Operations Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KeystoneCard(
                    onClick = onOpenProperties,
                    modifier = Modifier.weight(1.3f),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OccupancyDonutChart(
                            occupied = occupiedCount,
                            vacant = vacantCount,
                            maintenance = mntUnitCount,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Occupancy", style = MaterialTheme.typography.titleSmall)
                            Text("$occupiedCount Occupied", style = MaterialTheme.typography.bodySmall, color = extras.paid)
                            Text("$vacantCount Vacant", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (mntUnitCount > 0) {
                                Text("$mntUnitCount Repair", style = MaterialTheme.typography.bodySmall, color = extras.pending)
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricChipTile(
                        label = "Open Tickets",
                        value = "$openTickets",
                        accent = if (openTickets > 0) extras.pending else extras.paid,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Recent Receipts & Activity
        if (transactions.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Activity",
                    actionLabel = "All Ledger",
                    onAction = onOpenFinance,
                )
            }
            items(transactions.take(4), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    onClick = { onShowReceipt(tx) },
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TenantDashboardContent(
    profile: UserProfile?,
    units: List<UnitListing>,
    transactions: List<LedgerTransaction>,
    maintenance: List<MaintenanceRequest>,
    onPayRentOnline: (LedgerTransaction) -> Unit,
    onOpenMaintenance: () -> Unit,
    onShowReceipt: (LedgerTransaction) -> Unit,
) {
    val extras = LocalKeystoneColors.current
    val primaryUnit = units.firstOrNull { it.status == UnitStatus.OCCUPIED.name } ?: units.firstOrNull()
    val pendingRent = transactions.firstOrNull {
        it.kind == TransactionKind.INCOME.name && it.status != PaymentStatus.PAID.name
    }
    val paidReceipts = transactions.filter {
        it.kind == TransactionKind.INCOME.name && it.status == PaymentStatus.PAID.name
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.linearGradient(listOf(extras.heroStart, extras.heroEnd)))
                        .padding(22.dp),
                ) {
                    Column {
                        Text(
                            text = "TENANT PORTAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.onHero.copy(alpha = 0.78f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = primaryUnit?.let { "${it.propertyName} • Unit ${it.unitNumber}" }
                                ?: "Welcome, ${profile?.displayName ?: "Resident"}",
                            style = MaterialTheme.typography.titleLarge,
                            color = extras.onHero,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (pendingRent != null) {
                                FormatUtils.money(pendingRent.amount)
                            } else {
                                "$0.00 Due"
                            },
                            style = MoneyStyleLarge,
                            color = extras.onHero,
                        )
                        Text(
                            text = if (pendingRent != null) {
                                "${pendingRent.status} • Due ${pendingRent.dueDateIso.ifBlank { pendingRent.dateIso }}"
                            } else if (primaryUnit != null) {
                                "Monthly Rent: ${FormatUtils.money(primaryUnit.monthlyRent)} • Lease ends ${primaryUnit.leaseEnd.ifBlank { "—" }}"
                            } else {
                                "No active balance right now."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.onHero.copy(alpha = 0.85f),
                        )
                        if (pendingRent != null) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { onPayRentOnline(pendingRent) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extras.onHero,
                                    contentColor = extras.heroStart,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("tenant_pay_rent_button"),
                            ) {
                                Text("Pay Rent Online or by Check")
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Outlined.Payments,
                    label = "Pay Rent",
                    onClick = {
                        pendingRent?.let(onPayRentOnline)
                    },
                    tag = "tenant_quick_pay",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Outlined.Build,
                    label = "Request Repair",
                    onClick = onOpenMaintenance,
                    tag = "tenant_quick_repair",
                    modifier = Modifier.weight(1f),
                )
                QuickActionTile(
                    icon = Icons.Outlined.NotificationsActive,
                    label = "Receipts",
                    onClick = { paidReceipts.firstOrNull()?.let(onShowReceipt) },
                    tag = "tenant_quick_receipts",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionHeader(title = "Payment Receipts")
        }

        if (paidReceipts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No receipts yet",
                    subtitle = "Once you pay rent online or log a check, verified digital receipts appear here automatically.",
                )
            }
        } else {
            items(paidReceipts.take(6), key = { it.id }) { tx ->
                TransactionRowCard(tx = tx, onClick = { onShowReceipt(tx) })
            }
        }

        item {
            SectionHeader(title = "My Repair Tickets", actionLabel = "New Request", onAction = onOpenMaintenance)
        }
        if (maintenance.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Build,
                    title = "Everything looks good",
                    subtitle = "Submit a maintenance request anytime if something in your unit needs attention.",
                    primaryActionLabel = "Request Maintenance",
                    onPrimaryAction = onOpenMaintenance,
                )
            }
        } else {
            items(maintenance.take(3), key = { it.id }) { req ->
                KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${req.propertyName} • Unit ${req.unitNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = req.status.replace("_", " "),
                            containerColor = when (req.status) {
                                "RESOLVED" -> extras.paidBg
                                "IN_PROGRESS" -> extras.pendingBg
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = when (req.status) {
                                "RESOLVED" -> extras.paid
                                "IN_PROGRESS" -> extras.pending
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    KeystoneCard(
        onClick = onClick,
        modifier = modifier.testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: LedgerTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalKeystoneColors.current
    val isIncome = tx.kind == TransactionKind.INCOME.name
    val statusBg = when (tx.status) {
        PaymentStatus.PAID.name -> extras.paidBg
        PaymentStatus.OVERDUE.name -> extras.overdueBg
        else -> extras.pendingBg
    }
    val statusFg = when (tx.status) {
        PaymentStatus.PAID.name -> extras.paid
        PaymentStatus.OVERDUE.name -> extras.overdue
        else -> extras.pending
    }
    KeystoneCard(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(tx.dateIso)
                        if (tx.propertyName.isNotBlank()) append(" • ${tx.propertyName}")
                        if (tx.checkNumber.isNotBlank()) append(" • Check #${tx.checkNumber}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(label = tx.status, containerColor = statusBg, contentColor = statusFg)
                    Text(
                        text = tx.receiptNumber,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isIncome) "+" else "-"}${FormatUtils.moneyWhole(tx.amount)}",
                    style = MoneyStyleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isIncome) extras.paid else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = tx.category.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
