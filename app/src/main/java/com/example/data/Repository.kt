package com.example.data

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.example.R

object Repository {
    private const val TAG = "BalajiRepository"

    val SUPER_ADMIN_EMAILS = listOf(
        "vijaykumawat772787@gmail.com",
        "vijaykumawat3666@gmail.com",
        "theprinthous3666@gmail.com"
    )

    fun getFirestore(context: Context): FirebaseFirestore {
        val dbId = context.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId)
    }

    suspend fun fetchOrCreateUserProfile(context: Context, uid: String, email: String, name: String): UserProfile {
        val db = getFirestore(context)
        val docRef = db.collection("users").document(uid)
        val snapshot = docRef.get().await()

        val initialRole = if (SUPER_ADMIN_EMAILS.contains(email.lowercase())) {
            "super_admin"
        } else {
            "customer"
        }

        val generatedCode = "BALAJI-${uid.take(6).uppercase()}"

        if (snapshot.exists()) {
            val profile = snapshot.toObject(UserProfile::class.java)
            if (profile != null) {
                if (SUPER_ADMIN_EMAILS.contains(email.lowercase()) && profile.role != "super_admin") {
                    docRef.update("role", "super_admin").await()
                    return profile.copy(role = "super_admin")
                }
                if (profile.referralCode.isEmpty()) {
                    docRef.update("referralCode", generatedCode).await()
                    return profile.copy(referralCode = generatedCode)
                }
                return profile
            }
        }

        val newProfile = UserProfile(
            uid = uid,
            email = email,
            displayName = name.ifEmpty { "Balaji User" },
            role = initialRole,
            factoryName = "Bagru Industrial Area",
            factoryGate = "Gate 1",
            referralCode = generatedCode
        )
        docRef.set(newProfile).await()
        return newProfile
    }

    suspend fun updateUserRole(context: Context, uid: String, newRole: String) {
        val db = getFirestore(context)
        db.collection("users").document(uid).update("role", newRole).await()
    }

    suspend fun createPayment(context: Context, userId: String, amount: Double, utr: String) {
        val db = getFirestore(context)
        val payment = PaymentRecord(
            userId = userId,
            amount = amount,
            utr = utr,
            status = "Pending"
        )
        db.collection("payments").add(payment).await()
    }

    suspend fun getReferralSettings(context: Context): Double {
        val db = getFirestore(context)
        try {
            val doc = db.collection("business_settings").document("referral_config").get().await()
            if (doc.exists()) {
                val settings = doc.toObject(ReferralSettings::class.java)
                return settings?.commissionPerRenewal ?: 8.0
            }
        } catch (e: Exception) {
            // Default 8.0
        }
        return 8.0
    }

    suspend fun updateReferralSettings(context: Context, commission: Double) {
        val db = getFirestore(context)
        val settings = ReferralSettings(commissionPerRenewal = commission)
        db.collection("business_settings").document("referral_config").set(settings).await()
    }
}
