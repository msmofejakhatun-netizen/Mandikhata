package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.SupabaseConfig
import com.example.data.SupabaseCredentialSource
import com.example.data.auth.SessionStore
import com.example.data.model.AppConfigDto
import com.example.data.model.BillDto
import com.example.data.model.BillItemDto
import com.example.data.model.CreatedCustomerCredentials
import com.example.data.model.CustomerBillDetailsDto
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.CustomerPortalStatusDto
import com.example.data.model.DraftBillItem
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderWithItems
import com.example.data.model.PaymentMode
import com.example.data.model.PlaceOrderItemPayload
import com.example.data.model.SabjiItemDto
import com.example.data.model.SavedBillBundle
import com.example.data.model.SupabaseSession
import com.example.data.model.TransactionDto
import com.example.data.model.UserRole
import com.example.data.remote.SupabaseRealtimeManager
import com.example.data.repository.EmailAuthResult
import com.example.data.repository.MandiRepository
import com.example.data.repository.OnlineOrderRepository
import com.example.service.OnlineOrderForegroundService
import com.example.util.Formatters
import com.example.util.OrderAlertManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

enum class CustomerFilter {
    ALL,
    DUE_ONLY,
    CLEARED
}

enum class AuthAction {
    GOOGLE,
    EMAIL_LOGIN,
    EMAIL_SIGNUP
}

data class MandiUiState(
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val credentialSource: SupabaseCredentialSource = SupabaseConfig.activeSource,
    val hasBuildConfigSecrets: Boolean = SupabaseConfig.hasBuildConfigOrEnvSecrets,
    val isAuthLoading: Boolean = false,
    val activeAuthAction: AuthAction? = null,
    val isSessionChecked: Boolean = false,
    val session: SupabaseSession? = null,
    val isLoadingData: Boolean = false,
    val isSaving: Boolean = false,
    val customers: List<CustomerDto> = emptyList(),
    val sabjiItems: List<SabjiItemDto> = emptyList(),
    val bills: List<BillDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList(),
    val searchQuery: String = "",
    val customerFilter: CustomerFilter = CustomerFilter.ALL,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val authNoticeMessage: String? = null
) {
    val totalMarketDue: Double
        get() = customers.sumOf { max(0.0, it.totalDue) }

    val todaySaleTotal: Double
        get() {
            val today = Formatters.todayIsoDate()
            return bills.filter { it.billDate.startsWith(today) }.sumOf { it.todayTotal }
        }

    val todayVasooliTotal: Double
        get() {
            val today = Formatters.todayIsoDate()
            return transactions
                .filter { it.type.equals("PAYMENT", ignoreCase = true) && it.transactionDate.startsWith(today) }
                .sumOf { it.amount }
        }

    val filteredCustomers: List<CustomerDto>
        get() {
            val q = searchQuery.trim().lowercase()
            return customers.filter { customer ->
                val matchesQuery = q.isEmpty() ||
                    customer.name.lowercase().contains(q) ||
                    customer.phone.lowercase().contains(q) ||
                    customer.address.lowercase().contains(q)
                val matchesFilter = when (customerFilter) {
                    CustomerFilter.ALL -> true
                    CustomerFilter.DUE_ONLY -> customer.totalDue > 0.01
                    CustomerFilter.CLEARED -> customer.totalDue <= 0.01
                }
                matchesQuery && matchesFilter
            }
        }
}

data class CustomerDetailUiState(
    val isLoading: Boolean = false,
    val customer: CustomerDto? = null,
    val bills: List<BillDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList(),
    val billItemsByBillId: Map<String, List<BillItemDto>> = emptyMap(),
    val loadingBillIds: Set<String> = emptySet(),
    val errorMessage: String? = null
)

data class BillDraftUiState(
    val selectedCustomer: CustomerDto? = null,
    val isFetchingDue: Boolean = false,
    val previousDue: Double = 0.0,
    val draftItems: List<DraftBillItem> = emptyList(),
    val paidAmountText: String = "",
    val paymentMode: PaymentMode = PaymentMode.UPI,
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val sourceOnlineOrderId: String? = null,
    val openVerifyBagImmediately: Boolean = false
) {
    val todayTotal: Double
        get() = round(draftItems.sumOf { it.totalPrice } * 100.0) / 100.0

    val grandTotal: Double
        get() = round((previousDue + todayTotal) * 100.0) / 100.0

    val paidAmount: Double
        get() = paidAmountText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

    val closingDue: Double
        get() = round((grandTotal - paidAmount) * 100.0) / 100.0
}

data class WholesalerOnlineOrderUiState(
    val onlineOrderEnabled: Boolean = true,
    val isTogglingGlobal: Boolean = false,
    val isRealtimeConnected: Boolean = false,
    val isLoadingOrders: Boolean = false,
    val orders: List<OnlineOrderWithItems> = emptyList(),
    val ringingOrder: OnlineOrderWithItems? = null,
    val acceptedOrderPrompt: OnlineOrderWithItems? = null,
    val updatingOrderIds: Set<String> = emptySet(),
    val isCreatingLogin: Boolean = false,
    val createdCredentials: CreatedCustomerCredentials? = null,
    val loginCreationError: String? = null
) {
    val newOrdersCount: Int
        get() = orders.count { it.order.statusEnum == OnlineOrderStatus.NEW }
}

