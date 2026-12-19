package com.example.data

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "customer", // customer, delivery_partner, super_admin
    val phone: String = "",
    val factoryName: String = "",
    val factoryGate: String = "",
    val referralCode: String = "",
    val referredBy: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val durationDays: Int = 30,
    val price: Double = 0.0,
    val shift: String = "Both"
)

@IgnoreExtraProperties
data class CustomerSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planName: String = "",
    val remainingMeals: Int = 30,
    val totalMeals: Int = 30,
    val renewalCount: Int = 0,
    val status: String = "Active", // Active, Expired, Pending
    @ServerTimestamp val startDate: Date? = null
)

@IgnoreExtraProperties
data class DeliveryOrder(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val factory: String = "Bagru Industrial Area",
    val gate: String = "Gate 1",
    val shift: String = "Morning", // Morning, Evening
    val assignedPartnerId: String = "",
    val status: String = "Assigned", // Assigned, Picked Up, Completed, Failed
    val verificationCode: String = "123456",
    @ServerTimestamp val date: Date? = null
)

@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val utr: String = "",
    val status: String = "Pending", // Pending, Approved, Rejected
    @ServerTimestamp val createdAt: Date? = null
)

@IgnoreExtraProperties
data class KitchenProduction(
    @DocumentId val id: String = "",
    val morningCount: Int = 0,
    val eveningCount: Int = 0,
    val bothCount: Int = 0,
    val totalMeals: Int = 0,
    val dateString: String = ""
)

@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val itemName: String = "",
    val stockQty: Double = 0.0,
    val unit: String = "Kg"
)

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

@IgnoreExtraProperties
data class ReferralSettings(
    @DocumentId val id: String = "config",
    val commissionPerRenewal: Double = 8.0
)
