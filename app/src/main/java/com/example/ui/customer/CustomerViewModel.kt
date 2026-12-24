package com.example.ui.customer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActionBanner(val text: String, val isError: Boolean = false)

class CustomerViewModel(
    private val userId: String,
    private val repository: CustomerRepository,
    private val appContext: Context? = null
) : ViewModel() {

    private val _localReferredBy = MutableStateFlow(CustomerRepository.getLocalReferredBy(appContext, userId))
    val localReferredBy: StateFlow<String> = _localReferredBy.asStateFlow()

    val profile: StateFlow<UserProfile?> = repository.observeUserProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val featureConfig: StateFlow<CustomerFeatureConfig> = repository.observeFeatureConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerFeatureConfig())

    val referralSettings: StateFlow<ReferralSettings> = repository.observeReferralSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReferralSettings())

    val referralRate: StateFlow<Double> = repository.observeReferralRate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 200.0)

    val approvedReviews: StateFlow<List<FoodReview>> = repository.observeApprovedReviews()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activePlans: StateFlow<List<SubscriptionPlan>> = repository.observeActivePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val subscriptions: StateFlow<List<CustomerSubscription>> = repository.observeSubscriptions(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payments: StateFlow<List<PaymentRecord>> = repository.observePayments(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deliveries: StateFlow<List<DeliveryOrder>> = repository.observeDeliveries(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val leaveRequests: StateFlow<List<LeaveRequest>> = repository.observeLeaveRequests(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val supportTickets: StateFlow<List<SupportTicket>> = repository.observeSupportTickets(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referrals: StateFlow<List<ReferralRecord>> = repository.observeReferrals(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referralWithdrawals: StateFlow<List<ReferralWithdrawal>> = repository.observeReferralWithdrawals(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            profile.collect { p ->
                if (p != null) {
                    val phone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(p.phone)
                    if (phone10.length == 10 && phone10 != com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
                        repository.publishOwnReferralCode(userId, phone10, p.role, p.displayName)
                    }
                }
            }
        }
    }

    val walletTransactions: StateFlow<List<WalletTransaction>> = repository.observeWalletTransactions(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val myReviews: StateFlow<List<FoodReview>> = repository.observeMyReviews(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val announcements: StateFlow<List<Announcement>> = repository.observeAnnouncements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val menuItems: StateFlow<List<DailyMenuItem>> = repository.observeMenu()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val factories: StateFlow<List<com.example.data.Factory>> = repository.observeFactories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val upiAccounts: StateFlow<List<UpiAccount>> = repository.observeUpiAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notificationReads: StateFlow<List<NotificationReadReceipt>> = repository.observeNotificationReads(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val myFactoryRequests: StateFlow<List<FactoryRequest>> = repository.observeMyFactoryRequests(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val myUniversalCodes: StateFlow<List<UniversalCode>> = repository.observeMyUniversalCodes(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val beneficiaryDeliveries: StateFlow<List<DeliveryOrder>> = repository.observeBeneficiaryDeliveries(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val factoryDispatchBatches: StateFlow<List<DispatchBatch>> = profile
        .map { it?.factoryId.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { fid -> repository.observeFactoryDispatchBatches(fid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedPlan = MutableStateFlow<SubscriptionPlan?>(null)
    val selectedPlan: StateFlow<SubscriptionPlan?> = _selectedPlan.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _banner = MutableStateFlow<ActionBanner?>(null)
    val banner: StateFlow<ActionBanner?> = _banner.asStateFlow()

    fun selectPlan(plan: SubscriptionPlan?) {
        _selectedPlan.value = plan
    }

    fun clearBanner() {
        _banner.value = null
    }

    fun updateProfile(
        displayName: String,
        phone: String,
        address: String,
        factoryName: String,
        factoryGate: String,
        photoUrl: String,
        factoryId: String = "",
        requireAllOnboardingFields: Boolean = false
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCustomerProfile(
                uid = userId,
                displayName = displayName,
                phone = phone,
                address = address,
                factoryName = factoryName,
                factoryGate = factoryGate,
                photoUrl = photoUrl,
                factoryId = factoryId,
                requireAllOnboardingFields = requireAllOnboardingFields
            )
            _banner.value = res.fold(
                onSuccess = {
                    val phone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(phone)
                    val msg = if (phone10.length == 10) {
                        "Profile saved! Aapka referral code ab $phone10 hai."
                    } else "Profile saved to Firebase successfully."
                    ActionBanner(msg)
                },
                onFailure = { ActionBanner(it.message ?: "Failed to update profile.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun applyReferralCode(code: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val clean = com.example.util.TimeAndUpiUtils.normalizePhone10(code)
            val res = repository.applyReferralCodeOnce(userId, code)
            _banner.value = res.fold(
                onSuccess = {
                    _localReferredBy.value = clean
                    onSuccess()
                    val msg = if (clean == com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
                        "Company referral code $clean verify ho gaya! Ab apni profile complete karein."
                    } else {
                        "Referral number $clean verify ho gaya! Ab apni profile complete karein."
                    }
                    ActionBanner(msg)
                },
                onFailure = { ActionBanner(it.message ?: "Could not apply referral code.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun requestReferralWithdrawal(
        upiId: String,
        amountText: String,
        availableBalance: Double,
        onSuccess: () -> Unit = {}
    ) {
        val amount = amountText.toDoubleOrNull()
        if (amount == null || amount < 50.0) {
            _banner.value = ActionBanner("Minimum ₹50 ya usse zyada ka withdrawal dalein.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val p = profile.value
            val res = repository.submitReferralWithdrawal(
                uid = userId,
                role = p?.role ?: "customer",
                userName = p?.displayName.orEmpty().ifBlank { "Customer" },
                userPhone = p?.phone.orEmpty(),
                upiId = upiId,
                amount = amount,
                availableBalance = availableBalance
            )
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("₹${"%.0f".format(amount)} withdrawal request Admin ko bhej di gayi hai.")
                },
                onFailure = { ActionBanner(it.message ?: "Withdrawal request fail hui.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitPayment(
        plan: SubscriptionPlan?,
        amountText: String,
        utr: String,
        proofNote: String,
        onSuccess: () -> Unit
    ) {
        val amount = amountText.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _banner.value = ActionBanner("Enter a valid payment amount.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitPaymentRequest(userId, plan, amount, utr, proofNote)
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Payment request submitted. Subscription activates only after Admin verification.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit payment.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitLeave(
        startDate: String,
        endDate: String,
        shift: String,
        reason: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            if (!featureConfig.value.holidaysEnabled) {
                _banner.value = ActionBanner("Holiday requests are currently disabled by Admin.", isError = true)
                return@launch
            }
            val hasActive = subscriptions.value.any { CustomerRepository.isSubscriptionTrulyActive(it) }
            if (!hasActive) {
                _banner.value = ActionBanner(CustomerRepository.NO_ACTIVE_SUBSCRIPTION_MSG, isError = true)
                return@launch
            }
            _isBusy.value = true
            val res = repository.submitLeaveRequest(
                userId, startDate, endDate, shift, reason, leaveRequests.value
            )
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Holiday request submitted for Admin approval.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit holiday request.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitTicket(category: String, description: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitSupportTicket(userId, category, description)
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Support ticket submitted successfully.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit complaint.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitReview(
        existingId: String?,
        category: String,
        rating: Int,
        comment: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            if (!featureConfig.value.reviewsEnabled) {
                _banner.value = ActionBanner("Reviews are currently disabled by Admin.", isError = true)
                return@launch
            }
            _isBusy.value = true
            val name = profile.value?.displayName.orEmpty().ifBlank { "Customer" }
            val res = repository.submitOrUpdateReview(userId, name, existingId, category, rating, comment)
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Review submitted for moderation.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit review.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun saveCustomerLocation(lat: Double, lng: Double) {
        viewModelScope.launch {
            val res = repository.saveCustomerLocation(userId, lat, lng)
            _banner.value = res.fold(
                onSuccess = { ActionBanner("GPS location saved for faster delivery.") },
                onFailure = { ActionBanner(it.message ?: "Location save failed.", isError = true) }
            )
        }
    }

    fun submitFactoryRequest(
        factoryName: String,
        address: String,
        city: String,
        pinCode: String,
        contactPhone: String,
        latitude: Double,
        longitude: Double,
        onSuccess: () -> Unit = {},
        contactPerson: String = "",
        reason: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitFactoryAddRequest(
                uid = userId,
                requesterName = profile.value?.displayName.orEmpty().ifBlank { "Customer" },
                factoryName = factoryName,
                address = address,
                city = city,
                pinCode = pinCode,
                contactPhone = contactPhone,
                latitude = latitude,
                longitude = longitude,
                existingFactories = factories.value,
                contactPerson = contactPerson,
                reason = reason
            )
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Factory add request Admin ko bhej di gayi hai (Pending).")
                },
                onFailure = { ActionBanner(it.message ?: "Factory request failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitExtendedPayment(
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
        screenshotUrl: String = "",
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitPaymentRequestExtended(
                uid = userId,
                plan = plan,
                selectedDurationDays = selectedDurationDays,
                selectedShift = selectedShift,
                mealQuantity = mealQuantity,
                amount = amount,
                expectedAmountSnapshot = expectedAmountSnapshot,
                utr = utr,
                proofNote = proofNote,
                screenshotNote = screenshotNote,
                assignedUpi = assignedUpi,
                beneficiaryName = beneficiaryName,
                beneficiaryPhone = beneficiaryPhone,
                beneficiaryFactoryId = beneficiaryFactoryId,
                beneficiaryFactoryName = beneficiaryFactoryName,
                beneficiaryAddress = beneficiaryAddress,
                universalCodeId = universalCodeId,
                paymentMethod = paymentMethod,
                screenshotUrl = screenshotUrl
            )
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Payment submit ho gaya! Admin verification ke baad plan active hoga.")
                },
                onFailure = { ActionBanner(it.message ?: "Payment submit failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun markRead(notification: AppNotification) {
        viewModelScope.launch {
            repository.markNotificationRead(userId, notification)
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            val readIds = notificationReads.value.map { it.notificationId }.toSet()
            val res = repository.markAllNotificationsRead(userId, notifications.value, readIds)
            _banner.value = res.fold(
                onSuccess = { count ->
                    if (count > 0) ActionBanner("$count notification(s) marked as read.")
                    else ActionBanner("All notifications are already read.")
                },
                onFailure = { ActionBanner(it.message ?: "Could not mark all read.", isError = true) }
            )
        }
    }

    class Factory(
        private val userId: String,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return CustomerViewModel(userId, CustomerRepository(appCtx), appCtx) as T
        }
    }
}
