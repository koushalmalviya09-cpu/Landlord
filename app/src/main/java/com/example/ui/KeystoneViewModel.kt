package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AutomationRule
import com.example.data.AutomationTrigger
import com.example.data.ChatMessage
import com.example.data.KeystoneRepository
import com.example.data.LedgerTransaction
import com.example.data.MaintenanceCategory
import com.example.data.MaintenancePriority
import com.example.data.MaintenanceRequest
import com.example.data.MaintenanceStatus
import com.example.data.MessageType
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PortalRole
import com.example.data.Property
import com.example.data.PropertyType
import com.example.data.TransactionCategory
import com.example.data.TransactionKind
import com.example.data.UiState
import com.example.data.UnitListing
import com.example.data.UnitStatus
import com.example.data.UserProfile
import com.example.data.userFriendlyFirestoreMessage
import com.example.ui.theme.DashboardTheme
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeystoneViewModel(
    private val repository: KeystoneRepository,
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _receiptToShow = MutableStateFlow<LedgerTransaction?>(null)
    val receiptToShow: StateFlow<LedgerTransaction?> = _receiptToShow.asStateFlow()

    private val _profileBootError = MutableStateFlow<String?>(null)
    val profileBootError: StateFlow<String?> = _profileBootError.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        safeUiStateFlow(repository.observeProfile(), "Failed to load profile")

    val propertiesState: StateFlow<UiState<List<Property>>> =
        safeUiStateFlow(repository.observeProperties(), "Failed to load properties")

    val unitsState: StateFlow<UiState<List<UnitListing>>> =
        safeUiStateFlow(repository.observeUnits(), "Failed to load unit listings")

    val transactionsState: StateFlow<UiState<List<LedgerTransaction>>> =
        safeUiStateFlow(repository.observeTransactions(), "Failed to load transactions")

    val maintenanceState: StateFlow<UiState<List<MaintenanceRequest>>> =
        safeUiStateFlow(repository.observeMaintenance(), "Failed to load maintenance tickets")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        safeUiStateFlow(repository.observeMessages(), "Failed to load messages")

    val automationsState: StateFlow<UiState<List<AutomationRule>>> =
        safeUiStateFlow(repository.observeAutomations(), "Failed to load automations")

    init {
        ensureProfileInitialized()
    }

    fun ensureProfileInitialized() {
        viewModelScope.launch {
            _profileBootError.value = null
            repository.ensureUserProfile()
                .onFailure { error ->
                    _profileBootError.value = userFriendlyFirestoreMessage(error)
                }
        }
    }

    private fun <T> safeUiStateFlow(
        source: Flow<T>,
        fallbackMessage: String,
    ): StateFlow<UiState<T>> = source
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val message = userFriendlyFirestoreMessage(firestoreError ?: error)
            emit(UiState.Error(message.ifBlank { fallbackMessage }))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showReceipt(tx: LedgerTransaction?) {
        _receiptToShow.value = tx
    }

    fun switchRole(role: PortalRole) {
        viewModelScope.launch {
            repository.updateProfilePreferences(activeView = role.name)
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun switchTheme(theme: DashboardTheme) {
        viewModelScope.launch {
            repository.updateProfilePreferences(dashboardTheme = theme.name)
                .onSuccess { _feedbackMessage.value = "Dashboard theme set to ${theme.displayName}" }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun updateNotificationPrefs(
        autoReminders: Boolean? = null,
        reminderDays: Int? = null,
        renewalDays: Int? = null,
        autoReceipts: Boolean? = null,
        overdueAlerts: Boolean? = null,
    ) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                autoRemindersEnabled = autoReminders,
                reminderDaysBeforeDue = reminderDays,
                leaseRenewalDaysBefore = renewalDays,
                autoReceiptsEnabled = autoReceipts,
                overdueNotificationsEnabled = overdueAlerts,
            ).onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun addProperty(
        name: String,
        address: String,
        city: String,
        type: PropertyType,
        imageKey: String,
        totalUnits: Int,
        purchaseYear: Int?,
        notes: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addProperty(name, address, city, type, imageKey, totalUnits, purchaseYear, notes)
                .onSuccess {
                    _feedbackMessage.value = "Property added to your portfolio."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
                .onSuccess { _feedbackMessage.value = "Property removed." }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun addUnit(
        propertyId: String,
        propertyName: String,
        unitNumber: String,
        bedrooms: Int,
        bathrooms: Double,
        sqft: Int,
        monthlyRent: Double,
        depositAmount: Double,
        status: UnitStatus,
        tenantName: String,
        tenantEmail: String,
        tenantPhone: String,
        leaseStart: String,
        leaseEnd: String,
        dueDay: Int,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addUnit(
                propertyId, propertyName, unitNumber, bedrooms, bathrooms, sqft,
                monthlyRent, depositAmount, status, tenantName, tenantEmail, tenantPhone,
                leaseStart, leaseEnd, dueDay,
            ).onSuccess {
                _feedbackMessage.value = "Unit $unitNumber listed successfully."
                onDone()
            }.onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun assignTenant(
        unitId: String,
        tenantName: String,
        tenantEmail: String,
        tenantPhone: String,
        leaseStart: String,
        leaseEnd: String,
        monthlyRent: Double,
        dueDay: Int,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.assignTenantToUnit(
                unitId, tenantName, tenantEmail, tenantPhone,
                leaseStart, leaseEnd, monthlyRent, dueDay,
            ).onSuccess {
                _feedbackMessage.value = "Tenant $tenantName assigned."
                onDone()
            }.onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun recordTransaction(
        kind: TransactionKind,
        category: TransactionCategory,
        title: String,
        amount: Double,
        status: PaymentStatus,
        paymentMethod: PaymentMethod,
        propertyId: String,
        propertyName: String,
        unitId: String,
        unitNumber: String,
        tenantName: String,
        dateIso: String,
        dueDateIso: String,
        checkNumber: String,
        taxDeductible: Boolean,
        notes: String,
        sendAutoReceiptChat: Boolean,
        onCreated: (LedgerTransaction) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordTransaction(
                kind, category, title, amount, status, paymentMethod,
                propertyId, propertyName, unitId, unitNumber, tenantName,
                dateIso, dueDateIso, checkNumber, taxDeductible, notes,
                sendAutoReceiptChat = sendAutoReceiptChat,
            ).onSuccess { created ->
                _feedbackMessage.value = if (kind == TransactionKind.INCOME && status == PaymentStatus.PAID) {
                    "Payment recorded • Receipt ${created.receiptNumber}"
                } else {
                    "${kind.label} saved to ledger."
                }
                if (kind == TransactionKind.INCOME && status == PaymentStatus.PAID) {
                    _receiptToShow.value = created
                }
                onCreated(created)
            }.onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun collectPayment(
        tx: LedgerTransaction,
        method: PaymentMethod,
        checkNumber: String,
        onPaid: (LedgerTransaction) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.markTransactionPaid(tx, method, checkNumber)
                .onSuccess { updated ->
                    _feedbackMessage.value = "Paid! Automated receipt ${updated.receiptNumber} issued."
                    _receiptToShow.value = updated
                    onPaid(updated)
                }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
                .onSuccess { _feedbackMessage.value = "Transaction deleted." }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun submitMaintenance(
        propertyId: String,
        propertyName: String,
        unitNumber: String,
        tenantName: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        estimatedCost: Double,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addMaintenanceRequest(
                propertyId, propertyName, unitNumber, tenantName,
                title, description, category, priority, estimatedCost,
            ).onSuccess {
                _feedbackMessage.value = "Maintenance request submitted."
                onDone()
            }.onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun updateMaintenanceStatus(
        requestId: String,
        newStatus: MaintenanceStatus,
        vendorName: String? = null,
        estimatedCost: Double? = null,
    ) {
        viewModelScope.launch {
            repository.updateMaintenanceStatus(requestId, newStatus, vendorName, estimatedCost)
                .onSuccess { _feedbackMessage.value = "Ticket marked ${newStatus.label}." }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun sendChatMessage(
        threadId: String,
        threadTitle: String,
        propertyName: String,
        unitNumber: String,
        senderRole: String,
        senderName: String,
        body: String,
        messageType: MessageType = MessageType.CHAT,
        onSent: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                threadId, threadTitle, propertyName, unitNumber,
                senderRole, senderName, body, messageType,
            ).onSuccess { onSent() }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun addAutomationRule(
        title: String,
        trigger: AutomationTrigger,
        daysOffset: Int,
        templateBody: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addAutomationRule(title, trigger, daysOffset, templateBody)
                .onSuccess {
                    _feedbackMessage.value = "Automated message rule created."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun toggleAutomation(ruleId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAutomation(ruleId, enabled)
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
        }
    }

    fun broadcastAutomation(
        rule: AutomationRule,
        units: List<UnitListing>,
        onSent: (Int) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.runAutomationBroadcast(rule, units)
                .onSuccess { count ->
                    _feedbackMessage.value = if (count == 0) {
                        "No occupied tenants found to message."
                    } else {
                        "Sent $count automated message${if (count == 1) "" else "s"} to tenants."
                    }
                    onSent(count)
                }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun loadSamplePortfolio() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadSamplePortfolio()
                .onSuccess { _feedbackMessage.value = "Sample portfolio synced to cloud." }
                .onFailure { _feedbackMessage.value = userFriendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    companion object {
        fun factory(repository: KeystoneRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return KeystoneViewModel(repository) as T
                }
            }
    }
}
