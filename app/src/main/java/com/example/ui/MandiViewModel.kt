package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SupabaseConfig
import com.example.data.SupabaseCredentialSource
import com.example.data.auth.SessionStore
import com.example.data.model.BillDto
import com.example.data.model.BillItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.DraftBillItem
import com.example.data.model.PaymentMode
import com.example.data.model.SabjiItemDto
import com.example.data.model.SavedBillBundle
import com.example.data.model.SupabaseSession
import com.example.data.model.TransactionDto
import com.example.data.repository.MandiRepository
import com.example.util.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

enum class CustomerFilter {
    ALL,
    DUE_ONLY,
    CLEARED
}

data class MandiUiState(
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val credentialSource: SupabaseCredentialSource = SupabaseConfig.activeSource,
    val hasBuildConfigSecrets: Boolean = SupabaseConfig.hasBuildConfigOrEnvSecrets,
    val isAuthLoading: Boolean = false,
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
    val statusMessage: String? = null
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
    val isSubmitting: Boolean = false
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

class MandiViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = SessionStore(application.applicationContext)
    private val repository = MandiRepository(application.applicationContext, sessionStore)

    private val _uiState = MutableStateFlow(MandiUiState())
    val uiState: StateFlow<MandiUiState> = _uiState.asStateFlow()

    private val _customerDetailState = MutableStateFlow(CustomerDetailUiState())
    val customerDetailState: StateFlow<CustomerDetailUiState> = _customerDetailState.asStateFlow()

    private val _billDraftState = MutableStateFlow(BillDraftUiState())
    val billDraftState: StateFlow<BillDraftUiState> = _billDraftState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.loadSavedRuntimeCredentials()
            _uiState.update {
                it.copy(
                    isSupabaseConfigured = SupabaseConfig.isConfigured,
                    credentialSource = SupabaseConfig.activeSource,
                    hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets
                )
            }
            repository.sessionFlow.collect { session ->
                val hadSession = _uiState.value.session != null
                _uiState.update {
                    it.copy(
                        session = session,
                        isSessionChecked = true,
                        isSupabaseConfigured = SupabaseConfig.isConfigured,
                        credentialSource = SupabaseConfig.activeSource,
                        hasBuildConfigSecrets = SupabaseConfig.hasBuildConfigOrEnvSecrets
                    )
                }
                if (session != null && (!hadSession || _uiState.value.customers.isEmpty())) {
                    refreshDashboard()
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
            _uiState.update { it.copy(isAuthLoading = true, errorMessage = null) }
            repository.buildGoogleOAuthUri()
                .onSuccess { uri ->
                    _uiState.update { it.copy(isAuthLoading = false) }
                    onLaunchUri(uri)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            errorMessage = err.message ?: "Unable to launch Google Sign-In"
                        )
                    }
                }
        }
    }

    fun handleAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, errorMessage = null) }
            repository.handleOAuthCallback(uri)
                .onSuccess { session ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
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
                            errorMessage = err.message ?: "Google Sign-In failed"
                        )
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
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
        }
    }

    fun refreshDashboard() {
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
    fun addSabjiItem(name: String, rate: Double, unit: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.addSabjiItem(name, rate, unit)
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

    fun updateSabjiRate(item: SabjiItemDto, newRate: Double, newUnit: String = item.unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            repository.updateSabjiItem(item.id, defaultRate = newRate, unit = newUnit)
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
}
