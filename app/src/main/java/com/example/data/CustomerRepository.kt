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

class CustomerRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(Repository.getFirestore(context))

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

    suspend fun updateCustomerProfile(
        uid: String,
        displayName: String,
        phone: String,
        address: String,
        factoryName: String,
        factoryGate: String,
        photoUrl: String
    ): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanName = displayName.trim()
        require(cleanName.length >= 2) { "Please enter your full name." }
        val payload = hashMapOf<String, Any>(
            "displayName" to cleanName,
            "phone" to phone.trim(),
            "address" to address.trim(),
            "factoryName" to factoryName.trim(),
            "factoryGate" to factoryGate.trim(),
            "photoUrl" to photoUrl.trim()
        )
        db.collection("users").document(verifiedUid).update(payload).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun applyReferralCodeOnce(uid: String, code: String): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        val cleanCode = code.trim().uppercase()
        require(cleanCode.length >= 4) { "Enter a valid referral code." }
        val userRef = db.collection("users").document(verifiedUid)
        val snapshot = userRef.get().await()
        val ownCode = snapshot.getString("referralCode").orEmpty().uppercase()
        val existing = snapshot.getString("referredBy").orEmpty()
        require(existing.isBlank()) { "A referral code is already applied to your account." }
        require(cleanCode != ownCode) { "You cannot apply your own referral code." }
        userRef.update("referredBy", cleanCode).await()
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

    suspend fun markNotificationRead(uid: String, notification: AppNotification): Result<Unit> = runCatching {
        val verifiedUid = requireUserId(uid)
        if (notification.userId == verifiedUid && !notification.isRead && notification.id.isNotBlank()) {
            db.collection("notifications").document(notification.id)
                .update("isRead", true)
                .await()
        }
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    companion object {
        private const val TAG = "CustomerRepository"

        fun todayDateString(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun formatShortDate(date: Date?): String {
            if (date == null) return "Pending sync"
            return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
        }
    }
}
