package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PortalRole(val label: String) {
    LANDLORD("Landlord"),
    TENANT("Tenant");

    companion object {
        fun fromKey(raw: String): PortalRole =
            entries.firstOrNull { it.name == raw } ?: LANDLORD
    }
}

enum class PropertyType(val label: String) {
    APARTMENT("Apartment"),
    TOWNHOME("Townhome"),
    DUPLEX("Duplex"),
    SINGLE_FAMILY("Single Family"),
    COMMERCIAL("Commercial");

    companion object {
        fun fromKey(raw: String): PropertyType =
            entries.firstOrNull { it.name == raw } ?: APARTMENT
    }
}

enum class UnitStatus(val label: String) {
    OCCUPIED("Occupied"),
    VACANT("Vacant"),
    MAINTENANCE("Maintenance");

    companion object {
        fun fromKey(raw: String): UnitStatus =
            entries.firstOrNull { it.name == raw } ?: VACANT
    }
}

enum class TransactionKind(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense");

    companion object {
        fun fromKey(raw: String): TransactionKind =
            entries.firstOrNull { it.name == raw } ?: INCOME
    }
}

enum class TransactionCategory(val label: String, val isIncomeDefault: Boolean) {
    RENT("Rent", true),
    DEPOSIT("Security Deposit", true),
    LATE_FEE("Late Fee", true),
    REPAIRS("Repairs & Maintenance", false),
    TAXES("Property Taxes", false),
    INSURANCE("Insurance", false),
    UTILITIES("Utilities", false),
    HOA("HOA Fees", false),
    MANAGEMENT("Management Fees", false),
    SUPPLIES("Supplies", false),
    OTHER("Other", false);

    companion object {
        fun fromKey(raw: String): TransactionCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun incomeCategories(): List<TransactionCategory> =
            listOf(RENT, DEPOSIT, LATE_FEE, OTHER)

        fun expenseCategories(): List<TransactionCategory> =
            listOf(REPAIRS, TAXES, INSURANCE, UTILITIES, HOA, MANAGEMENT, SUPPLIES, OTHER)
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING("Pending"),
    OVERDUE("Overdue");

    companion object {
        fun fromKey(raw: String): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    ONLINE_ACH("Online ACH"),
    ONLINE_CARD("Online Card"),
    CHECK("Paper Check"),
    CASH("Cash"),
    WIRE("Wire Transfer"),
    AUTO_PAY("Auto-Pay");

    companion object {
        fun fromKey(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: ONLINE_ACH
    }
}

enum class MaintenanceCategory(val label: String) {
    PLUMBING("Plumbing"),
    ELECTRICAL("Electrical"),
    HVAC("HVAC"),
    APPLIANCE("Appliance"),
    STRUCTURAL("Structural"),
    PEST("Pest Control"),
    OTHER("Other");

    companion object {
        fun fromKey(raw: String): MaintenanceCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class MaintenancePriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromKey(raw: String): MaintenancePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class MaintenanceStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromKey(raw: String): MaintenanceStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MessageType(val label: String) {
    CHAT("Direct Message"),
    PAYMENT_REMINDER("Payment Reminder"),
    LEASE_RENEWAL("Lease Renewal"),
    RECEIPT("Payment Receipt"),
    OVERDUE_ALERT("Overdue Alert");

    companion object {
        fun fromKey(raw: String): MessageType =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class AutomationTrigger(val label: String) {
    PAYMENT_REMINDER("Rent Reminder"),
    OVERDUE_FOLLOWUP("Overdue Alert"),
    LEASE_RENEWAL("Lease Renewal"),
    RECEIPT_AUTO("Auto Receipt");

    companion object {
        fun fromKey(raw: String): AutomationTrigger =
            entries.firstOrNull { it.name == raw } ?: PAYMENT_REMINDER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Property Owner",
    val email: String = "",
    val activeView: String = PortalRole.LANDLORD.name,
    val dashboardTheme: String = "FOREST_BRASS",
    val autoRemindersEnabled: Boolean = true,
    val reminderDaysBeforeDue: Int = 5,
    val leaseRenewalDaysBefore: Int = 60,
    val autoReceiptsEnabled: Boolean = true,
    val overdueNotificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Property(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val address: String = "",
    val city: String = "",
    val propertyType: String = PropertyType.APARTMENT.name,
    val imageKey: String = "meridian",
    val totalUnits: Int = 1,
    val purchaseYear: Int = 2020,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UnitListing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyName: String = "",
    val unitNumber: String = "",
    val bedrooms: Int = 1,
    val bathrooms: Double = 1.0,
    val sqft: Int = 750,
    val monthlyRent: Double = 0.0,
    val depositAmount: Double = 0.0,
    val status: String = UnitStatus.VACANT.name,
    val tenantName: String = "",
    val tenantEmail: String = "",
    val tenantPhone: String = "",
    val leaseStart: String = "",
    val leaseEnd: String = "",
    val dueDay: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = TransactionKind.INCOME.name,
    val category: String = TransactionCategory.RENT.name,
    val title: String = "",
    val amount: Double = 0.0,
    val status: String = PaymentStatus.PAID.name,
    val paymentMethod: String = PaymentMethod.ONLINE_ACH.name,
    val propertyId: String = "",
    val propertyName: String = "",
    val unitId: String = "",
    val unitNumber: String = "",
    val tenantName: String = "",
    val receiptNumber: String = "",
    val dateIso: String = "",
    val dueDateIso: String = "",
    val checkNumber: String = "",
    val taxDeductible: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MaintenanceRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyName: String = "",
    val unitNumber: String = "",
    val tenantName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = MaintenanceCategory.PLUMBING.name,
    val priority: String = MaintenancePriority.MEDIUM.name,
    val status: String = MaintenanceStatus.OPEN.name,
    val vendorName: String = "",
    val estimatedCost: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val threadId: String = "",
    val threadTitle: String = "",
    val propertyName: String = "",
    val unitNumber: String = "",
    val senderRole: String = "LANDLORD",
    val senderName: String = "",
    val body: String = "",
    val messageType: String = MessageType.CHAT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val triggerType: String = AutomationTrigger.PAYMENT_REMINDER.name,
    val daysOffset: Int = 5,
    val templateBody: String = "",
    val enabled: Boolean = true,
    val sentCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