data class CustomerOrderUiState(
    val isLoading: Boolean = false,
    val portalStatus: CustomerPortalStatusDto? = null,
    val catalogItems: List<CustomerCatalogItemDto> = emptyList(),
    val cartQuantities: Map<String, Double> = emptyMap(),
    val cartUnits: Map<String, String> = emptyMap(),
    val orderNotes: String = "",
    val myOrders: List<OnlineOrderWithItems> = emptyList(),
    val isSubmitting: Boolean = false,
    val orderSubmittedSuccess: Boolean = false,
    val errorMessage: String? = null,
    val viewingBillDetails: CustomerBillDetailsDto? = null,
    val isLoadingBillDetails: Boolean = false,
    val billDetailsError: String? = null
) {
    val selectedItemCount: Int
        get() = cartQuantities.count { it.value > 0.0 }

    val canPlaceOrders: Boolean
        get() = portalStatus?.canPlaceOrders ?: true

    fun selectedUnitFor(item: CustomerCatalogItemDto): String =
        cartUnits[item.id]?.takeIf { it.isNotBlank() } ?: item.unit
}

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: AppConfigDto? = null,
    val isForceUpdate: Boolean = false,
    val dismissedForSession: Boolean = false
) {
    val shouldShowDialog: Boolean
        get() = availableUpdate != null && (isForceUpdate || !dismissedForSession)
}

class MandiViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = SessionStore(application.applicationContext)
    private val repository = MandiRepository(application.applicationContext, sessionStore)
    private val onlineOrderRepository = OnlineOrderRepository(repository)
    private val realtimeManager = SupabaseRealtimeManager()
    private val orderAlertManager = OrderAlertManager.getInstance(application.applicationContext)

    private val _uiState = MutableStateFlow(MandiUiState())
    val uiState: StateFlow<MandiUiState> = _uiState.asStateFlow()

    private val _customerDetailState = MutableStateFlow(CustomerDetailUiState())
    val customerDetailState: StateFlow<CustomerDetailUiState> = _customerDetailState.asStateFlow()

    private val _billDraftState = MutableStateFlow(BillDraftUiState())
    val billDraftState: StateFlow<BillDraftUiState> = _billDraftState.asStateFlow()

    private val _onlineOrderState = MutableStateFlow(WholesalerOnlineOrderUiState())
    val onlineOrderState: StateFlow<WholesalerOnlineOrderUiState> = _onlineOrderState.asStateFlow()

    private val _customerOrderState = MutableStateFlow(CustomerOrderUiState())
    val customerOrderState: StateFlow<CustomerOrderUiState> = _customerOrderState.asStateFlow()

    private val _appUpdateState = MutableStateFlow(AppUpdateUiState())
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private val alertedOrderIds = mutableSetOf<String>()
    private var initialOrdersLoaded = false
    private var orderPollJob: Job? = null

    init {
        viewModelScope.launch {
            realtimeManager.isConnected.collect { connected ->
                _onlineOrderState.update { it.copy(isRealtimeConnected = connected) }
            }
        }
        viewModelScope.launch {
            realtimeManager.newOrderIds.collect { orderId ->
                if (_uiState.value.session?.role == UserRole.WHOLESALER) {
                    handleIncomingOrderEvent(orderId)
                }
            }
        }
        viewModelScope.launch {
            repository.loadSavedRuntimeCredentials()
            alertedOrderIds.addAll(sessionStore.getAlertedOrderIds())
            val savedOnlineEnabled = sessionStore.getOnlineOrderEnabled()
            _onlineOrderState.update { it.copy(onlineOrderEnabled = savedOnlineEnabled) }
            _uiState.update {
                it.copy(
                    isSupabaseConfigured = SupabaseConfig.isConfigured,
                    credentialSource = SupabaseConfig.activeSource,
                    hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets
                )
            }
            checkForAppUpdate(manual = false)
            repository.sessionFlow.collect { session ->
                val previous = _uiState.value.session
                _uiState.update {
                    it.copy(
                        session = session,
                        isSessionChecked = true,
                        isSupabaseConfigured = SupabaseConfig.isConfigured,
                        credentialSource = SupabaseConfig.activeSource,
                        hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets
                    )
                }
                if (session == null) {
                    stopWholesalerListeners(stopBackgroundService = true)
                } else if (session.role == UserRole.CUSTOMER) {
                    stopWholesalerListeners(stopBackgroundService = true)
                    if (previous?.userId != session.userId || _customerOrderState.value.catalogItems.isEmpty()) {
                        refreshCustomerPortal()
                    }
                } else {
                    startWholesalerListeners(session)
                    if (previous?.userId != session.userId || _uiState.value.customers.isEmpty()) {
                        refreshDashboard()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Keep OnlineOrderForegroundService running in the background after UI closes.
        stopWholesalerListeners(stopBackgroundService = false)
    }

    private fun startWholesalerListeners(session: SupabaseSession) {
        realtimeManager.connect(session.userId, session.accessToken)
        if (_onlineOrderState.value.onlineOrderEnabled) {
            OnlineOrderForegroundService.start(getApplication())
        }
        if (orderPollJob?.isActive == true) return
        orderPollJob = viewModelScope.launch {
            while (isActive && _uiState.value.session?.role == UserRole.WHOLESALER) {
                delay(12_000L)
                fetchWholesalerOnlineOrders(triggerAlertForNew = initialOrdersLoaded)
            }
        }
    }

    private fun stopWholesalerListeners(stopBackgroundService: Boolean) {
        orderPollJob?.cancel()
        orderPollJob = null
        realtimeManager.disconnect()
        if (stopBackgroundService) {
            OnlineOrderForegroundService.stop(getApplication())
            orderAlertManager.stopRinging()
            alertedOrderIds.clear()
        }
        initialOrdersLoaded = false
    }

    fun checkForAppUpdate(manual: Boolean = false) {
        viewModelScope.launch {
            if (_appUpdateState.value.isChecking) return@launch
            _appUpdateState.update { it.copy(isChecking = true) }
            repository.fetchAppConfig()
                .onSuccess { config ->
                    if (config == null) {
                        _appUpdateState.update { it.copy(isChecking = false) }
                        if (manual) {
                            _uiState.update { it.copy(statusMessage = "App latest version par hai (v${BuildConfig.VERSION_NAME})") }
                        }
                        return@onSuccess
                    }
                    val currentCode = BuildConfig.VERSION_CODE
                    val isForced = config.forceUpdate || currentCode < config.minSupportedVersionCode
                    val hasNewer = config.latestVersionCode > currentCode || currentCode < config.minSupportedVersionCode
                    if (hasNewer) {
                        _appUpdateState.update {
                            it.copy(
                                isChecking = false,
                                availableUpdate = config,
                                isForceUpdate = isForced,
                                dismissedForSession = if (manual) false else it.dismissedForSession
                            )
                        }
                    } else {
                        _appUpdateState.update {
                            it.copy(isChecking = false, availableUpdate = null, isForceUpdate = false)
                        }
                        if (manual) {
                            _uiState.update { it.copy(statusMessage = "App latest version par hai (v${BuildConfig.VERSION_NAME})") }
                        }
                    }
                }
                .onFailure { err ->
                    _appUpdateState.update { it.copy(isChecking = false) }
                    if (manual) {
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Update check nahi ho paya")
                        }
                    }
                }
        }
    }

    fun dismissAppUpdateDialog() {
        _appUpdateState.update { state ->
            if (state.isForceUpdate) state else state.copy(dismissedForSession = true)
        }
    }

    fun consumeOpenVerifyBag() {
        _billDraftState.update { it.copy(openVerifyBagImmediately = false) }
    }

    fun openOrderFromNotification(orderId: String) {
        if (orderId.isBlank()) return
        viewModelScope.launch {
            val customerMap = _uiState.value.customers.associateBy { it.id }
            onlineOrderRepository.fetchNewOnlineOrderById(orderId, customerMap)
                .onSuccess { bundle ->
                    if (bundle != null && bundle.order.statusEnum == OnlineOrderStatus.NEW) {
                        _onlineOrderState.update { state ->
                            val merged = listOf(bundle) + state.orders.filterNot { it.order.id == bundle.order.id }
                            state.copy(orders = merged, ringingOrder = bundle, acceptedOrderPrompt = null)
                        }
                        alertedOrderIds.add(bundle.order.id)
                        sessionStore.markOrderAlerted(bundle.order.id)
                        if (!orderAlertManager.isCurrentlyRingingOrder(bundle.order.id)) {
                            orderAlertManager.startRinging(bundle)
                        }
                    }
                }
        }
    }

    fun saveSupabaseCredentials(url: String, anonKey: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, errorMessage = null) }
            repository.saveRuntimeCredentials(url, anonKey)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            isSupabaseConfigured = SupabaseConfig.isConfigured,
                            credentialSource = SupabaseConfig.activeSource,
                            hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets,
                            errorMessage = null,
                            statusMessage = "Supabase connected! You can now sign in with Google."
                        )
                    }
                    onSaved()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            errorMessage = err.message ?: "Invalid Supabase URL or Anon Key"
                        )
                    }
                }
        }
    }

    fun resetSupabaseCredentialsToSecrets() {
        viewModelScope.launch {
            repository.clearRuntimeCredentials()
            _uiState.update {
                it.copy(
                    isSupabaseConfigured = SupabaseConfig.isConfigured,
                    credentialSource = SupabaseConfig.activeSource,
                    hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets,
                    errorMessage = null,
                    statusMessage = if (SupabaseConfig.isConfigured) {
                        "Using AI Studio Secrets (BuildConfig)"
                    } else {
                        "Cleared manual override"
                    }
                )
            }
        }
    }

    fun startGoogleSignIn(onLaunchUri: (Uri) -> Unit) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAuthLoading = true,
                    activeAuthAction = AuthAction.GOOGLE,
                    errorMessage = null,
                    authNoticeMessage = null
                )
            }
            repository.buildGoogleOAuthUri()
                .onSuccess { uri ->
                    _uiState.update { it.copy(isAuthLoading = false, activeAuthAction = null) }
                    onLaunchUri(uri)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            errorMessage = err.message ?: "Unable to launch Google Sign-In"
                        )
                    }
                }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAuthLoading = true,
                    activeAuthAction = AuthAction.EMAIL_LOGIN,
                    errorMessage = null,
                    authNoticeMessage = null
                )
            }
            repository.signInWithEmail(email, password)
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            session = session,
                            errorMessage = null,
                            authNoticeMessage = null,
                            statusMessage = "Swagat hai, ${session.fullName}!"
                        )
                    }
                    if (session.role == UserRole.CUSTOMER) {
                        refreshCustomerPortal()
                    } else {
                        refreshDashboard()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            errorMessage = err.message ?: "Galat email ya password hai"
                        )
                    }
                }
        }
    }

    fun signUpWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAuthLoading = true,
                    activeAuthAction = AuthAction.EMAIL_SIGNUP,
                    errorMessage = null,
                    authNoticeMessage = null
                )
            }
            repository.signUpWithEmail(email, password)
                .onSuccess { result ->
                    when (result) {
                        is EmailAuthResult.SignedIn -> {
                            _uiState.update {
                                it.copy(
                                    isAuthLoading = false,
                                    activeAuthAction = null,
                                    session = result.session,
                                    errorMessage = null,
                                    authNoticeMessage = null,
                                    statusMessage = "Account ban gaya! Swagat hai, ${result.session.fullName}!"
                                )
                            }
                            if (result.session.role == UserRole.CUSTOMER) {
                                refreshCustomerPortal()
                            } else {
                                refreshDashboard()
                            }
                        }
                        is EmailAuthResult.ConfirmationRequired -> {
                            _uiState.update {
                                it.copy(
                                    isAuthLoading = false,
                                    activeAuthAction = null,
                                    errorMessage = null,
                                    authNoticeMessage = result.message
                                )
                            }
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            errorMessage = err.message ?: "Account nahi ban paya. Dobara try karein."
                        )
                    }
                }
        }
    }

    fun clearAuthFeedback() {
        _uiState.update { it.copy(errorMessage = null, authNoticeMessage = null) }
    }

    fun handleAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAuthLoading = true,
                    activeAuthAction = AuthAction.GOOGLE,
                    errorMessage = null,
                    authNoticeMessage = null
                )
            }
            repository.handleOAuthCallback(uri)
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            session = session,
                            statusMessage = "Swagat hai, ${session.fullName}!"
                        )
                    }
                    refreshDashboard()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            activeAuthAction = null,
                            errorMessage = err.message ?: "Google Sign-In failed"
                        )
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            stopWholesalerListeners(stopBackgroundService = true)
            repository.signOut()
            _uiState.update {
                MandiUiState(
                    isSupabaseConfigured = SupabaseConfig.isConfigured,
                    credentialSource = SupabaseConfig.activeSource,
                    hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets,
                    isSessionChecked = true,
                    session = null
                )
            }
            _billDraftState.value = BillDraftUiState()
            _customerDetailState.value = CustomerDetailUiState()
            _onlineOrderState.value = WholesalerOnlineOrderUiState()
            _customerOrderState.value = CustomerOrderUiState()
        }
    }

    fun refreshDashboard() {
        if (_uiState.value.session?.role == UserRole.CUSTOMER) {
            refreshCustomerPortal()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingData = true, errorMessage = null) }
            repository.fetchDashboardData()
                .onSuccess { payload ->
                    _uiState.update {
                        it.copy(
                            isLoadingData = false,
                            customers = payload.customers,
                            sabjiItems = payload.items,
                            bills = payload.bills,
                            transactions = payload.transactions
                        )
                    }
                    fetchWholesalerOnlineOrderSetting()
                    fetchWholesalerOnlineOrders(triggerAlertForNew = initialOrdersLoaded)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingData = false,
                            errorMessage = err.message ?: "Could not sync with Supabase"
                        )
                    }
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterChanged(filter: CustomerFilter) {
        _uiState.update { it.copy(customerFilter = filter) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun createCustomer(
        name: String,
        phone: String,
        address: String,
        openingDue: Double,
        photoUri: Uri?,
        onSuccess: (CustomerDto) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.createCustomer(name, phone, address, openingDue, photoUri)
                .onSuccess { created ->
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            customers = (listOf(created) + state.customers)
                                .sortedByDescending { it.totalDue },
                            statusMessage = "${created.name} added to MandiKhata"
                        )
                    }
                    onSuccess(created)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Could not save customer"
                        )
                    }
                }
        }
    }

    fun updateCustomer(
        customer: CustomerDto,
        name: String,
        phone: String,
        address: String,
        newPhotoUri: Uri?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.updateCustomer(
                customerId = customer.id,
                name = name,
                phone = phone,
                address = address,
                existingPhotoUrl = customer.photoUrl,
                newPhotoUri = newPhotoUri
            ).onSuccess { updated ->
                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        customers = state.customers.map { if (it.id == updated.id) updated else it },
                        statusMessage = "${updated.name} updated"
                    )
                }
                if (_customerDetailState.value.customer?.id == updated.id) {
                    _customerDetailState.update { it.copy(customer = updated) }
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Could not update customer"
                    )
                }
            }
        }
    }

    // --- BILL GENERATOR FLOW ---
    fun startBillForCustomer(customer: CustomerDto?) {
        _billDraftState.value = BillDraftUiState(
            selectedCustomer = customer,
            previousDue = customer?.totalDue ?: 0.0,
            isFetchingDue = customer != null
        )
        if (customer != null) {
            fetchFreshDueForBill(customer.id)
        }
    }

    fun selectBillCustomer(customer: CustomerDto) {
        _billDraftState.update {
            it.copy(
                selectedCustomer = customer,
                previousDue = customer.totalDue,
                isFetchingDue = true
            )
        }
        fetchFreshDueForBill(customer.id)
    }

    private fun fetchFreshDueForBill(customerId: String) {
        viewModelScope.launch {
            repository.fetchFreshCustomer(customerId)
                .onSuccess { fresh ->
                    _billDraftState.update {
                        if (it.selectedCustomer?.id == fresh.id) {
                            it.copy(
                                selectedCustomer = fresh,
                                previousDue = fresh.totalDue,
                                isFetchingDue = false
                            )
                        } else it
                    }
                }
                .onFailure {
                    _billDraftState.update { it.copy(isFetchingDue = false) }
                }
        }
    }

    fun addOrUpdateDraftItem(
        editingLocalId: String?,
        name: String,
        quantity: Double,
        unit: String,
        rate: Double
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || quantity <= 0.0 || rate < 0.0) return
        _billDraftState.update { state ->
            val updatedList = if (editingLocalId != null) {
                state.draftItems.map { item ->
                    if (item.localId == editingLocalId) {
                        item.copy(
                            itemName = cleanName,
                            quantity = quantity,
                            unit = unit,
                            rate = rate,
                            needsRateReview = rate <= 0.0
                        )
                    } else item
                }
            } else {
                state.draftItems + DraftBillItem(
                    itemName = cleanName,
                    quantity = quantity,
                    unit = unit,
                    rate = rate
                )
            }
            state.copy(draftItems = updatedList)
        }
    }

    fun addVoiceParsedItems(parsedItems: List<DraftBillItem>) {
        if (parsedItems.isEmpty()) return
        _billDraftState.update { state ->
            state.copy(draftItems = state.draftItems + parsedItems)
        }
        val missingRateCount = parsedItems.count { it.needsRateReview || it.rate <= 0.0 }
        val count = parsedItems.size
        val message = when {
            missingRateCount > 0 && count == 1 ->
                "1 item voice se add ho gaya! Amber item mein rate enter karein."
            missingRateCount > 0 ->
                "$count items voice se add ho gaye! ($missingRateCount item ka rate daalein)"
            count == 1 ->
                "1 item voice se add ho gaya!"
            else ->
                "$count items voice se add ho gaye!"
        }
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun showTransientMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun removeDraftItem(localId: String) {
        _billDraftState.update { state ->
            state.copy(draftItems = state.draftItems.filterNot { it.localId == localId })
        }
    }

    fun updateDraftPaidAmount(text: String) {
        val sanitized = text.filter { it.isDigit() || it == '.' }
        if (sanitized.count { it == '.' } <= 1) {
            _billDraftState.update { it.copy(paidAmountText = sanitized) }
        }
    }

    fun updateDraftPaymentMode(mode: PaymentMode) {
        _billDraftState.update { it.copy(paymentMode = mode) }
    }

    fun updateDraftNotes(notes: String) {
        _billDraftState.update { it.copy(notes = notes) }
    }

    fun saveCurrentBill(onSaved: (SavedBillBundle) -> Unit) {
        val draft = _billDraftState.value
        val customer = draft.selectedCustomer
        if (customer == null) {
            _uiState.update { it.copy(errorMessage = "Please select a restaurant/customer first") }
            return
        }
        if (draft.draftItems.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one sabji item") }
            return
        }

        viewModelScope.launch {
            _billDraftState.update { it.copy(isSubmitting = true) }
            repository.saveBill(
                customer = customer,
                previousDue = draft.previousDue,
                draftItems = draft.draftItems,
                paidAmount = draft.paidAmount,
                paymentMode = draft.paymentMode,
                notes = draft.notes
            ).onSuccess { bundle ->
                val linkedOrderId = draft.sourceOnlineOrderId
                if (!linkedOrderId.isNullOrBlank()) {
                    markOnlineOrderBilled(linkedOrderId, bundle.bill.id)
                }
                _billDraftState.value = BillDraftUiState()
                _uiState.update { state ->
                    state.copy(
                        customers = state.customers.map {
                            if (it.id == bundle.customer.id) bundle.customer else it
                        }.sortedByDescending { it.totalDue },
                        bills = listOf(bundle.bill) + state.bills,
                        statusMessage = "Bill saved! Closing due: ${Formatters.formatRupees(bundle.bill.closingDue)}"
                    )
                }
                refreshDashboard()
                onSaved(bundle)
            }.onFailure { err ->
                _billDraftState.update { it.copy(isSubmitting = false) }
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Failed to save bill")
                }
            }
        }
    }

    // --- CUSTOMER LEDGER SCREEN ---
    fun loadCustomerLedger(customerId: String) {
        val cached = _uiState.value.customers.firstOrNull { it.id == customerId }
        _customerDetailState.value = CustomerDetailUiState(
            isLoading = true,
            customer = cached
        )
        viewModelScope.launch {
            repository.fetchCustomerLedger(customerId)
                .onSuccess { payload ->
                    _customerDetailState.update {
                        it.copy(
                            isLoading = false,
                            customer = payload.customer,
                            bills = payload.bills,
                            transactions = payload.transactions,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _customerDetailState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Could not load customer ledger"
                        )
                    }
                }
        }
    }

    fun loadBillItemsIfNeeded(billId: String, onLoaded: (List<BillItemDto>) -> Unit = {}) {
        val existing = _customerDetailState.value.billItemsByBillId[billId]
        if (existing != null) {
            onLoaded(existing)
            return
        }
        viewModelScope.launch {
            _customerDetailState.update { it.copy(loadingBillIds = it.loadingBillIds + billId) }
            repository.fetchBillItems(billId)
                .onSuccess { items ->
                    _customerDetailState.update { state ->
                        state.copy(
                            billItemsByBillId = state.billItemsByBillId + (billId to items),
                            loadingBillIds = state.loadingBillIds - billId
                        )
                    }
                    onLoaded(items)
                }
                .onFailure { err ->
                    _customerDetailState.update { it.copy(loadingBillIds = it.loadingBillIds - billId) }
                    _uiState.update { it.copy(errorMessage = err.message ?: "Failed to fetch bill items") }
                }
        }
    }

    fun recordPayment(
        customer: CustomerDto,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String,
        onSuccess: (updatedCustomer: CustomerDto) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.recordStandalonePayment(customer, amount, paymentMode, notes)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            customers = state.customers.map {
                                if (it.id == updated.id) updated else it
                            }.sortedByDescending { it.totalDue },
                            statusMessage = "${Formatters.formatRupees(amount)} vasooli recorded!"
                        )
                    }
                    loadCustomerLedger(updated.id)
                    refreshDashboard()
                    onSuccess(updated)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Could not record payment"
                        )
                    }
                }
        }
    }

    // --- MASTER SABJI RATES ---
    fun addSabjiItem(
        name: String,
        rate: Double,
        unit: String,
        imageUri: Uri? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.addSabjiItem(name, rate, unit, imageUri = imageUri)
                .onSuccess { added ->
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            sabjiItems = (state.sabjiItems + added).sortedBy { it.name },
                            statusMessage = "${added.name} added to rate list"
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Could not add sabji item"
                        )
                    }
                }
        }
    }

    fun updateSabjiRate(
        item: SabjiItemDto,
        newRate: Double,
        newUnit: String = item.unit,
        imageUri: Uri? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.updateSabjiItem(
                itemId = item.id,
                defaultRate = newRate,
                unit = newUnit,
                imageUri = imageUri,
                imageUrl = item.imageUrl
            )
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            sabjiItems = state.sabjiItems.map { if (it.id == updated.id) updated else it },
                            statusMessage = "${updated.name} rate updated to ${Formatters.formatRupees(updated.defaultRate)}/${updated.unit}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Failed to update rate"
                        )
                    }
                }
        }
    }

    fun toggleSabjiActive(item: SabjiItemDto) {
        viewModelScope.launch {
            repository.updateSabjiItem(item.id, isActive = !item.isActive)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            sabjiItems = state.sabjiItems.map { if (it.id == updated.id) updated else it }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not update item status") }
                }
        }
    }

    // ========================================================================
    // WHOLESALER ONLINE ORDER MODULE (Toggle, Login ID, Zomato-Style Alerts)
    // ========================================================================

    fun fetchWholesalerOnlineOrderSetting() {
        viewModelScope.launch {
            onlineOrderRepository.fetchWholesalerOnlineOrderEnabled()
                .onSuccess { enabled ->
                    sessionStore.setOnlineOrderEnabled(enabled)
                    _onlineOrderState.update { it.copy(onlineOrderEnabled = enabled) }
                    if (enabled && _uiState.value.session?.role == UserRole.WHOLESALER) {
                        OnlineOrderForegroundService.start(getApplication())
                    } else {
                        OnlineOrderForegroundService.stop(getApplication())
                    }
                }
        }
    }

    fun toggleGlobalOnlineOrder(enabled: Boolean) {
        viewModelScope.launch {
            _onlineOrderState.update { it.copy(isTogglingGlobal = true, onlineOrderEnabled = enabled) }
            onlineOrderRepository.setWholesalerOnlineOrderEnabled(enabled)
                .onSuccess { saved ->
                    sessionStore.setOnlineOrderEnabled(saved)
                    _onlineOrderState.update { it.copy(isTogglingGlobal = false, onlineOrderEnabled = saved) }
                    if (saved) {
                        OnlineOrderForegroundService.start(getApplication())
                    } else {
                        OnlineOrderForegroundService.stop(getApplication())
                    }
                    _uiState.update {
                        it.copy(
                            statusMessage = if (saved) {
                                "Online Order ON — Grahak ab order bhej sakte hain!"
                            } else {
                                "Online Order OFF — Customers ke liye band kar diya gaya."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _onlineOrderState.update { it.copy(isTogglingGlobal = false, onlineOrderEnabled = !enabled) }
                    _uiState.update {
                        it.copy(errorMessage = err.message ?: "Could not update Online Order toggle")
                    }
                }
        }
    }

    fun toggleCustomerOnlineOrder(customer: CustomerDto, enabled: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            onlineOrderRepository.setCustomerOnlineOrderEnabled(customer.id, enabled)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        state.copy(
                            isSaving = false,
                            customers = state.customers.map { if (it.id == updated.id) updated else it },
                            statusMessage = if (enabled) {
                                "${updated.name} ke liye Online Order ON"
                            } else {
                                "${updated.name} ke liye Online Order OFF"
                            }
                        )
                    }
                    if (_customerDetailState.value.customer?.id == updated.id) {
                        _customerDetailState.update { it.copy(customer = updated) }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Customer toggle update nahi ho paya"
                        )
                    }
                }
        }
    }

    fun createCustomerLoginId(customer: CustomerDto, loginId: String, password: String) {
        viewModelScope.launch {
            _onlineOrderState.update {
                it.copy(isCreatingLogin = true, loginCreationError = null, createdCredentials = null)
            }
            onlineOrderRepository.createCustomerLoginId(customer, loginId, password)
                .onSuccess { creds ->
                    _onlineOrderState.update {
                        it.copy(
                            isCreatingLogin = false,
                            createdCredentials = creds,
                            loginCreationError = null
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            customers = state.customers.map {
                                if (it.id == customer.id) {
                                    it.copy(customerLoginId = creds.loginId, onlineOrderEnabled = true)
                                } else it
                            },
                            statusMessage = "Online Order ID '${creds.loginId}' ban gaya!"
                        )
                    }
                    if (_customerDetailState.value.customer?.id == customer.id) {
                        _customerDetailState.update {
                            it.copy(
                                customer = it.customer?.copy(
                                    customerLoginId = creds.loginId,
                                    onlineOrderEnabled = true
                                )
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _onlineOrderState.update {
                        it.copy(
                            isCreatingLogin = false,
                            loginCreationError = err.message ?: "Customer Login ID nahi ban paya"
                        )
                    }
                }
        }
    }

    fun clearCreatedCustomerCredentials() {
        _onlineOrderState.update { it.copy(createdCredentials = null, loginCreationError = null) }
    }

    fun fetchWholesalerOnlineOrders(triggerAlertForNew: Boolean = false) {
        viewModelScope.launch {
            _onlineOrderState.update { it.copy(isLoadingOrders = true) }
            val customerMap = _uiState.value.customers.associateBy { it.id }
            onlineOrderRepository.fetchWholesalerOnlineOrders(customerMap)
                .onSuccess { orders ->
                    _onlineOrderState.update { it.copy(isLoadingOrders = false, orders = orders) }
                    val newOnes = orders.filter { it.order.statusEnum == OnlineOrderStatus.NEW }
                    val activeRingingId = _onlineOrderState.value.ringingOrder?.order?.id
                    if (activeRingingId != null && newOnes.none { it.order.id == activeRingingId }) {
                        orderAlertManager.stopRingingIfOrderMatches(activeRingingId)
                        _onlineOrderState.update { state ->
                            if (state.ringingOrder?.order?.id == activeRingingId) {
                                state.copy(ringingOrder = null)
                            } else {
                                state
                            }
                        }
                    }
                    if (!initialOrdersLoaded) {
                        initialOrdersLoaded = true
                        // Ring on first load only if there is a fresh NEW order while wholesaler hasn't seen it
                        val firstUnseen = newOnes.firstOrNull { it.order.id !in alertedOrderIds }
                        if (firstUnseen != null && _onlineOrderState.value.ringingOrder == null && triggerAlertForNew) {
                            triggerRingingAlert(firstUnseen)
                        }
                    } else if (triggerAlertForNew) {
                        val incoming = newOnes.firstOrNull { it.order.id !in alertedOrderIds }
                        if (incoming != null && _onlineOrderState.value.ringingOrder == null) {
                            triggerRingingAlert(incoming)
                        }
                    }
                }
                .onFailure {
                    _onlineOrderState.update { it.copy(isLoadingOrders = false) }
                }
        }
    }

    private fun handleIncomingOrderEvent(orderId: String) {
        if (orderId in alertedOrderIds) return
        viewModelScope.launch {
            val customerMap = _uiState.value.customers.associateBy { it.id }
            onlineOrderRepository.fetchNewOnlineOrderById(orderId, customerMap)
                .onSuccess { bundle ->
                    if (bundle != null) {
                        _onlineOrderState.update { state ->
                            val merged = listOf(bundle) + state.orders.filterNot { it.order.id == bundle.order.id }
                            state.copy(orders = merged)
                        }
                        if (bundle.order.statusEnum == OnlineOrderStatus.NEW) {
                            triggerRingingAlert(bundle)
                        }
                    }
                }
        }
    }

    private fun triggerRingingAlert(order: OnlineOrderWithItems) {
        alertedOrderIds.add(order.order.id)
        viewModelScope.launch { sessionStore.markOrderAlerted(order.order.id) }
        _onlineOrderState.update { it.copy(ringingOrder = order, acceptedOrderPrompt = null) }
        orderAlertManager.startRinging(order)
    }

    fun acceptOnlineOrder(order: OnlineOrderWithItems, showBillPrompt: Boolean) {
        orderAlertManager.stopRinging()
        viewModelScope.launch {
            _onlineOrderState.update { state ->
                state.copy(
                    ringingOrder = if (state.ringingOrder?.order?.id == order.order.id) null else state.ringingOrder,
                    updatingOrderIds = state.updatingOrderIds + order.order.id
                )
            }
            onlineOrderRepository.updateOrderStatus(order.order.id, OnlineOrderStatus.ACCEPTED)
                .onSuccess { updatedDto ->
                    val updatedBundle = order.copy(order = updatedDto)
                    _onlineOrderState.update { state ->
                        state.copy(
                            updatingOrderIds = state.updatingOrderIds - order.order.id,
                            orders = state.orders.map { if (it.order.id == order.order.id) updatedBundle else it },
                            acceptedOrderPrompt = if (showBillPrompt) updatedBundle else state.acceptedOrderPrompt
                        )
                    }
                    _uiState.update { it.copy(statusMessage = "${order.customerName} ka order ACCEPT ho gaya!") }
                }
                .onFailure { err ->
                    _onlineOrderState.update { state ->
                        state.copy(updatingOrderIds = state.updatingOrderIds - order.order.id)
                    }
                    _uiState.update { it.copy(errorMessage = err.message ?: "Order accept nahi ho paya") }
                }
        }
    }

    fun rejectOnlineOrder(order: OnlineOrderWithItems) {
        orderAlertManager.stopRinging()
        viewModelScope.launch {
            _onlineOrderState.update { state ->
                state.copy(
                    ringingOrder = if (state.ringingOrder?.order?.id == order.order.id) null else state.ringingOrder,
                    acceptedOrderPrompt = null,
                    updatingOrderIds = state.updatingOrderIds + order.order.id
                )
            }
            onlineOrderRepository.updateOrderStatus(order.order.id, OnlineOrderStatus.REJECTED)
                .onSuccess { updatedDto ->
                    _onlineOrderState.update { state ->
                        state.copy(
                            updatingOrderIds = state.updatingOrderIds - order.order.id,
                            orders = state.orders.map {
                                if (it.order.id == order.order.id) it.copy(order = updatedDto) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(statusMessage = "${order.customerName} ka order REJECT kar diya gaya.") }
                }
                .onFailure { err ->
                    _onlineOrderState.update { state ->
                        state.copy(updatingOrderIds = state.updatingOrderIds - order.order.id)
                    }
                    _uiState.update { it.copy(errorMessage = err.message ?: "Order reject nahi ho paya") }
                }
        }
    }

    fun dismissAcceptedOrderPrompt() {
        _onlineOrderState.update { it.copy(acceptedOrderPrompt = null) }
    }

    fun prefillBillFromOnlineOrder(order: OnlineOrderWithItems) {
        orderAlertManager.stopRinging()
        _onlineOrderState.update {
            it.copy(ringingOrder = null, acceptedOrderPrompt = null)
        }
        val matchedCustomer = _uiState.value.customers.firstOrNull { it.id == order.order.customerId }
            ?: CustomerDto(
                id = order.order.customerId,
                name = order.customerName.ifBlank { "Restaurant" },
                phone = order.customerPhone,
                photoUrl = order.customerPhotoUrl
            )
        val rates = _uiState.value.sabjiItems
        val prefilledItems = order.items.map { ordered ->
            val matchedRateItem = rates.firstOrNull { !ordered.itemId.isNullOrBlank() && it.id == ordered.itemId }
                ?: rates.firstOrNull { it.name.equals(ordered.itemName, ignoreCase = true) }
                ?: rates.firstOrNull {
                    it.name.contains(ordered.itemName, ignoreCase = true) ||
                        ordered.itemName.contains(it.name.substringBefore("(").trim(), ignoreCase = true)
                }
            val rate = matchedRateItem?.defaultRate ?: 0.0
            DraftBillItem(
                itemName = ordered.itemName,
                quantity = ordered.quantity,
                unit = ordered.unit,
                rate = rate,
                needsRateReview = rate <= 0.0
            )
        }
        _billDraftState.value = BillDraftUiState(
            selectedCustomer = matchedCustomer,
            previousDue = matchedCustomer.totalDue,
            isFetchingDue = true,
            draftItems = prefilledItems,
            notes = order.order.notes.orEmpty(),
            sourceOnlineOrderId = order.order.id,
            openVerifyBagImmediately = true
        )
        fetchFreshDueForBill(matchedCustomer.id)
        _uiState.update {
            it.copy(statusMessage = "${prefilledItems.size} ordered items ready! Rate check/edit karke bill confirm karein.")
        }
    }

    private fun markOnlineOrderBilled(orderId: String, billId: String) {
        viewModelScope.launch {
            onlineOrderRepository.updateOrderStatus(
                orderId = orderId,
                status = OnlineOrderStatus.BILLED,
                billId = billId
            )
                .onSuccess { updated ->
                    _onlineOrderState.update { state ->
                        state.copy(
                            orders = state.orders.map {
                                if (it.order.id == orderId) it.copy(order = updated) else it
                            }
                        )
                    }
                }
        }
    }

    // ========================================================================
    // ZERO-PRICE CUSTOMER ORDER PORTAL
    // ========================================================================

    fun refreshCustomerPortal() {
        viewModelScope.launch {
            _customerOrderState.update { it.copy(isLoading = true, errorMessage = null) }
            val portalRes = onlineOrderRepository.fetchCustomerPortalStatus()
            val catalogRes = onlineOrderRepository.fetchCustomerCatalog()
            val ordersRes = onlineOrderRepository.fetchCustomerMyOrders()

            val portal = portalRes.getOrNull()
            val catalog = catalogRes.getOrDefault(emptyList())
            val myOrders = ordersRes.getOrDefault(emptyList())
            val err = portalRes.exceptionOrNull()?.message
                ?: catalogRes.exceptionOrNull()?.message
                ?: ordersRes.exceptionOrNull()?.message

            _customerOrderState.update {
                it.copy(
                    isLoading = false,
                    portalStatus = portal ?: it.portalStatus,
                    catalogItems = catalog,
                    myOrders = myOrders,
                    errorMessage = err
                )
            }
        }
    }

    fun updateCustomerCartQuantity(itemId: String, newQty: Double, unit: String? = null) {
        val safeQty = round(max(0.0, newQty) * 1000.0) / 1000.0
        _customerOrderState.update { state ->
            val updatedQty = state.cartQuantities.toMutableMap()
            val updatedUnits = state.cartUnits.toMutableMap()
            if (safeQty <= 0.0001) {
                updatedQty.remove(itemId)
                updatedUnits.remove(itemId)
            } else {
                updatedQty[itemId] = safeQty
                if (!unit.isNullOrBlank()) {
                    updatedUnits[itemId] = unit.trim()
                }
            }
            state.copy(
                cartQuantities = updatedQty,
                cartUnits = updatedUnits,
                errorMessage = null
            )
        }
    }

    fun updateCustomerOrderNotes(notes: String) {
        _customerOrderState.update { it.copy(orderNotes = notes) }
    }

    fun dismissCustomerOrderConfirmation() {
        _customerOrderState.update { it.copy(orderSubmittedSuccess = false) }
    }

    fun submitCustomerOnlineOrder() {
        val state = _customerOrderState.value
        if (!state.canPlaceOrders) {
            _customerOrderState.update {
                it.copy(errorMessage = "Abhi Online Order band hai, baad mein try karein.")
            }
            return
        }
        val selectedItems = state.catalogItems.mapNotNull { item ->
            val qty = state.cartQuantities[item.id] ?: 0.0
            if (qty > 0.0) {
                PlaceOrderItemPayload(
                    itemId = item.id,
                    itemName = item.name,
                    quantity = qty,
                    unit = state.selectedUnitFor(item)
                )
            } else null
        }
        if (selectedItems.isEmpty()) {
            _customerOrderState.update { it.copy(errorMessage = "Kam se kam ek sabji item chunein") }
            return
        }

        viewModelScope.launch {
            _customerOrderState.update { it.copy(isSubmitting = true, errorMessage = null) }
            onlineOrderRepository.placeCustomerOrder(
                notes = state.orderNotes,
                items = selectedItems,
                portalStatus = state.portalStatus
            )
                .onSuccess {
                    _customerOrderState.update {
                        it.copy(
                            isSubmitting = false,
                            cartQuantities = emptyMap(),
                            cartUnits = emptyMap(),
                            orderNotes = "",
                            orderSubmittedSuccess = true,
                            errorMessage = null
                        )
                    }
                    refreshCustomerPortal()
                }
                .onFailure { err ->
                    _customerOrderState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message
                                ?: err.javaClass.simpleName
                                ?: "Unknown error placing order"
                        )
                    }
                }
        }
    }

    fun loadCustomerBillDetails(orderId: String) {
        viewModelScope.launch {
            _customerOrderState.update {
                it.copy(
                    isLoadingBillDetails = true,
                    billDetailsError = null,
                    viewingBillDetails = null
                )
            }
            onlineOrderRepository.fetchCustomerBillDetails(orderId)
                .onSuccess { details ->
                    _customerOrderState.update {
                        it.copy(
                            isLoadingBillDetails = false,
                            viewingBillDetails = details,
                            billDetailsError = null
                        )
                    }
                }
                .onFailure { err ->
                    _customerOrderState.update {
                        it.copy(
                            isLoadingBillDetails = false,
                            billDetailsError = err.message ?: "Bill load nahi ho paya. Dobara try karein."
                        )
                    }
                }
        }
    }

    fun dismissCustomerBillDetails() {
        _customerOrderState.update {
            it.copy(
                viewingBillDetails = null,
                isLoadingBillDetails = false,
                billDetailsError = null
            )
        }
    }
}
