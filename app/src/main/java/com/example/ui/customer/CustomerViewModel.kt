package com.example.ui.customer

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActionBanner(val text: String, val isError: Boolean = false)

class CustomerViewModel(
    private val userId: String,
    private val repository: CustomerRepository
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = repository.observeUserProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val featureConfig: StateFlow<CustomerFeatureConfig> = repository.observeFeatureConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerFeatureConfig())

    val referralRate: StateFlow<Double> = repository.observeReferralRate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 8.0)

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
        photoUrl: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCustomerProfile(
                userId, displayName, phone, address, factoryName, factoryGate, photoUrl
            )
            _banner.value = res.fold(
                onSuccess = { ActionBanner("Profile saved to Firebase successfully.") },
                onFailure = { ActionBanner(it.message ?: "Failed to update profile.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun applyReferralCode(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.applyReferralCodeOnce(userId, code)
            _banner.value = res.fold(
                onSuccess = { ActionBanner("Referral code applied.") },
                onFailure = { ActionBanner(it.message ?: "Could not apply referral code.", isError = true) }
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

    fun markRead(notification: AppNotification) {
        viewModelScope.launch {
            repository.markNotificationRead(userId, notification)
        }
    }

    class Factory(
        private val userId: String,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CustomerViewModel(userId, CustomerRepository(context.applicationContext)) as T
        }
    }
}
