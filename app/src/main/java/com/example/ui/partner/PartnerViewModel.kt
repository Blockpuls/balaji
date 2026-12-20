package com.example.ui.partner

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PartnerViewModel(
    private val userId: String,
    private val repository: PartnerRepository
) : ViewModel() {

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val partnerProfile: StateFlow<DeliveryPartnerProfile?> = repository.observePartnerProfile(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isActivePartner: StateFlow<Boolean> = partnerProfile
        .map { it == null || it.status.equals("Active", ignoreCase = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val featureConfig: StateFlow<CustomerFeatureConfig> = repository.observeFeatureConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerFeatureConfig())

    val referralRate: StateFlow<Double> = repository.observeReferralRate()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 8.0)

    val assignedOrders: StateFlow<List<DeliveryOrder>> = repository.observeAssignedOrders(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val verificationLogs: StateFlow<List<VerificationLog>> = repository.observeVerificationLogs(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val factoryRequests: StateFlow<List<FactoryRequest>> = repository.observeFactoryRequests(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val earnings: StateFlow<List<PartnerEarningRecord>> = repository.observeEarnings(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payouts: StateFlow<List<PartnerPayoutRecord>> = repository.observePayouts(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referrals: StateFlow<List<ReferralRecord>> = repository.observeReferrals(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val supportTickets: StateFlow<List<SupportTicket>> = repository.observeSupportTickets(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val announcements: StateFlow<List<Announcement>> = repository.observeAnnouncements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedOrderId = MutableStateFlow<String?>(null)
    val selectedOrderId: StateFlow<String?> = _selectedOrderId.asStateFlow()

    private val _selectedShiftFilter = MutableStateFlow<String?>(null)
    val selectedShiftFilter: StateFlow<String?> = _selectedShiftFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _banner = MutableStateFlow<ActionBanner?>(null)
    val banner: StateFlow<ActionBanner?> = _banner.asStateFlow()

    fun selectOrderForVerification(orderId: String?, shift: String? = null) {
        _selectedOrderId.value = orderId
        _selectedShiftFilter.value = shift
    }

    fun clearBanner() {
        _banner.value = null
    }

    fun verifyDelivery(orderId: String, code: String, expectedShift: String?, onSuccess: () -> Unit = {}) {
        if (!isActivePartner.value) {
            _banner.value = ActionBanner("Account is not active. Delivery verification is blocked.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.verifyAndCompleteDelivery(userId, orderId, code, expectedShift)
            _banner.value = res.fold(
                onSuccess = { msg ->
                    onSuccess()
                    ActionBanner(msg)
                },
                onFailure = { ActionBanner(it.message ?: "Verification failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitFactoryRequest(
        requestType: String,
        requestedQty: Int,
        description: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!isActivePartner.value) {
            _banner.value = ActionBanner("Account is not active. Factory requests are blocked.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val p = partnerProfile.value
            val u = userProfile.value
            val res = repository.submitFactoryRequest(
                partnerId = userId,
                partnerName = p?.name?.ifBlank { u?.displayName.orEmpty() } ?: u?.displayName.orEmpty(),
                factoryId = p?.assignedFactoryId.orEmpty(),
                factoryName = p?.assignedFactoryName.orEmpty(),
                requestType = requestType,
                requestedQty = requestedQty,
                description = description
            )
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Factory request submitted to Admin.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit factory request.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun submitSupportTicket(category: String, description: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitSupportTicket(userId, category, description)
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Support ticket submitted.")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to submit ticket.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun updateProfile(name: String, phone: String, photoUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePartnerProfile(userId, name, phone, photoUrl)
            _banner.value = res.fold(
                onSuccess = { ActionBanner("Profile saved to Firebase.") },
                onFailure = { ActionBanner(it.message ?: "Failed to update profile.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun updateShiftPin(newPin: String, onSuccess: () -> Unit = {}) {
        val enabled = partnerProfile.value?.shiftPinEnabled == true
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateShiftPin(userId, newPin, enabled)
            _banner.value = res.fold(
                onSuccess = {
                    onSuccess()
                    ActionBanner("Shift PIN updated securely (SHA-256 hashed).")
                },
                onFailure = { ActionBanner(it.message ?: "Failed to update Shift PIN.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notification: AppNotification) {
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
            return PartnerViewModel(
                userId = userId,
                repository = PartnerRepository(context.applicationContext)
            ) as T
        }
    }
}
