package com.example.ui.partner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.customer.ActionBanner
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

class PartnerViewModel(
    private val userId: String,
    private val repository: PartnerRepository,
    private val appContext: Context? = null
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

    private val _localVerificationLogs = MutableStateFlow<List<VerificationLog>>(emptyList())

    val verificationLogs: StateFlow<List<VerificationLog>> = kotlinx.coroutines.flow.combine(
        repository.observeVerificationLogs(userId),
        _localVerificationLogs
    ) { remote, local ->
        (local + remote).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val factoryRequests: StateFlow<List<FactoryRequest>> = repository.observeFactoryRequests(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val earnings: StateFlow<List<PartnerEarningRecord>> = repository.observeEarnings(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payouts: StateFlow<List<PartnerPayoutRecord>> = repository.observePayouts(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referrals: StateFlow<List<ReferralRecord>> = repository.observeReferrals(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referralWithdrawals: StateFlow<List<ReferralWithdrawal>> = repository.observeReferralWithdrawals(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            userProfile.collect { u ->
                val rawPhone = partnerProfile.value?.phone?.ifBlank { u?.phone.orEmpty() } ?: u?.phone.orEmpty()
                val phone10 = com.example.util.TimeAndUpiUtils.normalizePhone10(rawPhone)
                if (phone10.length == 10 && phone10 != com.example.util.TimeAndUpiUtils.COMPANY_MASTER_REFERRAL_CODE) {
                    val name = partnerProfile.value?.name?.ifBlank { u?.displayName.orEmpty() } ?: u?.displayName.orEmpty()
                    repository.publishPartnerReferralCode(userId, phone10, name)
                }
            }
        }
    }

    val supportTickets: StateFlow<List<SupportTicket>> = repository.observeSupportTickets(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val announcements: StateFlow<List<Announcement>> = repository.observeAnnouncements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notificationReads: StateFlow<List<NotificationReadReceipt>> = repository.observeNotificationReads(userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val factories: StateFlow<List<com.example.data.Factory>> = repository.observeFactories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _localBatches = MutableStateFlow(
        appContext?.let { com.example.util.OfflineCodeVerifier.getLocalBatches(it, userId) } ?: emptyList()
    )

    val dispatchBatches: StateFlow<List<DispatchBatch>> = kotlinx.coroutines.flow.combine(
        repository.observePartnerDispatchBatches(userId),
        _localBatches
    ) { remote, local ->
        (remote + local).distinctBy { it.id }.sortedByDescending { it.dispatchTimeMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), _localBatches.value)

    @OptIn(ExperimentalCoroutinesApi::class)
    val factoryOrders: StateFlow<List<DeliveryOrder>> = partnerProfile
        .map { p -> com.example.util.DispatchUtils.enabledFactoryIds(p) }
        .distinctUntilChanged()
        .flatMapLatest { ids -> repository.observeFactoryOrders(ids) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _localCompletedOrders = MutableStateFlow<List<DeliveryOrder>>(emptyList())

    val allOrders: StateFlow<List<DeliveryOrder>> = kotlinx.coroutines.flow.combine(
        assignedOrders,
        factoryOrders,
        _localCompletedOrders
    ) { assigned, factory, localDone ->
        (localDone + assigned + factory)
            .groupBy { it.id.ifBlank { "${it.customerId}_${it.dateString}_${it.shift}" } }
            .values
            .map { group ->
                group.firstOrNull { it.status.equals("Completed", true) } ?: group.first()
            }
            .sortedByDescending { it.completedAt ?: it.date }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _unlockedDispatchCode = MutableStateFlow("")
    val unlockedDispatchCode: StateFlow<String> = _unlockedDispatchCode.asStateFlow()

    private val _selectedFactoryId = MutableStateFlow("")
    val selectedFactoryId: StateFlow<String> = _selectedFactoryId.asStateFlow()

    private val _rapidResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    val rapidResult: StateFlow<Pair<Boolean, String>?> = _rapidResult.asStateFlow()

    fun selectFactory(factoryId: String) {
        _selectedFactoryId.value = factoryId
    }

    fun clearRapidResult() {
        _rapidResult.value = null
    }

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
            val hint = (assignedOrders.value + factoryOrders.value).firstOrNull { it.id == orderId }
            val res = repository.verifyAndCompleteDelivery(userId, orderId, code, expectedShift, hint)
            _banner.value = res.fold(
                onSuccess = { msg ->
                    if (hint != null) {
                        _localCompletedOrders.value = listOf(
                            hint.copy(
                                status = "Completed",
                                assignedPartnerId = userId,
                                completedAt = java.util.Date()
                            )
                        ) + _localCompletedOrders.value.filterNot { it.id == hint.id }
                    }
                    _localVerificationLogs.value = listOf(
                        VerificationLog(
                            id = "local_${System.currentTimeMillis()}",
                            partnerId = userId,
                            customerId = hint?.customerId.orEmpty(),
                            factoryId = hint?.factoryId.orEmpty(),
                            deliveryOrderId = orderId,
                            dateString = hint?.dateString?.ifBlank { com.example.util.TimeAndUpiUtils.todayIstDateString() }
                                ?: com.example.util.TimeAndUpiUtils.todayIstDateString(),
                            shift = hint?.shift.orEmpty().ifBlank { expectedShift.orEmpty() },
                            result = "SUCCESS",
                            failureReason = ""
                        )
                    ) + _localVerificationLogs.value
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

    fun verifyRapidCode(factoryId: String, shift: String, code: String, onCompleted: (Boolean) -> Unit = {}) {
        if (!isActivePartner.value) {
            val msg = "Account active nahi hai. Verification blocked."
            _rapidResult.value = false to msg
            _banner.value = ActionBanner(msg, isError = true)
            onCompleted(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val partnerName = partnerProfile.value?.name?.ifBlank { userProfile.value?.displayName.orEmpty() }
                ?: userProfile.value?.displayName.orEmpty()
            val candidates = (assignedOrders.value + factoryOrders.value).distinctBy { it.id }
            val res = repository.verifyRapidCodeOrBatch(userId, partnerName, factoryId, shift, code, candidates)
            res.fold(
                onSuccess = { outcome ->
                    if (outcome.completedOrders.isNotEmpty()) {
                        val doneIds = outcome.completedOrders.map { it.id }.toSet()
                        _localCompletedOrders.value = outcome.completedOrders +
                            _localCompletedOrders.value.filterNot { it.id in doneIds }
                    }
                    _localVerificationLogs.value = listOf(
                        VerificationLog(
                            id = "local_${System.currentTimeMillis()}",
                            partnerId = userId,
                            customerId = outcome.completedOrders.firstOrNull()?.customerId.orEmpty(),
                            factoryId = outcome.completedOrders.firstOrNull()?.factoryId?.ifBlank { factoryId } ?: factoryId,
                            deliveryOrderId = outcome.completedOrders.firstOrNull()?.id.orEmpty(),
                            groupCode = code.trim().uppercase(),
                            verifiedQuantity = outcome.totalQuantity,
                            dateString = com.example.util.TimeAndUpiUtils.todayIstDateString(),
                            shift = outcome.shift,
                            result = "SUCCESS",
                            failureReason = ""
                        )
                    ) + _localVerificationLogs.value
                    _rapidResult.value = true to outcome.message
                    _banner.value = ActionBanner(outcome.message)
                    onCompleted(true)
                },
                onFailure = { e ->
                    val err = e.message ?: "Verification failed."
                    _rapidResult.value = false to err
                    _banner.value = ActionBanner(err, isError = true)
                    onCompleted(false)
                }
            )
            _isBusy.value = false
        }
    }

    fun submitFactoryAddRequest(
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
        if (!isActivePartner.value) {
            _banner.value = ActionBanner("Account active nahi hai. Request blocked.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitFactoryAddRequest(
                partnerId = userId,
                partnerName = partnerProfile.value?.name?.ifBlank { userProfile.value?.displayName.orEmpty() }
                    ?: userProfile.value?.displayName.orEmpty(),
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

    fun clearUnlockedDispatchCode() {
        _unlockedDispatchCode.value = ""
    }

    fun validateDispatchCode(inputCode: String) {
        if (!isActivePartner.value) {
            _banner.value = ActionBanner("Partner account active nahi hai. Dispatch blocked.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.validateDispatchCode(inputCode)
            _banner.value = res.fold(
                onSuccess = { validCode ->
                    _unlockedDispatchCode.value = validCode
                    ActionBanner("Dispatch Code verified! Ab factories aur quantity bharein.")
                },
                onFailure = { ActionBanner(it.message ?: "Invalid Dispatch Code.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun confirmDispatchBatch(
        session: String,
        entries: List<DispatchBatchFactoryItem>,
        allowExtraQty: Boolean = false,
        onSuccess: (DispatchBatch) -> Unit = {}
    ) {
        val code = _unlockedDispatchCode.value
        if (code.isBlank()) {
            _banner.value = ActionBanner("Pehle valid Dispatch Code verify karein.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val name = partnerProfile.value?.name?.ifBlank { userProfile.value?.displayName.orEmpty() }
                ?: userProfile.value?.displayName.orEmpty().ifBlank { "Delivery Partner" }
            val res = repository.confirmDispatchBatchAtomically(
                partnerId = userId,
                partnerName = name,
                dispatchCode = code,
                session = session,
                factoryEntries = entries,
                allowExtraQty = allowExtraQty
            )
            _banner.value = res.fold(
                onSuccess = { batch ->
                    _unlockedDispatchCode.value = ""
                    appContext?.let { _localBatches.value = com.example.util.OfflineCodeVerifier.getLocalBatches(it, userId) }
                    onSuccess(batch)
                    ActionBanner("Dispatch Batch ${batch.batchCode} confirmed (${batch.totalReceived} tiffins · OUT_FOR_DELIVERY).")
                },
                onFailure = { ActionBanner(it.message ?: "Dispatch confirmation failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun completeFactoryBulkDelivery(
        batchId: String,
        factory: com.example.data.Factory,
        verificationCode: String,
        deliveredQty: Int,
        shortReason: String,
        method: String = "CODE",
        onSuccess: () -> Unit = {}
    ) {
        if (!isActivePartner.value) {
            _banner.value = ActionBanner("Account active nahi hai.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.completeFactoryBulkDelivery(
                partnerId = userId,
                batchId = batchId,
                factory = factory,
                verificationCodeInput = verificationCode,
                deliveredQty = deliveredQty,
                shortReason = shortReason,
                verificationMethod = method
            )
            _banner.value = res.fold(
                onSuccess = { msg ->
                    appContext?.let { _localBatches.value = com.example.util.OfflineCodeVerifier.getLocalBatches(it, userId) }
                    onSuccess()
                    ActionBanner(msg)
                },
                onFailure = { ActionBanner(it.message ?: "Delivery completion failed.", isError = true) }
            )
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notification: AppNotification) {
        viewModelScope.launch {
            repository.markNotificationRead(userId, notification)
        }
    }

    fun markAllNotificationsRead() {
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
            val p = partnerProfile.value
            val u = userProfile.value
            val res = repository.submitReferralWithdrawal(
                uid = userId,
                userName = p?.name?.ifBlank { u?.displayName.orEmpty() } ?: u?.displayName.orEmpty(),
                userPhone = p?.phone?.ifBlank { u?.phone.orEmpty() } ?: u?.phone.orEmpty(),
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

    class Factory(
        private val userId: String,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return PartnerViewModel(
                userId = userId,
                repository = PartnerRepository(appCtx),
                appContext = appCtx
            ) as T
        }
    }
}
