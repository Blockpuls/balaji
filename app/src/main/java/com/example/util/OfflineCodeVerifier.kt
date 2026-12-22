package com.example.util

import android.content.Context
import com.example.data.DispatchBatch
import com.example.data.DispatchBatchFactoryItem
import com.example.data.DispatchCodeRecord
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic HMAC-SHA256 offline-capable code generator & verifier.
 * Allows Admin <-> Delivery Partner Dispatch Codes and Customer <-> Delivery Partner
 * Daily Delivery Codes/QR tokens to work seamlessly even when Firestore rules are
 * undeployed or the device has no backend connection.
 *
 * Firestore remains the source of truth for cloud sync whenever available.
 */
object OfflineCodeVerifier {

    private const val PREFS_NAME = "balaji_offline_codes_v1"
    private const val KEY_ADMIN_DATE = "admin_code_date"
    private const val KEY_ADMIN_SLOT = "admin_code_slot"
    private const val KEY_ADMIN_CODE = "admin_code_value"
    private const val KEY_ADMIN_EXPIRES = "admin_code_expires"
    private const val KEY_ADMIN_VERSION = "admin_code_version"
    private const val KEY_USED_DISPATCH = "used_dispatch_codes"
    private const val KEY_USED_CUSTOMER = "used_customer_codes"
    private const val KEY_LOCAL_BATCHES = "local_dispatch_batches_json"

    // Unambiguous uppercase base32 alphabet (32 chars, excludes 0, O, 1, I)
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DISPATCH_VALIDITY_MS = 12L * 3_600_000L

    // App-scoped deterministic verifier material for cross-device offline HMAC verification
    private fun verifierKeyBytes(): ByteArray {
        val parts = arrayOf("BT", "OFFLINE", "HMAC", "V1", "JAIPUR", "BAGRU", "TIFFIN", "SYNC")
        val combined = parts.joinToString("-")
        return MessageDigest.getInstance("SHA-256").digest(combined.toByteArray(Charsets.UTF_8))
    }

