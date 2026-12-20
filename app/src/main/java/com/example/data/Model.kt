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
    val factoryName: String = "",
    val factoryGate: String = "",
    val referralCode: String = "",
    val referredBy: String = "",
    val walletBalance: Double = 0.0,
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
    val durationDays: Int = 30,
    val totalMeals: Int = 0,
    val price: Double = 0.0,
    val shift: String = "Both", // Morning, Evening, Both
    val morningAvailable: Boolean = true,
    val eveningAvailable: Boolean = true,
    val morningTiming: String = "12:30 PM – 2:00 PM",
    val eveningTiming: String = "7:00 PM – 9:00 PM",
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
    val planPrice: Double = 0.0,
    val durationDays: Int = 30,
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
    val customerName: String = "",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val factoryId: String = "",
    val factory: String = "",
    val gate: String = "",
    val shift: String = "Morning", // Morning, Evening
    val mealDetails: String = "",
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
    val amount: Double = 0.0,
    val utr: String = "",
    val proofNote: String = "",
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
    val category: String = "Food", // Food, Service
    val rating: Int = 5,
    val comment: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected, Hidden
    val adminReply: String = "",
    val hidden: Boolean = false,
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "CREDIT", // CREDIT, DEBIT
    val amount: Double = 0.0,
    val title: String = "",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "", // Specific UID or "ALL"
    val title: String = "",
    val body: String = "",
    val type: String = "general", // subscription, payment, delivery, holiday, support, announcement
    @get:PropertyName("isRead")
    @PropertyName("isRead")
    val isRead: Boolean = false,
    @ServerTimestamp val createdAt: Date? = null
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
    val whatsappNumber: String = "",
    val supportEmail: String = "",
    val upiId: String = "",
    val upiAccountName: String = "Balaji Tiffin",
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
    val referredUserId: String = "",
    val referredUserName: String = "",
    val renewalCount: Int = 0,
    val commissionEarned: Double = 8.0,
    val status: String = "Credited",
    @ServerTimestamp val createdAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralSettings(
    @DocumentId val id: String = "config",
    val commissionPerRenewal: Double = 8.0
)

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
    val partnerId: String = "",
    val partnerName: String = "",
    val factoryId: String = "",
    val factoryName: String = "",
    val requestType: String = "Tiffin Quantity", // Tiffin Quantity, Insufficient Meal, Delivery Issue, Operational Issue
    val requestedQty: Int = 0,
    val description: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected, Completed
    val adminResponse: String = "",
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
    val location: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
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
