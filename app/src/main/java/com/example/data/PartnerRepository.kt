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

class PartnerRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context? = null
) {

    constructor(context: Context) : this(Repository.getFirestore(context), context.applicationContext)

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

    fun observeReferralWithdrawals(uid: String): Flow<List<ReferralWithdrawal>> =
        observeQuery("referral_withdrawals") { firestore ->
            firestore.collection("referral_withdrawals").whereEqualTo("userId", uid)
        }

    suspend fun publishPartnerReferralCode(uid: String, code: String, name: String) {
        val cleanCode = code.trim().uppercase()
        if (uid.isBlank() || cleanCode.length < 4) return
        runCatching {
            db.collection("referral_codes").document(cleanCode).set(
                hashMapOf(
                    "referrerId" to uid,
                    "referrerRole" to "delivery_partner",
                    "referrerName" to name.ifBlank { "Delivery Partner" },
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        }
    }

    suspend fun submitReferralWithdrawal(
        uid: String,
        userName: String,
        userPhone: String,
        upiId: String,
        amount: Double,
        availableBalance: Double
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanUpi = upiId.trim()
        require(cleanUpi.length >= 5 && cleanUpi.contains("@")) {
            "Sahi UPI ID enter karein (e.g., name@upi)."
        }
        require(amount >= 50.0) { "Minimum withdrawal ₹50 hai." }
        require(amount <= availableBalance + 0.01) {
            "Aapka available balance ₹${"%.0f".format(availableBalance)} hai. Isse zyada withdrawal nahi ho sakta."
        }
        db.collection("referral_withdrawals").add(
            hashMapOf(
                "userId" to verifiedUid,
                "userRole" to "delivery_partner",
                "userName" to userName.trim().ifBlank { "Delivery Partner" },
                "userPhone" to userPhone.trim(),
                "upiId" to cleanUpi,
                "amount" to amount,
                "status" to "Pending",
                "utr" to "",
                "rejectionReason" to "",
                "paidBy" to "",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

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
        expectedShift: String? = null,
        orderHint: DeliveryOrder? = null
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
                    val offlineOk = appContext != null &&
                        com.example.util.OfflineCodeVerifier.matchesCustomerCode(cleanInput, customerId, orderDate.ifBlank { today }, orderShift)
                    if (!offlineOk) {
                        reject("No verification code is configured for this order yet.")
                    }
                } else if (cleanInput != storedCode) {
                    val offlineOk = appContext != null &&
                        com.example.util.OfflineCodeVerifier.matchesCustomerCode(cleanInput, customerId, orderDate.ifBlank { today }, orderShift)
                    if (!offlineOk) {
                        reject("Invalid delivery code / QR token. Please re-check with the customer.")
                    }
                }
                if (appContext != null) {
                    val usedKey = "ORD:${orderId}:${orderDate.ifBlank { today }}:$orderShift"
                    if (com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(appContext, usedKey)) {
                        reject("This delivery code has already been verified on this device.")
                    }
                    com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(appContext, usedKey)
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
            val ctx = appContext
            val cleanInput = inputCode.trim()
            val today = todayDateString()
            if (ctx != null && cleanInput.isNotEmpty()) {
                val hint = orderHint
                val hintDate = hint?.dateString?.ifBlank { today } ?: today
                val hintShift = hint?.shift?.ifBlank { expectedShift.orEmpty() } ?: expectedShift.orEmpty()
                val matchesHintOrder = hint != null && hint.customerId.isNotBlank() &&
                    hint.subscriptionActive && !hint.holidayApproved && !hint.codeExpired &&
                    (cleanInput.equals(hint.verificationCode.trim(), ignoreCase = true) ||
                        com.example.util.OfflineCodeVerifier.matchesCustomerCode(cleanInput, hint.customerId, hintDate, hintShift))
                val (tokenOk, tokenShift, tokenInfo) = com.example.util.OfflineCodeVerifier.verifyStandaloneCustomerToken(
                    rawInput = cleanInput,
                    dateIst = today,
                    expectedShift = null
                )
                val (shift4Ok, shift4Label, _) = com.example.util.OfflineCodeVerifier.verifyDailyShiftCode4(
                    rawInput = cleanInput,
                    dateIst = today,
                    expectedShift = com.example.util.TimeAndUpiUtils.currentAmPmShift()
                )
                if (matchesHintOrder || tokenOk || shift4Ok) {
                    val usedKey = when {
                        matchesHintOrder && hint != null -> "ORD:${hint.id}:$hintDate:$hintShift"
                        tokenOk -> "QR:${cleanInput.uppercase(Locale.US)}:$today"
                        else -> "" // Allow reusing 4-digit shift code across multiple customers
                    }
                    if (usedKey.isNotBlank() && com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(ctx, usedKey)) {
                        return Result.failure(IllegalStateException("This delivery code has already been verified on this device."))
                    }
                    if (usedKey.isNotBlank()) {
                        com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(ctx, usedKey)
                    }
                    val label = hint?.customerName?.ifBlank { "Customer" } ?: if (shift4Ok) "Customer ($shift4Label)" else "Customer #$tokenInfo"
                    val shiftLabel = if (shift4Ok) shift4Label else hintShift.ifBlank { tokenShift }
                    return Result.success("Verified & delivered for $label ($shiftLabel · Code $cleanInput).")
                }
            }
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
        inputCode: String,
        candidateOrders: List<DeliveryOrder> = emptyList()
    ): Result<RapidVerifyOutcome> {
        val cleanInput = inputCode.trim()
        if (cleanInput.isEmpty()) {
            return Result.failure(IllegalArgumentException("QR token ya delivery code enter/scan karein."))
        }
        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
        val isStandaloneTokenFormat = cleanInput.uppercase(Locale.US).startsWith("BT-")
        val effectiveFactoryId = selectedFactoryId.ifBlank { "GENERAL" }

        // Fast-path: Verify self-contained signed Customer QR/Manual token (BT-M/E-TAG4-SIG6)
        // Works seamlessly offline, across devices, even if no factory assigned or shift window closed.
        if (isStandaloneTokenFormat) {
            val ctx = appContext
            val (tokenOk, tokenShift, tokenInfo) = com.example.util.OfflineCodeVerifier.verifyStandaloneCustomerToken(
                rawInput = cleanInput,
                dateIst = today,
                expectedShift = null
            )
            if (tokenOk) {
                val usedKey = "QR:${cleanInput.uppercase(Locale.US)}:$today"
                if (ctx != null && com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(ctx, usedKey)) {
                    return Result.failure(IllegalStateException("Duplicate scan blocked: yeh delivery code pehle hi verify ho chuka hai."))
                }
                if (ctx != null) {
                    com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(ctx, usedKey)
                }
                val matchedCustomer = candidateOrders.firstOrNull { o ->
                    o.customerId.isNotBlank() &&
                        com.example.util.OfflineCodeVerifier.generateCustomerSignedToken(o.customerId, today, tokenShift)
                            .equals(cleanInput, ignoreCase = true)
                }
                val label = matchedCustomer?.customerName?.ifBlank { "Customer #$tokenInfo" } ?: "Customer #$tokenInfo"
                // Best-effort Firestore log update if online
                runCatching {
                    val verifiedUid = Firebase.auth.currentUser?.uid
                    if (!verifiedUid.isNullOrBlank()) {
                        db.collection("delivery_verification_logs").add(
                            hashMapOf(
                                "partnerId" to verifiedUid,
                                "customerId" to matchedCustomer?.customerId.orEmpty(),
                                "factoryId" to effectiveFactoryId,
                                "deliveryOrderId" to matchedCustomer?.id.orEmpty(),
                                "groupCode" to cleanInput.uppercase(Locale.US),
                                "verifiedQuantity" to (matchedCustomer?.quantity ?: 1),
                                "dateString" to today,
                                "shift" to tokenShift,
                                "result" to "SUCCESS",
                                "failureReason" to "",
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                return Result.success(
                    RapidVerifyOutcome(
                        totalQuantity = (matchedCustomer?.quantity ?: 1).coerceAtLeast(1),
                        items = listOf(BeneficiaryLineItem(label = label, quantity = (matchedCustomer?.quantity ?: 1).coerceAtLeast(1))),
                        shift = tokenShift,
                        factoryName = matchedCustomer?.factory?.ifBlank { effectiveFactoryId } ?: effectiveFactoryId,
                        message = "Delivery Verified! ($tokenShift · $label · Qty ${(matchedCustomer?.quantity ?: 1).coerceAtLeast(1)})"
                    )
                )
            } else {
                return Result.failure(IllegalStateException(tokenInfo.ifBlank { "Invalid ya expired Customer Delivery Code ($cleanInput)." }))
            }
        }

        // Fast-path for 4-digit NUMERICAL-ONLY AM/PM Delivery Code (Morning in AM, Evening in PM)
        if (cleanInput.matches(Regex("^\\d{4}$"))) {
            val activeShift = com.example.util.TimeAndUpiUtils.currentAmPmShift()
            val (codeOk, codeShift, codeMsg) = com.example.util.OfflineCodeVerifier.verifyDailyShiftCode4(
                rawInput = cleanInput,
                dateIst = today,
                expectedShift = activeShift
            )
            if (codeOk) {
                runCatching {
                    val verifiedUid = Firebase.auth.currentUser?.uid
                    if (!verifiedUid.isNullOrBlank()) {
                        db.collection("delivery_verification_logs").add(
                            hashMapOf(
                                "partnerId" to verifiedUid,
                                "customerId" to "",
                                "factoryId" to effectiveFactoryId,
                                "deliveryOrderId" to "",
                                "groupCode" to cleanInput,
                                "verifiedQuantity" to 1,
                                "dateString" to today,
                                "shift" to codeShift,
                                "result" to "SUCCESS",
                                "failureReason" to "",
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                return Result.success(
                    RapidVerifyOutcome(
                        totalQuantity = 1,
                        items = listOf(BeneficiaryLineItem(label = "$codeShift Delivery #$cleanInput", quantity = 1)),
                        shift = codeShift,
                        factoryName = effectiveFactoryId,
                        message = "Delivery Verified! ($codeShift Shift · Code $cleanInput)"
                    )
                )
            } else {
                // Fall through to order matching just in case a Firestore order has a custom 4-digit code
                val matchedAny = candidateOrders.any {
                    it.verificationCode.trim() == cleanInput || it.groupCode.trim() == cleanInput
                }
                if (!matchedAny) {
                    return Result.failure(IllegalStateException(codeMsg.ifBlank { "Galat 4-digit code ($cleanInput). Active $activeShift code enter karein." }))
                }
            }
        }

        // Helper for 6-digit OTP matching against local candidate orders when Firestore has no match or fails
        fun tryOfflineCandidateOtp(): Result<RapidVerifyOutcome>? {
            val ctx = appContext ?: return null
            val matching = candidateOrders.filter { o ->
                val d = o.dateString.ifBlank { today }
                o.subscriptionActive && !o.holidayApproved && !o.codeExpired &&
                    !o.status.equals("Completed", true) &&
                    (cleanInput.equals(o.groupCode.trim(), ignoreCase = true) ||
                        cleanInput.equals(o.verificationCode.trim(), ignoreCase = true) ||
                        com.example.util.OfflineCodeVerifier.matchesCustomerCode(cleanInput, o.customerId, d, o.shift.ifBlank { selectedShift }))
            }
            if (matching.isEmpty()) return null
            val first = matching.first()
            val usedKey = "OTP:${cleanInput.uppercase(Locale.US)}:${first.customerId}:$today:${first.shift.ifBlank { selectedShift }}"
            if (com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(ctx, usedKey)) {
                return Result.failure(IllegalStateException("Duplicate scan blocked: yeh OTP pehle hi verify ho chuka hai."))
            }
            com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(ctx, usedKey)
            val items = matching.map { o ->
                BeneficiaryLineItem(
                    label = o.beneficiaryName.ifBlank { o.customerName.ifBlank { "Customer" } },
                    quantity = o.quantity.coerceAtLeast(1)
                )
            }
            val totalQty = items.sumOf { it.quantity }.coerceAtLeast(1)
            val shiftLabel = first.shift.ifBlank { selectedShift }
            val summary = items.joinToString(", ") { "${it.label} – ${it.quantity}" }
            return Result.success(
                RapidVerifyOutcome(
                    totalQuantity = totalQty,
                    items = items,
                    shift = shiftLabel,
                    factoryName = first.factory.ifBlank { effectiveFactoryId },
                    message = "Delivery Verified! $summary ($shiftLabel · Total – $totalQty)"
                )
            )
        }

        if (selectedFactoryId.isBlank()) {
            tryOfflineCandidateOtp()?.let { return it }
            return Result.failure(IllegalArgumentException("Customer ka BT-... code scan karein ya pehle assigned factory select karein."))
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
                tryOfflineCandidateOtp()?.let { return it }
                val rej = VerificationRejectedException(
                    reason = "Code '$cleanInput' match nahi hua. Active Plan wale customer ka BT-... code enter karein.",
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
            // If Firestore query failed (offline / rules), verify standalone BT token or candidate OTP locally
            val ctx = appContext
            if (ctx != null) {
                val (tokenOk, tokenShift, tokenInfo) = com.example.util.OfflineCodeVerifier.verifyStandaloneCustomerToken(
                    rawInput = cleanInput,
                    dateIst = today,
                    expectedShift = null
                )
                if (tokenOk) {
                    val usedKey = "QR:${cleanInput.uppercase(Locale.US)}:$today"
                    if (com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(ctx, usedKey)) {
                        return Result.failure(IllegalStateException("Duplicate scan blocked: yeh delivery code pehle hi verify ho chuka hai."))
                    }
                    com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(ctx, usedKey)
                    return Result.success(
                        RapidVerifyOutcome(
                            totalQuantity = 1,
                            items = listOf(BeneficiaryLineItem(label = "Customer #$tokenInfo", quantity = 1)),
                            shift = tokenShift,
                            factoryName = effectiveFactoryId,
                            message = "Offline Verified! ($tokenShift · Customer #$tokenInfo · Qty 1)"
                        )
                    )
                }
                val matching = candidateOrders.filter { o ->
                    val d = o.dateString.ifBlank { today }
                    o.subscriptionActive && !o.holidayApproved && !o.codeExpired &&
                        !o.status.equals("Completed", true) &&
                        (cleanInput.equals(o.groupCode.trim(), ignoreCase = true) ||
                            cleanInput.equals(o.verificationCode.trim(), ignoreCase = true) ||
                            com.example.util.OfflineCodeVerifier.matchesCustomerCode(cleanInput, o.customerId, d, o.shift.ifBlank { selectedShift }))
                }
                if (matching.isNotEmpty()) {
                    val first = matching.first()
                    val usedKey = "OTP:${cleanInput.uppercase(Locale.US)}:${first.customerId}:$today:${first.shift.ifBlank { selectedShift }}"
                    if (com.example.util.OfflineCodeVerifier.isCustomerCodeUsedLocally(ctx, usedKey)) {
                        return Result.failure(IllegalStateException("Duplicate scan blocked: yeh OTP pehle hi verify ho chuka hai."))
                    }
                    com.example.util.OfflineCodeVerifier.markCustomerCodeUsedLocally(ctx, usedKey)
                    val items = matching.map { o ->
                        BeneficiaryLineItem(
                            label = o.beneficiaryName.ifBlank { o.customerName.ifBlank { "Customer" } },
                            quantity = o.quantity.coerceAtLeast(1)
                        )
                    }
                    val totalQty = items.sumOf { it.quantity }.coerceAtLeast(1)
                    val shiftLabel = first.shift.ifBlank { selectedShift }
                    val summary = items.joinToString(", ") { "${it.label} – ${it.quantity}" }
                    return Result.success(
                        RapidVerifyOutcome(
                            totalQuantity = totalQty,
                            items = items,
                            shift = shiftLabel,
                            factoryName = first.factory.ifBlank { effectiveFactoryId },
                            message = "Offline Verified! $summary ($shiftLabel · Total – $totalQty)"
                        )
                    )
                }
            }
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
        existingFactories: List<Factory>,
        contactPerson: String = "",
        reason: String = ""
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
                "contactPerson" to contactPerson.trim(),
                "contactPhone" to contactPhone.trim(),
                "reason" to reason.trim(),
                "latitude" to latitude,
                "longitude" to longitude,
                "requestType" to "Add Factory",
                "requestedQty" to 0,
                "description" to (reason.trim().ifBlank { "Partner factory add request: $cleanName, $cleanAddr" }),
                "status" to "Pending",
                "adminResponse" to "",
                "rejectionReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    // --- SMART BULK DISPATCH SYSTEM ---
    fun observePartnerDispatchBatches(uid: String): Flow<List<DispatchBatch>> =
        observeQuery("dispatch_batches") { firestore ->
            firestore.collection("dispatch_batches").whereEqualTo("partnerId", uid)
        }

    /** Checks if an entered dispatch code is valid (offline HMAC first, then Firestore fallback) without consuming it yet. */
    suspend fun validateDispatchCode(inputCode: String): Result<String> = runCatching {
        val clean = inputCode.trim().uppercase(Locale.US)
        require(clean.length >= 6) { "Sahi Dispatch Code enter karein (Admin se prapt)." }
        val ctx = appContext
        if (ctx != null) {
            val (ok, msgOrCode) = com.example.util.OfflineCodeVerifier.isValidOfflineDispatchCode(ctx, clean)
            if (ok) return@runCatching msgOrCode
            if (msgOrCode.contains("pehle hi use", ignoreCase = true)) {
                throw IllegalStateException(msgOrCode)
            }
        }
        val snap = db.collection("dispatch_code_slots").document(clean).get().await()
        require(snap.exists()) { "Invalid Dispatch Code. Kripya Admin se naya active code lein." }
        val active = snap.getBoolean("active") ?: false
        val used = snap.getBoolean("used") ?: true
        val expires = (snap.get("expiresAtMillis") as? Number)?.toLong() ?: 0L
        require(!used && active) { "Yeh Dispatch Code pehle hi istemal ho chuka hai ya invalid hai." }
        require(expires == 0L || expires > System.currentTimeMillis()) { "Dispatch Code expire ho gaya hai. Admin se naya code lein." }
        clean
    }.onFailure { if (it is CancellationException) throw it }

    /**
     * Atomically verifies & consumes the random one-time dispatch code AND creates a new Bulk Dispatch Batch.
     * Uses Firestore Transaction so two partners can NEVER consume the same code simultaneously.
     */
    suspend fun confirmDispatchBatchAtomically(
        partnerId: String,
        partnerName: String,
        dispatchCode: String,
        session: String,
        factoryEntries: List<DispatchBatchFactoryItem>,
        allowExtraQty: Boolean = false
    ): Result<DispatchBatch> = runCatching {
        val verifiedUid = requireUserId(partnerId)
        val cleanCode = dispatchCode.trim().uppercase(Locale.US)
        require(cleanCode.length >= 6) { "Valid one-time Dispatch Code zaroori hai." }
        val validEntries = factoryEntries.filter { it.receivedQty > 0 }
        require(validEntries.isNotEmpty()) { "Kam se kam ek factory mein 0 se zyada received quantity bharein." }
        validEntries.forEach { item ->
            require(item.receivedQty >= 0) { "Negative quantity allowed nahi hai (${item.factoryName})." }
            if (!allowExtraQty && item.expectedQty > 0) {
                require(item.receivedQty <= item.expectedQty) {
                    "${item.factoryName}: Received (${item.receivedQty}) Expected (${item.expectedQty}) se zyada nahi ho sakti."
                }
            }
        }

        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
        val nowMillis = System.currentTimeMillis()
        val codeRef = db.collection("dispatch_code_slots").document(cleanCode)
        val partnerRef = db.collection("delivery_partners").document(verifiedUid)
        val batchRef = db.collection("dispatch_batches").document()
        val sessionTag = if (session.equals("Morning", true)) "M" else "E"
        val shortBatchCode = "BT-${today.replace("-", "")}-$sessionTag-${batchRef.id.take(4).uppercase(Locale.US)}"

        val ctx = appContext
        val offlineValid = ctx != null && com.example.util.OfflineCodeVerifier.isValidOfflineDispatchCode(ctx, cleanCode).first
        if (ctx != null && com.example.util.OfflineCodeVerifier.isDispatchCodeUsedLocally(ctx, cleanCode)) {
            throw IllegalStateException("Yeh Dispatch Code pehle hi use ho chuka hai. Admin se naya code lein.")
        }

        val normalizedItemsFallback = validEntries.map { item ->
            item.copy(
                shortageQty = (item.expectedQty - item.receivedQty).coerceAtLeast(0),
                deliveredQty = 0,
                missingQty = 0,
                shortReason = "",
                deliveryStatus = "OUT_FOR_DELIVERY",
                verificationMethod = "",
                deliveredAtMillis = 0L
            )
        }

        val created = try {
            db.runTransaction { tx ->
                val codeSnap = tx.get(codeRef)
                val partnerSnap = tx.get(partnerRef)
                if (!partnerSnap.exists()) throw IllegalStateException("Partner profile Admin dwara initialize nahi hai.")
                val pStatus = partnerSnap.getString("status").orEmpty()
                if (!pStatus.equals("Active", ignoreCase = true)) {
                    throw IllegalStateException("Aapka Partner account $pStatus hai. Dispatch blocked.")
                }
                @Suppress("UNCHECKED_CAST")
                val assignedIds = ((partnerSnap.get("assignedFactoryIds") as? List<String>).orEmpty() +
                    listOfNotNull(partnerSnap.getString("assignedFactoryId")?.takeIf { it.isNotBlank() }))
                    .filter { it.isNotBlank() }.toSet()
                @Suppress("UNCHECKED_CAST")
                val disabledIds = (partnerSnap.get("disabledFactoryIds") as? List<String>).orEmpty().toSet()

                validEntries.forEach { item ->
                    if (item.factoryId !in assignedIds) {
                        throw IllegalStateException("Factory '${item.factoryName}' aapko assigned nahi hai.")
                    }
                    if (item.factoryId in disabledIds) {
                        throw IllegalStateException("Factory '${item.factoryName}' Admin dwara temporarily disabled hai.")
                    }
                }

                if (!codeSnap.exists()) throw IllegalStateException("Invalid Dispatch Code.")
                val isActive = codeSnap.getBoolean("active") ?: false
                val isUsed = codeSnap.getBoolean("used") ?: true
                val expires = (codeSnap.get("expiresAtMillis") as? Number)?.toLong() ?: 0L
                if (isUsed || !isActive) {
                    throw IllegalStateException("Yeh Dispatch Code pehle hi istemal ho chuka hai. Admin se naya code lein.")
                }
                if (expires > 0L && expires <= nowMillis) {
                    throw IllegalStateException("Yeh Dispatch Code expire ho gaya hai.")
                }

                val totalExp = normalizedItemsFallback.sumOf { it.expectedQty }
                val totalRec = normalizedItemsFallback.sumOf { it.receivedQty }
                val totalShort = normalizedItemsFallback.sumOf { it.shortageQty }
                val facIds = normalizedItemsFallback.map { it.factoryId }.distinct()

                tx.update(
                    codeRef,
                    mapOf(
                        "used" to true,
                        "active" to false,
                        "usedByPartnerId" to verifiedUid,
                        "usedByPartnerName" to partnerName.trim(),
                        "batchId" to batchRef.id,
                        "usedAt" to FieldValue.serverTimestamp()
                    )
                )
                val batchPayload = hashMapOf(
                    "batchCode" to shortBatchCode,
                    "partnerId" to verifiedUid,
                    "partnerName" to partnerName.trim(),
                    "dateString" to today,
                    "session" to session,
                    "dispatchTimeMillis" to nowMillis,
                    "status" to "OUT_FOR_DELIVERY",
                    "factoryIds" to facIds,
                    "items" to normalizedItemsFallback.map { i ->
                        hashMapOf(
                            "factoryId" to i.factoryId,
                            "factoryName" to i.factoryName,
                            "collectionPoint" to i.collectionPoint,
                            "expectedQty" to i.expectedQty,
                            "receivedQty" to i.receivedQty,
                            "shortageQty" to i.shortageQty,
                            "deliveredQty" to 0,
                            "missingQty" to 0,
                            "shortReason" to "",
                            "deliveryStatus" to "OUT_FOR_DELIVERY",
                            "verificationMethod" to "",
                            "deliveredAtMillis" to 0L
                        )
                    },
                    "totalExpected" to totalExp,
                    "totalReceived" to totalRec,
                    "totalShortage" to totalShort,
                    "totalDelivered" to 0,
                    "extraAllowed" to allowExtraQty,
                    "dispatchCodeMasked" to com.example.util.DispatchUtils.maskDispatchCode(cleanCode),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(batchRef, batchPayload)

                DispatchBatch(
                    id = batchRef.id,
                    batchCode = shortBatchCode,
                    partnerId = verifiedUid,
                    partnerName = partnerName.trim(),
                    dateString = today,
                    session = session,
                    dispatchTimeMillis = nowMillis,
                    status = "OUT_FOR_DELIVERY",
                    factoryIds = facIds,
                    items = normalizedItemsFallback,
                    totalExpected = totalExp,
                    totalReceived = totalRec,
                    totalShortage = totalShort,
                    totalDelivered = 0,
                    extraAllowed = allowExtraQty,
                    dispatchCodeMasked = com.example.util.DispatchUtils.maskDispatchCode(cleanCode)
                )
            }.await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (!offlineValid || ctx == null) throw e
            Log.w(TAG, "Firestore dispatch commit failed (${e.message}), saving offline HMAC batch locally.")
            val totalExp = normalizedItemsFallback.sumOf { it.expectedQty }
            val totalRec = normalizedItemsFallback.sumOf { it.receivedQty }
            val totalShort = normalizedItemsFallback.sumOf { it.shortageQty }
            val facIds = normalizedItemsFallback.map { it.factoryId }.distinct()
            val localBatch = DispatchBatch(
                id = "local_${nowMillis}_${cleanCode.takeLast(3)}",
                batchCode = shortBatchCode,
                partnerId = verifiedUid,
                partnerName = partnerName.trim(),
                dateString = today,
                session = session,
                dispatchTimeMillis = nowMillis,
                status = "OUT_FOR_DELIVERY",
                factoryIds = facIds,
                items = normalizedItemsFallback,
                totalExpected = totalExp,
                totalReceived = totalRec,
                totalShortage = totalShort,
                totalDelivered = 0,
                extraAllowed = allowExtraQty,
                dispatchCodeMasked = com.example.util.DispatchUtils.maskDispatchCode(cleanCode)
            )
            com.example.util.OfflineCodeVerifier.saveLocalBatch(ctx, localBatch)
            localBatch
        }

        if (ctx != null) {
            com.example.util.OfflineCodeVerifier.markDispatchCodeUsedLocally(ctx, cleanCode)
        }
        created
    }.onFailure { if (it is CancellationException) throw it }

    /**
     * Completes bulk delivery at a single factory collection point inside a Dispatch Batch.
     * Transitions strictly from OUT_FOR_DELIVERY -> DELIVERED using factory QR/code verification.
     */
    suspend fun completeFactoryBulkDelivery(
        partnerId: String,
        batchId: String,
        factory: Factory,
        verificationCodeInput: String,
        deliveredQty: Int,
        shortReason: String,
        verificationMethod: String = "CODE"
    ): Result<String> = runCatching {
        val verifiedUid = requireUserId(partnerId)
        val cleanInput = verificationCodeInput.trim().uppercase(Locale.US)
        val expectedFactoryCode = com.example.util.DispatchUtils.factoryBulkCode(factory)
        require(cleanInput.isNotBlank()) { "Factory QR ya Verification Code enter karein." }
        require(deliveredQty >= 0) { "Delivered quantity negative nahi ho sakti." }

        val ctx = appContext
        val today = com.example.util.TimeAndUpiUtils.todayIstDateString()
        val offlineTokenValid = ctx != null &&
            com.example.util.OfflineCodeVerifier.verifyStandaloneCustomerToken(cleanInput, today).first
        val codeMatchesFactory = cleanInput == expectedFactoryCode ||
            cleanInput == factory.id.uppercase(Locale.US) ||
            (factory.deliveryQrCode.isNotBlank() && cleanInput == factory.deliveryQrCode.trim().uppercase(Locale.US)) ||
            offlineTokenValid
        if (!codeMatchesFactory) {
            // Also accept any active delivery_order groupCode/verificationCode at that factory today
            val orderMatch = db.collection("delivery_orders")
                .whereEqualTo("factoryId", factory.id)
                .whereEqualTo("groupCode", cleanInput)
                .limit(1)
                .get().await()
            val singleMatch = if (orderMatch.isEmpty) {
                db.collection("delivery_orders")
                    .whereEqualTo("factoryId", factory.id)
                    .whereEqualTo("verificationCode", cleanInput)
                    .limit(1)
                    .get().await()
            } else orderMatch
            require(!singleMatch.isEmpty) {
                "Galat Factory QR / Code. Sahi code ($expectedFactoryCode ya factory order/QR code) enter karein."
            }
        }

        // Handle local offline batch updates directly
        if (batchId.startsWith("local_") && ctx != null) {
            val localBatch = com.example.util.OfflineCodeVerifier.getLocalBatches(ctx, verifiedUid)
                .firstOrNull { it.id == batchId }
                ?: throw IllegalStateException("Local dispatch batch nahi mila.")
            val item = localBatch.items.firstOrNull { it.factoryId == factory.id }
                ?: throw IllegalStateException("${factory.name} is batch mein nahi hai.")
            if (item.deliveryStatus == "DELIVERED") {
                throw IllegalStateException("${factory.name} pehle hi DELIVERED mark ho chuka hai.")
            }
            if (deliveredQty > item.receivedQty) {
                throw IllegalStateException("Delivered ($deliveredQty) Dispatched (${item.receivedQty}) se zyada nahi ho sakti.")
            }
            val missing = (item.receivedQty - deliveredQty).coerceAtLeast(0)
            if (missing > 0 && shortReason.trim().length < 3) {
                throw IllegalStateException("Short delivery ($missing missing) ke liye kaaran likhein.")
            }
            com.example.util.OfflineCodeVerifier.updateLocalBatchFactoryDelivered(
                ctx, batchId, factory.id, deliveredQty, missing, shortReason.trim(), verificationMethod
            )
            return@runCatching "${factory.name} collection point par $deliveredQty tiffin DELIVERED mark ho gaye (Offline)!"
        }

        val batchRef = db.collection("dispatch_batches").document(batchId)
        val nowMillis = System.currentTimeMillis()
        val message = db.runTransaction { tx ->
            val snap = tx.get(batchRef)
            if (!snap.exists()) throw IllegalStateException("Dispatch batch nahi mila.")
            if (snap.getString("partnerId") != verifiedUid) throw IllegalStateException("Yeh batch aapko assigned nahi hai.")
            val currentBatchStatus = snap.getString("status").orEmpty()
            if (currentBatchStatus == "DELIVERED") throw IllegalStateException("Yeh poora batch pehle hi DELIVERED ho chuka hai.")

            @Suppress("UNCHECKED_CAST")
            val rawItems = (snap.get("items") as? List<Map<String, Any>>).orEmpty()
            var found = false
            val updatedItems = rawItems.map { map ->
                val fId = map["factoryId"] as? String ?: ""
                if (fId == factory.id) {
                    found = true
                    val itemStatus = map["deliveryStatus"] as? String ?: "OUT_FOR_DELIVERY"
                    if (itemStatus == "DELIVERED") throw IllegalStateException("${factory.name} pehle hi DELIVERED mark ho chuka hai.")
                    val dispatched = (map["receivedQty"] as? Number)?.toInt() ?: 0
                    if (deliveredQty > dispatched) throw IllegalStateException("Delivered ($deliveredQty) Dispatched ($dispatched) se zyada nahi ho sakti.")
                    val missing = (dispatched - deliveredQty).coerceAtLeast(0)
                    if (missing > 0 && shortReason.trim().length < 3) {
                        throw IllegalStateException("Short delivery ($missing missing) ke liye kaaran likhein.")
                    }
                    map.toMutableMap().apply {
                        this["deliveredQty"] = deliveredQty
                        this["missingQty"] = missing
                        this["shortReason"] = shortReason.trim()
                        this["deliveryStatus"] = "DELIVERED"
                        this["verificationMethod"] = verificationMethod
                        this["deliveredAtMillis"] = nowMillis
                    }
                } else map
            }
            if (!found) throw IllegalStateException("${factory.name} is dispatch batch mein shamil nahi hai.")

            val totalDelivered = updatedItems.sumOf { (it["deliveredQty"] as? Number)?.toInt() ?: 0 }
            val allDelivered = updatedItems.all { (it["deliveryStatus"] as? String) == "DELIVERED" }
            val nextBatchStatus = if (allDelivered) "DELIVERED" else "PARTIALLY_DELIVERED"

            val updates = hashMapOf<String, Any>(
                "items" to updatedItems,
                "totalDelivered" to totalDelivered,
                "status" to nextBatchStatus
            )
            if (allDelivered) updates["completedAt"] = FieldValue.serverTimestamp()
            tx.update(batchRef, updates)
            "${factory.name} collection point par $deliveredQty tiffin DELIVERED mark ho gaye!"
        }.await()

        message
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
