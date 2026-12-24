package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "customer", // customer, delivery_partner, super_admin
    val phone: String = "",
    val address: String = "",
    val photoUrl: String = "",
    val factoryId: String = "",
    val factoryName: String = "",
    val factoryGate: String = "",
    val assignedFactoryId: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationCaptured: Boolean = false,
    val referralCode: String = "",
    val referredBy: String = "",
    val registrationCompleted: Boolean = true,
    val walletBalance: Double = 0.0,
    val referralEarnings: Double = 0.0,
    val accountStatus: String = "Active", // Active, Deactivated, Blocked
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val mealDetails: String = "",
    val photoUrl: String = "",
    val durationDays: Int = 30,
    val totalMeals: Int = 0,
    val price: Double = 0.0,
    val shift: String = "Both", // Morning, Evening, Both
    val morningAvailable: Boolean = true,
    val eveningAvailable: Boolean = true,
    val morningTiming: String = "12:30 PM – 2:00 PM",
    val eveningTiming: String = "7:00 PM – 9:00 PM",
    val applicableFactoryIds: List<String> = emptyList(), // empty = all factories
    val customerReferralReward: Double = 0.0,
    val partnerReferralReward: Double = 0.0,
    val morningCustomerReward: Double = 0.0,
    val eveningCustomerReward: Double = 0.0,
    val morningPartnerReward: Double = 0.0,
    val eveningPartnerReward: Double = 0.0,
    val displayOrder: Int = 0,
    val holidayRules: String = "",
    val badge: String = "",
    val active: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class CustomerSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = "",
    val planName: String = "",
    val shift: String = "Both",
    val remainingMeals: Int = 0,
    val consumedMeals: Int = 0,
    val totalMeals: Int = 0,
    val balanceAmount: Double = 0.0,
    val renewalCount: Int = 0,
    val status: String = "Pending", // Active, Pending, Rejected, Expired, Cancelled
    val endDateString: String = "",
    val purchaseDateString: String = "",
    val planPrice: Double = 0.0,
    val durationDays: Int = 30,
    val selectedDurationDays: Int = 30,
    val mealQuantity: Int = 1,
    val totalPayable: Double = 0.0,
    val referralRewardSnapshot: Double = 0.0,
    val beneficiaryName: String = "",
    val beneficiaryPhone: String = "",
    val beneficiaryFactoryId: String = "",
    val beneficiaryFactoryName: String = "",
    val beneficiaryAddress: String = "",
    val beneficiaryLat: Double = 0.0,
    val beneficiaryLng: Double = 0.0,
    val universalCodeId: String = "",
    val holidayRules: String = "",
    val morningTiming: String = "12:30 PM – 2:00 PM",
    val eveningTiming: String = "7:00 PM – 9:00 PM",
    @ServerTimestamp val startDate: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryOrder(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val bookedByUserId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val customerLat: Double = 0.0,
    val customerLng: Double = 0.0,
    val beneficiaryName: String = "",
    val beneficiaryPhone: String = "",
    val factoryId: String = "",
    val factory: String = "",
    val gate: String = "",
    val shift: String = "Morning", // Morning, Evening
    val mealDetails: String = "",
    val quantity: Int = 1,
    val groupCode: String = "", // shared code for same-factory multi-beneficiary batch verification
    val universalCodeId: String = "", // approved universal code for different-factory booking
    val instructions: String = "",
    val assignedPartnerId: String = "",
    val partnerName: String = "",
    val partnerPhone: String = "",
    val status: String = "Assigned", // Assigned, Accepted, Picked Up, Out for Delivery, Completed, Failed
    val verificationCode: String = "",
    val codeExpired: Boolean = false,
    val subscriptionActive: Boolean = true,
    val holidayApproved: Boolean = false,
    val dateString: String = "",
    @ServerTimestamp val date: Date? = null,
    @ServerTimestamp val completedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = "",
    val planName: String = "",
    val shift: String = "Both",
    val durationDays: Int = 30,
    val selectedDurationDays: Int = 30,
    val mealQuantity: Int = 1,
    val amount: Double = 0.0,
    val expectedAmountSnapshot: Double = 0.0,
    val utr: String = "",
    val proofNote: String = "",
    val screenshotNote: String = "",
    val screenshotUrl: String = "", // Only real uploaded HTTPS URLs; never raw local device URIs
    val paymentMethod: String = "UPI", // UPI_QR, DIRECT_UPI, Manual
    val assignedUpiDocId: String = "",
    val assignedUpiId: String = "",
    val assignedUpiAccountName: String = "",
    val beneficiaryName: String = "",
    val beneficiaryPhone: String = "",
    val beneficiaryFactoryId: String = "",
    val beneficiaryFactoryName: String = "",
    val beneficiaryAddress: String = "",
    val universalCodeId: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected, Refunded
    val type: String = "UPI", // UPI, Manual, Refund, Adjustment
    val rejectionReason: String = "",
    val refundReason: String = "",
    val referencePaymentId: String = "",
    val receiptNumber: String = "",
    val verifiedBy: String = "",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val verifiedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subscriptionId: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val shift: String = "Both",
    val reason: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected
    val adminRemark: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Delivery",
    val description: String = "",
    val status: String = "Pending", // Pending, In Progress, Resolved, Rejected
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class FoodReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val authorRole: String = "customer", // customer, super_admin
    val isOfficialAdminReview: Boolean = false,
    val category: String = "Food", // Food, Service
    val rating: Int = 5,
    val comment: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected, Hidden, Removed
    val adminReply: String = "",
    val hidden: Boolean = false,
    val removed: Boolean = false,
    val removedReason: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "CREDIT", // CREDIT, DEBIT
    val category: String = "WALLET", // WALLET, REFERRAL, REFUND_REVERSAL
    val amount: Double = 0.0,
    val title: String = "",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "", // Specific UID, "ALL", or "PARTNERS"
    val title: String = "",
    val body: String = "",
    val type: String = "general", // subscription, payment, delivery, holiday, support, announcement, referral, menu, beneficiary
    val dedupeKey: String = "",
    @get:PropertyName("isRead")
    @PropertyName("isRead")
    val isRead: Boolean = false,
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationReadReceipt(
    @DocumentId val id: String = "", // "{uid}_{notifId}"
    val userId: String = "",
    val notificationId: String = "",
    @ServerTimestamp val readAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class DailyMenuItem(
    @DocumentId val id: String = "",
    val dayLabel: String = "",
    val planCategory: String = "Halka Fulka",
    val lunchItems: String = "",
    val dinnerItems: String = "",
    val description: String = "",
    val shift: String = "Both", // Morning, Evening, Both
    val dateString: String = "",
    val imageUrl: String = "",
    val isSpecial: Boolean = false,
    val isHolidayMenu: Boolean = false,
    val published: Boolean = true,
    val sortOrder: Int = 0
)

@Keep
@IgnoreExtraProperties
data class CustomerFeatureConfig(
    @DocumentId val id: String = "app_config",
    val appName: String = "Balaji Tiffin",
    val bannerText: String = "",
    val contactPhone: String = "",
    val whatsappNumber: String = "7727879055",
    val supportEmail: String = "vijaykumawat772787@gmail.com",
    val upiId: String = "paytmqr5ga4pv@ptys",
    val upiAccountName: String = "Balaji Tiffin",
    val defaultQrUrl: String = "", // HTTPS URL set by Admin; blank uses built-in default QR or dynamic UPI QR
    val paymentInstructions: String = "",
    val holidayRules: String = "",
    val subscriptionRules: String = "",
    val morningTiming: String = "12:30 PM – 2:00 PM",
    val eveningTiming: String = "7:00 PM – 9:00 PM",
    val maxHolidayDaysPerMonth: Int = 0,
    val referralsEnabled: Boolean = true,
    val walletEnabled: Boolean = true,
    val holidaysEnabled: Boolean = true,
    val reviewsEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class KitchenProduction(
    @DocumentId val id: String = "",
    val morningCount: Int = 0,
    val eveningCount: Int = 0,
    val bothCount: Int = 0,
    val totalMeals: Int = 0,
    val dateString: String = ""
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val itemName: String = "",
    val stockQty: Double = 0.0,
    val unit: String = "Kg"
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerId: String = "", // Customer or Delivery Partner UID
    val referrerType: String = "customer", // customer, delivery_partner
    val referrerCode: String = "",
    val referredUserId: String = "",
    val referredUserName: String = "",
    val referredUserEmail: String = "",
    val referredUserPhone: String = "",
    val planActive: Boolean = false,
    val paymentId: String = "",
    val planId: String = "",
    val planName: String = "",
    val shift: String = "Both",
    val durationDays: Int = 30,
    val renewalCount: Int = 0,
    val commissionEarned: Double = 0.0,
    val entryType: String = "CREDIT", // SIGNUP, CREDIT, REVERSAL
    val reason: String = "",
    val status: String = "Approved", // Signed Up, Pending, Approved, Credited, Paid, Reversed, Rejected
    @ServerTimestamp val createdAt: Date? = null,
    val paidAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralWithdrawal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userRole: String = "customer", // customer, delivery_partner
    val userName: String = "",
    val userPhone: String = "",
    val upiId: String = "",
    val amount: Double = 0.0,
    val status: String = "Pending", // Pending, Paid, Rejected
    val utr: String = "",
    val rejectionReason: String = "",
    val paidBy: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    val paidAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralSettings(
    @DocumentId val id: String = "referral_config",
    val enabled: Boolean = true,
    val rate30Days: Double = 200.0,
    val rate15Days: Double = 100.0,
    val rate7Days: Double = 30.0,
    val rate3Days: Double = 24.0,
    val rate1Day: Double = 8.0,
    val commissionPerRenewal: Double = 200.0,
    val partnerCommissionPerRenewal: Double = 200.0
) {
    fun rateForDuration(durationDays: Int): Double = when {
        durationDays >= 30 -> rate30Days
        durationDays >= 15 -> rate15Days
        durationDays >= 7 -> rate7Days
        durationDays >= 3 -> rate3Days
        durationDays >= 1 -> rate1Day
        else -> 0.0
    }
}

@Keep
@IgnoreExtraProperties
data class DeliveryPartnerProfile(
    @DocumentId val uid: String = "",
    val name: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val status: String = "Active", // Pending, Active, Suspended, Inactive, Rejected
    val assignedFactoryId: String = "",
    val assignedFactoryName: String = "",
    val assignedFactoryLocation: String = "",
    val assignedFactoryIds: List<String> = emptyList(),
    val disabledFactoryIds: List<String> = emptyList(),
    val assignedRoutes: String = "",
    val morningTiming: String = "12:30 PM – 2:00 PM",
    val eveningTiming: String = "7:00 PM – 9:00 PM",
    val perDeliveryRate: Double = 0.0,
    val earningsConfigured: Boolean = false,
    val shiftPinEnabled: Boolean = false,
    val shiftPinHash: String = "",
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class FactoryRequest(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterRole: String = "delivery_partner", // customer, delivery_partner
    val partnerId: String = "",
    val partnerName: String = "",
    val factoryId: String = "",
    val factoryName: String = "",
    val address: String = "",
    val city: String = "Jaipur",
    val pinCode: String = "303007",
    val contactPerson: String = "",
    val contactPhone: String = "",
    val reason: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val requestType: String = "Tiffin Quantity", // Add Factory, Tiffin Quantity, Insufficient Meal, Delivery Issue, Operational Issue
    val requestedQty: Int = 0,
    val description: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected, Completed
    val adminResponse: String = "",
    val rejectionReason: String = "",
    val createdFactoryId: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerEarningRecord(
    @DocumentId val id: String = "",
    val partnerId: String = "",
    val dateString: String = "",
    val completedDeliveries: Int = 0,
    val amount: Double = 0.0,
    val incentiveAmount: Double = 0.0,
    val description: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class PartnerPayoutRecord(
    @DocumentId val id: String = "",
    val partnerId: String = "",
    val amount: Double = 0.0,
    val periodLabel: String = "",
    val status: String = "Pending", // Pending, Paid, Rejected
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class VerificationLog(
    @DocumentId val id: String = "",
    val partnerId: String = "",
    val customerId: String = "",
    val factoryId: String = "",
    val deliveryOrderId: String = "",
    val groupCode: String = "",
    val verifiedQuantity: Int = 1,
    val dateString: String = "",
    val shift: String = "",
    val result: String = "FAILED", // SUCCESS, FAILED
    val failureReason: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class Factory(
    @DocumentId val id: String = "",
    val name: String = "",
    val address: String = "",
    val city: String = "Jaipur",
    val pinCode: String = "303007",
    val location: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val contactName: String = "",
    val contactPhone: String = "",
    val collectionPoint: String = "Main Gate Collection Point",
    val deliveryQrCode: String = "",
    val assignedPartnerIds: List<String> = emptyList(),
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class HolidayRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val dateString: String = "",
    val factoryId: String = "", // empty = common holiday
    val factoryName: String = "",
    val shift: String = "Both",
    val reason: String = "",
    val mealAdjustmentRule: String = "Extend subscription by 1 meal",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val actionType: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    val reason: String = "",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

/** Public-safe UPI entry rotated every 10 minutes. Internal admin label lives in upi_accounts_admin. */
@Keep
@IgnoreExtraProperties
data class UpiAccount(
    @DocumentId val id: String = "",
    val upiId: String = "",
    val accountName: String = "",
    val qrImageUrl: String = "",
    val active: Boolean = true,
    val sequence: Int = 1,
    @ServerTimestamp val createdAt: Date? = null
)

/** Admin-only metadata for a UPI account so internalName is never exposed to customers. */
@Keep
@IgnoreExtraProperties
data class UpiAccountAdminMeta(
    @DocumentId val id: String = "",
    val internalName: String = "",
    val adminNotes: String = "",
    @ServerTimestamp val updatedAt: Date? = null
)

/** Admin-approved Universal Code for cross-factory beneficiary bookings. */
@Keep
@IgnoreExtraProperties
data class UniversalCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val ownerUserId: String = "",
    val ownerName: String = "",
    val allowedFactoryIds: List<String> = emptyList(), // empty = all factories
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val active: Boolean = true,
    val revoked: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

/** Admin-only active dispatch code document stored at dispatch_codes/active. */
@Keep
@IgnoreExtraProperties
data class DispatchCodeRecord(
    @DocumentId val id: String = "active",
    val activeCode: String = "",
    val active: Boolean = false,
    val used: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val createdBy: String = "",
    val usedByPartnerId: String = "",
    val usedByPartnerName: String = "",
    val batchId: String = "",
    val version: Int = 1,
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val usedAt: Date? = null
)

/** Per-factory item inside a Bulk Dispatch Batch. */
@Keep
@IgnoreExtraProperties
data class DispatchBatchFactoryItem(
    val factoryId: String = "",
    val factoryName: String = "",
    val collectionPoint: String = "Main Gate Collection Point",
    val expectedQty: Int = 0,
    val receivedQty: Int = 0,
    val shortageQty: Int = 0,
    val deliveredQty: Int = 0,
    val missingQty: Int = 0,
    val shortReason: String = "",
    val deliveryStatus: String = "OUT_FOR_DELIVERY", // OUT_FOR_DELIVERY, DELIVERED
    val verificationMethod: String = "", // QR, CODE
    val deliveredAtMillis: Long = 0L
)

/** Batch-wise bulk dispatch document stored in dispatch_batches. */
@Keep
@IgnoreExtraProperties
data class DispatchBatch(
    @DocumentId val id: String = "",
    val batchCode: String = "",
    val partnerId: String = "",
    val partnerName: String = "",
    val dateString: String = "",
    val session: String = "Morning", // Morning, Evening
    val dispatchTimeMillis: Long = 0L,
    val status: String = "OUT_FOR_DELIVERY", // OUT_FOR_DELIVERY, PARTIALLY_DELIVERED, DELIVERED
    val factoryIds: List<String> = emptyList(),
    val items: List<DispatchBatchFactoryItem> = emptyList(),
    val totalExpected: Int = 0,
    val totalReceived: Int = 0,
    val totalShortage: Int = 0,
    val totalDelivered: Int = 0,
    val extraAllowed: Boolean = false,
    val dispatchCodeMasked: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val completedAt: Date? = null
)

/** Computed live per-factory daily tiffin summary (not stored separately in Firestore). */
data class FactoryDailyStats(
    val factoryId: String,
    val factoryName: String,
    val activeCustomers: Int,
    val morningQty: Int,
    val eveningQty: Int,
    val holidayPausedCustomers: Int,
    val totalRequiredTiffins: Int,
    val readyTiffins: Int,
    val dispatchedTiffins: Int,
    val deliveredTiffins: Int,
    val remainingTiffins: Int
)
