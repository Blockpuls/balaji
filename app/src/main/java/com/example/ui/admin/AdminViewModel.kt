package com.example.ui.admin

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.customer.ActionBanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repo: AdminRepository,
    private val appContext: Context? = null
) : ViewModel() {

    val users: StateFlow<List<UserProfile>> = repo.observeUsers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val partners: StateFlow<List<DeliveryPartnerProfile>> = repo.observePartners().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val factories: StateFlow<List<com.example.data.Factory>> = repo.observeFactories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val plans: StateFlow<List<SubscriptionPlan>> = repo.observePlans().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val subscriptions: StateFlow<List<CustomerSubscription>> = repo.observeSubscriptions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val payments: StateFlow<List<PaymentRecord>> = repo.observePayments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deliveries: StateFlow<List<DeliveryOrder>> = repo.observeDeliveries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val verificationLogs: StateFlow<List<VerificationLog>> = repo.observeVerificationLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val factoryRequests: StateFlow<List<FactoryRequest>> = repo.observeFactoryRequests().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val partnerEarnings: StateFlow<List<PartnerEarningRecord>> = repo.observePartnerEarnings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val partnerPayouts: StateFlow<List<PartnerPayoutRecord>> = repo.observePartnerPayouts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val menuItems: StateFlow<List<DailyMenuItem>> = repo.observeMenu().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val leaveRequests: StateFlow<List<LeaveRequest>> = repo.observeLeaveRequests().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val holidays: StateFlow<List<HolidayRecord>> = repo.observeHolidays().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val referrals: StateFlow<List<ReferralRecord>> = repo.observeReferrals().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val referralWithdrawals: StateFlow<List<ReferralWithdrawal>> = repo.observeReferralWithdrawals().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val walletTransactions: StateFlow<List<WalletTransaction>> = repo.observeWalletTransactions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val reviews: StateFlow<List<FoodReview>> = repo.observeReviews().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val supportTickets: StateFlow<List<SupportTicket>> = repo.observeSupportTickets().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val announcements: StateFlow<List<Announcement>> = repo.observeAnnouncements().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val auditLogs: StateFlow<List<AdminAuditLog>> = repo.observeAuditLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val featureConfig: StateFlow<CustomerFeatureConfig> = repo.observeFeatureConfig().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerFeatureConfig())
    val referralSettings: StateFlow<ReferralSettings> = repo.observeReferralSettings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReferralSettings())
    val referralRate: StateFlow<Double> = repo.observeReferralRate().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 200.0)
    val notifications: StateFlow<List<AppNotification>> = repo.observeNotifications().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val upiAccounts: StateFlow<List<UpiAccount>> = repo.observeUpiAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val upiAdminMeta: StateFlow<List<UpiAccountAdminMeta>> = repo.observeUpiAdminMeta().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val universalCodes: StateFlow<List<UniversalCode>> = repo.observeUniversalCodes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeDispatchCode: StateFlow<DispatchCodeRecord?> = repo.observeActiveDispatchCode().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val dispatchBatches: StateFlow<List<DispatchBatch>> = repo.observeDispatchBatches().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val kitchenEntries: StateFlow<List<KitchenProduction>> = repo.observeKitchenReadyEntries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _banner = MutableStateFlow<ActionBanner?>(null)
    val banner: StateFlow<ActionBanner?> = _banner.asStateFlow()

    private val _dispatchCodeError = MutableStateFlow<String?>(null)
    val dispatchCodeError: StateFlow<String?> = _dispatchCodeError.asStateFlow()

    private val _localDispatchCode = MutableStateFlow<DispatchCodeRecord?>(
        appContext?.let { com.example.util.OfflineCodeVerifier.getOrInitAdminDispatchCode(it) }
    )
    val localDispatchCode: StateFlow<DispatchCodeRecord?> = _localDispatchCode.asStateFlow()

    private var isCheckingDispatchCode = false

    fun clearBanner() { _banner.value = null }

    private fun launchAction(successMessage: String, block: suspend () -> Result<Unit>) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _banner.value = res.fold(
                onSuccess = { ActionBanner(successMessage) },
                onFailure = { ActionBanner(it.message ?: "Action failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun updateCustomer(uid: String, name: String, phone: String, address: String, factoryName: String, gate: String, status: String, prevStatus: String, reason: String = "") =
        launchAction("Customer updated & audited.") { repo.updateUserProfileAndStatus(uid, name, phone, address, factoryName, gate, status, prevStatus, reason) }

    fun convertRole(uid: String, email: String, newRole: String, prevRole: String) =
        launchAction("Role updated to $newRole.") { repo.convertUserRole(uid, email, newRole, prevRole) }

    fun updatePartner(
        partnerUid: String,
        status: String,
        factory: com.example.data.Factory?,
        routes: String,
        rate: Double,
        pinEnabled: Boolean,
        prevSummary: String,
        reason: String = "",
        assignedFactoryIds: List<String> = listOfNotNull(factory?.id?.takeIf { it.isNotBlank() }),
        disabledFactoryIds: List<String> = emptyList()
    ) = launchAction("Partner updated & synced.") {
        repo.updatePartnerAssignment(partnerUid, status, factory, routes, rate, pinEnabled, prevSummary, reason, assignedFactoryIds, disabledFactoryIds)
    }

    fun togglePartnerFactoryDisabled(partner: DeliveryPartnerProfile, factoryId: String, disable: Boolean) =
        launchAction(if (disable) "Factory assignment temporarily disabled." else "Factory assignment re-enabled.") {
            repo.togglePartnerFactoryDisabled(partner, factoryId, disable)
        }

    fun transferFactory(factory: com.example.data.Factory, fromPartnerUid: String, toPartnerUid: String) =
        launchAction("${factory.name} transferred successfully.") {
            repo.transferFactoryBetweenPartners(factory, fromPartnerUid, toPartnerUid)
        }

    fun matchFactoryRequestToExisting(req: FactoryRequest, existingFactory: com.example.data.Factory, note: String = "") =
        launchAction("Request matched to ${existingFactory.name}.") {
            repo.matchExistingFactoryRequest(req, existingFactory, note)
        }

    fun resetPartnerPin(partnerUid: String) =
        launchAction("Shift PIN reset.") { repo.resetPartnerShiftPin(partnerUid) }

    fun addPartnerEarning(partnerId: String, dateString: String, deliveriesCount: Int, amount: Double, incentive: Double, desc: String) =
        launchAction("Partner earning recorded.") { repo.recordPartnerEarning(partnerId, dateString, deliveriesCount, amount, incentive, desc) }

    fun addPartnerPayout(partnerId: String, amount: Double, period: String, status: String, ref: String) =
        launchAction("Payout $status recorded.") { repo.recordPartnerPayout(partnerId, amount, period, status, ref) }

    fun resolveFactoryRequest(reqId: String, partnerId: String, status: String, reply: String) =
        launchAction("Factory request marked $status.") { repo.resolveFactoryRequest(reqId, partnerId, status, reply) }

    fun approveFactoryAddRequest(req: FactoryRequest, note: String = "") =
        launchAction("Factory approved, created & linked!") { repo.approveFactoryAddRequest(req, note) }

    fun saveFactory(factory: com.example.data.Factory) =
        launchAction("Factory saved.") { repo.saveFactory(factory) }

    fun deleteFactory(factory: com.example.data.Factory) =
        launchAction("Factory deleted.") { repo.deleteFactorySafely(factory) }

    fun savePlan(plan: SubscriptionPlan) =
        launchAction("Tiffin plan saved & synced.") { repo.savePlan(plan) }

    fun createManualSubscription(userId: String, plan: SubscriptionPlan) =
        launchAction("Manual subscription activated.") { repo.createManualSubscription(userId, plan) }

    fun updateSubscription(sub: CustomerSubscription, status: String, extraDays: Int = 0, extraMeals: Int = 0, reason: String = "") =
        launchAction("Subscription updated.") { repo.updateSubscriptionStatusOrExtend(sub, status, extraDays, extraMeals, reason) }

    fun approvePayment(payment: PaymentRecord) {
        val plan = plans.value.firstOrNull { it.id == payment.planId }
            ?: plans.value.firstOrNull { it.name.equals(payment.planName, true) }
        launchAction("Payment approved & subscription activated atomically.") { repo.approvePaymentAtomically(payment, plan) }
    }

    fun rejectPayment(payment: PaymentRecord, reason: String) =
        launchAction("Payment rejected & audited.") { repo.rejectPayment(payment, reason) }

    fun refundPayment(payment: PaymentRecord, reason: String) =
        launchAction("Refund recorded safely.") { repo.recordRefund(payment, reason) }

    fun addManualPayment(userId: String, amount: Double, ref: String, note: String) =
        launchAction("Manual payment recorded.") { repo.addManualPayment(userId, amount, ref, note) }

    fun correctDelivery(order: DeliveryOrder, partnerId: String, partnerName: String, status: String, holidayApproved: Boolean, reason: String) =
        launchAction("Delivery corrected & audited.") { repo.reassignOrCorrectDelivery(order, partnerId, partnerName, status, holidayApproved, reason) }

    fun saveMenuItem(item: DailyMenuItem) =
        launchAction("Food menu saved & synced.") { repo.saveMenuItem(item) }

    fun publishAnnouncement(title: String, msg: String, target: String = "ALL") =
        launchAction("Announcement published.") { repo.publishAnnouncement(title, msg, target) }

    fun resolveLeave(req: LeaveRequest, status: String, remark: String) =
        launchAction("Holiday request $status.") { repo.resolveLeaveRequest(req, status, remark) }

    fun publishCommonHoliday(holiday: HolidayRecord) =
        launchAction("Holiday notice published.") { repo.saveCommonHoliday(holiday) }

    fun adjustWallet(userId: String, type: String, amount: Double, reason: String) =
        launchAction("Wallet $type applied & audited.") { repo.adjustCustomerWallet(userId, type, amount, reason) }

    fun updateReferralStatus(rec: ReferralRecord, status: String) =
        launchAction("Referral marked $status.") { repo.updateReferralStatus(rec, status) }

    fun markWithdrawalPaid(w: ReferralWithdrawal, utr: String) =
        launchAction("Withdrawal Paid marked with UTR $utr.") { repo.markReferralWithdrawalPaid(w, utr) }

    fun rejectWithdrawal(w: ReferralWithdrawal, reason: String) =
        launchAction("Withdrawal rejected.") { repo.rejectReferralWithdrawal(w, reason) }

    fun createOfficialReview(category: String, rating: Int, comment: String) =
        launchAction("Official Admin review published.") { repo.createOfficialAdminReview(category, rating, comment) }

    fun moderateReview(rev: FoodReview, status: String, hidden: Boolean, reply: String) =
        launchAction("Review updated.") { repo.moderateReview(rev, status, hidden, reply) }

    fun removeReview(rev: FoodReview, reason: String) =
        launchAction("Review removed with audit log.") { repo.removeReviewWithReason(rev, reason) }

    fun saveUpiAccount(id: String, internalName: String, upiId: String, accountName: String, qrImageUrl: String, active: Boolean, sequence: Int) =
        launchAction("UPI account saved & synced.") { repo.saveUpiAccount(id, internalName, upiId, accountName, qrImageUrl, active, sequence) }

    fun saveUniversalCode(code: String, ownerUserId: String, ownerName: String, allowedFactoryIds: List<String>, maxUses: Int, expiryDays: Int, note: String) =
        launchAction("Universal code created.") { repo.saveUniversalCode(code, ownerUserId, ownerName, allowedFactoryIds, maxUses, expiryDays, note) }

    fun updateUniversalCodeStatus(codeId: String, active: Boolean, revoked: Boolean) =
        launchAction("Universal code updated.") { repo.updateUniversalCodeStatus(codeId, active, revoked) }

    fun markNotificationRead(uid: String, notif: AppNotification) {
        viewModelScope.launch { repo.markNotificationRead(uid, notif) }
    }

    fun markAllNotificationsRead(uid: String, alreadyReadIds: Set<String>) =
        launchAction("All notifications marked as read.") {
            repo.markAllNotificationsRead(uid, notifications.value, alreadyReadIds).map { }
        }

    fun resolveTicket(ticket: SupportTicket, status: String, reply: String) =
        launchAction("Ticket marked $status.") { repo.resolveSupportTicket(ticket, status, reply) }

    fun saveAppConfig(cfg: CustomerFeatureConfig, rate: Double) =
        launchAction("App settings saved.") { repo.saveAppConfig(cfg, rate) }

    fun saveReferralSettings(settings: ReferralSettings) =
        launchAction("Lifetime referral rates saved & synced!") { repo.saveReferralSettings(settings) }

    fun savePaymentSettings(upiId: String, accountName: String, defaultQrUrl: String, instructions: String) =
        launchAction("Payment settings & UPI QR updated!") {
            repo.savePaymentSettings(upiId, accountName, defaultQrUrl, instructions)
        }

    fun rotateDispatchCode(validityHours: Int = 12) {
        val ctx = appContext
        if (ctx != null) {
            val localRec = com.example.util.OfflineCodeVerifier.rotateAdminDispatchCode(ctx)
            _localDispatchCode.value = localRec
            _dispatchCodeError.value = null
            _banner.value = ActionBanner("New Dispatch Code ready: ${localRec.activeCode}")
            // Best-effort silent cloud sync (never blocks or shows error if Firestore rules aren't deployed)
            viewModelScope.launch {
                repo.generateAndRotateDispatchCode(validityHours, forcedCode = localRec.activeCode)
            }
            return
        }
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _dispatchCodeError.value = null
            val res = repo.generateAndRotateDispatchCode(validityHours)
            _banner.value = res.fold(
                onSuccess = { newCode ->
                    ActionBanner("New random Dispatch Code generated: $newCode")
                },
                onFailure = { e ->
                    val msg = e.message ?: "Dispatch code generate nahi ho paya."
                    _dispatchCodeError.value = msg
                    ActionBanner(msg, isError = true)
                }
            )
            _isBusy.value = false
        }
    }

    fun ensureFreshDispatchCode() {
        val ctx = appContext
        if (ctx != null) {
            val localRec = com.example.util.OfflineCodeVerifier.getOrInitAdminDispatchCode(ctx)
            _localDispatchCode.value = localRec
            _dispatchCodeError.value = null
            if (isCheckingDispatchCode) return
            viewModelScope.launch {
                isCheckingDispatchCode = true
                // Best-effort background sync to Firestore without blocking the local code
                runCatching {
                    repo.generateAndRotateDispatchCode(12, forcedCode = localRec.activeCode)
                }
                isCheckingDispatchCode = false
            }
            return
        }
        if (isCheckingDispatchCode) return
        viewModelScope.launch {
            isCheckingDispatchCode = true
            val res = repo.syncUsedSlotAndRotateIfConsumed()
            res.fold(
                onSuccess = {
                    _dispatchCodeError.value = null
                },
                onFailure = { e ->
                    val msg = e.message ?: "Dispatch code check/generate fail hua."
                    _dispatchCodeError.value = msg
                    _banner.value = ActionBanner(msg, isError = true)
                }
            )
            isCheckingDispatchCode = false
        }
    }

    fun saveFactoryReadyQty(factoryId: String, dateString: String, session: String, readyQty: Int) =
        launchAction("Ready tiffin quantity updated.") {
            repo.saveFactoryReadyQty(factoryId, dateString, session, readyQty)
        }

    fun notifyCustomersForBatch(factoryId: String, factoryName: String, session: String, stageLabel: String, batchCode: String) =
        launchAction("Factory status notification sent to customers.") {
            repo.notifyCustomersForFactoryBatch(factoryId, factoryName, session, stageLabel, batchCode).map { }
        }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return AdminViewModel(AdminRepository(appCtx), appCtx) as T
        }
    }
}
