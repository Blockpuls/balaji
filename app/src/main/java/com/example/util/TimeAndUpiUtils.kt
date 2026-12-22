package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.UpiAccount
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimeAndUpiUtils {
    private val IST_TZ: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")
    const val TEN_MINUTES_MS: Long = 10L * 60L * 1000L

    fun todayIstDateString(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = IST_TZ
        return sdf.format(Date(nowMillis))
    }

    fun currentIstDisplayTime(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a 'IST'", Locale.US)
        sdf.timeZone = IST_TZ
        return sdf.format(Date(nowMillis))
    }

    fun istHourOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(IST_TZ)
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    /** Morning shift QR/OTP becomes available after 04:00 AM IST. */
    fun isMorningQrOpen(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return istHourOfDay(nowMillis) >= 4
    }

    /** Evening shift QR/OTP becomes available after 01:00 PM (13:00) IST. */
    fun isEveningQrOpen(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return istHourOfDay(nowMillis) >= 13
    }

    fun isShiftQrOpen(shift: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return when {
            shift.equals("Evening", ignoreCase = true) -> isEveningQrOpen(nowMillis)
            shift.equals("Morning", ignoreCase = true) -> isMorningQrOpen(nowMillis)
            else -> isMorningQrOpen(nowMillis)
        }
    }

    /** Returns true when current IST time is AM (00:00 - 11:59), false when PM (12:00 - 23:59). */
    fun isCurrentShiftAm(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return istHourOfDay(nowMillis) < 12
    }

    /** Returns "Morning" during AM IST hours and "Evening" during PM IST hours. */
    fun currentAmPmShift(nowMillis: Long = System.currentTimeMillis()): String {
        return if (isCurrentShiftAm(nowMillis)) "Morning" else "Evening"
    }

    fun shiftAvailabilityLabel(shift: String, nowMillis: Long = System.currentTimeMillis()): String {
        return if (shift.equals("Evening", ignoreCase = true)) {
            if (isEveningQrOpen(nowMillis)) "Evening QR/OTP Active (1:00 PM IST+)"
            else "Available after 1:00 PM IST"
        } else {
            if (isMorningQrOpen(nowMillis)) "Morning QR/OTP Active (4:00 AM IST+)"
            else "Available after 4:00 AM IST"
        }
    }

    /**
     * Deterministic sequential 10-minute UPI rotation.
     * Uses shared UTC epoch window / 10 minutes so all clients pick the same slot
     * in sequence order when using the same timestamp.
     */
    fun pickActiveUpiForTimestamp(
        accounts: List<UpiAccount>,
        nowMillis: Long = System.currentTimeMillis()
    ): UpiAccount? {
        val activeOrdered = accounts
            .filter { it.active && it.upiId.isNotBlank() }
            .sortedWith(compareBy<UpiAccount>({ it.sequence }, { it.id }))
        if (activeOrdered.isEmpty()) return null
        val slot = (nowMillis / TEN_MINUTES_MS)
        val idx = ((slot % activeOrdered.size) + activeOrdered.size) % activeOrdered.size
        return activeOrdered[idx.toInt()]
    }

    fun currentRotationWindowId(nowMillis: Long = System.currentTimeMillis()): Long {
        return nowMillis / TEN_MINUTES_MS
    }

    fun secondsRemainingInRotationWindow(nowMillis: Long = System.currentTimeMillis()): Long {
        val elapsed = nowMillis % TEN_MINUTES_MS
        return ((TEN_MINUTES_MS - elapsed) / 1000L).coerceAtLeast(0L)
    }

    /** Builds a standard UPI payment deep link intent URI. */
    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amount: Double,
        note: String
    ): Uri {
        val amtFormatted = String.format(Locale.US, "%.2f", amount.coerceAtLeast(0.0))
        return Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId.trim())
            .appendQueryParameter("pn", payeeName.trim().ifBlank { "Balaji Tiffin" })
            .appendQueryParameter("am", amtFormatted)
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", note.trim().take(48))
            .build()
    }

    fun launchUpiApp(
        context: Context,
        upiId: String,
        payeeName: String,
        amount: Double,
        note: String,
        targetPackage: String? = null
    ): Result<Unit> {
        return try {
            val uri = buildUpiPaymentUri(upiId, payeeName, amount, note)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val finalIntent = if (!targetPackage.isNullOrBlank() &&
                intent.resolveActivity(context.packageManager) == null
            ) {
                Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Pay via UPI").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                if (targetPackage.isNullOrBlank()) {
                    Intent.createChooser(intent, "Pay via UPI").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else intent
            }
            context.startActivity(finalIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openInGoogleMaps(
        context: Context,
        lat: Double,
        lng: Double,
        label: String = ""
    ): Result<Unit> {
        return try {
            val encodedLabel = Uri.encode(label.ifBlank { "Balaji Tiffin Location" })
            val uri = if (lat != 0.0 || lng != 0.0) {
                Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
            } else {
                Uri.parse("geo:0,0?q=$encodedLabel")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun normalizeAddressKey(address: String, city: String = "", pinCode: String = ""): String {
        return listOf(address, city, pinCode)
            .joinToString(" ")
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
    }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        if ((lat1 == 0.0 && lng1 == 0.0) || (lat2 == 0.0 && lng2 == 0.0)) return Double.MAX_VALUE
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * c
    }

    const val DEFAULT_UPI_ID: String = "paytmqr5ga4pv@ptys"
    const val DEFAULT_MERCHANT_NAME: String = "Balaji Tiffin"

    /**
     * Exact day-wise pricing formula:
     * Final Price = (30 Days Plan Price ÷ 30) × Selected Days (rounded HALF_UP to 2 decimals)
     */
    fun calculateMonthlyDayWisePrice(
        monthlyPrice: Double,
        selectedDays: Int,
        mealQuantity: Int = 1
    ): Double {
        if (monthlyPrice <= 0.0 || selectedDays <= 0) return 0.0
        val base = BigDecimal.valueOf(monthlyPrice)
        val perDay = base.divide(BigDecimal.valueOf(30), 10, RoundingMode.HALF_UP)
        val total = perDay
            .multiply(BigDecimal.valueOf(selectedDays.toLong()))
            .multiply(BigDecimal.valueOf(mealQuantity.coerceAtLeast(1).toLong()))
            .setScale(2, RoundingMode.HALF_UP)
        return total.toDouble()
    }

    /** Formats INR cleanly: whole integers as ₹4,000 and fractional as ₹933.33 */
    fun formatInr(amount: Double): String {
        val rounded = BigDecimal.valueOf(amount.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        val isWhole = rounded.stripTrailingZeros().scale() <= 0
        nf.minimumFractionDigits = if (isWhole) 0 else 2
        nf.maximumFractionDigits = if (isWhole) 0 else 2
        return "₹${nf.format(rounded)}"
    }

    fun calculatePlanPayable(
        baseDailyOrPerShiftPrice: Double,
        durationDays: Int,
        shift: String,
        mealQuantity: Int = 1,
        baseDurationDays: Int = 30
    ): Pair<Int, Double> {
        val qty = mealQuantity.coerceAtLeast(1)
        val days = durationDays.coerceAtLeast(1)
        val shiftsPerDay = if (shift.equals("Both", ignoreCase = true)) 2 else 1
        val totalMeals = days * shiftsPerDay * qty
        val safeBaseDuration = baseDurationDays.coerceAtLeast(1)
        val total = if (safeBaseDuration == 30) {
            calculateMonthlyDayWisePrice(baseDailyOrPerShiftPrice, days, qty)
        } else {
            BigDecimal.valueOf(baseDailyOrPerShiftPrice)
                .divide(BigDecimal.valueOf(safeBaseDuration.toLong()), 10, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(days.toLong()))
                .multiply(BigDecimal.valueOf(qty.toLong()))
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()
        }
        return totalMeals to total
    }

    fun resolvePlanReferralReward(
        plan: com.example.data.SubscriptionPlan,
        referrerRole: String,
        shift: String,
        fallbackRate: Double
    ): Double {
        val isPartner = referrerRole.equals("delivery_partner", ignoreCase = true)
        val specific = when {
            isPartner && shift.equals("Morning", ignoreCase = true) -> plan.morningPartnerReward
            isPartner && shift.equals("Evening", ignoreCase = true) -> plan.eveningPartnerReward
            isPartner -> if (plan.partnerReferralReward > 0) plan.partnerReferralReward
                else plan.morningPartnerReward + plan.eveningPartnerReward
            shift.equals("Morning", ignoreCase = true) -> plan.morningCustomerReward
            shift.equals("Evening", ignoreCase = true) -> plan.eveningCustomerReward
            else -> if (plan.customerReferralReward > 0) plan.customerReferralReward
                else plan.morningCustomerReward + plan.eveningCustomerReward
        }
        return if (specific > 0.0) specific else if (isPartner && plan.partnerReferralReward > 0) plan.partnerReferralReward
            else if (!isPartner && plan.customerReferralReward > 0) plan.customerReferralReward
            else fallbackRate
    }
}