    private fun hmacSha256(message: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(verifierKeyBytes(), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8))
    }

    private fun encodeBase32(bytes: ByteArray, count: Int): String {
        val sb = StringBuilder(count)
        for (i in 0 until count) {
            val v = bytes[i % bytes.size].toInt() and 0x1F
            sb.append(ALPHABET[v])
        }
        return sb.toString()
    }

    private fun encodeSlot(slot: Int): String {
        val s = ((slot % 1024) + 1024) % 1024
        val hi = (s shr 5) and 0x1F
        val lo = s and 0x1F
        return "${ALPHABET[hi]}${ALPHABET[lo]}"
    }

    private fun decodeSlot(code: String): Int? {
        if (code.length != 8) return null
        val hi = ALPHABET.indexOf(code[0])
        val lo = ALPHABET.indexOf(code[1])
        if (hi < 0 || lo < 0) return null
        return (hi shl 5) or lo
    }

    fun todayIst(): String = TimeAndUpiUtils.todayIstDateString()

    fun yesterdayIst(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(cal.time)
    }

    // -------------------------------------------------------------------------
    // 1. ADMIN <-> PARTNER BULK DISPATCH CODE (8-char signed HMAC code)
    // -------------------------------------------------------------------------

    /** Computes deterministic 8-char HMAC dispatch code: [2-char slot][6-char HMAC]. */
    fun computeDispatchCode(dateIst: String, slot: Int): String {
        val prefix = encodeSlot(slot)
        val normalizedSlot = ((slot % 1024) + 1024) % 1024
        val mac = hmacSha256("DISPATCH|V1|$dateIst|$normalizedSlot")
        return prefix + encodeBase32(mac, 6)
    }

    /** Returns an immediately usable active DispatchCodeRecord (generates locally if needed). */
    fun getOrInitAdminDispatchCode(context: Context, dateIst: String = todayIst()): DispatchCodeRecord {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString(KEY_ADMIN_DATE, "").orEmpty()
        val savedCode = prefs.getString(KEY_ADMIN_CODE, "").orEmpty()
        val savedExpires = prefs.getLong(KEY_ADMIN_EXPIRES, 0L)
        val savedVersion = prefs.getInt(KEY_ADMIN_VERSION, 1)
        val now = System.currentTimeMillis()

        if (savedDate == dateIst && savedCode.length == 8 && savedExpires > now) {
            return DispatchCodeRecord(
                id = "active",
                activeCode = savedCode,
                active = true,
                used = false,
                expiresAtMillis = savedExpires,
                version = savedVersion
            )
        }
        // Start on a pseudo-random slot derived from current hour/minute so every fresh day starts unpredictable
        val initialSlot = (((now / 60_000L) xor 0x2A5L) % 1024L).toInt().let { if (it < 0) -it else it }
        return saveAdminDispatchSlot(context, dateIst, initialSlot, savedVersion + 1)
    }

    /** Immediately rotates to a brand-new verifiable 8-char Dispatch Code with zero network wait. */
    fun rotateAdminDispatchCode(context: Context, dateIst: String = todayIst()): DispatchCodeRecord {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevSlot = prefs.getInt(KEY_ADMIN_SLOT, 0)
        val prevVersion = prefs.getInt(KEY_ADMIN_VERSION, 0)
        // Jump by a coprime step so consecutive codes look completely unrelated
        val nextSlot = (prevSlot + 37 + ((System.currentTimeMillis() / 1000L) % 19L).toInt()) % 1024
        return saveAdminDispatchSlot(context, dateIst, nextSlot, prevVersion + 1)
    }

    private fun saveAdminDispatchSlot(
        context: Context,
        dateIst: String,
        slot: Int,
        version: Int
    ): DispatchCodeRecord {
        val code = computeDispatchCode(dateIst, slot)
        val expiresAt = System.currentTimeMillis() + DISPATCH_VALIDITY_MS
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_ADMIN_DATE, dateIst)
            .putInt(KEY_ADMIN_SLOT, slot)
            .putString(KEY_ADMIN_CODE, code)
            .putLong(KEY_ADMIN_EXPIRES, expiresAt)
            .putInt(KEY_ADMIN_VERSION, version)
            .apply()
        return DispatchCodeRecord(
            id = "active",
            activeCode = code,
            active = true,
            used = false,
            expiresAtMillis = expiresAt,
            version = version
        )
    }

    /**
     * Verifies an 8-char Admin Dispatch Code mathematically on the Delivery Partner phone
     * without requiring Firestore connectivity.
     */
    fun isValidOfflineDispatchCode(
        context: Context,
        rawInput: String,
        today: String = todayIst(),
        yesterday: String = yesterdayIst()
    ): Pair<Boolean, String> {
        val clean = rawInput.trim().uppercase(Locale.US)
        if (clean.length != 8) return false to "Invalid Dispatch Code format."
        if (isDispatchCodeUsedLocally(context, clean)) {
            return false to "Yeh Dispatch Code is device par pehle hi use ho chuka hai. Admin se naya code lein."
        }
        val slot = decodeSlot(clean) ?: return false to "Invalid Dispatch Code characters."
        val matchToday = computeDispatchCode(today, slot) == clean
        val matchYesterday = computeDispatchCode(yesterday, slot) == clean
        return if (matchToday || matchYesterday) {
            true to clean
        } else {
            false to "Galat ya expired Dispatch Code."
        }
    }

    fun isDispatchCodeUsedLocally(context: Context, rawCode: String): Boolean {
        val clean = rawCode.trim().uppercase(Locale.US)
        val set = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_USED_DISPATCH, emptySet()) ?: emptySet()
        return "${todayIst()}:$clean" in set || "${yesterdayIst()}:$clean" in set
    }

    fun markDispatchCodeUsedLocally(context: Context, rawCode: String) {
        val clean = rawCode.trim().uppercase(Locale.US)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = (prefs.getStringSet(KEY_USED_DISPATCH, emptySet()) ?: emptySet()).toMutableSet()
        existing.add("${todayIst()}:$clean")
        // Keep last 120 entries bounded
        val trimmed = if (existing.size > 120) existing.toList().takeLast(120).toSet() else existing
        prefs.edit().putStringSet(KEY_USED_DISPATCH, trimmed).apply()
    }

    // -------------------------------------------------------------------------
    // 2. CUSTOMER <-> PARTNER DELIVERY CODE & SIGNED QR TOKEN
    // -------------------------------------------------------------------------

    /** Generates a deterministic 6-digit daily delivery OTP for (customerId, date, shift). */
    fun generateCustomerDailyOtp(customerId: String, dateIst: String, shift: String): String {
        val normShift = shift.trim().uppercase(Locale.US).ifBlank { "MORNING" }
        val mac = hmacSha256("CUST_OTP|V1|$customerId|$dateIst|$normShift")
        val num = (((mac[0].toInt() and 0x7F) shl 24) or
            ((mac[1].toInt() and 0xFF) shl 16) or
            ((mac[2].toInt() and 0xFF) shl 8) or
            (mac[3].toInt() and 0xFF)) % 1_000_000
        return num.toString().padStart(6, '0')
    }

    /** Generates a self-contained signed QR token (BT-<M|E>-<USER_TAG4>-<HMAC6>) verifiable without any order lookup. */
    fun generateCustomerSignedToken(customerId: String, dateIst: String, shift: String): String {
        val sChar = if (shift.equals("Evening", ignoreCase = true)) "E" else "M"
        val userTag = encodeBase32(
            MessageDigest.getInstance("SHA-256").digest(customerId.toByteArray(Charsets.UTF_8)),
            4
        )
        val mac = hmacSha256("CUST_QR|V1|$userTag|$dateIst|$sChar")
        val sig = encodeBase32(mac, 6)
        return "BT-$sChar-$userTag-$sig"
    }

    /**
     * Generates a deterministic 4-digit NUMERICAL-ONLY (0000-9999) delivery code
     * based on the IST date and AM/PM shift ("Morning" for AM, "Evening" for PM).
     * Matches identically on Customer and Delivery Partner devices even offline.
     */
    fun generateDailyShiftCode4(dateIst: String, shift: String): String {
        val normShift = if (shift.equals("Evening", ignoreCase = true)) "EVENING" else "MORNING"
        val mac = hmacSha256("SHIFT4|V1|$dateIst|$normShift")
        val num = (((mac[0].toInt() and 0x7F) shl 24) or
            ((mac[1].toInt() and 0xFF) shl 16) or
            ((mac[2].toInt() and 0xFF) shl 8) or
            (mac[3].toInt() and 0xFF)) % 10_000
        return num.toString().padStart(4, '0')
    }

    /**
     * Verifies a 4-digit numeric code against today's IST AM/PM shift code.
     * Returns Triple(isValid, matchedShift, errorMessage).
     */
    fun verifyDailyShiftCode4(
        rawInput: String,
        dateIst: String = todayIst(),
        expectedShift: String? = null
    ): Triple<Boolean, String, String> {
        val clean = rawInput.trim()
        if (!clean.matches(Regex("^\\d{4}$"))) return Triple(false, "", "")
        val activeShift = expectedShift?.takeIf { it.isNotBlank() } ?: TimeAndUpiUtils.currentAmPmShift()
        val otherShift = if (activeShift.equals("Evening", ignoreCase = true)) "Morning" else "Evening"
        val activeCode = generateDailyShiftCode4(dateIst, activeShift)
        val otherCode = generateDailyShiftCode4(dateIst, otherShift)
        return when (clean) {
            activeCode -> Triple(true, activeShift, "")
            otherCode -> Triple(
                false,
                otherShift,
                "Shift mismatch: yeh $otherShift shift ka code hai, abhi $activeShift shift ($dateIst) chal rahi hai."
            )
            else -> Triple(false, activeShift, "Galat 4-digit delivery code. Active Plan wale customer ka sahi code dalein.")
        }
    }

    /** Verifies a customer delivery code (4-digit AM/PM code, 6-digit OTP, or signed QR token). */
    fun matchesCustomerCode(
        rawInput: String,
        customerId: String,
        dateIst: String,
        shift: String
    ): Boolean {
        val clean = rawInput.trim().uppercase(Locale.US)
        if (clean.isBlank()) return false
        if (clean == generateDailyShiftCode4(dateIst, shift)) return true
        if (customerId.isBlank()) return false
        val expectedOtp = generateCustomerDailyOtp(customerId, dateIst, shift)
        val expectedToken = generateCustomerSignedToken(customerId, dateIst, shift)
        return clean == expectedOtp || clean == expectedToken
    }

    /** Verifies a standalone signed QR token BT-<M|E>-<TAG4>-<SIG6> even with ZERO Firestore order records. */
    fun verifyStandaloneCustomerToken(
        rawInput: String,
        dateIst: String,
        expectedShift: String? = null
    ): Triple<Boolean, String, String> {
        val clean = rawInput.trim().uppercase(Locale.US)
        val parts = clean.split("-")
        if (parts.size != 4 || parts[0] != "BT") return Triple(false, "", "")
        val sChar = parts[1]
        val userTag = parts[2]
        val sig = parts[3]
        if ((sChar != "M" && sChar != "E") || userTag.length != 4 || sig.length != 6) {
            return Triple(false, "", "")
        }
        val shiftLabel = if (sChar == "E") "Evening" else "Morning"
        if (!expectedShift.isNullOrBlank() && !expectedShift.equals(shiftLabel, ignoreCase = true)) {
            return Triple(false, shiftLabel, "Shift mismatch: yeh $shiftLabel code hai, $expectedShift nahi.")
        }
        val expectedSig = encodeBase32(hmacSha256("CUST_QR|V1|$userTag|$dateIst|$sChar"), 6)
        return if (sig == expectedSig) {
            Triple(true, shiftLabel, userTag)
        } else {
            Triple(false, shiftLabel, "Invalid ya expired QR token.")
        }
    }

    fun isCustomerCodeUsedLocally(context: Context, key: String): Boolean {
        val set = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_USED_CUSTOMER, emptySet()) ?: emptySet()
        return key.uppercase(Locale.US) in set
    }

    fun markCustomerCodeUsedLocally(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = (prefs.getStringSet(KEY_USED_CUSTOMER, emptySet()) ?: emptySet()).toMutableSet()
        existing.add(key.uppercase(Locale.US))
        val trimmed = if (existing.size > 200) existing.toList().takeLast(200).toSet() else existing
        prefs.edit().putStringSet(KEY_USED_CUSTOMER, trimmed).apply()
    }

    // -------------------------------------------------------------------------
    // 3. LOCAL FALLBACK BATCH STORAGE (keeps Partner UI working if Firestore blocked)
    // -------------------------------------------------------------------------

    fun saveLocalBatch(context: Context, batch: DispatchBatch) {
        val list = getLocalBatches(context).toMutableList()
        list.removeAll { it.id == batch.id }
        list.add(0, batch)
        persistLocalBatches(context, list.take(60))
    }

    fun getLocalBatches(context: Context, partnerId: String? = null): List<DispatchBatch> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCAL_BATCHES, "[]").orEmpty()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<DispatchBatch>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pid = o.optString("partnerId")
            if (!partnerId.isNullOrBlank() && pid != partnerId) continue
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<DispatchBatchFactoryItem>()
            for (j in 0 until itemsArr.length()) {
                val io = itemsArr.optJSONObject(j) ?: continue
                items.add(
                    DispatchBatchFactoryItem(
                        factoryId = io.optString("factoryId"),
                        factoryName = io.optString("factoryName"),
                        collectionPoint = io.optString("collectionPoint"),
                        expectedQty = io.optInt("expectedQty"),
                        receivedQty = io.optInt("receivedQty"),
                        shortageQty = io.optInt("shortageQty"),
                        deliveredQty = io.optInt("deliveredQty"),
                        missingQty = io.optInt("missingQty"),
                        shortReason = io.optString("shortReason"),
                        deliveryStatus = io.optString("deliveryStatus", "OUT_FOR_DELIVERY"),
                        verificationMethod = io.optString("verificationMethod"),
                        deliveredAtMillis = io.optLong("deliveredAtMillis")
                    )
                )
            }
            val facArr = o.optJSONArray("factoryIds") ?: JSONArray()
            val facIds = (0 until facArr.length()).map { facArr.optString(it) }
            out.add(
                DispatchBatch(
                    id = o.optString("id"),
                    batchCode = o.optString("batchCode"),
                    partnerId = pid,
                    partnerName = o.optString("partnerName"),
                    dateString = o.optString("dateString"),
                    session = o.optString("session", "Morning"),
                    dispatchTimeMillis = o.optLong("dispatchTimeMillis"),
                    status = o.optString("status", "OUT_FOR_DELIVERY"),
                    factoryIds = facIds,
                    items = items,
                    totalExpected = o.optInt("totalExpected"),
                    totalReceived = o.optInt("totalReceived"),
                    totalShortage = o.optInt("totalShortage"),
                    totalDelivered = o.optInt("totalDelivered"),
                    extraAllowed = o.optBoolean("extraAllowed"),
                    dispatchCodeMasked = o.optString("dispatchCodeMasked")
                )
            )
        }
        return out
    }

    fun updateLocalBatchFactoryDelivered(
        context: Context,
        batchId: String,
        factoryId: String,
        deliveredQty: Int,
        missingQty: Int,
        shortReason: String,
        method: String
    ): DispatchBatch? {
        val list = getLocalBatches(context).toMutableList()
        val idx = list.indexOfFirst { it.id == batchId }
        if (idx < 0) return null
        val old = list[idx]
        val now = System.currentTimeMillis()
        val updatedItems = old.items.map { item ->
            if (item.factoryId == factoryId) {
                item.copy(
                    deliveredQty = deliveredQty,
                    missingQty = missingQty,
                    shortReason = shortReason,
                    deliveryStatus = "DELIVERED",
                    verificationMethod = method,
                    deliveredAtMillis = now
                )
            } else item
        }
        val allDone = updatedItems.all { it.deliveryStatus == "DELIVERED" }
        val updated = old.copy(
            items = updatedItems,
            totalDelivered = updatedItems.sumOf { it.deliveredQty },
            status = if (allDone) "DELIVERED" else "PARTIALLY_DELIVERED"
        )
        list[idx] = updated
        persistLocalBatches(context, list)
        return updated
    }

    private fun persistLocalBatches(context: Context, list: List<DispatchBatch>) {
        val arr = JSONArray()
        list.forEach { b ->
            val itemsArr = JSONArray()
            b.items.forEach { item ->
                itemsArr.put(
                    JSONObject().apply {
                        put("factoryId", item.factoryId)
                        put("factoryName", item.factoryName)
                        put("collectionPoint", item.collectionPoint)
                        put("expectedQty", item.expectedQty)
                        put("receivedQty", item.receivedQty)
                        put("shortageQty", item.shortageQty)
                        put("deliveredQty", item.deliveredQty)
                        put("missingQty", item.missingQty)
                        put("shortReason", item.shortReason)
                        put("deliveryStatus", item.deliveryStatus)
                        put("verificationMethod", item.verificationMethod)
                        put("deliveredAtMillis", item.deliveredAtMillis)
                    }
                )
            }
            val facArr = JSONArray()
            b.factoryIds.forEach { facArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("batchCode", b.batchCode)
                    put("partnerId", b.partnerId)
                    put("partnerName", b.partnerName)
                    put("dateString", b.dateString)
                    put("session", b.session)
                    put("dispatchTimeMillis", b.dispatchTimeMillis)
                    put("status", b.status)
                    put("factoryIds", facArr)
                    put("items", itemsArr)
                    put("totalExpected", b.totalExpected)
                    put("totalReceived", b.totalReceived)
                    put("totalShortage", b.totalShortage)
                    put("totalDelivered", b.totalDelivered)
                    put("extraAllowed", b.extraAllowed)
                    put("dispatchCodeMasked", b.dispatchCodeMasked)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LOCAL_BATCHES, arr.toString())
            .apply()
    }
}
