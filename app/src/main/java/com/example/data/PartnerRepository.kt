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
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PartnerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(Repository.getFirestore(context))

    private fun requireUserId(expectedUid: String): String {
        val authUid = Firebase.auth.currentUser?.uid
        check(!authUid.isNullOrBlank()) { "Please sign in to continue." }
        check(authUid == expectedUid) { "Account session mismatch. Please sign in again." }
        return authUid
    }

    private inline fun <reified T> observeQuery(
        tag: String,
        crossinline buildQuery: (FirebaseFirestore) -> Query
    ): Flow<List<T>> = callbackFlow {
        val registration = buildQuery(db).addSnapshotListener { snapshot: QuerySnapshot?, error ->
            if (error != null) {
                Log.w(TAG, "Query failed for $tag: ${error.message}")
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

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val registration = db.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "User profile listener error: ${error.message}")
                    return@addSnapshotListener
                }
                val profile = snapshot?.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(profile)
            }
        awaitClose { registration.remove() }
    }

    fun observePartnerProfile(uid: String): Flow<DeliveryPartnerProfile?> = callbackFlow {
        val registration = db.collection("delivery_partners").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Partner profile listener error: ${error.message}")
                    trySend(null)
                    return@addSnapshotListener
                }
                val profile = snapshot?.toObject(
                    DeliveryPartnerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                trySend(profile)
            }
        awaitClose { registration.remove() }
    }

    fun observeFeatureConfig(): Flow<CustomerFeatureConfig> = callbackFlow {
        val registration = db.collection("business_settings").document("app_config")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(CustomerFeatureConfig())
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(CustomerFeatureConfig::class.java) ?: CustomerFeatureConfig())
            }
        awaitClose { registration.remove() }
    }

    fun observeReferralRate(): Flow<Double> = callbackFlow {
        val registration = db.collection("business_settings").document("referral_config")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(8.0)
                    return@addSnapshotListener
                }
                val rate = (snapshot?.get("commissionPerRenewal") as? Number)?.toDouble() ?: 8.0
                trySend(rate)
            }
        awaitClose { registration.remove() }
    }

    fun observeAssignedOrders(uid: String): Flow<List<DeliveryOrder>> =
        observeQuery("delivery_orders") { firestore ->
            firestore.collection("delivery_orders").whereEqualTo("assignedPartnerId", uid)
        }

    fun observeVerificationLogs(uid: String): Flow<List<VerificationLog>> =
        observeQuery("delivery_verification_logs") { firestore ->
            firestore.collection("delivery_verification_logs").whereEqualTo("partnerId", uid)
        }

    fun observeFactoryRequests(uid: String): Flow<List<FactoryRequest>> =
        observeQuery("factory_requests") { firestore ->
            firestore.collection("factory_requests").whereEqualTo("partnerId", uid)
        }

    fun observeEarnings(uid: String): Flow<List<PartnerEarningRecord>> =
        observeQuery("partner_earnings") { firestore ->
            firestore.collection("partner_earnings").whereEqualTo("partnerId", uid)
        }

    fun observePayouts(uid: String): Flow<List<PartnerPayoutRecord>> =
        observeQuery("partner_payouts") { firestore ->
            firestore.collection("partner_payouts").whereEqualTo("partnerId", uid)
        }

    fun observeReferrals(uid: String): Flow<List<ReferralRecord>> =
        observeQuery("referrals") { firestore ->
            firestore.collection("referrals").whereEqualTo("referrerId", uid)
        }

    fun observeSupportTickets(uid: String): Flow<List<SupportTicket>> =
        observeQuery("support_tickets") { firestore ->
            firestore.collection("support_tickets").whereEqualTo("userId", uid)
        }

    fun observeAnnouncements(): Flow<List<Announcement>> =
        observeQuery("announcements") { firestore ->
            firestore.collection("announcements").whereEqualTo("published", true)
        }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        observeQuery("notifications") { firestore ->
            firestore.collection("notifications")
                .whereIn("userId", listOf(uid, "ALL", "PARTNERS"))
        }

    fun observeNotificationReads(uid: String): Flow<List<NotificationReadReceipt>> =
        observeQuery("notification_reads") { firestore ->
            firestore.collection("notification_reads").whereEqualTo("userId", uid)
        }

    fun observeFactories(): Flow<List<Factory>> =
        observeQuery("factories") { firestore ->
            firestore.collection("factories").whereEqualTo("active", true)
        }

    fun observeFactoryOrders(factoryIds: List<String>): Flow<List<DeliveryOrder>> {
        val cleanIds = factoryIds.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanIds.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return observeQuery("delivery_orders_factory") { firestore ->
            firestore.collection("delivery_orders").whereIn("factoryId", cleanIds)
        }
    }

    data class BeneficiaryLineItem(
        val label: String,
        val quantity: Int
    )

    data class RapidVerifyOutcome(
        val totalQuantity: Int,
        val items: List<BeneficiaryLineItem>,
        val shift: String,
        val factoryName: String,
        val message: String
    )

    private class VerificationRejectedException(
        val reason: String,
        val customerId: String = "",
        val factoryId: String = "",
        val dateString: String = "",
        val shift: String = ""
    ) : Exception(reason)

    suspend fun verifyAndCompleteDelivery(
        partnerId: String,
        orderId: String,
        inputCode: String,
        expectedShift: String? = null
    ): Result<String> {
        return try {
            val verifiedUid = requireUserId(partnerId)
            val cleanInput = inputCode.trim()
            if (cleanInput.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter the customer's daily delivery code or QR token."))
            }

            val today = todayDateString()
            val partnerRef = db.collection("delivery_partners").document(verifiedUid)
            val orderRef = db.collection("delivery_orders").document(orderId)
            val logRef = db.collection("delivery_verification_logs").document()

            val successMessage = db.runTransaction { transaction ->
                val partnerSnap = transaction.get(partnerRef)
                val orderSnap = transaction.get(orderRef)

                if (partnerSnap.exists()) {
                    val partnerStatus = partnerSnap.getString("status").orEmpty()
                    if (!partnerStatus.equals("Active", ignoreCase = true)) {
                        throw VerificationRejectedException(
                            reason = "Your Delivery Partner account is currently $partnerStatus. Delivery operations are blocked."
                        )
                    }
                    val assignedFactoryId = partnerSnap.getString("assignedFactoryId").orEmpty()
                    val orderFactoryId = orderSnap.getString("factoryId").orEmpty()
                    if (orderSnap.exists() && assignedFactoryId.isNotBlank() && orderFactoryId.isNotBlank() && assignedFactoryId != orderFactoryId) {
                        throw VerificationRejectedException(
                            reason = "Order does not belong to your assigned factory.",
                            customerId = orderSnap.getString("customerId").orEmpty(),
                            factoryId = orderFactoryId,
                            dateString = orderSnap.getString("dateString").orEmpty(),
                            shift = orderSnap.getString("shift").orEmpty()
                        )
                    }
                }

                if (!orderSnap.exists()) {
                    throw VerificationRejectedException(reason = "Delivery order record was not found.")
                }

                val customerId = orderSnap.getString("customerId").orEmpty()
                val factoryId = orderSnap.getString("factoryId").orEmpty()
                val orderShift = orderSnap.getString("shift").orEmpty()
                val orderDate = orderSnap.getString("dateString").orEmpty()
                val assignedPartner = orderSnap.getString("assignedPartnerId").orEmpty()
                val status = orderSnap.getString("status").orEmpty()
                val subActive = orderSnap.getBoolean("subscriptionActive") ?: true
                val holidayApproved = orderSnap.getBoolean("holidayApproved") ?: false
                val codeExpired = orderSnap.getBoolean("codeExpired") ?: false
                val storedCode = orderSnap.getString("verificationCode").orEmpty().trim()

                fun reject(msg: String): Nothing = throw VerificationRejectedException(
                    reason = msg,
                    customerId = customerId,
                    factoryId = factoryId,
                    dateString = orderDate,
                    shift = orderShift
                )

                if (assignedPartner != verifiedUid) {
                    reject("This order is not assigned to your account.")
                }
                if (!expectedShift.isNullOrBlank() && !orderShift.equals(expectedShift, ignoreCase = true)) {
                    reject("Shift mismatch: this is a $orderShift delivery, not $expectedShift.")
                }
                if (orderDate.isNotBlank() && orderDate != today) {
                    reject("This delivery code is for $orderDate, not today ($today).")
                }
                if (status.equals("Completed", ignoreCase = true)) {
                    reject("This delivery has already been completed.")
                }
                if (!subActive) {
                    reject("Customer subscription is inactive. Delivery cannot be verified.")
                }
                if (holidayApproved) {
                    reject("Customer has an approved holiday for this shift.")
                }
                if (codeExpired) {
                    reject("Verification code has expired. Contact Admin.")
                }
                if (storedCode.isEmpty()) {
                    reject("No verification code is configured for this order yet.")
                }
                if (cleanInput != storedCode) {
                    reject("Invalid delivery code / QR token. Please re-check with the customer.")
                }

                transaction.update(
                    orderRef,
                    mapOf(
                        "status" to "Completed",
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.set(
                    logRef,
                    hashMapOf(
                        "partnerId" to verifiedUid,
                        "customerId" to customerId,
                        "factoryId" to factoryId,
                        "deliveryOrderId" to orderId,
                        "dateString" to orderDate.ifBlank { today },
                        "shift" to orderShift,
                        "result" to "SUCCESS",
                        "failureReason" to "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "Delivery verified & completed for ${orderSnap.getString("customerName").orEmpty().ifBlank { "customer" }}."
            }.await()

            Result.success(successMessage)
        } catch (rejected: VerificationRejectedException) {
            recordFailedVerificationLog(
                partnerId = partnerId,
                orderId = orderId,
                rejected = rejected
            )
            Result.failure(IllegalStateException(rejected.reason))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Verification transaction failed: ${e.message}")
            Result.failure(IllegalStateException(e.message ?: "Verification failed. Please check your connection and try again."))
        }
    }

    private suspend fun recordFailedVerificationLog(
        partnerId: String,
        orderId: String,
        rejected: VerificationRejectedException
    ) {
        try {
            val authUid = Firebase.auth.currentUser?.uid ?: return
            if (authUid != partnerId) return
            db.collection("delivery_verification_logs").add(
                hashMapOf(
                    "partnerId" to authUid,
                    "customerId" to rejected.customerId,
                    "factoryId" to rejected.factoryId,
                    "deliveryOrderId" to orderId,
                    "dateString" to rejected.dateString.ifBlank { todayDateString() },
                    "shift" to rejected.shift,
                    "result" to "FAILED",
                    "failureReason" to rejected.reason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to record audit log: ${e.message}")
        }
    }

    suspend fun submitFactoryRequest(
        partnerId: String,
        partnerName: String,
        factoryId: String,
        factoryName: String,
        requestType: String,
        requestedQty: Int,
        description: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(partnerId)
        val cleanDesc = description.trim()
        require(cleanDesc.length >= 4) { "Please describe the request (at least 4 characters)." }
        require(requestedQty >= 0) { "Requested quantity cannot be negative." }

        val payload = hashMapOf<String, Any>(
            "partnerId" to verifiedUid,
            "partnerName" to partnerName.trim(),
            "factoryId" to factoryId.trim(),
            "factoryName" to factoryName.trim(),
            "requestType" to requestType,
            "requestedQty" to requestedQty,
            "description" to cleanDesc,
            "status" to "Pending",
            "adminResponse" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("factory_requests").add(payload).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun submitSupportTicket(
        uid: String,
        category: String,
        description: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val desc = description.trim()
        require(desc.length >= 4) { "Please describe your issue (at least 4 characters)." }
        db.collection("support_tickets").add(
            hashMapOf(
                "userId" to verifiedUid,
                "category" to category,
                "description" to desc,
                "status" to "Pending",
                "adminReply" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun updatePartnerProfile(
        uid: String,
        name: String,
        phone: String,
        photoUrl: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanName = name.trim()
        require(cleanName.length >= 2) { "Please enter your full name." }

        // Always update permitted fields in users/{uid}
        db.collection("users").document(verifiedUid).update(
            hashMapOf<String, Any>(
                "displayName" to cleanName,
                "phone" to phone.trim(),
                "photoUrl" to photoUrl.trim()
            )
        ).await()

        // Update permitted fields in delivery_partners/{uid} if Admin created the record
        val partnerRef = db.collection("delivery_partners").document(verifiedUid)
        val partnerSnap = partnerRef.get().await()
        if (partnerSnap.exists()) {
            partnerRef.update(
                hashMapOf<String, Any>(
                    "name" to cleanName,
                    "phone" to phone.trim(),
                    "photoUrl" to photoUrl.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun updateShiftPin(
        uid: String,
        newPin: String,
        pinEnabledByAdmin: Boolean
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        require(pinEnabledByAdmin) { "Shift PIN setup is not enabled by Admin for your account." }
        val cleanPin = newPin.trim()
        require(cleanPin.length in 4..6 && cleanPin.all { it.isDigit() }) {
            "Shift PIN must be 4 to 6 numeric digits."
        }
        val hashed = sha256Hex("$verifiedUid:$cleanPin")
        val partnerRef = db.collection("delivery_partners").document(verifiedUid)
        val snap = partnerRef.get().await()
        require(snap.exists()) { "Partner record not initialized by Admin yet." }
        partnerRef.update(
            hashMapOf<String, Any>(
                "shiftPinHash" to hashed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    /**
     * Rapid QR / Token verification supporting single order OR shared groupCode multi-beneficiary batch.
     * Atomically verifies every eligible matching order for the selected factory & shift.
     */
    suspend fun verifyRapidCodeOrBatch(
        partnerId: String,
        partnerName: String,
        selectedFactoryId: String,
        selectedShift: String,
        inputCode: String
    ): Result<RapidVerifyOutcome> {
        val cleanInput = inputCode.trim()
        if (cleanInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("QR token ya delivery code enter/scan karein."))
        }
        if (selectedFactoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Pehle assigned factory select karein."))
        }
        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
        if (!com.example.util.TimeAndUpiUtils.isShiftQrOpen(selectedShift)) {
            val openMsg = com.example.util.TimeAndUpiUtils.shiftAvailabilityLabel(selectedShift)
            return Result.failure(IllegalStateException("Abhi $selectedShift shift verification window open nahi hai ($openMsg)."))
        }

        return try {
            val verifiedUid = requireUserId(partnerId)
            val byGroup = db.collection("delivery_orders")
                .whereEqualTo("factoryId", selectedFactoryId)
                .whereEqualTo("groupCode", cleanInput)
                .get().await().documents
            val matchedDocs = if (byGroup.isNotEmpty()) {
                byGroup
            } else {
                db.collection("delivery_orders")
                    .whereEqualTo("factoryId", selectedFactoryId)
                    .whereEqualTo("verificationCode", cleanInput)
                    .get().await().documents
            }

            if (matchedDocs.isEmpty()) {
                val rej = VerificationRejectedException(
                    reason = "Code '$cleanInput' is factory me match nahi hua.",
                    factoryId = selectedFactoryId,
                    dateString = today,
                    shift = selectedShift
                )
                recordFailedVerificationLog(verifiedUid, "", rej)
                return Result.failure(IllegalStateException(rej.reason))
            }

            val partnerRef = db.collection("delivery_partners").document(verifiedUid)
            val logRef = db.collection("delivery_verification_logs").document()

            val outcome = db.runTransaction { tx ->
                val partnerSnap = tx.get(partnerRef)
                if (partnerSnap.exists()) {
                    val status = partnerSnap.getString("status").orEmpty()
                    if (!status.equals("Active", ignoreCase = true)) {
                        throw VerificationRejectedException("Partner account status is $status. Verification blocked.")
                    }
                    val primaryFactory = partnerSnap.getString("assignedFactoryId").orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val multiFactories = (partnerSnap.get("assignedFactoryIds") as? List<String>).orEmpty()
                    val allowed = (primaryFactory == selectedFactoryId) || multiFactories.contains(selectedFactoryId)
                    if (!allowed) {
                        throw VerificationRejectedException("Aap is factory ke liye assigned nahi hain.", factoryId = selectedFactoryId, dateString = today, shift = selectedShift)
                    }
                }

                val orderSnaps = matchedDocs.map { tx.get(it.reference) }
                val lineItems = mutableListOf<BeneficiaryLineItem>()
                var totalQty = 0
                var factoryName = ""
                var firstCustomerId = ""
                var firstOrderId = ""

                orderSnaps.forEach { snap ->
                    if (!snap.exists()) throw VerificationRejectedException("Order missing during scan.")
                    val orderShift = snap.getString("shift").orEmpty()
                    val orderDate = snap.getString("dateString").orEmpty()
                    val orderStatus = snap.getString("status").orEmpty()
                    val subActive = snap.getBoolean("subscriptionActive") ?: true
                    val holiday = snap.getBoolean("holidayApproved") ?: false
                    val expired = snap.getBoolean("codeExpired") ?: false
                    val orderFactory = snap.getString("factoryId").orEmpty()

                    if (orderFactory != selectedFactoryId) {
                        throw VerificationRejectedException("Wrong factory order blocked.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (!orderShift.equals(selectedShift, ignoreCase = true)) {
                        throw VerificationRejectedException("Shift mismatch: yeh $orderShift order hai, $selectedShift nahi.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (orderDate.isNotBlank() && orderDate != today) {
                        throw VerificationRejectedException("Expired date code ($orderDate != $today IST).", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (orderStatus.equals("Completed", ignoreCase = true)) {
                        throw VerificationRejectedException("Duplicate scan blocked: delivery already completed.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (!subActive) {
                        throw VerificationRejectedException("Subscription inactive. Delivery blocked.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (holiday) {
                        throw VerificationRejectedException("Approved holiday order blocked.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }
                    if (expired) {
                        throw VerificationRejectedException("Verification code expired.", factoryId = orderFactory, dateString = orderDate, shift = orderShift)
                    }

                    val qty = ((snap.get("quantity") as? Number)?.toInt() ?: 1).coerceAtLeast(1)
                    val person = snap.getString("beneficiaryName").orEmpty().ifBlank {
                        snap.getString("customerName").orEmpty().ifBlank { "Customer" }
                    }
                    lineItems.add(BeneficiaryLineItem(label = person, quantity = qty))
                    totalQty += qty
                    if (factoryName.isBlank()) factoryName = snap.getString("factory").orEmpty()
                    if (firstCustomerId.isBlank()) firstCustomerId = snap.getString("customerId").orEmpty()
                    if (firstOrderId.isBlank()) firstOrderId = snap.id

                    tx.update(
                        snap.reference,
                        mapOf(
                            "status" to "Completed",
                            "assignedPartnerId" to verifiedUid,
                            "partnerName" to partnerName.ifBlank { snap.getString("partnerName").orEmpty() },
                            "completedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    logRef,
                    hashMapOf(
                        "partnerId" to verifiedUid,
                        "customerId" to firstCustomerId,
                        "factoryId" to selectedFactoryId,
                        "deliveryOrderId" to firstOrderId,
                        "groupCode" to cleanInput,
                        "verifiedQuantity" to totalQty,
                        "dateString" to today,
                        "shift" to selectedShift,
                        "result" to "SUCCESS",
                        "failureReason" to "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val summary = lineItems.joinToString(", ") { "${it.label} – ${it.quantity}" }
                RapidVerifyOutcome(
                    totalQuantity = totalQty,
                    items = lineItems,
                    shift = selectedShift,
                    factoryName = factoryName,
                    message = "Verified! $summary (Total – $totalQty)"
                )
            }.await()

            Result.success(outcome)
        } catch (rejected: VerificationRejectedException) {
            recordFailedVerificationLog(partnerId, "", rejected)
            Result.failure(IllegalStateException(rejected.reason))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Rapid verify failed: ${e.message}")
            Result.failure(IllegalStateException(e.message ?: "Verification failed."))
        }
    }

    suspend fun submitFactoryAddRequest(
        partnerId: String,
        partnerName: String,
        factoryName: String,
        address: String,
        city: String,
        pinCode: String,
        contactPhone: String,
        latitude: Double,
        longitude: Double,
        existingFactories: List<Factory>
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(partnerId)
        val cleanName = factoryName.trim()
        val cleanAddr = address.trim()
        require(cleanName.length >= 2) { "Factory name daalein." }
        require(cleanAddr.length >= 4) { "Factory address daalein." }

        val normNew = com.example.util.TimeAndUpiUtils.normalizeAddressKey(cleanAddr, city, pinCode)
        val dup = existingFactories.firstOrNull { f ->
            val normExisting = com.example.util.TimeAndUpiUtils.normalizeAddressKey(f.address, f.city, f.pinCode)
            f.name.trim().equals(cleanName, ignoreCase = true) ||
                (normNew.isNotBlank() && normExisting == normNew) ||
                com.example.util.TimeAndUpiUtils.distanceMeters(latitude, longitude, f.latitude, f.longitude) < 100.0
        }
        require(dup == null) { "Yeh factory pehle se maujood hai: ${dup?.name}" }

        db.collection("factory_requests").add(
            hashMapOf(
                "requesterId" to verifiedUid,
                "requesterRole" to "delivery_partner",
                "partnerId" to verifiedUid,
                "partnerName" to partnerName.trim(),
                "factoryId" to "",
                "factoryName" to cleanName,
                "address" to cleanAddr,
                "city" to city.trim().ifBlank { "Jaipur" },
                "pinCode" to pinCode.trim().ifBlank { "303007" },
                "contactPhone" to contactPhone.trim(),
                "latitude" to latitude,
                "longitude" to longitude,
                "requestType" to "Add Factory",
                "requestedQty" to 0,
                "description" to "Partner factory add request: $cleanName, $cleanAddr",
                "status" to "Pending",
                "adminResponse" to "",
                "rejectionReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun markNotificationRead(uid: String, notification: AppNotification): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        if (notification.id.isBlank()) return@runCatching
        if (notification.userId == verifiedUid && !notification.isRead) {
            db.collection("notifications").document(notification.id)
                .update("isRead", true)
                .await()
        }
        db.collection("notification_reads").document("${verifiedUid}_${notification.id}")
            .set(
                hashMapOf(
                    "userId" to verifiedUid,
                    "notificationId" to notification.id,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun markAllNotificationsRead(
        uid: String,
        notifications: List<AppNotification>,
        alreadyReadIds: Set<String>
    ): Result<Int> = runCatching {
        val verifiedUid = requireUserId(uid)
        val targets = notifications.filter { n ->
            n.id.isNotBlank() && !alreadyReadIds.contains(n.id) &&
                !(n.userId == verifiedUid && n.isRead)
        }
        if (targets.isEmpty()) return@runCatching 0
        val batch = db.batch()
        targets.take(450).forEach { n ->
            if (n.userId == verifiedUid && !n.isRead) {
                batch.update(db.collection("notifications").document(n.id), "isRead", true)
            }
            batch.set(
                db.collection("notification_reads").document("${verifiedUid}_${n.id}"),
                hashMapOf(
                    "userId" to verifiedUid,
                    "notificationId" to n.id,
                    "readAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        targets.size
    }.onFailure { if (it is CancellationException) throw it }

    companion object {
        private const val TAG = "PartnerRepository"

        fun todayDateString(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun sha256Hex(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
