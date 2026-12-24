package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AdminRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(Repository.getFirestore(context))

    data class AdminIdentity(val uid: String, val email: String)

    private fun requireSuperAdmin(): AdminIdentity {
        val user = Firebase.auth.currentUser
        check(user != null) { "Please sign in as an authorized Super Admin." }
        val email = user.email?.trim()?.lowercase().orEmpty()
        check(user.isEmailVerified && Repository.SUPER_ADMIN_EMAILS.contains(email)) {
            "Access denied. This account is not an authorized Super Admin."
        }
        return AdminIdentity(uid = user.uid, email = email)
    }

    private inline fun <reified T> observeQuery(
        tag: String,
        crossinline buildQuery: (FirebaseFirestore) -> Query
    ): Flow<List<T>> = callbackFlow {
        val registration = buildQuery(db).addSnapshotListener { snapshot: QuerySnapshot?, error ->
            if (error != null) {
                Log.w(TAG, "Admin query failed for $tag: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                try {
                    doc.toObject(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } catch (e: Exception) {
                    Log.w(TAG, "Deserialize error in $tag (${doc.id}): ${e.message}")
                    null
                }
            } ?: emptyList()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    fun observeUsers(): Flow<List<UserProfile>> = observeQuery("users") { it.collection("users") }
    fun observePartners(): Flow<List<DeliveryPartnerProfile>> = observeQuery("delivery_partners") { it.collection("delivery_partners") }
    fun observeFactories(): Flow<List<Factory>> = observeQuery("factories") { it.collection("factories") }
    fun observePlans(): Flow<List<SubscriptionPlan>> = observeQuery("tiffin_plans") { it.collection("tiffin_plans") }
    fun observeSubscriptions(): Flow<List<CustomerSubscription>> = observeQuery("subscriptions") { it.collection("subscriptions") }
    fun observePayments(): Flow<List<PaymentRecord>> = observeQuery("payments") { it.collection("payments") }
    fun observeDeliveries(): Flow<List<DeliveryOrder>> = observeQuery("delivery_orders") { it.collection("delivery_orders") }
    fun observeVerificationLogs(): Flow<List<VerificationLog>> = observeQuery("delivery_verification_logs") { it.collection("delivery_verification_logs") }
    fun observeFactoryRequests(): Flow<List<FactoryRequest>> = observeQuery("factory_requests") { it.collection("factory_requests") }
    fun observePartnerEarnings(): Flow<List<PartnerEarningRecord>> = observeQuery("partner_earnings") { it.collection("partner_earnings") }
    fun observePartnerPayouts(): Flow<List<PartnerPayoutRecord>> = observeQuery("partner_payouts") { it.collection("partner_payouts") }
    fun observeMenu(): Flow<List<DailyMenuItem>> = observeQuery("menu") { it.collection("menu") }
    fun observeLeaveRequests(): Flow<List<LeaveRequest>> = observeQuery("leave_requests") { it.collection("leave_requests") }
    fun observeHolidays(): Flow<List<HolidayRecord>> = observeQuery("holidays") { it.collection("holidays") }
    fun observeReferrals(): Flow<List<ReferralRecord>> = observeQuery("referrals") { it.collection("referrals") }
    fun observeReferralWithdrawals(): Flow<List<ReferralWithdrawal>> = observeQuery("referral_withdrawals") { it.collection("referral_withdrawals") }
    fun observeWalletTransactions(): Flow<List<WalletTransaction>> = observeQuery("wallet_transactions") { it.collection("wallet_transactions") }
    fun observeReviews(): Flow<List<FoodReview>> = observeQuery("reviews") { it.collection("reviews") }
    fun observeSupportTickets(): Flow<List<SupportTicket>> = observeQuery("support_tickets") { it.collection("support_tickets") }
    fun observeAnnouncements(): Flow<List<Announcement>> = observeQuery("announcements") { it.collection("announcements") }
    fun observeAuditLogs(): Flow<List<AdminAuditLog>> = observeQuery("admin_audit_logs") { it.collection("admin_audit_logs") }
    fun observeNotifications(): Flow<List<AppNotification>> = observeQuery("notifications") { it.collection("notifications") }
    fun observeNotificationReads(uid: String): Flow<List<NotificationReadReceipt>> =
        observeQuery("notification_reads") { it.collection("notification_reads").whereEqualTo("userId", uid) }
    fun observeUpiAccounts(): Flow<List<UpiAccount>> = observeQuery("upi_accounts") { it.collection("upi_accounts") }
    fun observeUpiAdminMeta(): Flow<List<UpiAccountAdminMeta>> = observeQuery("upi_accounts_admin") { it.collection("upi_accounts_admin") }
    fun observeUniversalCodes(): Flow<List<UniversalCode>> = observeQuery("universal_codes") { it.collection("universal_codes") }

    fun observeFeatureConfig(): Flow<CustomerFeatureConfig> = callbackFlow {
        val reg = db.collection("business_settings").document("app_config")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(CustomerFeatureConfig())
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(CustomerFeatureConfig::class.java) ?: CustomerFeatureConfig())
            }
        awaitClose { reg.remove() }
    }

    fun observeReferralSettings(): Flow<ReferralSettings> = callbackFlow {
        val reg = db.collection("business_settings").document("referral_config")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(ReferralSettings())
                    return@addSnapshotListener
                }
                val parsed = snap?.let { doc ->
                    val legacy = (doc.get("commissionPerRenewal") as? Number)?.toDouble() ?: 200.0
                    ReferralSettings(
                        id = doc.id,
                        enabled = doc.getBoolean("enabled") ?: true,
                        rate30Days = (doc.get("rate30Days") as? Number)?.toDouble() ?: legacy,
                        rate15Days = (doc.get("rate15Days") as? Number)?.toDouble() ?: 100.0,
                        rate7Days = (doc.get("rate7Days") as? Number)?.toDouble() ?: 30.0,
                        rate3Days = (doc.get("rate3Days") as? Number)?.toDouble() ?: 24.0,
                        rate1Day = (doc.get("rate1Day") as? Number)?.toDouble() ?: 8.0,
                        commissionPerRenewal = legacy,
                        partnerCommissionPerRenewal = (doc.get("partnerCommissionPerRenewal") as? Number)?.toDouble() ?: legacy
                    )
                } ?: ReferralSettings()
                trySend(parsed)
            }
        awaitClose { reg.remove() }
    }

    fun observeReferralRate(): Flow<Double> = callbackFlow {
        val reg = db.collection("business_settings").document("referral_config")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(200.0)
                    return@addSnapshotListener
                }
                val rate = (snap?.get("rate30Days") as? Number)?.toDouble()
                    ?: (snap?.get("commissionPerRenewal") as? Number)?.toDouble()
                    ?: 200.0
                trySend(rate)
            }
        awaitClose { reg.remove() }
    }

    private fun auditMap(
        admin: AdminIdentity,
        actionType: String,
        targetCollection: String,
        targetId: String,
        previousValue: String = "",
        newValue: String = "",
        reason: String = "",
        referenceId: String = ""
    ): HashMap<String, Any> = hashMapOf(
        "adminUid" to admin.uid,
        "adminEmail" to admin.email,
        "actionType" to actionType,
        "targetCollection" to targetCollection,
        "targetId" to targetId,
        "previousValue" to previousValue,
        "newValue" to newValue,
        "reason" to reason,
        "referenceId" to referenceId,
        "createdAt" to FieldValue.serverTimestamp()
    )

    private suspend fun writeAudit(
        admin: AdminIdentity,
        actionType: String,
        targetCollection: String,
        targetId: String,
        previousValue: String = "",
        newValue: String = "",
        reason: String = "",
        referenceId: String = ""
    ) {
        try {
            db.collection("admin_audit_logs").add(
                auditMap(admin, actionType, targetCollection, targetId, previousValue, newValue, reason, referenceId)
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "Audit log write warning: ${e.message}")
        }
    }

    private suspend fun sendNotification(userId: String, title: String, body: String, type: String) {
        try {
            db.collection("notifications").add(
                hashMapOf(
                    "userId" to userId,
                    "title" to title,
                    "body" to body,
                    "type" to type,
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "Notification dispatch warning: ${e.message}")
        }
    }

    // --- CUSTOMER & ROLE MANAGEMENT ---
    suspend fun updateUserProfileAndStatus(
        targetUid: String,
        displayName: String,
        phone: String,
        address: String,
        factoryName: String,
        factoryGate: String,
        accountStatus: String,
        previousStatus: String,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val ref = db.collection("users").document(targetUid)
        ref.update(
            hashMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "phone" to phone.trim(),
                "address" to address.trim(),
                "factoryName" to factoryName.trim(),
                "factoryGate" to factoryGate.trim(),
                "accountStatus" to accountStatus
            )
        ).await()
        writeAudit(admin, "CUSTOMER_UPDATE", "users", targetUid, "status=$previousStatus", "status=$accountStatus, factory=$factoryName", reason)
        if (previousStatus != accountStatus) {
            sendNotification(targetUid, "Account Status Updated", "Your account status is now $accountStatus.", "general")
        }
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun convertUserRole(targetUid: String, targetEmail: String, newRole: String, previousRole: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(newRole == "customer" || newRole == "delivery_partner") {
            "Only Customer and Delivery Partner roles can be assigned."
        }
        require(!Repository.SUPER_ADMIN_EMAILS.contains(targetEmail.trim().lowercase())) {
            "Cannot demote or alter a permanent Super Admin account."
        }
        db.collection("users").document(targetUid).update("role", newRole).await()
        if (newRole == "delivery_partner") {
            val partnerRef = db.collection("delivery_partners").document(targetUid)
            if (!partnerRef.get().await().exists()) {
                val uSnap = db.collection("users").document(targetUid).get().await()
                partnerRef.set(
                    hashMapOf(
                        "name" to (uSnap.getString("displayName") ?: "Delivery Partner"),
                        "phone" to (uSnap.getString("phone") ?: ""),
                        "photoUrl" to (uSnap.getString("photoUrl") ?: ""),
                        "status" to "Active",
                        "assignedFactoryId" to "",
                        "assignedFactoryName" to "",
                        "assignedFactoryLocation" to "",
                        "assignedRoutes" to "",
                        "morningTiming" to "12:30 PM – 2:00 PM",
                        "eveningTiming" to "7:00 PM – 9:00 PM",
                        "perDeliveryRate" to 0.0,
                        "earningsConfigured" to false,
                        "shiftPinEnabled" to false,
                        "shiftPinHash" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        writeAudit(admin, "ROLE_CHANGE", "users", targetUid, previousRole, newRole)
        sendNotification(targetUid, "Role Updated", "Your Balaji Tiffin account role is now ${if (newRole == "delivery_partner") "Delivery Partner" else "Customer"}.", "general")
    }.onFailure { if (it is CancellationException) throw it }

    // --- DELIVERY PARTNER MANAGEMENT ---
    suspend fun updatePartnerAssignment(
        partnerUid: String,
        status: String,
        factory: Factory?,
        routes: String,
        perDeliveryRate: Double,
        shiftPinEnabled: Boolean,
        previousSummary: String,
        reason: String = "",
        assignedFactoryIds: List<String> = listOfNotNull(factory?.id?.takeIf { it.isNotBlank() }),
        disabledFactoryIds: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val ref = db.collection("delivery_partners").document(partnerUid)
        val existingSnap = ref.get().await()
        @Suppress("UNCHECKED_CAST")
        val oldFactoryIds = ((existingSnap.get("assignedFactoryIds") as? List<String>).orEmpty() +
            listOfNotNull(existingSnap.getString("assignedFactoryId")?.takeIf { it.isNotBlank() }))
            .filter { it.isNotBlank() }.toSet()

        val cleanIds = assignedFactoryIds.filter { it.isNotBlank() }.distinct()
        val cleanDisabled = disabledFactoryIds.filter { it in cleanIds }.distinct()
        val primaryFactory = factory?.takeIf { it.id in cleanIds }
        val data = hashMapOf<String, Any>(
            "status" to status,
            "assignedFactoryId" to (primaryFactory?.id ?: cleanIds.firstOrNull().orEmpty()),
            "assignedFactoryName" to (primaryFactory?.name ?: ""),
            "assignedFactoryLocation" to (primaryFactory?.location?.ifBlank { primaryFactory.address } ?: ""),
            "assignedFactoryIds" to cleanIds,
            "disabledFactoryIds" to cleanDisabled,
            "assignedRoutes" to routes.trim(),
            "perDeliveryRate" to perDeliveryRate.coerceAtLeast(0.0),
            "earningsConfigured" to (perDeliveryRate > 0.0),
            "shiftPinEnabled" to shiftPinEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        if (existingSnap.exists()) {
            batch.update(ref, data)
        } else {
            val uSnap = db.collection("users").document(partnerUid).get().await()
            data["name"] = uSnap.getString("displayName") ?: "Delivery Partner"
            data["phone"] = uSnap.getString("phone") ?: ""
            data["photoUrl"] = uSnap.getString("photoUrl") ?: ""
            data["morningTiming"] = "12:30 PM – 2:00 PM"
            data["eveningTiming"] = "7:00 PM – 9:00 PM"
            data["shiftPinHash"] = ""
            batch.set(ref, data)
        }
        // Keep factories/{id}.assignedPartnerIds strictly in sync with Admin assignment
        val newSet = cleanIds.toSet()
        (newSet - oldFactoryIds).forEach { fid ->
            batch.update(db.collection("factories").document(fid), "assignedPartnerIds", FieldValue.arrayUnion(partnerUid))
        }
        (oldFactoryIds - newSet).forEach { fid ->
            batch.update(db.collection("factories").document(fid), "assignedPartnerIds", FieldValue.arrayRemove(partnerUid))
        }
        batch.commit().await()
        writeAudit(
            admin, "PARTNER_UPDATE", "delivery_partners", partnerUid,
            previousSummary, "status=$status, factories=${cleanIds.joinToString(",")}, disabled=${cleanDisabled.joinToString(",")}, rate=$perDeliveryRate", reason
        )
        sendNotification(partnerUid, "Partner Status / Assignment Updated", "Status: $status · Active Factories: ${(cleanIds - cleanDisabled.toSet()).size}", "delivery")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun togglePartnerFactoryDisabled(
        partner: DeliveryPartnerProfile,
        factoryId: String,
        disable: Boolean
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val ref = db.collection("delivery_partners").document(partner.uid)
        if (disable) {
            ref.update(
                "disabledFactoryIds", FieldValue.arrayUnion(factoryId),
                "updatedAt", FieldValue.serverTimestamp()
            ).await()
        } else {
            ref.update(
                "disabledFactoryIds", FieldValue.arrayRemove(factoryId),
                "updatedAt", FieldValue.serverTimestamp()
            ).await()
        }
        writeAudit(
            admin,
            if (disable) "FACTORY_ASSIGNMENT_DISABLED" else "FACTORY_ASSIGNMENT_ENABLED",
            "delivery_partners",
            partner.uid,
            factoryId,
            if (disable) "disabled" else "enabled"
        )
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun transferFactoryBetweenPartners(
        factory: Factory,
        fromPartnerUid: String,
        toPartnerUid: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(fromPartnerUid != toPartnerUid && toPartnerUid.isNotBlank()) { "Select a different target partner." }
        val toRef = db.collection("delivery_partners").document(toPartnerUid)
        val toSnap = toRef.get().await()
        require(toSnap.exists()) { "Target partner record not found." }
        val batch = db.batch()
        if (fromPartnerUid.isNotBlank()) {
            val fromRef = db.collection("delivery_partners").document(fromPartnerUid)
            val fromSnap = fromRef.get().await()
            if (fromSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val oldList = (fromSnap.get("assignedFactoryIds") as? List<String>).orEmpty().filter { it != factory.id }
                val newPrimary = if (fromSnap.getString("assignedFactoryId") == factory.id) oldList.firstOrNull().orEmpty() else fromSnap.getString("assignedFactoryId").orEmpty()
                batch.update(
                    fromRef,
                    mapOf(
                        "assignedFactoryIds" to oldList,
                        "assignedFactoryId" to newPrimary,
                        "disabledFactoryIds" to FieldValue.arrayRemove(factory.id),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(db.collection("factories").document(factory.id), "assignedPartnerIds", FieldValue.arrayRemove(fromPartnerUid))
        }
        batch.update(
            toRef,
            mapOf(
                "assignedFactoryIds" to FieldValue.arrayUnion(factory.id),
                "disabledFactoryIds" to FieldValue.arrayRemove(factory.id),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (toSnap.getString("assignedFactoryId").isNullOrBlank()) {
            batch.update(
                toRef,
                mapOf(
                    "assignedFactoryId" to factory.id,
                    "assignedFactoryName" to factory.name,
                    "assignedFactoryLocation" to factory.location.ifBlank { factory.address }
                )
            )
        }
        batch.update(
            db.collection("factories").document(factory.id),
            mapOf(
                "assignedPartnerIds" to FieldValue.arrayUnion(toPartnerUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        writeAudit(admin, "FACTORY_TRANSFERRED", "factories", factory.id, fromPartnerUid, toPartnerUid, "Transferred ${factory.name}")
        if (fromPartnerUid.isNotBlank()) sendNotification(fromPartnerUid, "Factory Transferred", "${factory.name} was transferred by Admin.", "delivery")
        sendNotification(toPartnerUid, "New Factory Assigned", "${factory.name} has been assigned to you by Admin.", "delivery")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun resetPartnerShiftPin(partnerUid: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("delivery_partners").document(partnerUid).update(
            mapOf("shiftPinHash" to "", "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(admin, "PARTNER_PIN_RESET", "delivery_partners", partnerUid, "hashed_pin", "cleared")
        sendNotification(partnerUid, "Shift PIN Reset", "Admin reset your Shift PIN. Set a new PIN in My Profile if enabled.", "general")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun recordPartnerEarning(
        partnerId: String,
        dateString: String,
        completedDeliveries: Int,
        amount: Double,
        incentiveAmount: Double,
        description: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(amount >= 0 && incentiveAmount >= 0) { "Amounts must be non-negative." }
        val ref = db.collection("partner_earnings").add(
            hashMapOf(
                "partnerId" to partnerId,
                "dateString" to dateString.ifBlank { todayDateString() },
                "completedDeliveries" to completedDeliveries,
                "amount" to amount,
                "incentiveAmount" to incentiveAmount,
                "description" to description.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "PARTNER_EARNING_ADDED", "partner_earnings", ref.id, "", "partner=$partnerId, amt=$amount, inc=$incentiveAmount")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun recordPartnerPayout(
        partnerId: String,
        amount: Double,
        periodLabel: String,
        status: String,
        referenceId: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(amount > 0) { "Payout amount must be greater than ₹0." }
        val ref = db.collection("partner_payouts").add(
            hashMapOf(
                "partnerId" to partnerId,
                "amount" to amount,
                "periodLabel" to periodLabel.trim(),
                "status" to status,
                "referenceId" to referenceId.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "PARTNER_PAYOUT", "partner_payouts", ref.id, "", "partner=$partnerId, amt=$amount, status=$status", referenceId = referenceId)
        sendNotification(partnerId, "Payout $status", "Payout of ₹${"%.0f".format(amount)} ($periodLabel) is $status.", "payment")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun resolveFactoryRequest(requestId: String, partnerId: String, status: String, response: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("factory_requests").document(requestId).update(
            mapOf("status" to status, "adminResponse" to response.trim(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(admin, "FACTORY_REQUEST_$status", "factory_requests", requestId, "", "status=$status, reply=$response")
        sendNotification(partnerId, "Factory Request $status", response.ifBlank { "Your factory request was marked $status." }, "delivery")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun approveFactoryAddRequest(req: FactoryRequest, adminNote: String = ""): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        // Rule: Approved factory joins Master List ONLY — NEVER auto-assign to any partner!
        val factoryPayload = hashMapOf<String, Any>(
            "name" to req.factoryName.trim(),
            "address" to req.address.trim(),
            "city" to req.city.trim().ifBlank { "Jaipur" },
            "pinCode" to req.pinCode.trim().ifBlank { "303007" },
            "location" to "${req.address.trim()}, ${req.city.trim().ifBlank { "Jaipur" }}",
            "latitude" to req.latitude,
            "longitude" to req.longitude,
            "contactName" to req.contactPerson.ifBlank { req.partnerName }.trim(),
            "contactPhone" to req.contactPhone.trim(),
            "collectionPoint" to "Main Gate Collection Point",
            "deliveryQrCode" to "",
            "assignedPartnerIds" to emptyList<String>(),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val newFactoryId = db.collection("factories").add(factoryPayload).await().id
        db.collection("factory_requests").document(req.id).update(
            mapOf(
                "status" to "Approved",
                "adminResponse" to adminNote.trim().ifBlank { "Approved & added to Factory Master List. Assign a partner from Admin Panel." },
                "createdFactoryId" to newFactoryId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val targetUid = req.requesterId.ifBlank { req.partnerId }
        if (targetUid.isNotBlank()) {
            sendNotification(
                targetUid,
                "Factory Request Approved",
                "${req.factoryName} Master List mein jod di gayi hai (Assignment Admin dwara hoga).",
                "delivery"
            )
        }
        writeAudit(admin, "FACTORY_REQUEST_APPROVED_CREATED", "factories", newFactoryId, "", "fromReq=${req.id}, name=${req.factoryName}, autoAssigned=false")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun matchExistingFactoryRequest(req: FactoryRequest, existingFactory: Factory, adminNote: String = ""): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("factory_requests").document(req.id).update(
            mapOf(
                "status" to "Approved",
                "createdFactoryId" to existingFactory.id,
                "adminResponse" to adminNote.trim().ifBlank { "Matched to existing factory: ${existingFactory.name}" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val targetUid = req.requesterId.ifBlank { req.partnerId }
        if (targetUid.isNotBlank()) {
            sendNotification(targetUid, "Factory Matched", "Aapki request '${req.factoryName}' pehle se maujood factory '${existingFactory.name}' se match ki gayi hai.", "delivery")
        }
        writeAudit(admin, "FACTORY_REQUEST_MATCHED_EXISTING", "factory_requests", req.id, req.factoryName, existingFactory.id)
    }.onFailure { if (it is CancellationException) throw it }

    // --- FACTORY MANAGEMENT ---
    suspend fun saveFactory(factory: Factory): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(factory.name.trim().length >= 2) { "Factory name is required." }
        val payload = hashMapOf<String, Any>(
            "name" to factory.name.trim(),
            "address" to factory.address.trim(),
            "city" to factory.city.trim().ifBlank { "Jaipur" },
            "pinCode" to factory.pinCode.trim().ifBlank { "303007" },
            "location" to factory.location.trim().ifBlank { "${factory.address.trim()}, ${factory.city.trim()}" },
            "latitude" to factory.latitude,
            "longitude" to factory.longitude,
            "contactName" to factory.contactName.trim(),
            "contactPhone" to factory.contactPhone.trim(),
            "collectionPoint" to factory.collectionPoint.trim().ifBlank { "Main Gate Collection Point" },
            "deliveryQrCode" to factory.deliveryQrCode.trim().uppercase(Locale.US),
            "assignedPartnerIds" to factory.assignedPartnerIds.distinct(),
            "active" to factory.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val id = if (factory.id.isBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            db.collection("factories").add(payload).await().id
        } else {
            db.collection("factories").document(factory.id).update(payload).await()
            factory.id
        }
        writeAudit(admin, if (factory.id.isBlank()) "FACTORY_CREATE" else "FACTORY_UPDATE", "factories", id, "", "name=${factory.name}, lat=${factory.latitude}, lng=${factory.longitude}, active=${factory.active}")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun deleteFactorySafely(factory: Factory): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val hasPartner = !db.collection("delivery_partners").whereEqualTo("assignedFactoryId", factory.id).limit(1).get().await().isEmpty
        val hasOrder = !db.collection("delivery_orders").whereEqualTo("factoryId", factory.id).limit(1).get().await().isEmpty
        val hasCustomer = !db.collection("users").whereEqualTo("factoryName", factory.name).limit(1).get().await().isEmpty
        require(!hasPartner && !hasOrder && !hasCustomer) {
            "Cannot delete factory with existing customers, partner assignments, or delivery history. Deactivate it instead."
        }
        db.collection("factories").document(factory.id).delete().await()
        writeAudit(admin, "FACTORY_DELETE", "factories", factory.id, factory.name, "deleted")
    }.onFailure { if (it is CancellationException) throw it }

    // --- PLANS & SUBSCRIPTIONS (With Immutable Snapshots) ---
    suspend fun savePlan(plan: SubscriptionPlan): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(plan.name.trim().isNotBlank() && plan.price > 0 && plan.durationDays > 0) {
            "Enter valid plan name, price, and duration."
        }
        val payload = hashMapOf<String, Any>(
            "name" to plan.name.trim(),
            "description" to plan.description.trim(),
            "mealDetails" to plan.mealDetails.trim(),
            "photoUrl" to plan.photoUrl.trim(),
            "durationDays" to plan.durationDays,
            "totalMeals" to if (plan.totalMeals > 0) plan.totalMeals else plan.durationDays * if (plan.shift == "Both") 2 else 1,
            "price" to plan.price,
            "shift" to plan.shift,
            "morningAvailable" to (plan.shift != "Evening"),
            "eveningAvailable" to (plan.shift != "Morning"),
            "morningTiming" to plan.morningTiming.trim(),
            "eveningTiming" to plan.eveningTiming.trim(),
            "applicableFactoryIds" to plan.applicableFactoryIds.distinct(),
            "customerReferralReward" to plan.customerReferralReward.coerceAtLeast(0.0),
            "partnerReferralReward" to plan.partnerReferralReward.coerceAtLeast(0.0),
            "morningCustomerReward" to plan.morningCustomerReward.coerceAtLeast(0.0),
            "eveningCustomerReward" to plan.eveningCustomerReward.coerceAtLeast(0.0),
            "morningPartnerReward" to plan.morningPartnerReward.coerceAtLeast(0.0),
            "eveningPartnerReward" to plan.eveningPartnerReward.coerceAtLeast(0.0),
            "displayOrder" to plan.displayOrder,
            "holidayRules" to plan.holidayRules.trim(),
            "badge" to plan.badge.trim(),
            "active" to plan.active
        )
        val id = if (plan.id.isBlank()) {
            db.collection("tiffin_plans").add(payload).await().id
        } else {
            db.collection("tiffin_plans").document(plan.id).set(payload).await()
            plan.id
        }
        writeAudit(admin, if (plan.id.isBlank()) "PLAN_CREATE" else "PLAN_UPDATE", "tiffin_plans", id, "", "${plan.name} ₹${plan.price} refC=${plan.customerReferralReward} refP=${plan.partnerReferralReward}")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun createManualSubscription(userId: String, plan: SubscriptionPlan): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val meals = if (plan.totalMeals > 0) plan.totalMeals else plan.durationDays * if (plan.shift == "Both") 2 else 1
        val endDate = addDaysToToday(plan.durationDays)
        val ref = db.collection("subscriptions").add(
            hashMapOf(
                "userId" to userId,
                "planId" to plan.id,
                "planName" to plan.name,
                "shift" to plan.shift,
                "remainingMeals" to meals,
                "consumedMeals" to 0,
                "totalMeals" to meals,
                "balanceAmount" to plan.price,
                "renewalCount" to 1,
                "status" to "Active",
                "endDateString" to endDate,
                "planPrice" to plan.price,
                "durationDays" to plan.durationDays,
                "holidayRules" to plan.holidayRules,
                "morningTiming" to plan.morningTiming,
                "eveningTiming" to plan.eveningTiming,
                "startDate" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "SUBSCRIPTION_MANUAL_CREATE", "subscriptions", ref.id, "", "user=$userId plan=${plan.name} meals=$meals")
        sendNotification(userId, "Subscription Activated", "${plan.name} is now active until $endDate.", "subscription")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun updateSubscriptionStatusOrExtend(
        sub: CustomerSubscription,
        newStatus: String,
        extraDays: Int = 0,
        extraMeals: Int = 0,
        reason: String = ""
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val newRemaining = (sub.remainingMeals + extraMeals).coerceAtLeast(0)
        val newTotal = (sub.totalMeals + extraMeals).coerceAtLeast(newRemaining)
        val newEndDate = if (extraDays > 0) addDaysToDate(sub.endDateString, extraDays) else sub.endDateString
        db.collection("subscriptions").document(sub.id).update(
            mapOf(
                "status" to newStatus,
                "remainingMeals" to newRemaining,
                "totalMeals" to newTotal,
                "endDateString" to newEndDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "SUBSCRIPTION_UPDATE", "subscriptions", sub.id, "status=${sub.status}, meals=${sub.remainingMeals}", "status=$newStatus, meals=$newRemaining, end=$newEndDate", reason)
        sendNotification(sub.userId, "Subscription Updated", "${sub.planName} status: $newStatus · Meals left: $newRemaining", "subscription")
    }.onFailure { if (it is CancellationException) throw it }

    // --- PAYMENTS (Atomic Financial Integrity + Purchase-Based Recurring Referral Reward) ---
    suspend fun approvePaymentAtomically(payment: PaymentRecord, matchingPlan: SubscriptionPlan?): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val payRef = db.collection("payments").document(payment.id)
        val subRef = db.collection("subscriptions").document()
        val auditRef = db.collection("admin_audit_logs").document()
        val receipt = "BT-${System.currentTimeMillis().toString().takeLast(8)}"
        val duration = payment.selectedDurationDays.takeIf { it > 0 }
            ?: matchingPlan?.durationDays
            ?: payment.durationDays.takeIf { it > 0 } ?: 30
        val shift = payment.shift.ifBlank { matchingPlan?.shift ?: "Both" }
        val qty = payment.mealQuantity.coerceAtLeast(1)
        val meals = duration * (if (shift.equals("Both", true)) 2 else 1) * qty
        val endDate = addDaysToToday(duration)
        val today = todayDateString()

        // Prevent reusing the SAME UTR across different customers or duplicate approvals
        val cleanUtr = payment.utr.trim()
        if (cleanUtr.isNotBlank()) {
            val dupApproved = db.collection("payments")
                .whereEqualTo("utr", cleanUtr)
                .whereEqualTo("status", "Approved")
                .get()
                .await()
            val reusedElsewhere = dupApproved.documents.any { it.id != payment.id }
            require(!reusedElsewhere) { "Duplicate UTR detected! UTR $cleanUtr has already been approved on another payment." }
        }

        // Count prior subscriptions for accurate renewal tracking
        val priorSubsCount = db.collection("subscriptions")
            .whereEqualTo("userId", payment.userId)
            .get()
            .await()
            .size()
        val nextRenewalCount = priorSubsCount + 1

        // Lookup buyer & permanent original referrer BEFORE transaction
        val buyerSnap = db.collection("users").document(payment.userId).get().await()
        val buyerName = buyerSnap.getString("displayName").orEmpty().ifBlank { "Customer" }
        val referredByCode = buyerSnap.getString("referredBy").orEmpty().trim().uppercase()

        var referrerUid = ""
        var referrerRole = "customer"
        if (referredByCode.isNotBlank() && referredByCode != com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
            val dirSnap = runCatching {
                db.collection("referral_codes").document(referredByCode).get().await()
            }.getOrNull()
            val dirUid = dirSnap?.getString("referrerId").orEmpty()
            if (dirUid.isNotBlank() && dirUid != payment.userId) {
                referrerUid = dirUid
                referrerRole = dirSnap?.getString("referrerRole").orEmpty().ifBlank { "customer" }
            } else {
                val refQuery = db.collection("users")
                    .whereEqualTo("referralCode", referredByCode)
                    .limit(1)
                    .get()
                    .await()
                val refDoc = refQuery.documents.firstOrNull()
                if (refDoc != null && refDoc.id != payment.userId) {
                    referrerUid = refDoc.id
                    referrerRole = refDoc.getString("role").orEmpty().ifBlank { "customer" }
                }
            }
        }

        val appCfgSnap = db.collection("business_settings").document("app_config").get().await()
        val appReferralsEnabled = appCfgSnap.getBoolean("referralsEnabled") ?: true

        val refConfigSnap = db.collection("business_settings").document("referral_config").get().await()
        val refConfigEnabled = refConfigSnap.getBoolean("enabled") ?: true
        val refSettings = ReferralSettings(
            enabled = refConfigEnabled,
            rate30Days = (refConfigSnap.get("rate30Days") as? Number)?.toDouble()
                ?: (refConfigSnap.get("commissionPerRenewal") as? Number)?.toDouble() ?: 200.0,
            rate15Days = (refConfigSnap.get("rate15Days") as? Number)?.toDouble() ?: 100.0,
            rate7Days = (refConfigSnap.get("rate7Days") as? Number)?.toDouble() ?: 30.0,
            rate3Days = (refConfigSnap.get("rate3Days") as? Number)?.toDouble() ?: 24.0,
            rate1Day = (refConfigSnap.get("rate1Day") as? Number)?.toDouble() ?: 8.0
        )

        // Lifetime duration-based commission on EVERY approved purchase & renewal
        val referralRewardAmount = if (referrerUid.isNotBlank() && appReferralsEnabled && refSettings.enabled) {
            refSettings.rateForDuration(duration)
        } else 0.0

        val refLedgerDocId = "referral_reward_${payment.id}"
        val refLedgerRef = db.collection("referrals").document(refLedgerDocId)

        db.runTransaction { tx ->
            val snap = tx.get(payRef)
            check(snap.exists()) { "Payment record not found." }
            val currentStatus = snap.getString("status").orEmpty()
            check(currentStatus == "Pending") { "Payment already processed ($currentStatus). Duplicate approval blocked." }

            val existingRefDoc = if (referrerUid.isNotBlank()) tx.get(refLedgerRef) else null
            val referrerUserRef = if (referrerUid.isNotBlank()) db.collection("users").document(referrerUid) else null
            val referrerUserSnap = if (referrerUserRef != null) tx.get(referrerUserRef) else null

            tx.update(
                payRef,
                mapOf(
                    "status" to "Approved",
                    "verifiedBy" to admin.uid,
                    "receiptNumber" to receipt,
                    "verifiedAt" to FieldValue.serverTimestamp()
                )
            )
            val fallbackFactoryId = buyerSnap.getString("factoryId").orEmpty()
            val fallbackFactoryName = buyerSnap.getString("factoryName").orEmpty()
            tx.set(
                subRef,
                hashMapOf(
                    "userId" to payment.userId,
                    "planId" to (matchingPlan?.id ?: payment.planId),
                    "planName" to (matchingPlan?.name ?: payment.planName.ifBlank { "Tiffin Plan" }),
                    "shift" to shift,
                    "remainingMeals" to meals,
                    "consumedMeals" to 0,
                    "totalMeals" to meals,
                    "balanceAmount" to payment.amount,
                    "renewalCount" to nextRenewalCount,
                    "status" to "Active",
                    "purchaseDateString" to today,
                    "endDateString" to endDate,
                    "planPrice" to (matchingPlan?.price ?: payment.amount),
                    "durationDays" to duration,
                    "selectedDurationDays" to duration,
                    "mealQuantity" to qty,
                    "totalPayable" to payment.amount,
                    "referralRewardSnapshot" to referralRewardAmount,
                    "beneficiaryName" to payment.beneficiaryName.ifBlank { buyerName },
                    "beneficiaryPhone" to payment.beneficiaryPhone.ifBlank { buyerSnap.getString("phone").orEmpty() },
                    "beneficiaryFactoryId" to payment.beneficiaryFactoryId.ifBlank { fallbackFactoryId },
                    "beneficiaryFactoryName" to payment.beneficiaryFactoryName.ifBlank { fallbackFactoryName },
                    "beneficiaryAddress" to payment.beneficiaryAddress.ifBlank { buyerSnap.getString("address").orEmpty() },
                    "universalCodeId" to payment.universalCodeId,
                    "holidayRules" to (matchingPlan?.holidayRules ?: ""),
                    "morningTiming" to (matchingPlan?.morningTiming ?: "12:30 PM – 2:00 PM"),
                    "eveningTiming" to (matchingPlan?.eveningTiming ?: "7:00 PM – 9:00 PM"),
                    "startDate" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Deduped lifetime referral reward (one per payment, immutable snapshot)
            if (referrerUid.isNotBlank() && referralRewardAmount > 0.0 && existingRefDoc != null && !existingRefDoc.exists() && referrerUserRef != null && referrerUserSnap != null) {
                val prevEarnings = (referrerUserSnap.get("referralEarnings") as? Number)?.toDouble() ?: 0.0
                tx.update(referrerUserRef, "referralEarnings", prevEarnings + referralRewardAmount)
                tx.set(
                    refLedgerRef,
                    hashMapOf(
                        "referrerId" to referrerUid,
                        "referrerType" to referrerRole,
                        "referrerCode" to referredByCode,
                        "referredUserId" to payment.userId,
                        "referredUserName" to buyerName,
                        "referredUserEmail" to buyerSnap.getString("email").orEmpty(),
                        "referredUserPhone" to buyerSnap.getString("phone").orEmpty(),
                        "planActive" to true,
                        "paymentId" to payment.id,
                        "planId" to (matchingPlan?.id ?: payment.planId),
                        "planName" to (matchingPlan?.name ?: payment.planName),
                        "shift" to shift,
                        "durationDays" to duration,
                        "renewalCount" to nextRenewalCount,
                        "commissionEarned" to referralRewardAmount,
                        "entryType" to "CREDIT",
                        "reason" to "Approved ${if (nextRenewalCount > 1) "renewal #$nextRenewalCount" else "first booking"} · ${duration}d ($receipt)",
                        "status" to "Approved",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            tx.set(
                auditRef,
                auditMap(admin, "PAYMENT_APPROVED", "payments", payment.id, "Pending", "Approved (sub=${subRef.id}, receipt=$receipt, renewal=#$nextRenewalCount, refReward=₹$referralRewardAmount)", "UTR ${payment.utr}", payment.utr)
            )
        }.await()

        if (referrerUid.isNotBlank()) {
            // Also update the SIGNUP record so referrer sees Active Plan status immediately
            runCatching {
                db.collection("referrals").document("${payment.userId}_signup").set(
                    hashMapOf(
                        "referrerId" to referrerUid,
                        "referrerType" to referrerRole,
                        "referrerCode" to referredByCode,
                        "referredUserId" to payment.userId,
                        "referredUserName" to buyerName,
                        "planActive" to true,
                        "planName" to (matchingPlan?.name ?: payment.planName),
                        "status" to "Active Plan"
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }
        }
        sendNotification(payment.userId, "Payment Approved!", "Receipt $receipt: ₹${"%.2f".format(payment.amount)} verified. ${payment.planName} ($duration days, $shift) active till $endDate.", "payment")
        if (referrerUid.isNotBlank() && referralRewardAmount > 0.0) {
            sendNotification(referrerUid, "Lifetime Referral Reward!", "₹${"%.0f".format(referralRewardAmount)} earned from $buyerName's ${duration}d ${payment.planName} (${if (nextRenewalCount > 1) "renewal #$nextRenewalCount" else "first booking"}).", "referral")
        }
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun rejectPayment(payment: PaymentRecord, reason: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(reason.trim().length >= 3) { "Please provide a rejection reason." }
        val payRef = db.collection("payments").document(payment.id)
        val auditRef = db.collection("admin_audit_logs").document()
        db.runTransaction { tx ->
            val snap = tx.get(payRef)
            check(snap.getString("status") == "Pending") { "Only Pending payments can be rejected." }
            tx.update(payRef, mapOf("status" to "Rejected", "rejectionReason" to reason.trim(), "verifiedBy" to admin.uid, "verifiedAt" to FieldValue.serverTimestamp()))
            tx.set(auditRef, auditMap(admin, "PAYMENT_REJECTED", "payments", payment.id, "Pending", "Rejected", reason.trim(), payment.utr))
        }.await()
        sendNotification(payment.userId, "Payment Rejected", "UTR ${payment.utr} was rejected: ${reason.trim()}", "payment")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun recordRefund(payment: PaymentRecord, reason: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(payment.status == "Approved") { "Only Approved payments can be refunded." }
        require(reason.trim().length >= 3) { "Enter refund reason." }
        val origRef = db.collection("payments").document(payment.id)
        val refundRef = db.collection("payments").document()
        val auditRef = db.collection("admin_audit_logs").document()
        val rewardRef = db.collection("referrals").document("referral_reward_${payment.id}")
        val reversalRef = db.collection("referrals").document("referral_reversal_${payment.id}")

        val rewardSnap = rewardRef.get().await()
        val referrerToReverse = if (rewardSnap.exists() && rewardSnap.getString("status") == "Credited") {
            rewardSnap.getString("referrerId").orEmpty()
        } else ""
        val reverseAmount = if (referrerToReverse.isNotBlank()) {
            (rewardSnap.get("commissionEarned") as? Number)?.toDouble() ?: 0.0
        } else 0.0

        db.runTransaction { tx ->
            val snap = tx.get(origRef)
            check(snap.getString("status") == "Approved") { "Payment is not in Approved state." }

            val referrerUserRef = if (referrerToReverse.isNotBlank()) db.collection("users").document(referrerToReverse) else null
            val referrerUserSnap = if (referrerUserRef != null) tx.get(referrerUserRef) else null

            tx.update(origRef, mapOf("status" to "Refunded", "refundReason" to reason.trim()))
            tx.set(
                refundRef,
                hashMapOf(
                    "userId" to payment.userId,
                    "planId" to payment.planId,
                    "planName" to "Refund: ${payment.planName}",
                    "amount" to payment.amount,
                    "utr" to "REF-${payment.utr}",
                    "status" to "Refunded",
                    "type" to "Refund",
                    "refundReason" to reason.trim(),
                    "referencePaymentId" to payment.id,
                    "verifiedBy" to admin.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "verifiedAt" to FieldValue.serverTimestamp()
                )
            )
            if (referrerToReverse.isNotBlank() && reverseAmount > 0.0 && referrerUserRef != null && referrerUserSnap != null) {
                val prevEarnings = (referrerUserSnap.get("referralEarnings") as? Number)?.toDouble() ?: 0.0
                tx.update(referrerUserRef, "referralEarnings", (prevEarnings - reverseAmount).coerceAtLeast(0.0))
                tx.update(rewardRef, "status", "Reversed")
                tx.set(
                    reversalRef,
                    hashMapOf(
                        "referrerId" to referrerToReverse,
                        "referrerType" to (rewardSnap.getString("referrerType") ?: "customer"),
                        "referredUserId" to payment.userId,
                        "referredUserName" to (rewardSnap.getString("referredUserName") ?: ""),
                        "paymentId" to payment.id,
                        "planId" to payment.planId,
                        "planName" to payment.planName,
                        "commissionEarned" to -reverseAmount,
                        "entryType" to "REVERSAL",
                        "reason" to "Refund reversal: ${reason.trim()}",
                        "status" to "Reversed",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            tx.set(auditRef, auditMap(admin, "PAYMENT_REFUNDED", "payments", payment.id, "Approved", "Refunded (${refundRef.id}, refReversed=₹$reverseAmount)", reason.trim(), payment.utr))
        }.await()
        sendNotification(payment.userId, "Payment Refunded", "₹${"%.0f".format(payment.amount)} refunded: ${reason.trim()}", "payment")
        if (referrerToReverse.isNotBlank() && reverseAmount > 0.0) {
            sendNotification(referrerToReverse, "Referral Reversal", "₹${"%.0f".format(reverseAmount)} referral reward reversed due to payment refund.", "referral")
        }
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun addManualPayment(userId: String, amount: Double, reference: String, note: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(userId.isNotBlank() && amount > 0 && reference.trim().length >= 3) { "Valid user, amount, and reference required." }
        val dup = !db.collection("payments").whereEqualTo("utr", reference.trim()).limit(1).get().await().isEmpty
        require(!dup) { "A payment record with this reference already exists." }
        val receipt = "BT-M-${System.currentTimeMillis().toString().takeLast(6)}"
        val ref = db.collection("payments").add(
            hashMapOf(
                "userId" to userId,
                "planName" to "Manual Collection",
                "amount" to amount,
                "utr" to reference.trim(),
                "status" to "Approved",
                "type" to "Manual",
                "receiptNumber" to receipt,
                "adminNote" to note.trim(),
                "verifiedBy" to admin.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "verifiedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "PAYMENT_MANUAL", "payments", ref.id, "", "user=$userId amt=$amount ref=${reference.trim()}", note.trim(), reference.trim())
    }.onFailure { if (it is CancellationException) throw it }

    // --- DELIVERIES (Audited Corrections, Zero Verification Log Deletion) ---
    suspend fun reassignOrCorrectDelivery(
        order: DeliveryOrder,
        newPartnerId: String,
        newPartnerName: String,
        newStatus: String,
        holidayApproved: Boolean,
        reason: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(reason.trim().length >= 3) { "Provide an audit reason for this delivery correction." }
        db.collection("delivery_orders").document(order.id).update(
            mapOf(
                "assignedPartnerId" to newPartnerId,
                "partnerName" to newPartnerName,
                "status" to newStatus,
                "holidayApproved" to holidayApproved
            )
        ).await()
        writeAudit(
            admin, "DELIVERY_CORRECTION", "delivery_orders", order.id,
            "partner=${order.assignedPartnerId}, status=${order.status}, holiday=${order.holidayApproved}",
            "partner=$newPartnerId, status=$newStatus, holiday=$holidayApproved",
            reason.trim()
        )
    }.onFailure { if (it is CancellationException) throw it }

    // --- MENU & ANNOUNCEMENTS ---
    suspend fun saveMenuItem(item: DailyMenuItem): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(item.dayLabel.trim().isNotBlank()) { "Day label is required." }
        val payload = hashMapOf<String, Any>(
            "dayLabel" to item.dayLabel.trim(),
            "planCategory" to item.planCategory.trim(),
            "lunchItems" to item.lunchItems.trim(),
            "dinnerItems" to item.dinnerItems.trim(),
            "description" to item.description.trim(),
            "shift" to item.shift,
            "dateString" to item.dateString.trim(),
            "imageUrl" to item.imageUrl.trim(),
            "isSpecial" to item.isSpecial,
            "isHolidayMenu" to item.isHolidayMenu,
            "published" to item.published,
            "sortOrder" to item.sortOrder
        )
        val id = if (item.id.isBlank()) {
            db.collection("menu").add(payload).await().id
        } else {
            db.collection("menu").document(item.id).set(payload).await()
            item.id
        }
        writeAudit(admin, "MENU_SAVE", "menu", id, "", "${item.dayLabel} (${item.planCategory}) published=${item.published}")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun publishAnnouncement(title: String, message: String, target: String = "ALL"): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(title.trim().isNotBlank() && message.trim().length >= 3) { "Title and message required." }
        val ref = db.collection("announcements").add(
            hashMapOf("title" to title.trim(), "message" to message.trim(), "published" to true, "createdAt" to FieldValue.serverTimestamp())
        ).await()
        sendNotification(target, title.trim(), message.trim(), "announcement")
        writeAudit(admin, "ANNOUNCEMENT_PUBLISHED", "announcements", ref.id, "", "$title -> $target")
    }.onFailure { if (it is CancellationException) throw it }

    // --- HOLIDAYS & LEAVE REQUESTS ---
    suspend fun resolveLeaveRequest(req: LeaveRequest, newStatus: String, remark: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("leave_requests").document(req.id).update(
            mapOf("status" to newStatus, "adminRemark" to remark.trim())
        ).await()
        if (newStatus == "Approved") {
            val orders = db.collection("delivery_orders")
                .whereEqualTo("customerId", req.userId)
                .whereEqualTo("dateString", req.startDate)
                .get()
                .await()
            for (doc in orders.documents) {
                val shift = doc.getString("shift").orEmpty()
                if (req.shift == "Both" || shift.equals(req.shift, true)) {
                    if (doc.getString("status") != "Completed") {
                        doc.reference.update("holidayApproved", true).await()
                    }
                }
            }
        }
        writeAudit(admin, "HOLIDAY_$newStatus", "leave_requests", req.id, req.status, newStatus, remark.trim())
        sendNotification(req.userId, "Holiday Request $newStatus", "${req.startDate} (${req.shift}) — ${remark.ifBlank { newStatus }}", "holiday")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun saveCommonHoliday(holiday: HolidayRecord): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(holiday.title.trim().isNotBlank() && holiday.dateString.trim().isNotBlank()) { "Title and date required." }
        val ref = db.collection("holidays").add(
            hashMapOf(
                "title" to holiday.title.trim(),
                "dateString" to holiday.dateString.trim(),
                "factoryId" to holiday.factoryId,
                "factoryName" to holiday.factoryName,
                "shift" to holiday.shift,
                "reason" to holiday.reason.trim(),
                "mealAdjustmentRule" to holiday.mealAdjustmentRule.trim(),
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "HOLIDAY_PUBLISHED", "holidays", ref.id, "", "${holiday.title} on ${holiday.dateString}")
        sendNotification("ALL", "Holiday Notice: ${holiday.title}", "${holiday.dateString} · ${holiday.reason}", "holiday")
    }.onFailure { if (it is CancellationException) throw it }

    // --- WALLET & REFERRALS ---
    suspend fun adjustCustomerWallet(userId: String, type: String, amount: Double, title: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(amount > 0 && title.trim().length >= 3) { "Positive amount and reason required." }
        val userRef = db.collection("users").document(userId)
        val txRef = db.collection("wallet_transactions").document()
        val auditRef = db.collection("admin_audit_logs").document()
        db.runTransaction { tx ->
            val snap = tx.get(userRef)
            val prev = (snap.get("walletBalance") as? Number)?.toDouble() ?: 0.0
            val next = if (type == "CREDIT") prev + amount else (prev - amount).coerceAtLeast(0.0)
            tx.update(userRef, "walletBalance", next)
            tx.set(
                txRef,
                hashMapOf(
                    "userId" to userId,
                    "type" to type,
                    "amount" to amount,
                    "title" to title.trim(),
                    "referenceId" to "ADM-${admin.uid.take(6)}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(auditRef, auditMap(admin, "WALLET_$type", "users", userId, "₹$prev", "₹$next", title.trim(), txRef.id))
        }.await()
        sendNotification(userId, "Wallet $type", "₹${"%.0f".format(amount)} — ${title.trim()}", "general")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun updateReferralStatus(refRecord: ReferralRecord, newStatus: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val updates = hashMapOf<String, Any>("status" to newStatus)
        if (newStatus.equals("Paid", ignoreCase = true)) {
            updates["paidAt"] = FieldValue.serverTimestamp()
        }
        db.collection("referrals").document(refRecord.id).update(updates).await()
        writeAudit(admin, "REFERRAL_$newStatus", "referrals", refRecord.id, refRecord.status, newStatus)
        if (newStatus.equals("Paid", ignoreCase = true)) {
            sendNotification(refRecord.referrerId, "Referral Payout Sent", "₹${"%.0f".format(refRecord.commissionEarned)} referral commission marked as Paid.", "referral")
        }
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun markReferralWithdrawalPaid(withdrawal: ReferralWithdrawal, utr: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val cleanUtr = utr.trim()
        require(cleanUtr.length >= 4) { "Kripya valid UTR / transaction reference number enter karein." }
        val ref = db.collection("referral_withdrawals").document(withdrawal.id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            check(snap.exists()) { "Withdrawal request not found." }
            val curr = snap.getString("status").orEmpty()
            check(curr == "Pending") { "Yeh withdrawal pehle hi process ho chuka hai ($curr)." }
            tx.update(
                ref,
                mapOf(
                    "status" to "Paid",
                    "utr" to cleanUtr,
                    "paidBy" to admin.uid,
                    "paidAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        writeAudit(
            admin,
            "REFERRAL_WITHDRAWAL_PAID",
            "referral_withdrawals",
            withdrawal.id,
            withdrawal.status,
            "Paid ₹${"%.0f".format(withdrawal.amount)} to ${withdrawal.upiId} (UTR: $cleanUtr)"
        )
        sendNotification(
            withdrawal.userId,
            "Referral Withdrawal Paid!",
            "₹${"%.0f".format(withdrawal.amount)} aapke UPI (${withdrawal.upiId}) par bhej diya gaya hai. UTR: $cleanUtr",
            "referral"
        )
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun rejectReferralWithdrawal(withdrawal: ReferralWithdrawal, reason: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(reason.trim().length >= 3) { "Rejection ka karan likhein." }
        db.collection("referral_withdrawals").document(withdrawal.id).update(
            mapOf(
                "status" to "Rejected",
                "rejectionReason" to reason.trim(),
                "paidBy" to admin.uid,
                "paidAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "REFERRAL_WITHDRAWAL_REJECTED", "referral_withdrawals", withdrawal.id, withdrawal.status, "Rejected: ${reason.trim()}")
        sendNotification(
            withdrawal.userId,
            "Withdrawal Rejected",
            "₹${"%.0f".format(withdrawal.amount)} withdrawal reject hua: ${reason.trim()}",
            "referral"
        )
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun saveReferralSettings(settings: ReferralSettings): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(settings.rate30Days >= 0 && settings.rate15Days >= 0 && settings.rate7Days >= 0 && settings.rate3Days >= 0 && settings.rate1Day >= 0) {
            "Commission rates cannot be negative."
        }
        db.collection("business_settings").document("referral_config").set(
            hashMapOf(
                "enabled" to settings.enabled,
                "rate30Days" to settings.rate30Days,
                "rate15Days" to settings.rate15Days,
                "rate7Days" to settings.rate7Days,
                "rate3Days" to settings.rate3Days,
                "rate1Day" to settings.rate1Day,
                "commissionPerRenewal" to settings.rate30Days,
                "partnerCommissionPerRenewal" to settings.rate30Days
            )
        ).await()
        db.collection("business_settings").document("app_config").set(
            hashMapOf("referralsEnabled" to settings.enabled),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        writeAudit(
            admin, "REFERRAL_SETTINGS_UPDATED", "business_settings", "referral_config", "",
            "enabled=${settings.enabled}, 30d=${settings.rate30Days}, 15d=${settings.rate15Days}, 7d=${settings.rate7Days}, 3d=${settings.rate3Days}, 1d=${settings.rate1Day}"
        )
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun savePaymentSettings(
        upiId: String,
        accountName: String,
        defaultQrUrl: String,
        paymentInstructions: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val cleanUpi = upiId.trim()
        val cleanName = accountName.trim().ifBlank { "Balaji Tiffin" }
        val cleanQr = defaultQrUrl.trim().takeIf {
            it.isBlank() || it.startsWith("https://", true) || it.startsWith("http://", true)
        } ?: throw IllegalArgumentException("QR URL must start with https:// (or leave blank for built-in default QR).")
        require(cleanUpi.contains("@") && cleanUpi.length >= 5) { "Enter a valid UPI ID (e.g. name@bank)." }
        db.collection("business_settings").document("app_config").set(
            hashMapOf(
                "upiId" to cleanUpi,
                "upiAccountName" to cleanName,
                "defaultQrUrl" to cleanQr,
                "paymentInstructions" to paymentInstructions.trim()
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        writeAudit(admin, "PAYMENT_SETTINGS_UPDATED", "business_settings", "app_config", "", "upi=$cleanUpi, name=$cleanName, qr=${cleanQr.ifBlank { "default" }}")
    }.onFailure { if (it is CancellationException) throw it }

    // --- REVIEWS & SUPPORT ---
    suspend fun createOfficialAdminReview(
        category: String,
        rating: Int,
        comment: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(rating in 1..5 && comment.trim().length >= 3) { "Valid rating (1-5) and comment required." }
        val ref = db.collection("reviews").add(
            hashMapOf(
                "userId" to admin.uid,
                "userName" to "Balaji Tiffin (Official)",
                "authorRole" to "super_admin",
                "isOfficialAdminReview" to true,
                "category" to category,
                "rating" to rating,
                "comment" to comment.trim(),
                "status" to "Approved",
                "adminReply" to "",
                "hidden" to false,
                "removed" to false,
                "removedReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "REVIEW_OFFICIAL_CREATE", "reviews", ref.id, "", "$category $rating★")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun moderateReview(review: FoodReview, status: String, hidden: Boolean, adminReply: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("reviews").document(review.id).update(
            mapOf("status" to status, "hidden" to hidden, "adminReply" to adminReply.trim(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(admin, "REVIEW_MODERATE", "reviews", review.id, "status=${review.status}, hidden=${review.hidden}", "status=$status, hidden=$hidden")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun removeReviewWithReason(review: FoodReview, reason: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(reason.trim().length >= 3) { "Enter removal reason for audit trail." }
        db.collection("reviews").document(review.id).update(
            mapOf(
                "status" to "Removed",
                "removed" to true,
                "hidden" to true,
                "removedReason" to reason.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "REVIEW_REMOVED", "reviews", review.id, "status=${review.status}", "Removed", reason.trim())
    }.onFailure { if (it is CancellationException) throw it }

    // --- MULTIPLE UPI ACCOUNTS (Public + Admin-Only Metadata Split) ---
    suspend fun saveUpiAccount(
        id: String,
        internalName: String,
        upiId: String,
        accountName: String,
        qrImageUrl: String,
        active: Boolean,
        sequence: Int
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(upiId.contains("@") && accountName.trim().length >= 2) { "Enter valid UPI ID and account name." }
        val publicData = hashMapOf<String, Any>(
            "upiId" to upiId.trim(),
            "accountName" to accountName.trim(),
            "qrImageUrl" to qrImageUrl.trim(),
            "active" to active,
            "sequence" to sequence.coerceAtLeast(1)
        )
        val docId = if (id.isBlank()) {
            publicData["createdAt"] = FieldValue.serverTimestamp()
            db.collection("upi_accounts").add(publicData).await().id
        } else {
            db.collection("upi_accounts").document(id).set(publicData, com.google.firebase.firestore.SetOptions.merge()).await()
            id
        }
        db.collection("upi_accounts_admin").document(docId).set(
            hashMapOf(
                "internalName" to internalName.trim().ifBlank { accountName.trim() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, if (id.isBlank()) "UPI_CREATE" else "UPI_UPDATE", "upi_accounts", docId, "", "upi=$upiId seq=$sequence active=$active")
    }.onFailure { if (it is CancellationException) throw it }

    // --- UNIVERSAL CODES (Cross-Factory Beneficiary Bookings) ---
    suspend fun saveUniversalCode(
        code: String,
        ownerUserId: String,
        ownerName: String,
        allowedFactoryIds: List<String>,
        maxUses: Int,
        expiryDays: Int,
        note: String
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val cleanCode = code.trim().uppercase()
        require(cleanCode.length >= 4) { "Universal code must be at least 4 characters." }
        val expiresAt = if (expiryDays > 0) System.currentTimeMillis() + expiryDays * 86_400_000L else 0L
        val ref = db.collection("universal_codes").add(
            hashMapOf(
                "code" to cleanCode,
                "ownerUserId" to ownerUserId.trim(),
                "ownerName" to ownerName.trim(),
                "allowedFactoryIds" to allowedFactoryIds.distinct(),
                "maxUses" to maxUses.coerceAtLeast(1),
                "usedCount" to 0,
                "active" to true,
                "revoked" to false,
                "expiresAtMillis" to expiresAt,
                "note" to note.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        writeAudit(admin, "UNIVERSAL_CODE_CREATE", "universal_codes", ref.id, "", "code=$cleanCode maxUses=$maxUses")
        if (ownerUserId.isNotBlank()) {
            sendNotification(ownerUserId, "Universal Code Approved", "Code $cleanCode is active for cross-factory meal bookings.", "beneficiary")
        }
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun updateUniversalCodeStatus(codeId: String, active: Boolean, revoked: Boolean): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("universal_codes").document(codeId).update(
            mapOf("active" to active, "revoked" to revoked)
        ).await()
        writeAudit(admin, "UNIVERSAL_CODE_STATUS", "universal_codes", codeId, "", "active=$active revoked=$revoked")
    }.onFailure { if (it is CancellationException) throw it }

    // --- ADMIN NOTIFICATION READ / MARK ALL READ ---
    suspend fun markNotificationRead(uid: String, notification: AppNotification): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        if (notification.id.isBlank()) return@runCatching
        if (notification.userId == admin.uid && !notification.isRead) {
            db.collection("notifications").document(notification.id).update("isRead", true).await()
        }
        db.collection("notification_reads").document("${uid}_${notification.id}").set(
            hashMapOf("userId" to uid, "notificationId" to notification.id, "readAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun markAllNotificationsRead(
        uid: String,
        notifications: List<AppNotification>,
        alreadyReadIds: Set<String>
    ): Result<Int> = runCatching {
        requireSuperAdmin()
        val targets = notifications.filter { it.id.isNotBlank() && !alreadyReadIds.contains(it.id) }
        if (targets.isEmpty()) return@runCatching 0
        val batch = db.batch()
        targets.take(450).forEach { n ->
            if (n.userId == uid && !n.isRead) {
                batch.update(db.collection("notifications").document(n.id), "isRead", true)
            }
            batch.set(
                db.collection("notification_reads").document("${uid}_${n.id}"),
                hashMapOf("userId" to uid, "notificationId" to n.id, "readAt" to FieldValue.serverTimestamp())
            )
        }
        batch.commit().await()
        targets.size
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun resolveSupportTicket(ticket: SupportTicket, status: String, reply: String): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        db.collection("support_tickets").document(ticket.id).update(
            mapOf("status" to status, "adminReply" to reply.trim(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(admin, "SUPPORT_$status", "support_tickets", ticket.id, ticket.status, "$status: $reply")
        sendNotification(ticket.userId, "Support Ticket $status", reply.ifBlank { "Your ticket status is now $status." }, "support")
    }.onFailure { if (it is CancellationException) throw it }

    // --- APP SETTINGS ---
    suspend fun saveAppConfig(config: CustomerFeatureConfig, referralRate: Double): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        require(referralRate >= 0.0) { "Referral rate cannot be negative." }
        db.collection("business_settings").document("app_config").set(
            hashMapOf(
                "appName" to config.appName.trim().ifBlank { "Balaji Tiffin" },
                "bannerText" to config.bannerText.trim(),
                "contactPhone" to config.contactPhone.trim(),
                "whatsappNumber" to config.whatsappNumber.trim(),
                "supportEmail" to config.supportEmail.trim(),
                "upiId" to config.upiId.trim(),
                "upiAccountName" to config.upiAccountName.trim(),
                "defaultQrUrl" to config.defaultQrUrl.trim(),
                "paymentInstructions" to config.paymentInstructions.trim(),
                "holidayRules" to config.holidayRules.trim(),
                "subscriptionRules" to config.subscriptionRules.trim(),
                "morningTiming" to config.morningTiming.trim(),
                "eveningTiming" to config.eveningTiming.trim(),
                "maxHolidayDaysPerMonth" to config.maxHolidayDaysPerMonth.coerceAtLeast(0),
                "referralsEnabled" to config.referralsEnabled,
                "walletEnabled" to config.walletEnabled,
                "holidaysEnabled" to config.holidaysEnabled,
                "reviewsEnabled" to config.reviewsEnabled,
                "notificationsEnabled" to config.notificationsEnabled
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        writeAudit(
            admin, "SETTINGS_UPDATED", "business_settings", "app_config", "",
            "upi=${config.upiId}, flags=[hol=${config.holidaysEnabled},ref=${config.referralsEnabled},wal=${config.walletEnabled},rev=${config.reviewsEnabled}]"
        )
    }.onFailure { if (it is CancellationException) throw it }

    // --- SMART DISPATCH CODE & BULK DISPATCH MANAGEMENT ---
    fun observeActiveDispatchCode(): Flow<DispatchCodeRecord?> = callbackFlow {
        val reg = db.collection("dispatch_codes").document("active")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "observeActiveDispatchCode failed: ${err.message}")
                    trySend(null)
                    return@addSnapshotListener
                }
                val rec = snap?.toObject(DispatchCodeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                trySend(rec)
            }
        awaitClose { reg.remove() }
    }

    fun observeDispatchBatches(): Flow<List<DispatchBatch>> =
        observeQuery("dispatch_batches") { it.collection("dispatch_batches") }

    fun observeKitchenReadyEntries(): Flow<List<KitchenProduction>> =
        observeQuery("kitchen_production") { it.collection("kitchen_production") }

    private fun friendlyDispatchError(t: Throwable): Throwable {
        val msg = t.message.orEmpty()
        return if (msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
            msg.contains("Missing or insufficient permissions", ignoreCase = true)
        ) {
            IllegalStateException("Firebase Firestore Rules deploy nahi hain! dispatch_codes permission denied — updated firestore.rules deploy karein.")
        } else t
    }

    suspend fun generateAndRotateDispatchCode(validityHours: Int = 12, forcedCode: String? = null): Result<String> = runCatching {
        val admin = requireSuperAdmin()
        val activeRef = db.collection("dispatch_codes").document("active")
        val existingSnap = try {
            activeRef.get().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw friendlyDispatchError(e)
        }
        val previousCode = existingSnap.getString("activeCode").orEmpty().trim().uppercase(Locale.US)
        val nextVersion = ((existingSnap.get("version") as? Number)?.toInt() ?: 0) + 1

        var newCode = forcedCode?.trim()?.uppercase(Locale.US).takeIf { !it.isNullOrBlank() }
            ?: com.example.util.DispatchUtils.generateSecureDispatchCode(8)
        if (forcedCode.isNullOrBlank() && newCode == previousCode) {
            newCode = com.example.util.DispatchUtils.generateSecureDispatchCode(8)
        }
        val expiresAt = System.currentTimeMillis() + (validityHours.coerceIn(1, 48) * 3_600_000L)

        val batch = db.batch()
        if (previousCode.isNotBlank()) {
            batch.set(
                db.collection("dispatch_code_slots").document(previousCode),
                hashMapOf("active" to false, "used" to true),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }
        batch.set(
            db.collection("dispatch_code_slots").document(newCode),
            hashMapOf(
                "active" to true,
                "used" to false,
                "expiresAtMillis" to expiresAt,
                "createdBy" to admin.uid,
                "usedByPartnerId" to "",
                "usedByPartnerName" to "",
                "batchId" to "",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            activeRef,
            hashMapOf(
                "activeCode" to newCode,
                "active" to true,
                "used" to false,
                "expiresAtMillis" to expiresAt,
                "createdBy" to admin.uid,
                "usedByPartnerId" to "",
                "usedByPartnerName" to "",
                "batchId" to "",
                "version" to nextVersion,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw friendlyDispatchError(e)
        }
        writeAudit(
            admin, "DISPATCH_CODE_GENERATED", "dispatch_codes", "active",
            com.example.util.DispatchUtils.maskDispatchCode(previousCode),
            com.example.util.DispatchUtils.maskDispatchCode(newCode),
            "Rotated one-time dispatch code v$nextVersion"
        )
        newCode
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun syncUsedSlotAndRotateIfConsumed(): Result<Boolean> = runCatching {
        requireSuperAdmin()
        val activeRef = db.collection("dispatch_codes").document("active")
        val snap = try {
            activeRef.get().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw friendlyDispatchError(e)
        }
        if (!snap.exists()) {
            generateAndRotateDispatchCode().getOrThrow()
            return@runCatching true
        }
        val code = snap.getString("activeCode").orEmpty().trim().uppercase(Locale.US)
        val isActive = snap.getBoolean("active") ?: false
        val isUsed = snap.getBoolean("used") ?: false
        val expires = (snap.get("expiresAtMillis") as? Number)?.toLong() ?: 0L
        if (code.isBlank() || !isActive || isUsed || (expires > 0L && expires <= System.currentTimeMillis())) {
            generateAndRotateDispatchCode().getOrThrow()
            return@runCatching true
        }
        val slotSnap = try {
            db.collection("dispatch_code_slots").document(code).get().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            throw friendlyDispatchError(e)
        }
        val slotUsed = slotSnap.getBoolean("used") ?: false
        val slotActive = slotSnap.getBoolean("active") ?: false
        if (!slotSnap.exists() || slotUsed || !slotActive) {
            generateAndRotateDispatchCode().getOrThrow()
            return@runCatching true
        }
        false
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun saveFactoryReadyQty(
        factoryId: String,
        dateString: String,
        session: String,
        readyQty: Int
    ): Result<Unit> = runCatching {
        val admin = requireSuperAdmin()
        val cleanQty = readyQty.coerceAtLeast(0)
        val docId = "${dateString}_${session.lowercase(Locale.US)}_$factoryId"
        db.collection("kitchen_production").document(docId).set(
            hashMapOf(
                "dateString" to dateString,
                "morningCount" to if (session.equals("Morning", true)) cleanQty else 0,
                "eveningCount" to if (session.equals("Evening", true)) cleanQty else 0,
                "bothCount" to 0,
                "totalMeals" to cleanQty
            )
        ).await()
        writeAudit(admin, "FACTORY_READY_QTY_UPDATED", "kitchen_production", docId, "", "ready=$cleanQty")
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun notifyCustomersForFactoryBatch(
        factoryId: String,
        factoryName: String,
        session: String,
        stageLabel: String,
        batchCode: String
    ): Result<Int> = runCatching {
        val admin = requireSuperAdmin()
        val usersSnap = db.collection("users").whereEqualTo("factoryId", factoryId).get().await()
        val targets = usersSnap.documents.filter { it.getString("role") != "delivery_partner" && it.getString("role") != "super_admin" }
        val batch = db.batch()
        val msg = when (stageLabel) {
            "DELIVERED" -> "$factoryName collection point par $session tiffin pahunch chuke hain (Batch $batchCode). Note: yeh vyaktigat customer collection nahi hai."
            "OUT_FOR_DELIVERY" -> "$factoryName ke liye $session tiffin dispatch ho chuke hain (Batch $batchCode)."
            else -> "$factoryName ke $session tiffin kitchen mein taiyar ho rahe hain."
        }
        val title = when (stageLabel) {
            "DELIVERED" -> "Delivered at Factory"
            "OUT_FOR_DELIVERY" -> "Dispatched"
            else -> "Meal Prepared"
        }
        targets.take(400).forEach { doc ->
            val ref = db.collection("notifications").document()
            batch.set(
                ref,
                hashMapOf(
                    "userId" to doc.id,
                    "title" to title,
                    "body" to msg,
                    "type" to "delivery",
                    "dedupeKey" to "${batchCode}_$stageLabel",
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (targets.isNotEmpty()) batch.commit().await()
        writeAudit(admin, "BATCH_STAGE_NOTIFICATION", "dispatch_batches", batchCode, "", "$stageLabel to ${targets.size} customers at $factoryName")
        targets.size
    }.onFailure { if (it is CancellationException) throw it }

    companion object {
        private const val TAG = "AdminRepository"

        fun todayDateString(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun addDaysToToday(days: Int): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, days)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }

        fun addDaysToDate(dateStr: String, days: Int): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            runCatching { fmt.parse(dateStr) }.getOrNull()?.let { cal.time = it }
            cal.add(Calendar.DAY_OF_YEAR, days)
            return fmt.format(cal.time)
        }

        fun buildPaymentsCsv(payments: List<PaymentRecord>): String = buildString {
            appendLine("ID,UserID,Plan,Amount,UTR,Type,Status,Receipt")
            payments.forEach {
                appendLine("${it.id},${it.userId},\"${it.planName}\",${it.amount},${it.utr},${it.type},${it.status},${it.receiptNumber}")
            }
        }

        fun buildOrdersCsv(orders: List<DeliveryOrder>): String = buildString {
            appendLine("ID,Date,Shift,Customer,Factory,Gate,Partner,Status")
            orders.forEach {
                appendLine("${it.id},${it.dateString},${it.shift},\"${it.customerName}\",\"${it.factory}\",\"${it.gate}\",\"${it.partnerName}\",${it.status}")
            }
        }
    }
}
