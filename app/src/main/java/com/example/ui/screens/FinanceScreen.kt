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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.KeystoneRepository
import com.example.data.LedgerTransaction
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Property
import com.example.data.TransactionCategory
import com.example.data.TransactionKind
import com.example.data.UnitListing
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KeystoneCard
import com.example.ui.components.MetricChipTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalKeystoneColors
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.FormatUtils

@Composable
fun FinanceScreen(
    transactions: List<LedgerTransaction>,
    onOpenRecordTransaction: (TransactionKind) -> Unit,
    onExportTaxCsv: (String) -> Unit,
    onShareTaxCsv: (String) -> Unit,
    onCollectOverdue: (LedgerTransaction) -> Unit,
    onRemindOverdue: (LedgerTransaction) -> Unit,
    onShowReceipt: (LedgerTransaction) -> Unit,
) {
    val extras = LocalKeystoneColors.current
    var filterTab by remember { mutableStateOf("ALL") }
    var taxYear by remember { mutableStateOf("2026") }

    val yearFiltered = remember(transactions, taxYear) {
        if (taxYear == "All") transactions else transactions.filter { it.dateIso.startsWith(taxYear) }
    }
    val totalIncome = remember(yearFiltered) {
        yearFiltered.filter { it.kind == TransactionKind.INCOME.name && it.status == PaymentStatus.PAID.name }.sumOf { it.amount }
    }
    val totalExpenses = remember(yearFiltered) {
        yearFiltered.filter { it.kind == TransactionKind.EXPENSE.name }.sumOf { it.amount }
    }
    val deductibleTotal = remember(yearFiltered) {
        yearFiltered.filter { it.kind == TransactionKind.EXPENSE.name && it.taxDeductible }.sumOf { it.amount }
    }
    val expenseByCategory = remember(yearFiltered) {
        yearFiltered.filter { it.kind == TransactionKind.EXPENSE.name }
            .groupBy { TransactionCategory.fromKey(it.category).label }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
    }

    val displayed = remember(yearFiltered, filterTab) {
        when (filterTab) {
            "INCOME" -> yearFiltered.filter { it.kind == TransactionKind.INCOME.name }
            "EXPENSE" -> yearFiltered.filter { it.kind == TransactionKind.EXPENSE.name }
            "OVERDUE" -> yearFiltered.filter { it.status == PaymentStatus.OVERDUE.name }
            else -> yearFiltered
        }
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
                    onClick = { onOpenRecordTransaction(TransactionKind.INCOME) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("record_rent_button"),
                ) {
                    Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Collect Rent")
                }
                OutlinedButton(
                    onClick = { onOpenRecordTransaction(TransactionKind.EXPENSE) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("record_expense_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Expense")
                }
            }
        }

        // KPI Summary Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricChipTile(
                    label = "Paid Income",
                    value = FormatUtils.moneyWhole(totalIncome),
                    accent = extras.paid,
                    modifier = Modifier.weight(1f),
                )
                MetricChipTile(
                    label = "Expenses",
                    value = FormatUtils.moneyWhole(totalExpenses),
                    accent = extras.pending,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricChipTile(
                    label = "Tax Deductible",
                    value = FormatUtils.moneyWhole(deductibleTotal),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                MetricChipTile(
                    label = "Net Cash Flow",
                    value = FormatUtils.moneyWhole(totalIncome - totalExpenses),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Exportable Tax Report Card
        item {
            KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Schedule E Tax Report", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Export income, deductible expenses & receipt ledger as CSV",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("2026", "2025", "All").forEach { yr ->
                            FilterChip(
                                selected = taxYear == yr,
                                onClick = { taxYear = yr },
                                label = { Text(yr) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onExportTaxCsv(taxYear) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("export_tax_csv_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save CSV")
                        }
                        OutlinedButton(
                            onClick = { onShareTaxCsv(taxYear) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("share_tax_csv_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        // Tax-Deductible Expense Breakdown
        if (expenseByCategory.isNotEmpty()) {
            item {
                KeystoneCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Expense Breakdown", style = MaterialTheme.typography.titleMedium)
                        val maxExpense = totalExpenses.coerceAtLeast(1.0)
                        expenseByCategory.forEach { (label, amt) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                    Text(FormatUtils.money(amt), style = MoneyStyleSmall, fontWeight = FontWeight.SemiBold)
                                }
                                LinearProgressIndicator(
                                    progress = { (amt / maxExpense).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = extras.chartExpense,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips + Ledger
        item {
            SectionHeader(title = "Transactions (${displayed.size})")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("ALL" to "All", "INCOME" to "Income", "EXPENSE" to "Expenses", "OVERDUE" to "Overdue").forEach { (key, label) ->
                    FilterChip(
                        selected = filterTab == key,
                        onClick = { filterTab = key },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No matching transactions",
                    subtitle = "Record rent payments or property expenses to build your live ledger and tax report.",
                )
            }
        } else {
            items(displayed, key = { it.id }) { tx ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionRowCard(tx = tx, onClick = { onShowReceipt(tx) })
                    if (tx.status != PaymentStatus.PAID.name && tx.kind == TransactionKind.INCOME.name) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onCollectOverdue(tx) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Mark Paid / Collect")
                            }
                            OutlinedButton(
                                onClick = { onRemindOverdue(tx) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send Alert")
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
fun RecordTransactionDialog(
    initialKind: TransactionKind,
    properties: List<Property>,
    units: List<UnitListing>,
    onDismiss: () -> Unit,
    onSubmit: (
        TransactionKind,
        TransactionCategory,
        String,
        Double,
        PaymentStatus,
        PaymentMethod,
        String,
        String,
        String,
        String,
        String,
        String,
        String,
        String,
        Boolean,
        String,
        Boolean,
    ) -> Unit,
) {
    var kind by remember { mutableStateOf(initialKind) }
    var category by remember {
        mutableStateOf(if (initialKind == TransactionKind.INCOME) TransactionCategory.RENT else TransactionCategory.REPAIRS)
    }
    var selectedUnit by remember { mutableStateOf(units.firstOrNull { it.tenantName.isNotBlank() } ?: units.firstOrNull()) }
    var selectedProperty by remember { mutableStateOf(properties.firstOrNull()) }
    var title by remember {
        mutableStateOf(
            if (initialKind == TransactionKind.INCOME) {
                selectedUnit?.let { "Rent — Unit ${it.unitNumber}" } ?: "Monthly Rent Payment"
            } else ""
        )
    }
    var amount by remember {
        mutableStateOf(
            if (initialKind == TransactionKind.INCOME && (selectedUnit?.monthlyRent ?: 0.0) > 0) {
                selectedUnit!!.monthlyRent.toInt().toString()
            } else ""
        )
    }
    var status by remember { mutableStateOf(PaymentStatus.PAID) }
    var method by remember { mutableStateOf(PaymentMethod.ONLINE_ACH) }
    var checkNumber by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(KeystoneRepository.todayIso()) }
    var deductible by remember { mutableStateOf(initialKind == TransactionKind.EXPENSE) }
    var sendAutoReceipt by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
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
                    Text(
                        if (kind == TransactionKind.INCOME) "Collect Rent Payment" else "Record Property Expense",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = {
                                kind = k
                                category = if (k == TransactionKind.INCOME) TransactionCategory.RENT else TransactionCategory.REPAIRS
                                deductible = (k == TransactionKind.EXPENSE)
                            },
                            label = { Text(k.label) },
                        )
                    }
                }
                if (kind == TransactionKind.INCOME && units.isNotEmpty()) {
                    Text("Unit / Tenant", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        units.forEach { u ->
                            FilterChip(
                                selected = selectedUnit?.id == u.id,
                                onClick = {
                                    selectedUnit = u
                                    title = "Rent — Unit ${u.unitNumber}"
                                    if (u.monthlyRent > 0) amount = u.monthlyRent.toInt().toString()
                                },
                                label = { Text("${u.unitNumber}${if (u.tenantName.isNotBlank()) " • ${u.tenantName.substringBefore(" ")}" else ""}") },
                            )
                        }
                    }
                } else if (properties.isNotEmpty()) {
                    Text("Property", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        properties.forEach { p ->
                            FilterChip(
                                selected = selectedProperty?.id == p.id,
                                onClick = { selectedProperty = p },
                                label = { Text(p.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val cats = if (kind == TransactionKind.INCOME) TransactionCategory.incomeCategories() else TransactionCategory.expenseCategories()
                    cats.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                if (method == PaymentMethod.CHECK) {
                    OutlinedTextField(
                        value = checkNumber,
                        onValueChange = { checkNumber = it },
                        label = { Text("Check Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (kind == TransactionKind.INCOME) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentStatus.entries.forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sendAutoReceipt, onCheckedChange = { sendAutoReceipt = it })
                        Text("Send automated receipt to tenant chat", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deductible, onCheckedChange = { deductible = it })
                        Text("Tax-deductible Schedule E expense", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Memo (optional)") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        val amt = amount.toDoubleOrNull()
                        if (title.isBlank() || amt == null || amt <= 0.0) {
                            error = "Please enter a valid description and positive amount."
                        } else {
                            val propId = if (kind == TransactionKind.INCOME) selectedUnit?.propertyId ?: "" else selectedProperty?.id ?: ""
                            val propName = if (kind == TransactionKind.INCOME) selectedUnit?.propertyName ?: "" else selectedProperty?.name ?: ""
                            onSubmit(
                                kind, category, title, amt,
                                if (kind == TransactionKind.EXPENSE) PaymentStatus.PAID else status,
                                method, propId, propName,
                                if (kind == TransactionKind.INCOME) selectedUnit?.id ?: "" else "",
                                if (kind == TransactionKind.INCOME) selectedUnit?.unitNumber ?: "" else "",
                                if (kind == TransactionKind.INCOME) selectedUnit?.tenantName ?: "" else "",
                                dateIso, "", checkNumber, deductible, notes,
                                kind == TransactionKind.INCOME && sendAutoReceipt,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_transaction_button"),
                ) {
                    Text(if (kind == TransactionKind.INCOME) "Save & Issue Receipt" else "Save Expense")
                }
            }
        }
    }
}

@Composable
fun CollectPaymentDialog(
    tx: LedgerTransaction,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod, String) -> Unit,
) {
    var method by remember { mutableStateOf(PaymentMethod.ONLINE_ACH) }
    var checkNumber by remember { mutableStateOf("") }
    var bankLast4 by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = LocalKeystoneColors.current.paid, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Secure Rent Payment", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                Text(
                    text = "${tx.title} • ${FormatUtils.money(tx.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                HorizontalDivider(color = LocalKeystoneColors.current.cardBorder)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(PaymentMethod.ONLINE_ACH, PaymentMethod.ONLINE_CARD, PaymentMethod.CHECK).forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                    }
                }
                if (method == PaymentMethod.CHECK) {
                    OutlinedTextField(
                        value = checkNumber,
                        onValueChange = { checkNumber = it },
                        label = { Text("Check Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = bankLast4,
                        onValueChange = { bankLast4 = it.filter(Char::isDigit).take(4) },
                        label = { Text(if (method == PaymentMethod.ONLINE_ACH) "Bank Last 4 Digits (Optional)" else "Card Last 4 Digits (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Only the payment reference & receipt number are stored in your cloud ledger—never full account or card numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        val ref = if (method == PaymentMethod.CHECK) checkNumber else if (bankLast4.isNotBlank()) "****$bankLast4" else ""
                        onConfirm(method, ref)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_payment_button"),
                ) {
                    Text("Confirm ${FormatUtils.money(tx.amount)} Payment")
                }
            }
        }
    }
}
