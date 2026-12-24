package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CustomerRepository(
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
        crossinline buildQuery: (FirebaseFirestore) -> com.google.firebase.firestore.Query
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
                    Log.w(TAG, "Profile listener error: ${error.message}")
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

    fun observeFeatureConfig(): Flow<CustomerFeatureConfig> = callbackFlow {
        val registration = db.collection("business_settings").document("app_config")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Feature config error: ${error.message}")
                    trySend(CustomerFeatureConfig())
                    return@addSnapshotListener
                }
                val cfg = snapshot?.toObject(CustomerFeatureConfig::class.java) ?: CustomerFeatureConfig()
                trySend(cfg)
            }
        awaitClose { registration.remove() }
    }

    fun observeReferralSettings(): Flow<ReferralSettings> = callbackFlow {
        val registration = db.collection("business_settings").document("referral_config")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(ReferralSettings())
                    return@addSnapshotListener
                }
                val parsed = snapshot?.let { doc ->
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
        awaitClose { registration.remove() }
    }

    fun observeReferralRate(): Flow<Double> = callbackFlow {
        val registration = db.collection("business_settings").document("referral_config")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(200.0)
                    return@addSnapshotListener
                }
                val rate = (snapshot?.get("rate30Days") as? Number)?.toDouble()
                    ?: (snapshot?.get("commissionPerRenewal") as? Number)?.toDouble()
                    ?: 200.0
                trySend(rate)
            }
        awaitClose { registration.remove() }
    }

    fun observeApprovedReviews(): Flow<List<FoodReview>> =
        observeQuery("reviews") { firestore ->
            firestore.collection("reviews").whereEqualTo("status", "Approved")
        }

    fun observeActivePlans(): Flow<List<SubscriptionPlan>> =
        observeQuery("tiffin_plans") { firestore ->
            firestore.collection("tiffin_plans").whereEqualTo("active", true)
        }

    fun observeSubscriptions(uid: String): Flow<List<CustomerSubscription>> =
        observeQuery("subscriptions") { firestore ->
            firestore.collection("subscriptions").whereEqualTo("userId", uid)
        }

    fun observePayments(uid: String): Flow<List<PaymentRecord>> =
        observeQuery("payments") { firestore ->
            firestore.collection("payments").whereEqualTo("userId", uid)
        }

    fun observeDeliveries(uid: String): Flow<List<DeliveryOrder>> =
        observeQuery("delivery_orders") { firestore ->
            firestore.collection("delivery_orders").whereEqualTo("customerId", uid)
        }

    fun observeLeaveRequests(uid: String): Flow<List<LeaveRequest>> =
        observeQuery("leave_requests") { firestore ->
            firestore.collection("leave_requests").whereEqualTo("userId", uid)
        }

    fun observeSupportTickets(uid: String): Flow<List<SupportTicket>> =
        observeQuery("support_tickets") { firestore ->
            firestore.collection("support_tickets").whereEqualTo("userId", uid)
        }

    fun observeReferrals(uid: String): Flow<List<ReferralRecord>> =
        observeQuery("referrals") { firestore ->
            firestore.collection("referrals").whereEqualTo("referrerId", uid)
        }

    fun observeReferralWithdrawals(uid: String): Flow<List<ReferralWithdrawal>> =
        observeQuery("referral_withdrawals") { firestore ->
            firestore.collection("referral_withdrawals").whereEqualTo("userId", uid)
        }

    suspend fun publishOwnReferralCode(uid: String, code: String, role: String, name: String) {
        val phone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(code)
        if (uid.isBlank() || phone10.isBlank()) return
        if (phone10 == com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) return
        runCatching {
            db.collection("referral_codes").document(phone10).set(
                hashMapOf(
                    "referrerId" to uid,
                    "referrerRole" to role.ifBlank { "customer" },
                    "referrerName" to name.ifBlank { "User" },
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        }
    }

    suspend fun submitReferralWithdrawal(
        uid: String,
        role: String,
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
        val payload = hashMapOf<String, Any>(
            "userId" to verifiedUid,
            "userRole" to role.ifBlank { "customer" },
            "userName" to userName.trim().ifBlank { "User" },
            "userPhone" to userPhone.trim(),
            "upiId" to cleanUpi,
            "amount" to amount,
            "status" to "Pending",
            "utr" to "",
            "rejectionReason" to "",
            "paidBy" to "",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("referral_withdrawals").add(payload).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    fun observeWalletTransactions(uid: String): Flow<List<WalletTransaction>> =
        observeQuery("wallet_transactions") { firestore ->
            firestore.collection("wallet_transactions").whereEqualTo("userId", uid)
        }

    fun observeMyReviews(uid: String): Flow<List<FoodReview>> =
        observeQuery("reviews") { firestore ->
            firestore.collection("reviews").whereEqualTo("userId", uid)
        }

    fun observeAnnouncements(): Flow<List<Announcement>> =
        observeQuery("announcements") { firestore ->
            firestore.collection("announcements").whereEqualTo("published", true)
        }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        observeQuery("notifications") { firestore ->
            firestore.collection("notifications").whereIn("userId", listOf(uid, "ALL"))
        }

    fun observeMenu(): Flow<List<DailyMenuItem>> =
        observeQuery("menu") { firestore ->
            firestore.collection("menu")
        }

    fun observeFactories(): Flow<List<Factory>> =
        observeQuery("factories") { firestore ->
            firestore.collection("factories").whereEqualTo("active", true)
        }

    fun observeUpiAccounts(): Flow<List<UpiAccount>> =
        observeQuery("upi_accounts") { firestore ->
            firestore.collection("upi_accounts").whereEqualTo("active", true)
        }

    fun observeNotificationReads(uid: String): Flow<List<NotificationReadReceipt>> =
        observeQuery("notification_reads") { firestore ->
            firestore.collection("notification_reads").whereEqualTo("userId", uid)
        }

    fun observeMyFactoryRequests(uid: String): Flow<List<FactoryRequest>> =
        observeQuery("factory_requests") { firestore ->
            firestore.collection("factory_requests").whereEqualTo("requesterId", uid)
        }

    fun observeMyUniversalCodes(uid: String): Flow<List<UniversalCode>> =
        observeQuery("universal_codes") { firestore ->
            firestore.collection("universal_codes").whereEqualTo("ownerUserId", uid)
        }

    fun observeBeneficiaryDeliveries(uid: String): Flow<List<DeliveryOrder>> =
        observeQuery("delivery_orders") { firestore ->
            firestore.collection("delivery_orders").whereEqualTo("bookedByUserId", uid)
        }

    suspend fun updateCustomerProfile(
        uid: String,
        displayName: String,
        phone: String,
        address: String,
        factoryName: String,
        factoryGate: String,
        photoUrl: String,
        factoryId: String = "",
        requireAllOnboardingFields: Boolean = false
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanName = displayName.trim()
        val phone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(phone)
        val cleanAddress = address.trim()
        val cleanFactory = factoryName.trim()
        require(cleanName.length >= 2) { "Please enter your full name." }
        if (requireAllOnboardingFields) {
            require(phone10.length == 10) { "Kripya sahi 10-digit mobile number enter karein." }
            require(cleanFactory.length >= 2) { "Kripya apni factory select ya enter karein." }
            require(cleanAddress.length >= 4) { "Kripya apna poora delivery address enter karein." }
        } else if (phone.isNotBlank()) {
            require(phone10.length == 10) { "Kripya sahi 10-digit mobile number enter karein." }
        }

        val payload = hashMapOf<String, Any>(
            "displayName" to cleanName,
            "phone" to phone10.ifBlank { phone.trim() },
            "address" to cleanAddress,
            "factoryName" to cleanFactory,
            "factoryGate" to factoryGate.trim(),
            "photoUrl" to photoUrl.trim()
        )
        if (factoryId.isNotBlank()) {
            payload["factoryId"] = factoryId.trim()
        }
        if (phone10.length == 10 && phone10 != com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
            payload["referralCode"] = phone10
        }
        if (requireAllOnboardingFields || (phone10.length == 10 && cleanFactory.length >= 2 && cleanAddress.length >= 4)) {
            payload["registrationCompleted"] = true
        }
        db.collection("users").document(verifiedUid).update(payload).await()

        // Publish user's 10-digit mobile number as their referral code
        if (phone10.length == 10 && phone10 != com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
            publishOwnReferralCode(verifiedUid, phone10, "customer", cleanName)
        }
        // Keep referrer dashboard signup row synced with customer's real name & mobile number
        if (phone10.length == 10) {
            runCatching {
                db.collection("referrals").document("${verifiedUid}_signup").update(
                    mapOf(
                        "referredUserName" to cleanName,
                        "referredUserPhone" to phone10
                    )
                ).await()
            }
        }
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun applyReferralCodeOnce(uid: String, code: String): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanCode = com.example.util.TimeAndUpiUtils.normalizePhone10(code)
        require(cleanCode.length == 10) {
            "Kripya sahi 10-digit mobile referral code dalein (ya company code ${com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE})."
        }

        val userRef = db.collection("users").document(verifiedUid)
        val snapshot = userRef.get().await()
        val ownPhone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(snapshot.getString("phone").orEmpty())
        val existing = snapshot.getString("referredBy").orEmpty()
        require(existing.isBlank()) { "A referral code is already applied to your account." }
        require(ownPhone10.isBlank() || cleanCode != ownPhone10) {
            "Aap apna khud ka mobile number referral code ke roop me use nahi kar sakte."
        }

        val isCompanyMaster = cleanCode == com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE
        var referrerId = ""
        var referrerRole = "customer"

        if (!isCompanyMaster) {
            val dirSnap = db.collection("referral_codes").document(cleanCode).get().await()
            referrerId = dirSnap.getString("referrerId").orEmpty()
            referrerRole = dirSnap.getString("referrerRole").orEmpty().ifBlank { "customer" }
            require(dirSnap.exists() && referrerId.isNotBlank()) {
                "Yeh referral number ($cleanCode) registered nahi hai. Sahi 10-digit mobile number ya company code ${com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE} dalein."
            }
            require(referrerId != verifiedUid) {
                "Aap apna khud ka mobile number referral code ke roop me use nahi kar sakte."
            }
        }

        userRef.update("referredBy", cleanCode).await()

        // Immediately link referred customer profile into referrer's Referral Dashboard (zero commission for master code)
        if (!isCompanyMaster && referrerId.isNotBlank() && referrerId != verifiedUid) {
            val signupDocId = "${verifiedUid}_signup"
            val buyerName = snapshot.getString("displayName").orEmpty()
                .ifBlank { Firebase.auth.currentUser?.displayName.orEmpty() }
                .ifBlank { "New Customer" }
            val buyerEmail = snapshot.getString("email").orEmpty()
                .ifBlank { Firebase.auth.currentUser?.email.orEmpty() }
            val buyerPhone = snapshot.getString("phone").orEmpty()
            runCatching {
                db.collection("referrals").document(signupDocId).set(
                    hashMapOf(
                        "referrerId" to referrerId,
                        "referrerType" to referrerRole,
                        "referrerCode" to cleanCode,
                        "referredUserId" to verifiedUid,
                        "referredUserName" to buyerName,
                        "referredUserEmail" to buyerEmail,
                        "referredUserPhone" to buyerPhone,
                        "planActive" to false,
                        "renewalCount" to 0,
                        "commissionEarned" to 0.0,
                        "entryType" to "SIGNUP",
                        "reason" to "Signed up with referral number $cleanCode",
                        "status" to "Signed Up",
                        "createdAt" to FieldValue.serverTimestamp()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }
        }

        saveLocalReferredBy(appContext, verifiedUid, cleanCode)
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun submitPaymentRequest(
        uid: String,
        plan: SubscriptionPlan?,
        amount: Double,
        utr: String,
        proofNote: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanUtr = utr.trim()
        require(amount > 0.0) { "Amount must be greater than ₹0." }
        require(cleanUtr.length >= 4) { "Please enter a valid UTR / transaction reference." }

        // Prevent duplicate UTR submission by the same customer
        val existing = db.collection("payments")
            .whereEqualTo("userId", verifiedUid)
            .whereEqualTo("utr", cleanUtr)
            .get()
            .await()
        require(existing.isEmpty) { "This UTR number has already been submitted." }

        val data = hashMapOf<String, Any>(
            "userId" to verifiedUid,
            "planId" to (plan?.id ?: ""),
            "planName" to (plan?.name ?: "Custom Plan"),
            "shift" to (plan?.shift ?: "Both"),
            "durationDays" to (plan?.durationDays ?: 30),
            "amount" to amount,
            "utr" to cleanUtr,
            "proofNote" to proofNote.trim(),
            "status" to "Pending",
            "rejectionReason" to "",
            "verifiedBy" to "",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("payments").add(data).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun submitLeaveRequest(
        uid: String,
        startDate: String,
        endDate: String,
        shift: String,
        reason: String,
        existingRequests: List<LeaveRequest>
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val todayIst = com.example.util.TimeAndUpiUtils.todayIstDateString()
        val activeSubsSnap = db.collection("subscriptions")
            .whereEqualTo("userId", verifiedUid)
            .whereEqualTo("status", "Active")
            .get()
            .await()
        val activeSubDoc = activeSubsSnap.documents.firstOrNull { doc ->
            val sub = doc.toObject(CustomerSubscription::class.java) ?: return@firstOrNull false
            isSubscriptionTrulyActive(sub, todayIst)
        }
        check(activeSubDoc != null) { NO_ACTIVE_SUBSCRIPTION_MSG }

        val s = startDate.trim()
        val e = endDate.trim().ifBlank { s }
        require(s.isNotBlank()) { "Please select a start date." }
        require(reason.trim().length >= 3) { "Please enter a brief reason." }
        val duplicate = existingRequests.any {
            it.status != "Rejected" && it.startDate == s && it.endDate == e && it.shift == shift
        }
        require(!duplicate) { "A leave request for these dates already exists." }

        val data = hashMapOf<String, Any>(
            "userId" to verifiedUid,
            "subscriptionId" to activeSubDoc.id,
            "startDate" to s,
            "endDate" to e,
            "shift" to shift,
            "reason" to reason.trim(),
            "status" to "Pending",
            "adminRemark" to "",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("leave_requests").add(data).await()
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
        val data = hashMapOf<String, Any>(
            "userId" to verifiedUid,
            "category" to category,
            "description" to desc,
            "status" to "Pending",
            "adminReply" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("support_tickets").add(data).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun submitOrUpdateReview(
        uid: String,
        userName: String,
        existingReviewId: String?,
        category: String,
        rating: Int,
        comment: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        require(rating in 1..5) { "Rating must be between 1 and 5 stars." }
        require(comment.trim().length >= 3) { "Please write a short feedback comment." }
        if (!existingReviewId.isNullOrBlank()) {
            val update = hashMapOf<String, Any>(
                "category" to category,
                "rating" to rating,
                "comment" to comment.trim(),
                "status" to "Pending",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("reviews").document(existingReviewId).update(update).await()
        } else {
            val create = hashMapOf<String, Any>(
                "userId" to verifiedUid,
                "userName" to userName.ifBlank { "Customer" },
                "category" to category,
                "rating" to rating,
                "comment" to comment.trim(),
                "status" to "Pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("reviews").add(create).await()
        }
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun saveCustomerLocation(
        uid: String,
        latitude: Double,
        longitude: Double
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        db.collection("users").document(verifiedUid).update(
            hashMapOf<String, Any>(
                "latitude" to latitude,
                "longitude" to longitude,
                "locationCaptured" to true
            )
        ).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun submitFactoryAddRequest(
        uid: String,
        requesterName: String,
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
        val verifiedUid = requireUserId(uid)
        val cleanName = factoryName.trim()
        val cleanAddr = address.trim()
        require(cleanName.length >= 2) { "Factory name daalein." }
        require(cleanAddr.length >= 4) { "Factory ka poora address daalein." }

        val normNew = com.example.util.TimeAndUpiUtils.normalizeAddressKey(cleanAddr, city, pinCode)
        val dupFactory = existingFactories.firstOrNull { f ->
            val normExisting = com.example.util.TimeAndUpiUtils.normalizeAddressKey(f.address, f.city, f.pinCode)
            val nameMatch = f.name.trim().equals(cleanName, ignoreCase = true)
            val addrMatch = normNew.isNotBlank() && normExisting == normNew
            val coordMatch = com.example.util.TimeAndUpiUtils.distanceMeters(latitude, longitude, f.latitude, f.longitude) < 100.0
            nameMatch || addrMatch || coordMatch
        }
        require(dupFactory == null) {
            "Yeh factory pehle se listed hai: ${dupFactory?.name}. List se select karein."
        }

        val payload = hashMapOf<String, Any>(
            "requesterId" to verifiedUid,
            "requesterRole" to "customer",
            "partnerId" to "",
            "partnerName" to requesterName.trim(),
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
            "description" to (reason.trim().ifBlank { "Factory add request: $cleanName, $cleanAddr" }),
            "status" to "Pending",
            "adminResponse" to "",
            "rejectionReason" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("factory_requests").add(payload).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    fun observeFactoryDispatchBatches(factoryId: String): Flow<List<DispatchBatch>> {
        if (factoryId.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        return observeQuery("dispatch_batches_customer") { firestore ->
            firestore.collection("dispatch_batches").whereArrayContains("factoryIds", factoryId)
        }
    }

    suspend fun submitPaymentRequestExtended(
        uid: String,
        plan: SubscriptionPlan?,
        selectedDurationDays: Int,
        selectedShift: String,
        mealQuantity: Int,
        amount: Double,
        expectedAmountSnapshot: Double,
        utr: String,
        proofNote: String,
        screenshotNote: String,
        assignedUpi: UpiAccount?,
        beneficiaryName: String = "",
        beneficiaryPhone: String = "",
        beneficiaryFactoryId: String = "",
        beneficiaryFactoryName: String = "",
        beneficiaryAddress: String = "",
        universalCodeId: String = "",
        paymentMethod: String = "UPI_QR",
        screenshotUrl: String = ""
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanUtr = utr.trim()
        require(amount > 0.0) { "Amount must be greater than ₹0." }
        require(cleanUtr.length >= 4) { "Please enter a valid UTR / transaction reference." }

        val existing = db.collection("payments")
            .whereEqualTo("userId", verifiedUid)
            .whereEqualTo("utr", cleanUtr)
            .get()
            .await()
        require(existing.isEmpty) { "This UTR number has already been submitted." }

        // Only ever store real uploaded HTTPS URLs — never local device content:// paths
        val safeRemoteScreenshotUrl = screenshotUrl.trim().takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }.orEmpty()

        val data = hashMapOf<String, Any>(
            "userId" to verifiedUid,
            "planId" to (plan?.id ?: ""),
            "planName" to (plan?.name ?: "Custom Plan"),
            "shift" to selectedShift.ifBlank { plan?.shift ?: "Both" },
            "durationDays" to selectedDurationDays.coerceAtLeast(1),
            "selectedDurationDays" to selectedDurationDays.coerceAtLeast(1),
            "mealQuantity" to mealQuantity.coerceAtLeast(1),
            "amount" to amount,
            "expectedAmountSnapshot" to expectedAmountSnapshot,
            "utr" to cleanUtr,
            "proofNote" to proofNote.trim(),
            "screenshotNote" to screenshotNote.trim(),
            "screenshotUrl" to safeRemoteScreenshotUrl,
            "paymentMethod" to paymentMethod.ifBlank { "UPI_QR" },
            "assignedUpiDocId" to (assignedUpi?.id ?: ""),
            "assignedUpiId" to (assignedUpi?.upiId ?: ""),
            "assignedUpiAccountName" to (assignedUpi?.accountName ?: ""),
            "beneficiaryName" to beneficiaryName.trim(),
            "beneficiaryPhone" to beneficiaryPhone.trim(),
            "beneficiaryFactoryId" to beneficiaryFactoryId.trim(),
            "beneficiaryFactoryName" to beneficiaryFactoryName.trim(),
            "beneficiaryAddress" to beneficiaryAddress.trim(),
            "universalCodeId" to universalCodeId.trim(),
            "status" to "Pending",
            "type" to paymentMethod.ifBlank { "UPI" },
            "rejectionReason" to "",
            "verifiedBy" to "",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("payments").add(data).await()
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
        val receiptRef = db.collection("notification_reads").document("${verifiedUid}_${notification.id}")
        receiptRef.set(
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
            val receiptRef = db.collection("notification_reads").document("${verifiedUid}_${n.id}")
            batch.set(
                receiptRef,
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
        private const val TAG = "CustomerRepository"

        const val NO_ACTIVE_SUBSCRIPTION_MSG =
            "आपके पास अभी कोई Active Tiffin Plan नहीं है। कृपया पहले अपना Tiffin Plan खरीदें और Activate करवाएं।"

        /**
         * Strictly checks that a subscription is Active, not expired (IST date), and has meals left.
         * Pending, Expired, Cancelled, Rejected, and Inactive subscriptions ALWAYS return false.
         */
        fun isSubscriptionTrulyActive(
            sub: CustomerSubscription,
            todayIst: String = com.example.util.TimeAndUpiUtils.todayIstDateString()
        ): Boolean {
            if (!sub.status.equals("Active", ignoreCase = true)) return false
            if (sub.endDateString.isNotBlank() && sub.endDateString < todayIst) return false
            if (sub.totalMeals > 0 && sub.remainingMeals <= 0) return false
            return true
        }

        fun todayDateString(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun formatShortDate(date: Date?): String {
            if (date == null) return "Pending sync"
            return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
        }

        private const val REFERRAL_PREFS = "balaji_referral_prefs"

        fun getLocalReferredBy(context: Context?, uid: String): String {
            if (context == null || uid.isBlank()) return ""
            return context.getSharedPreferences(REFERRAL_PREFS, Context.MODE_PRIVATE)
                .getString("referred_by_$uid", "").orEmpty()
        }

        fun saveLocalReferredBy(context: Context?, uid: String, code: String) {
            if (context == null || uid.isBlank() || code.isBlank()) return
            context.getSharedPreferences(REFERRAL_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString("referred_by_$uid", code.trim().uppercase())
                .apply()
        }
    }
}
