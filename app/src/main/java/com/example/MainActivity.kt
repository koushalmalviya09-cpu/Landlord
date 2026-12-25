package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.signOutUser
import com.example.data.KeystoneRepository
import com.example.data.LedgerTransaction
import com.example.data.MessageType
import com.example.data.PortalRole
import com.example.data.Property
import com.example.data.TransactionKind
import com.example.data.UiState
import com.example.data.UnitListing
import com.example.ui.KeystoneViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.AddMaintenanceDialog
import com.example.ui.screens.AddPropertyDialog
import com.example.ui.screens.AddUnitDialog
import com.example.ui.screens.AssignTenantDialog
import com.example.ui.screens.CollectPaymentDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.PropertiesScreen
import com.example.ui.screens.RecordTransactionDialog
import com.example.ui.screens.SettingsDialog
import com.example.ui.theme.DashboardTheme
import com.example.ui.theme.KeystoneTheme
import com.example.util.FormatUtils
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class KeystoneTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    PROPERTIES("Units", Icons.Filled.Apartment, Icons.Outlined.Apartment),
    FINANCE("Finance", Icons.Filled.Payments, Icons.Outlined.Payments),
    REPAIRS("Repairs", Icons.Filled.Build, Icons.Outlined.Build),
    CHAT("Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        setContent {
            KeystoneAppRoot()
        }
    }
}

