package com.example.util

import com.example.data.*
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DispatchUtils {

    // Unambiguous uppercase alphanumeric alphabet (excludes 0, O, 1, I)
    private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val secureRandom = SecureRandom()

    /** Generates an unpredictable 8-character random one-time dispatch code. */
    fun generateSecureDispatchCode(length: Int = 8): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    /** Returns masked display string of a dispatch code (e.g. ****9M4P) for immutable batch records. */
    fun maskDispatchCode(code: String): String {
        val clean = code.trim().uppercase(Locale.US)
        return if (clean.length <= 4) "****" else "****${clean.takeLast(4)}"
    }

    /** Returns the effective QR/verification code for factory bulk delivery confirmation. */
    fun factoryBulkCode(factory: Factory): String {
        if (factory.deliveryQrCode.isNotBlank()) return factory.deliveryQrCode.trim().uppercase(Locale.US)
        return "BTF-${factory.id.take(6).uppercase(Locale.US)}"
    }

    /** Formats epoch millis into readable IST date & time string. */
    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "-"
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        }
        return sdf.format(Date(millis))
    }

    /** Returns true if a delivery partner currently has active access to this factory. */
    fun isFactoryAssignedAndEnabled(partner: DeliveryPartnerProfile?, factoryId: String): Boolean {
        if (partner == null || factoryId.isBlank()) return false
        val assigned = buildSet {
            addAll(partner.assignedFactoryIds.filter { it.isNotBlank() })
            if (partner.assignedFactoryId.isNotBlank()) add(partner.assignedFactoryId)
        }
        val disabled = partner.disabledFactoryIds.filter { it.isNotBlank() }.toSet()
        return factoryId in assigned && factoryId !in disabled
    }

    /** Returns all active (assigned & not temporarily disabled) factory IDs for a partner. */
    fun enabledFactoryIds(partner: DeliveryPartnerProfile?): List<String> {
        if (partner == null) return emptyList()
        val assigned = buildSet {
            addAll(partner.assignedFactoryIds.filter { it.isNotBlank() })
            if (partner.assignedFactoryId.isNotBlank()) add(partner.assignedFactoryId)
        }
        val disabled = partner.disabledFactoryIds.filter { it.isNotBlank() }.toSet()
        return assigned.filter { it !in disabled }
    }

    private fun isDateInHolidayRange(targetDate: String, start: String, end: String): Boolean {
        if (start.isBlank()) return false
        val effectiveEnd = end.ifBlank { start }
        return targetDate >= start && targetDate <= effectiveEnd
    }

    /**
     * Admin-side live factory counting strictly from Active Subscriptions, Holidays, Leaves, and Dispatch Batches.
     * Excludes Holiday, Cancelled, Expired, and Inactive customers from required tiffin quantity.
     */
    fun computeAdminFactoryStats(
        factories: List<Factory>,
        users: List<UserProfile>,
        subscriptions: List<CustomerSubscription>,
        leaveRequests: List<LeaveRequest>,
        holidays: List<HolidayRecord>,
        dispatchBatches: List<DispatchBatch>,
        readyQtyByFactory: Map<String, Int>,
        dateString: String,
        session: String
    ): List<FactoryDailyStats> {
        val userMap = users.associateBy { it.uid }
        val activeSubs = subscriptions.filter { CustomerRepository.isSubscriptionTrulyActive(it) }
        val approvedLeaves = leaveRequests.filter { it.status.equals("Approved", ignoreCase = true) }
        val activeHolidays = holidays.filter {
            it.published && it.dateString == dateString &&
                (it.shift.equals("Both", true) || it.shift.equals(session, true))
        }
        val commonHoliday = activeHolidays.any { it.factoryId.isBlank() }
        val sessionBatches = dispatchBatches.filter {
            it.dateString == dateString && it.session.equals(session, ignoreCase = true)
        }

        return factories.map { fac ->
            val facHoliday = commonHoliday || activeHolidays.any { it.factoryId == fac.id }
            var activeCustomerIds = mutableSetOf<String>()
            var holidayCustomerIds = mutableSetOf<String>()
            var morningQty = 0
            var eveningQty = 0

            activeSubs.forEach { sub ->
                val user = userMap[sub.userId]
                val effectiveFactoryId = sub.beneficiaryFactoryId.ifBlank { user?.factoryId.orEmpty() }
                val effectiveFactoryName = sub.beneficiaryFactoryName.ifBlank { user?.factoryName.orEmpty() }
                val matchesFactory = (effectiveFactoryId.isNotBlank() && effectiveFactoryId == fac.id) ||
                    (effectiveFactoryId.isBlank() && effectiveFactoryName.equals(fac.name, ignoreCase = true))
                if (!matchesFactory) return@forEach

                val accountActive = user == null || user.accountStatus.equals("Active", ignoreCase = true)
                if (!accountActive) return@forEach

                val qty = sub.mealQuantity.coerceAtLeast(1)
                val coversMorning = sub.shift.equals("Morning", true) || sub.shift.equals("Both", true)
                val coversEvening = sub.shift.equals("Evening", true) || sub.shift.equals("Both", true)

                val onMorningLeave = facHoliday || approvedLeaves.any { l ->
                    l.userId == sub.userId &&
                        isDateInHolidayRange(dateString, l.startDate, l.endDate) &&
                        (l.shift.equals("Both", true) || l.shift.equals("Morning", true))
                }
                val onEveningLeave = facHoliday || approvedLeaves.any { l ->
                    l.userId == sub.userId &&
                        isDateInHolidayRange(dateString, l.startDate, l.endDate) &&
                        (l.shift.equals("Both", true) || l.shift.equals("Evening", true))
                }

                if (coversMorning && !onMorningLeave) morningQty += qty
                if (coversEvening && !onEveningLeave) eveningQty += qty

                val onThisSessionLeave = if (session.equals("Morning", true)) onMorningLeave else onEveningLeave
                val coversThisSession = if (session.equals("Morning", true)) coversMorning else coversEvening

                if (coversThisSession) {
                    if (onThisSessionLeave) holidayCustomerIds.add(sub.userId)
                    else activeCustomerIds.add(sub.userId)
                }
            }

            val requiredQty = if (session.equals("Morning", true)) morningQty else eveningQty
            val dispatched = sessionBatches.sumOf { batch ->
                batch.items.filter { it.factoryId == fac.id }.sumOf { it.receivedQty }
            }
            val delivered = sessionBatches.sumOf { batch ->
                batch.items.filter { it.factoryId == fac.id }.sumOf { it.deliveredQty }
            }
            val ready = readyQtyByFactory[fac.id] ?: requiredQty
            val remaining = (requiredQty - dispatched).coerceAtLeast(0)

            FactoryDailyStats(
                factoryId = fac.id,
                factoryName = fac.name,
                activeCustomers = activeCustomerIds.size,
                morningQty = morningQty,
                eveningQty = eveningQty,
                holidayPausedCustomers = holidayCustomerIds.size,
                totalRequiredTiffins = requiredQty,
                readyTiffins = ready,
                dispatchedTiffins = dispatched,
                deliveredTiffins = delivered,
                remainingTiffins = remaining
            )
        }
    }

    /**
     * Partner-side factory counting from assigned-factory delivery_orders + dispatch_batches.
     * Excludes holidayApproved, !subscriptionActive, codeExpired, and Failed/Cancelled orders.
     */
    fun computePartnerFactoryStats(
        assignedFactories: List<Factory>,
        factoryOrders: List<DeliveryOrder>,
        dispatchBatches: List<DispatchBatch>,
        dateString: String,
        session: String
    ): List<FactoryDailyStats> {
        val todayOrders = factoryOrders.filter { it.dateString.isBlank() || it.dateString == dateString }
        val sessionBatches = dispatchBatches.filter {
            it.dateString == dateString && it.session.equals(session, ignoreCase = true)
        }
        return assignedFactories.map { fac ->
            val facOrders = todayOrders.filter {
                it.factoryId == fac.id || (it.factoryId.isBlank() && it.factory.equals(fac.name, true))
            }
            val eligibleOrders = facOrders.filter {
                it.subscriptionActive && !it.holidayApproved && !it.codeExpired &&
                    !it.status.equals("Failed", true) && !it.status.equals("Cancelled", true)
            }
            val holidayOrders = facOrders.filter { it.holidayApproved }
            val morningQty = eligibleOrders.filter { it.shift.equals("Morning", true) }.sumOf { it.quantity.coerceAtLeast(1) }
            val eveningQty = eligibleOrders.filter { it.shift.equals("Evening", true) }.sumOf { it.quantity.coerceAtLeast(1) }
            val sessionEligible = eligibleOrders.filter { it.shift.equals(session, true) }
            val requiredQty = if (session.equals("Morning", true)) morningQty else eveningQty
            val dispatched = sessionBatches.sumOf { batch ->
                batch.items.filter { it.factoryId == fac.id }.sumOf { it.receivedQty }
            }
            val delivered = sessionBatches.sumOf { batch ->
                batch.items.filter { it.factoryId == fac.id }.sumOf { it.deliveredQty }
            }
            FactoryDailyStats(
                factoryId = fac.id,
                factoryName = fac.name,
                activeCustomers = sessionEligible.map { it.customerId }.filter { it.isNotBlank() }.distinct().size,
                morningQty = morningQty,
                eveningQty = eveningQty,
                holidayPausedCustomers = holidayOrders.map { it.customerId }.filter { it.isNotBlank() }.distinct().size,
                totalRequiredTiffins = requiredQty,
                readyTiffins = requiredQty,
                dispatchedTiffins = dispatched,
                deliveredTiffins = delivered,
                remainingTiffins = (requiredQty - dispatched).coerceAtLeast(0)
            )
        }
    }
}
