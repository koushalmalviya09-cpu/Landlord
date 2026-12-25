package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class KeystoneRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotFlow(
        path: String,
        uid: String,
        query: Flow<List<T>>,
    ): Flow<List<T>> = query.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- User Profile & Automated Onboarding ("Sign Up" Sync) ---

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser
            docPath = "users/$uid"
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid)
                return Result.success(existing)
            }
            val displayName = (user?.displayName?.takeIf { it.isNotBlank() }
                ?: user?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Property Owner").take(80)
            val email = (user?.email ?: "").take(120)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "activeView" to PortalRole.LANDLORD.name,
                "dashboardTheme" to "FOREST_BRASS",
                "autoRemindersEnabled" to true,
                "reminderDaysBeforeDue" to 5,
                "leaseRenewalDaysBefore" to 60,
                "autoReceiptsEnabled" to true,
                "overdueNotificationsEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    email = email,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        activeView: String? = null,
        dashboardTheme: String? = null,
        displayName: String? = null,
        autoRemindersEnabled: Boolean? = null,
        reminderDaysBeforeDue: Int? = null,
        leaseRenewalDaysBefore: Int? = null,
        autoReceiptsEnabled: Boolean? = null,
        overdueNotificationsEnabled: Boolean? = null,
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val updates = buildMap<String, Any> {
                activeView?.let {
                    require(it in listOf("LANDLORD", "TENANT")) { "Invalid portal view" }
                    put("activeView", it)
                }
                dashboardTheme?.let {
                    require(it in listOf("FOREST_BRASS", "OBSIDIAN_NIGHT", "SLATE_INDIGO", "TERRACOTTA_SAND")) { "Invalid theme" }
                    put("dashboardTheme", it)
                }
                displayName?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    put("displayName", it.take(80))
                }
                autoRemindersEnabled?.let { put("autoRemindersEnabled", it) }
                reminderDaysBeforeDue?.let { put("reminderDaysBeforeDue", it.coerceIn(1, 15)) }
                leaseRenewalDaysBefore?.let { put("leaseRenewalDaysBefore", it.coerceIn(15, 120)) }
                autoReceiptsEnabled?.let { put("autoReceiptsEnabled", it) }
                overdueNotificationsEnabled?.let { put("overdueNotificationsEnabled", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-Time Subcollection Streams ---

    fun observeProperties(): Flow<List<Property>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/properties"
        val stream = userDoc(uid).collection("properties")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    fun observeUnits(): Flow<List<UnitListing>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/units"
        val stream = userDoc(uid).collection("units")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(UnitListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    fun observeTransactions(): Flow<List<LedgerTransaction>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/transactions"
        val stream = userDoc(uid).collection("transactions")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(LedgerTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    fun observeMaintenance(): Flow<List<MaintenanceRequest>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/maintenance"
        val stream = userDoc(uid).collection("maintenance")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(MaintenanceRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    fun observeMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/messages"
        val stream = userDoc(uid).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    fun observeAutomations(): Flow<List<AutomationRule>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/automations"
        val stream = userDoc(uid).collection("automations")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(AutomationRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        emitAll(safeSnapshotFlow(path, uid, stream))
    }

    // --- Properties ---

    suspend fun addProperty(
        name: String,
        address: String,
        city: String,
        propertyType: PropertyType,
        imageKey: String,
        totalUnits: Int,
        purchaseYear: Int?,
        notes: String,
    ): Result<String> {
        var docPath = "users/unauthenticated/properties"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanAddress = address.trim()
            val cleanCity = city.trim()
            require(cleanName.isNotEmpty()) { "Property name is required." }
            require(cleanAddress.isNotEmpty()) { "Street address is required." }
            require(cleanCity.isNotEmpty()) { "City is required." }
            val safeUnits = totalUnits.coerceIn(1, 500)
            val safeImageKey = imageKey.takeIf { it in listOf("meridian", "harbor", "parkview", "hero") } ?: "meridian"

            val docRef = userDoc(uid).collection("properties").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName.take(80),
                "address" to cleanAddress.take(160),
                "city" to cleanCity.take(60),
                "propertyType" to propertyType.name,
                "imageKey" to safeImageKey,
                "totalUnits" to safeUnits,
                "purchaseYear" to purchaseYear?.coerceIn(1900, 2100),
                "notes" to notes.trim().takeIf { it.isNotEmpty() }?.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProperty(propertyId: String): Result<Unit> {
        var docPath = "users/unauthenticated/properties/$propertyId"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Property ID missing." }
            val docRef = userDoc(uid).collection("properties").document(propertyId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Units & Tenant Assignment ---

    suspend fun addUnit(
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
    ): Result<String> {
        var docPath = "users/unauthenticated/units"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Please select a property." }
            require(unitNumber.trim().isNotEmpty()) { "Unit number is required." }
            require(monthlyRent >= 0.0 && monthlyRent <= 1_000_000.0) { "Enter a valid monthly rent." }
            val docRef = userDoc(uid).collection("units").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "propertyId" to propertyId.take(128),
                "propertyName" to propertyName.trim().ifEmpty { "Property" }.take(80),
                "unitNumber" to unitNumber.trim().take(20),
                "bedrooms" to bedrooms.coerceIn(0, 20),
                "bathrooms" to bathrooms.coerceIn(0.0, 20.0),
                "sqft" to sqft.coerceIn(0, 50_000),
                "monthlyRent" to monthlyRent,
                "depositAmount" to depositAmount.coerceIn(0.0, 1_000_000.0),
                "status" to status.name,
                "tenantName" to tenantName.trim().takeIf { it.isNotEmpty() }?.take(80),
                "tenantEmail" to tenantEmail.trim().takeIf { it.isNotEmpty() }?.take(120),
                "tenantPhone" to tenantPhone.trim().takeIf { it.isNotEmpty() }?.take(30),
                "leaseStart" to leaseStart.trim().takeIf { it.isNotEmpty() }?.take(20),
                "leaseEnd" to leaseEnd.trim().takeIf { it.isNotEmpty() }?.take(20),
                "dueDay" to dueDay.coerceIn(1, 28),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignTenantToUnit(
        unitId: String,
        tenantName: String,
        tenantEmail: String,
        tenantPhone: String,
        leaseStart: String,
        leaseEnd: String,
        monthlyRent: Double,
        dueDay: Int,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID missing." }
            require(tenantName.trim().isNotEmpty()) { "Tenant name is required." }
            val docRef = userDoc(uid).collection("units").document(unitId)
            docPath = docRef.path
            val updates = buildMap<String, Any> {
                put("status", UnitStatus.OCCUPIED.name)
                put("tenantName", tenantName.trim().take(80))
                if (tenantEmail.isNotBlank()) put("tenantEmail", tenantEmail.trim().take(120))
                if (tenantPhone.isNotBlank()) put("tenantPhone", tenantPhone.trim().take(30))
                if (leaseStart.isNotBlank()) put("leaseStart", leaseStart.trim().take(20))
                if (leaseEnd.isNotBlank()) put("leaseEnd", leaseEnd.trim().take(20))
                put("monthlyRent", monthlyRent.coerceIn(0.0, 1_000_000.0))
                put("dueDay", dueDay.coerceIn(1, 28))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Transactions (Rent Collection, Checks, Expenses & Automated Receipts) ---

    suspend fun recordTransaction(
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
        sendAutoReceiptChat: Boolean = false,
        senderName: String = "Keystone Billing",
    ): Result<LedgerTransaction> {
        var docPath = "users/unauthenticated/transactions"
        return try {
            val uid = requireUserId()
            require(title.trim().isNotEmpty()) { "Title is required." }
            require(amount > 0.0 && amount <= 10_000_000.0) { "Amount must be greater than zero." }
            val receiptNo = generateReceiptNumber()
            val cleanDate = dateIso.ifBlank { todayIso() }
            val txRef = userDoc(uid).collection("transactions").document()
            docPath = txRef.path

            val batch = db.batch()
            val txPayload = mapOf(
                "userId" to uid,
                "kind" to kind.name,
                "category" to category.name,
                "title" to title.trim().take(100),
                "amount" to amount,
                "status" to status.name,
                "paymentMethod" to paymentMethod.name,
                "propertyId" to propertyId.trim().takeIf { it.isNotEmpty() }?.take(128),
                "propertyName" to propertyName.trim().takeIf { it.isNotEmpty() }?.take(80),
                "unitId" to unitId.trim().takeIf { it.isNotEmpty() }?.take(128),
                "unitNumber" to unitNumber.trim().takeIf { it.isNotEmpty() }?.take(20),
                "tenantName" to tenantName.trim().takeIf { it.isNotEmpty() }?.take(80),
                "receiptNumber" to receiptNo,
                "dateIso" to cleanDate.take(20),
                "dueDateIso" to dueDateIso.trim().takeIf { it.isNotEmpty() }?.take(20),
                "checkNumber" to checkNumber.trim().takeIf { it.isNotEmpty() }?.take(40),
                "taxDeductible" to taxDeductible,
                "notes" to notes.trim().takeIf { it.isNotEmpty() }?.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(txRef, txPayload)

            if (sendAutoReceiptChat && kind == TransactionKind.INCOME && status == PaymentStatus.PAID && tenantName.isNotBlank()) {
                val threadKey = unitId.ifBlank { tenantName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_") }
                val msgRef = userDoc(uid).collection("messages").document()
                val methodLabel = if (paymentMethod == PaymentMethod.CHECK && checkNumber.isNotBlank()) {
                    "Check #$checkNumber"
                } else {
                    paymentMethod.label
                }
                val receiptBody = "Automated Receipt $receiptNo: Received $${String.format(Locale.US, "%,.2f", amount)} via $methodLabel for ${title.trim()}. Thank you!"
                val msgPayload = mapOf(
                    "userId" to uid,
                    "threadId" to threadKey.take(128),
                    "threadTitle" to tenantName.trim().take(100),
                    "propertyName" to propertyName.trim().takeIf { it.isNotEmpty() }?.take(80),
                    "unitNumber" to unitNumber.trim().takeIf { it.isNotEmpty() }?.take(20),
                    "senderRole" to "SYSTEM",
                    "senderName" to senderName.take(80),
                    "body" to receiptBody.take(1000),
                    "messageType" to MessageType.RECEIPT.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(msgRef, msgPayload)
            }

            batch.commit().await()
            Result.success(
                LedgerTransaction(
                    id = txRef.id,
                    userId = uid,
                    kind = kind.name,
                    category = category.name,
                    title = title.trim().take(100),
                    amount = amount,
                    status = status.name,
                    paymentMethod = paymentMethod.name,
                    propertyId = propertyId,
                    propertyName = propertyName,
                    unitId = unitId,
                    unitNumber = unitNumber,
                    tenantName = tenantName,
                    receiptNumber = receiptNo,
                    dateIso = cleanDate,
                    dueDateIso = dueDateIso,
                    checkNumber = checkNumber,
                    taxDeductible = taxDeductible,
                    notes = notes,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markTransactionPaid(
        transaction: LedgerTransaction,
        paymentMethod: PaymentMethod,
        checkNumber: String = "",
    ): Result<LedgerTransaction> {
        var docPath = "users/unauthenticated/transactions/${transaction.id}"
        return try {
            val uid = requireUserId()
            require(transaction.id.isNotBlank()) { "Transaction ID missing." }
            val txRef = userDoc(uid).collection("transactions").document(transaction.id)
            docPath = txRef.path
            val batch = db.batch()
            val updates = buildMap<String, Any> {
                put("status", PaymentStatus.PAID.name)
                put("paymentMethod", paymentMethod.name)
                put("dateIso", todayIso())
                if (checkNumber.isNotBlank()) put("checkNumber", checkNumber.trim().take(40))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(txRef, updates)

            if (transaction.tenantName.isNotBlank()) {
                val threadKey = transaction.unitId.ifBlank {
                    transaction.tenantName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")
                }
                val msgRef = userDoc(uid).collection("messages").document()
                val methodLabel = if (paymentMethod == PaymentMethod.CHECK && checkNumber.isNotBlank()) {
                    "Check #$checkNumber"
                } else {
                    paymentMethod.label
                }
                val body = "Automated Receipt ${transaction.receiptNumber}: Payment of $${String.format(Locale.US, "%,.2f", transaction.amount)} confirmed via $methodLabel for ${transaction.title}."
                batch.set(
                    msgRef,
                    mapOf(
                        "userId" to uid,
                        "threadId" to threadKey.take(128),
                        "threadTitle" to transaction.tenantName.take(100),
                        "propertyName" to transaction.propertyName.takeIf { it.isNotEmpty() }?.take(80),
                        "unitNumber" to transaction.unitNumber.takeIf { it.isNotEmpty() }?.take(20),
                        "senderRole" to "SYSTEM",
                        "senderName" to "Keystone Billing",
                        "body" to body.take(1000),
                        "messageType" to MessageType.RECEIPT.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                )
            }
            batch.commit().await()
            Result.success(
                transaction.copy(
                    status = PaymentStatus.PAID.name,
                    paymentMethod = paymentMethod.name,
                    dateIso = todayIso(),
                    checkNumber = checkNumber.ifBlank { transaction.checkNumber },
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var docPath = "users/unauthenticated/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID missing." }
            val ref = userDoc(uid).collection("transactions").document(transactionId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Maintenance ---

    suspend fun addMaintenanceRequest(
        propertyId: String,
        propertyName: String,
        unitNumber: String,
        tenantName: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        estimatedCost: Double,
    ): Result<String> {
        var docPath = "users/unauthenticated/maintenance"
        return try {
            val uid = requireUserId()
            require(title.trim().isNotEmpty()) { "Title is required." }
            require(description.trim().isNotEmpty()) { "Description is required." }
            val ref = userDoc(uid).collection("maintenance").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "propertyId" to propertyId.trim().takeIf { it.isNotEmpty() }?.take(128),
                "propertyName" to propertyName.trim().ifEmpty { "General Property" }.take(80),
                "unitNumber" to unitNumber.trim().ifEmpty { "Common" }.take(20),
                "tenantName" to tenantName.trim().takeIf { it.isNotEmpty() }?.take(80),
                "title" to title.trim().take(100),
                "description" to description.trim().take(800),
                "category" to category.name,
                "priority" to priority.name,
                "status" to MaintenanceStatus.OPEN.name,
                "estimatedCost" to estimatedCost.coerceIn(0.0, 1_000_000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMaintenanceStatus(
        requestId: String,
        newStatus: MaintenanceStatus,
        vendorName: String? = null,
        estimatedCost: Double? = null,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/maintenance/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "Request ID missing." }
            val ref = userDoc(uid).collection("maintenance").document(requestId)
            docPath = ref.path
            val updates = buildMap<String, Any> {
                put("status", newStatus.name)
                vendorName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("vendorName", it.take(80)) }
                estimatedCost?.let { put("estimatedCost", it.coerceIn(0.0, 1_000_000.0)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Direct Chat & Automated Messages ---

    suspend fun sendMessage(
        threadId: String,
        threadTitle: String,
        propertyName: String,
        unitNumber: String,
        senderRole: String,
        senderName: String,
        body: String,
        messageType: MessageType = MessageType.CHAT,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/messages"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty()) { "Message cannot be empty." }
            require(threadId.isNotBlank()) { "Thread missing." }
            val safeRole = senderRole.takeIf { it in listOf("LANDLORD", "TENANT", "SYSTEM") } ?: "LANDLORD"
            val ref = userDoc(uid).collection("messages").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "threadId" to threadId.take(128),
                "threadTitle" to threadTitle.trim().ifEmpty { "Conversation" }.take(100),
                "propertyName" to propertyName.trim().takeIf { it.isNotEmpty() }?.take(80),
                "unitNumber" to unitNumber.trim().takeIf { it.isNotEmpty() }?.take(20),
                "senderRole" to safeRole,
                "senderName" to senderName.trim().ifEmpty { "User" }.take(80),
                "body" to cleanBody.take(1000),
                "messageType" to messageType.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Automation Rules ---

    suspend fun addAutomationRule(
        title: String,
        triggerType: AutomationTrigger,
        daysOffset: Int,
        templateBody: String,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/automations"
        return try {
            val uid = requireUserId()
            require(title.trim().isNotEmpty()) { "Rule title is required." }
            require(templateBody.trim().isNotEmpty()) { "Message template is required." }
            val ref = userDoc(uid).collection("automations").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(80),
                "triggerType" to triggerType.name,
                "daysOffset" to daysOffset.coerceIn(-30, 120),
                "templateBody" to templateBody.trim().take(600),
                "enabled" to true,
                "sentCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAutomation(ruleId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/automations/$ruleId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("automations").document(ruleId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun runAutomationBroadcast(
        rule: AutomationRule,
        targetUnits: List<UnitListing>,
    ): Result<Int> {
        var docPath = "users/unauthenticated/automations/${rule.id}"
        return try {
            val uid = requireUserId()
            val occupied = targetUnits.filter { it.tenantName.isNotBlank() }
            if (occupied.isEmpty()) return Result.success(0)

            val batch = db.batch()
            val msgType = when (AutomationTrigger.fromKey(rule.triggerType)) {
                AutomationTrigger.PAYMENT_REMINDER -> MessageType.PAYMENT_REMINDER
                AutomationTrigger.OVERDUE_FOLLOWUP -> MessageType.OVERDUE_ALERT
                AutomationTrigger.LEASE_RENEWAL -> MessageType.LEASE_RENEWAL
                AutomationTrigger.RECEIPT_AUTO -> MessageType.RECEIPT
            }
            occupied.forEach { unit ->
                val resolvedBody = rule.templateBody
                    .replace("{tenant}", unit.tenantName)
                    .replace("{unit}", unit.unitNumber)
                    .replace("{property}", unit.propertyName)
                    .replace("{rent}", "$${String.format(Locale.US, "%,.0f", unit.monthlyRent)}")
                    .replace("{dueDay}", "${unit.dueDay}")
                    .replace("{leaseEnd}", unit.leaseEnd.ifBlank { "upcoming term" })
                val msgRef = userDoc(uid).collection("messages").document()
                batch.set(
                    msgRef,
                    mapOf(
                        "userId" to uid,
                        "threadId" to unit.id.ifBlank { unit.tenantName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_") },
                        "threadTitle" to unit.tenantName.take(100),
                        "propertyName" to unit.propertyName.take(80),
                        "unitNumber" to unit.unitNumber.take(20),
                        "senderRole" to "SYSTEM",
                        "senderName" to "Keystone Automation",
                        "body" to resolvedBody.take(1000),
                        "messageType" to msgType.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            if (rule.id.isNotBlank()) {
                val ruleRef = userDoc(uid).collection("automations").document(rule.id)
                batch.update(
                    ruleRef,
                    mapOf(
                        "sentCount" to FieldValue.increment(occupied.size.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(occupied.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Optional User-Initiated Sample Portfolio (only runs when user explicitly clicks button) ---

    suspend fun loadSamplePortfolio(): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val batch = db.batch()
            val prop1 = userDoc(uid).collection("properties").document("prop_meridian")
            val prop2 = userDoc(uid).collection("properties").document("prop_harbor")
            val prop3 = userDoc(uid).collection("properties").document("prop_parkview")

            batch.set(
                prop1, mapOf(
                    "userId" to uid,
                    "name" to "The Meridian Flats",
                    "address" to "418 Alder Street",
                    "city" to "Portland, OR",
                    "propertyType" to PropertyType.APARTMENT.name,
                    "imageKey" to "meridian",
                    "totalUnits" to 6,
                    "purchaseYear" to 2019,
                    "notes" to "Boutique brick mid-rise with courtyard entry and bike storage.",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                prop2, mapOf(
                    "userId" to uid,
                    "name" to "Harbor Cedar Row",
                    "address" to "1452 Bayside Ave",
                    "city" to "Seattle, WA",
                    "propertyType" to PropertyType.TOWNHOME.name,
                    "imageKey" to "harbor",
                    "totalUnits" to 3,
                    "purchaseYear" to 2021,
                    "notes" to "Cedar-clad townhomes with private patios and EV hookups.",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                prop3, mapOf(
                    "userId" to uid,
                    "name" to "Parkview Lofts",
                    "address" to "89 Olmsted Lane",
                    "city" to "Denver, CO",
                    "propertyType" to PropertyType.DUPLEX.name,
                    "imageKey" to "parkview",
                    "totalUnits" to 2,
                    "purchaseYear" to 2022,
                    "notes" to "Renovated industrial loft duplex facing Washington Park.",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val u1 = userDoc(uid).collection("units").document("unit_m101")
            val u2 = userDoc(uid).collection("units").document("unit_m204")
            val u3 = userDoc(uid).collection("units").document("unit_h1452")
            val u4 = userDoc(uid).collection("units").document("unit_p01")

            batch.set(
                u1, mapOf(
                    "userId" to uid, "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitNumber" to "101", "bedrooms" to 2, "bathrooms" to 1.5, "sqft" to 960,
                    "monthlyRent" to 2350.0, "depositAmount" to 2350.0, "status" to UnitStatus.OCCUPIED.name,
                    "tenantName" to "Maya Lin", "tenantEmail" to "maya.lin@example.com", "tenantPhone" to "(503) 555-0142",
                    "leaseStart" to "2026-02-01", "leaseEnd" to "2027-01-31", "dueDay" to 1,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                u2, mapOf(
                    "userId" to uid, "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitNumber" to "204", "bedrooms" to 1, "bathrooms" to 1.0, "sqft" to 720,
                    "monthlyRent" to 1875.0, "depositAmount" to 1875.0, "status" to UnitStatus.OCCUPIED.name,
                    "tenantName" to "Daniel Brooks", "tenantEmail" to "d.brooks@example.com", "tenantPhone" to "(503) 555-0198",
                    "leaseStart" to "2026-05-01", "leaseEnd" to "2027-04-30", "dueDay" to 1,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                u3, mapOf(
                    "userId" to uid, "propertyId" to "prop_harbor", "propertyName" to "Harbor Cedar Row",
                    "unitNumber" to "1452", "bedrooms" to 3, "bathrooms" to 2.5, "sqft" to 1640,
                    "monthlyRent" to 3200.0, "depositAmount" to 3200.0, "status" to UnitStatus.OCCUPIED.name,
                    "tenantName" to "Priya Patel", "tenantEmail" to "priya.patel@example.com", "tenantPhone" to "(206) 555-0175",
                    "leaseStart" to "2026-03-01", "leaseEnd" to "2027-02-28", "dueDay" to 5,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                u4, mapOf(
                    "userId" to uid, "propertyId" to "prop_parkview", "propertyName" to "Parkview Lofts",
                    "unitNumber" to "Loft A", "bedrooms" to 2, "bathrooms" to 2.0, "sqft" to 1320,
                    "monthlyRent" to 2850.0, "depositAmount" to 2850.0, "status" to UnitStatus.VACANT.name,
                    "dueDay" to 1,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Transactions (Income + Expenses + 1 Overdue for alerts testing)
            val txSeeds = listOf(
                mapOf(
                    "id" to "tx_inc_oct1", "kind" to "INCOME", "category" to "RENT", "title" to "Oct Rent — Unit 101",
                    "amount" to 2350.0, "status" to "PAID", "paymentMethod" to "ONLINE_ACH",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitId" to "unit_m101", "unitNumber" to "101", "tenantName" to "Maya Lin",
                    "receiptNumber" to "RCP-202610-1041", "dateIso" to "2026-10-01", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_inc_nov1", "kind" to "INCOME", "category" to "RENT", "title" to "Nov Rent — Unit 101",
                    "amount" to 2350.0, "status" to "PAID", "paymentMethod" to "ONLINE_ACH",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitId" to "unit_m101", "unitNumber" to "101", "tenantName" to "Maya Lin",
                    "receiptNumber" to "RCP-202611-2084", "dateIso" to "2026-11-01", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_inc_nov2", "kind" to "INCOME", "category" to "RENT", "title" to "Nov Rent — Unit 1452",
                    "amount" to 3200.0, "status" to "PAID", "paymentMethod" to "CHECK", "checkNumber" to "4418",
                    "propertyId" to "prop_harbor", "propertyName" to "Harbor Cedar Row",
                    "unitId" to "unit_h1452", "unitNumber" to "1452", "tenantName" to "Priya Patel",
                    "receiptNumber" to "RCP-202611-2090", "dateIso" to "2026-11-04", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_inc_dec1", "kind" to "INCOME", "category" to "RENT", "title" to "Dec Rent — Unit 101",
                    "amount" to 2350.0, "status" to "PAID", "paymentMethod" to "AUTO_PAY",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitId" to "unit_m101", "unitNumber" to "101", "tenantName" to "Maya Lin",
                    "receiptNumber" to "RCP-202612-3012", "dateIso" to "2026-12-01", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_inc_dec2", "kind" to "INCOME", "category" to "RENT", "title" to "Dec Rent — Unit 204",
                    "amount" to 1875.0, "status" to "OVERDUE", "paymentMethod" to "ONLINE_ACH",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitId" to "unit_m204", "unitNumber" to "204", "tenantName" to "Daniel Brooks",
                    "receiptNumber" to "INV-202612-3018", "dateIso" to "2026-12-01", "dueDateIso" to "2026-12-01", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_inc_dec3", "kind" to "INCOME", "category" to "RENT", "title" to "Dec Rent — Unit 1452",
                    "amount" to 3200.0, "status" to "PAID", "paymentMethod" to "ONLINE_CARD",
                    "propertyId" to "prop_harbor", "propertyName" to "Harbor Cedar Row",
                    "unitId" to "unit_h1452", "unitNumber" to "1452", "tenantName" to "Priya Patel",
                    "receiptNumber" to "RCP-202612-3025", "dateIso" to "2026-12-05", "taxDeductible" to false,
                ),
                mapOf(
                    "id" to "tx_exp_tax", "kind" to "EXPENSE", "category" to "TAXES", "title" to "Q4 Property Tax Installment",
                    "amount" to 1640.0, "status" to "PAID", "paymentMethod" to "WIRE",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "receiptNumber" to "EXP-202611-8810", "dateIso" to "2026-11-15", "taxDeductible" to true,
                ),
                mapOf(
                    "id" to "tx_exp_ins", "kind" to "EXPENSE", "category" to "INSURANCE", "title" to "Landlord Hazard Policy",
                    "amount" to 890.0, "status" to "PAID", "paymentMethod" to "AUTO_PAY",
                    "propertyId" to "prop_harbor", "propertyName" to "Harbor Cedar Row",
                    "receiptNumber" to "EXP-202612-9012", "dateIso" to "2026-12-03", "taxDeductible" to true,
                ),
                mapOf(
                    "id" to "tx_exp_rep", "kind" to "EXPENSE", "category" to "REPAIRS", "title" to "Boiler Valve Replacement",
                    "amount" to 425.0, "status" to "PAID", "paymentMethod" to "CHECK", "checkNumber" to "1109",
                    "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "receiptNumber" to "EXP-202612-9045", "dateIso" to "2026-12-10", "taxDeductible" to true,
                ),
            )
            txSeeds.forEach { seed ->
                val id = seed["id"] as String
                val ref = userDoc(uid).collection("transactions").document(id)
                val data = HashMap<String, Any>(seed.filterKeys { it != "id" })
                data["userId"] = uid
                data["createdAt"] = FieldValue.serverTimestamp()
                data["updatedAt"] = FieldValue.serverTimestamp()
                batch.set(ref, data)
            }

            // Maintenance tickets
            batch.set(
                userDoc(uid).collection("maintenance").document("mnt_1"),
                mapOf(
                    "userId" to uid, "propertyId" to "prop_meridian", "propertyName" to "The Meridian Flats",
                    "unitNumber" to "101", "tenantName" to "Maya Lin",
                    "title" to "Slow kitchen sink drain", "description" to "Water drains slowly after running the dishwasher cycle.",
                    "category" to "PLUMBING", "priority" to "MEDIUM", "status" to "OPEN",
                    "vendorName" to "Cascade Plumbing", "estimatedCost" to 180.0,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(uid).collection("maintenance").document("mnt_2"),
                mapOf(
                    "userId" to uid, "propertyId" to "prop_harbor", "propertyName" to "Harbor Cedar Row",
                    "unitNumber" to "1452", "tenantName" to "Priya Patel",
                    "title" to "Thermostat display flickering", "description" to "Living room smart thermostat blinks intermittently at night.",
                    "category" to "HVAC", "priority" to "HIGH", "status" to "IN_PROGRESS",
                    "vendorName" to "Northwind HVAC", "estimatedCost" to 260.0,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Messages
            batch.set(
                userDoc(uid).collection("messages").document("msg_1"),
                mapOf(
                    "userId" to uid, "threadId" to "unit_m101", "threadTitle" to "Maya Lin",
                    "propertyName" to "The Meridian Flats", "unitNumber" to "101",
                    "senderRole" to "TENANT", "senderName" to "Maya Lin",
                    "body" to "Hi! December rent went through on Auto-Pay. Also submitted a quick ticket for the kitchen sink.",
                    "messageType" to MessageType.CHAT.name,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(uid).collection("messages").document("msg_2"),
                mapOf(
                    "userId" to uid, "threadId" to "unit_m204", "threadTitle" to "Daniel Brooks",
                    "propertyName" to "The Meridian Flats", "unitNumber" to "204",
                    "senderRole" to "SYSTEM", "senderName" to "Keystone Automation",
                    "body" to "Overdue Notice: Rent of $1,875 for Unit 204 was due on the 1st. Please submit securely via ACH, Card, or Check.",
                    "messageType" to MessageType.OVERDUE_ALERT.name,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // Automation rules
            batch.set(
                userDoc(uid).collection("automations").document("auto_rent"),
                mapOf(
                    "userId" to uid, "title" to "5-Day Rent Reminder",
                    "triggerType" to AutomationTrigger.PAYMENT_REMINDER.name, "daysOffset" to 5,
                    "templateBody" to "Hi {tenant}, friendly reminder that {rent} rent for {property} Unit {unit} is due on the {dueDay}th.",
                    "enabled" to true, "sentCount" to 12,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(uid).collection("automations").document("auto_renewal"),
                mapOf(
                    "userId" to uid, "title" to "60-Day Lease Renewal Offer",
                    "triggerType" to AutomationTrigger.LEASE_RENEWAL.name, "daysOffset" to 60,
                    "templateBody" to "Hi {tenant}, your lease for {property} Unit {unit} ends on {leaseEnd}. Reply here if you'd like to renew for 12 months!",
                    "enabled" to true, "sentCount" to 3,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                userDoc(uid).collection("automations").document("auto_overdue"),
                mapOf(
                    "userId" to uid, "title" to "Overdue Rent Follow-Up",
                    "triggerType" to AutomationTrigger.OVERDUE_FOLLOWUP.name, "daysOffset" to -3,
                    "templateBody" to "Hello {tenant}, rent of {rent} for Unit {unit} is currently past due. Please pay online or log your check today.",
                    "enabled" to true, "sentCount" to 4,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun generateReceiptNumber(): String {
            val ym = SimpleDateFormat("yyyyMM", Locale.US).format(Date())
            val rand = Random.nextInt(1000, 9999)
            return "RCP-$ym-$rand"
        }
    }
}