@Composable
fun KeystoneAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        KeystoneTheme(dashboardTheme = DashboardTheme.FOREST_BRASS) {
            Surface(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                color = MaterialTheme.colorScheme.background,
            ) {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                )
            }
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedKeystoneShell(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedKeystoneShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repository = remember(context, currentUserId) { KeystoneRepository(context) }
    val vm: KeystoneViewModel = viewModel(
        key = currentUserId,
        factory = KeystoneViewModel.factory(repository),
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val propertiesState by vm.propertiesState.collectAsStateWithLifecycle()
    val unitsState by vm.unitsState.collectAsStateWithLifecycle()
    val transactionsState by vm.transactionsState.collectAsStateWithLifecycle()
    val maintenanceState by vm.maintenanceState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val automationsState by vm.automationsState.collectAsStateWithLifecycle()
    val feedback by vm.feedbackMessage.collectAsStateWithLifecycle()
    val receiptToShow by vm.receiptToShow.collectAsStateWithLifecycle()
    val profileBootError by vm.profileBootError.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val properties = (propertiesState as? UiState.Success)?.data ?: emptyList()
    val units = (unitsState as? UiState.Success)?.data ?: emptyList()
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val maintenance = (maintenanceState as? UiState.Success)?.data ?: emptyList()
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val automations = (automationsState as? UiState.Success)?.data ?: emptyList()

    val activeTheme = DashboardTheme.fromKey(profile?.dashboardTheme ?: DashboardTheme.FOREST_BRASS.name)
    val activeRole = PortalRole.fromKey(profile?.activeView ?: PortalRole.LANDLORD.name)

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(KeystoneTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showAddProperty by remember { mutableStateOf(false) }
    var unitDialogProperty by remember { mutableStateOf<Property?>(null) }
    var showAddUnit by remember { mutableStateOf(false) }
    var unitForTenant by remember { mutableStateOf<UnitListing?>(null) }
    var recordTxKind by remember { mutableStateOf<TransactionKind?>(null) }
    var txToCollect by remember { mutableStateOf<LedgerTransaction?>(null) }
    var showAddMaintenance by remember { mutableStateOf(false) }
    var selectedChatThreadId by remember { mutableStateOf<String?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPermission = granted
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            }.onSuccess {
                // Snack handled cleanly
            }
        }
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearFeedback()
        }
    }

    fun shareText(title: String, text: String, mime: String = "text/plain") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    KeystoneTheme(dashboardTheme = activeTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                        title = {
                            Column {
                                Text(
                                    text = when (currentTab) {
                                        KeystoneTab.HOME -> "Keystone"
                                        KeystoneTab.PROPERTIES -> "Properties & Units"
                                        KeystoneTab.FINANCE -> "Finance & Taxes"
                                        KeystoneTab.REPAIRS -> "Maintenance"
                                        KeystoneTab.CHAT -> "Messages"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "${activeRole.label} Portal • ${activeTheme.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            Surface(
                                onClick = {
                                    val next = if (activeRole == PortalRole.LANDLORD) PortalRole.TENANT else PortalRole.LANDLORD
                                    vm.switchRole(next)
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(end = 4.dp).testTag("toggle_role_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Outlined.SwapHoriz,
                                        contentDescription = "Switch portal",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = activeRole.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.testTag("open_settings_button"),
                            ) {
                                Icon(
                                    Icons.Outlined.Palette,
                                    contentDescription = "Theme & settings",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            KeystoneTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            KeystoneTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        val anyInitialError = profileBootError
                            ?: (propertiesState as? UiState.Error)?.message
                            ?: (transactionsState as? UiState.Error)?.message

                        if (profileState is UiState.Loading && propertiesState is UiState.Loading && anyInitialError == null) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator()
                                Text("Syncing your Keystone workspace…", style = MaterialTheme.typography.bodySmall)
                            }
                        } else if (anyInitialError != null && properties.isEmpty() && transactions.isEmpty()) {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(anyInitialError, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                Button(onClick = { vm.ensureProfileInitialized() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry Sync")
                                }
                            }
                        } else {
                            when (currentTab) {
                                KeystoneTab.HOME -> DashboardScreen(
                                    profile = profile,
                                    properties = properties,
                                    units = units,
                                    transactions = transactions,
                                    maintenance = maintenance,
                                    onLoadSample = { vm.loadSamplePortfolio() },
                                    onAddProperty = { showAddProperty = true },
                                    onAddTenant = {
                                        if (units.isNotEmpty()) unitForTenant = units.firstOrNull { it.tenantName.isBlank() } ?: units.first()
                                        else currentTab = KeystoneTab.PROPERTIES
                                    },
                                    onCollectRent = { recordTxKind = TransactionKind.INCOME },
                                    onOpenMaintenance = { showAddMaintenance = true },
                                    onOpenFinance = { currentTab = KeystoneTab.FINANCE },
                                    onOpenProperties = { currentTab = KeystoneTab.PROPERTIES },
                                    onSendOverdueAlert = { tx ->
                                        val msg = "Overdue Reminder: ${tx.title} (${FormatUtils.money(tx.amount)}) is past due. Please pay securely online or via check."
                                        NotificationHelper.sendOverdueAlert(context, "Overdue Rent Alert", msg)
                                        val tid = tx.unitId.ifBlank { tx.id }
                                        vm.sendChatMessage(
                                            threadId = tid,
                                            threadTitle = tx.tenantName.ifBlank { tx.title },
                                            propertyName = tx.propertyName,
                                            unitNumber = tx.unitNumber,
                                            senderRole = "SYSTEM",
                                            senderName = "Keystone Alerts",
                                            body = msg,
                                            messageType = MessageType.OVERDUE_ALERT,
                                        )
                                    },
                                    onShowReceipt = { vm.showReceipt(it) },
                                    onPayRentOnline = { txToCollect = it },
                                )
                                KeystoneTab.PROPERTIES -> PropertiesScreen(
                                    properties = properties,
                                    units = units,
                                    onOpenAddProperty = { showAddProperty = true },
                                    onOpenAddUnit = { prop ->
                                        unitDialogProperty = prop
                                        showAddUnit = true
                                    },
                                    onAssignTenant = { unitForTenant = it },
                                    onDeleteProperty = { vm.deleteProperty(it) },
                                    onMessageTenant = { u ->
                                        selectedChatThreadId = u.id
                                        currentTab = KeystoneTab.CHAT
                                    },
                                )
                                KeystoneTab.FINANCE -> FinanceScreen(
                                    transactions = transactions,
                                    onOpenRecordTransaction = { recordTxKind = it },
                                    onExportTaxCsv = { year ->
                                        val csv = FormatUtils.buildTaxReportCsv(year, transactions)
                                        pendingCsvContent = csv
                                        saveCsvLauncher.launch("keystone_tax_report_${year}.csv")
                                    },
                                    onShareTaxCsv = { year ->
                                        val csv = FormatUtils.buildTaxReportCsv(year, transactions)
                                        shareText("Keystone Tax Report ($year)", csv, "text/csv")
                                    },
                                    onCollectOverdue = { txToCollect = it },
                                    onRemindOverdue = { tx ->
                                        val msg = "Payment Reminder: ${tx.title} (${FormatUtils.money(tx.amount)}) is currently overdue. Submit payment to receive your automated receipt."
                                        NotificationHelper.sendOverdueAlert(context, "Overdue Alert Sent", msg)
                                        vm.sendChatMessage(
                                            threadId = tx.unitId.ifBlank { tx.id },
                                            threadTitle = tx.tenantName.ifBlank { tx.title },
                                            propertyName = tx.propertyName,
                                            unitNumber = tx.unitNumber,
                                            senderRole = "SYSTEM",
                                            senderName = "Keystone Billing",
                                            body = msg,
                                            messageType = MessageType.OVERDUE_ALERT,
                                        )
                                    },
                                    onShowReceipt = { vm.showReceipt(it) },
                                )
                                KeystoneTab.REPAIRS -> MaintenanceScreen(
                                    requests = maintenance,
                                    onOpenAddRequest = { showAddMaintenance = true },
                                    onUpdateStatus = { id, st -> vm.updateMaintenanceStatus(id, st) },
                                )
                                KeystoneTab.CHAT -> MessagesScreen(
                                    role = activeRole,
                                    senderName = profile?.displayName ?: "Owner",
                                    units = units,
                                    messages = messages,
                                    automations = automations,
                                    selectedThreadId = selectedChatThreadId,
                                    onSelectThread = { selectedChatThreadId = it },
                                    onSendMessage = { tid, tTitle, pName, uNum, body ->
                                        vm.sendChatMessage(
                                            threadId = tid,
                                            threadTitle = tTitle,
                                            propertyName = pName,
                                            unitNumber = uNum,
                                            senderRole = activeRole.name,
                                            senderName = profile?.displayName ?: activeRole.label,
                                            body = body,
                                        )
                                    },
                                    onToggleAutomation = { id, enabled -> vm.toggleAutomation(id, enabled) },
                                    onBroadcastAutomation = { rule ->
                                        vm.broadcastAutomation(rule, units) { count ->
                                            if (count > 0) {
                                                NotificationHelper.sendReminderNotification(
                                                    context,
                                                    rule.title,
                                                    "Sent $count automated message${if (count == 1) "" else "s"} to tenants.",
                                                )
                                            }
                                        }
                                    },
                                    onAddAutomationRule = { title, trigger, days, body ->
                                        vm.addAutomationRule(title, trigger, days, body)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // --- Modals & Dialogs ---
            if (showAddProperty) {
                AddPropertyDialog(
                    onDismiss = { showAddProperty = false },
                    onSave = { name, addr, city, type, img, total, year, notes ->
                        vm.addProperty(name, addr, city, type, img, total, year, notes) {
                            showAddProperty = false
                        }
                    },
                )
            }
            if (showAddUnit && properties.isNotEmpty()) {
                AddUnitDialog(
                    properties = properties,
                    preselected = unitDialogProperty,
                    onDismiss = { showAddUnit = false },
                    onSave = { propId, propName, uNum, beds, baths, sqft, rent, dep, status, tName, tEmail, tPhone, lStart, lEnd, due ->
                        vm.addUnit(propId, propName, uNum, beds, baths, sqft, rent, dep, status, tName, tEmail, tPhone, lStart, lEnd, due) {
                            showAddUnit = false
                        }
                    },
                )
            }
            unitForTenant?.let { u ->
                AssignTenantDialog(
                    unit = u,
                    onDismiss = { unitForTenant = null },
                    onSave = { id, name, email, phone, lStart, lEnd, rent, due ->
                        vm.assignTenant(id, name, email, phone, lStart, lEnd, rent, due) {
                            unitForTenant = null
                        }
                    },
                )
            }
            recordTxKind?.let { k ->
                RecordTransactionDialog(
                    initialKind = k,
                    properties = properties,
                    units = units,
                    onDismiss = { recordTxKind = null },
                    onSubmit = { kind, cat, title, amt, status, method, propId, propName, uId, uNum, tName, dateIso, dueIso, chk, ded, notes, autoChat ->
                        vm.recordTransaction(
                            kind, cat, title, amt, status, method,
                            propId, propName, uId, uNum, tName,
                            dateIso, dueIso, chk, ded, notes,
                            sendAutoReceiptChat = autoChat,
                        ) { created ->
                            if (created.kind == TransactionKind.INCOME.name && created.status == "PAID" && (profile?.autoReceiptsEnabled != false)) {
                                NotificationHelper.sendReceiptNotification(
                                    context,
                                    created.receiptNumber,
                                    FormatUtils.money(created.amount),
                                    "${created.title} confirmed via ${created.paymentMethod}",
                                )
                            }
                            recordTxKind = null
                        }
                    },
                )
            }
            txToCollect?.let { tx ->
                CollectPaymentDialog(
                    tx = tx,
                    onDismiss = { txToCollect = null },
                    onConfirm = { method, ref ->
                        vm.collectPayment(tx, method, ref) { updated ->
                            NotificationHelper.sendReceiptNotification(
                                context,
                                updated.receiptNumber,
                                FormatUtils.money(updated.amount),
                                "Payment received for ${updated.title}",
                            )
                            txToCollect = null
                        }
                    },
                )
            }
            if (showAddMaintenance) {
                AddMaintenanceDialog(
                    units = units,
                    onDismiss = { showAddMaintenance = false },
                    onSave = { propId, propName, uNum, tName, title, desc, cat, prio, cost ->
                        vm.submitMaintenance(propId, propName, uNum, tName, title, desc, cat, prio, cost) {
                            showAddMaintenance = false
                        }
                    },
                )
            }
            receiptToShow?.let { tx ->
                ReceiptDialog(
                    transaction = tx,
                    onDismiss = { vm.showReceipt(null) },
                    onShare = { text -> shareText("Receipt ${tx.receiptNumber}", text) },
                )
            }
            if (showSettings) {
                SettingsDialog(
                    profile = profile,
                    activeTheme = activeTheme,
                    hasNotificationPermission = hasNotifPermission,
                    onDismiss = { showSettings = false },
                    onSwitchRole = { vm.switchRole(it) },
                    onSelectTheme = { vm.switchTheme(it) },
                    onToggleReminders = { vm.updateNotificationPrefs(autoReminders = it) },
                    onToggleAutoReceipts = { vm.updateNotificationPrefs(autoReceipts = it) },
                    onToggleOverdueAlerts = { vm.updateNotificationPrefs(overdueAlerts = it) },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLoadSamplePortfolio = { vm.loadSamplePortfolio() },
                    onSignOut = {
                        showSettings = false
                        signOutUser(credentialManager = credentialManager, scope = scope)
                    },
                )
            }
        }
    }
}
