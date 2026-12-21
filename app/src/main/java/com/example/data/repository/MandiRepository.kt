package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.SupabaseConfig
import com.example.data.auth.SessionStore
import com.example.data.model.AppConfigDto
import com.example.data.model.BillDto
import com.example.data.model.BillInsert
import com.example.data.model.BillItemDto
import com.example.data.model.BillItemInsert
import com.example.data.model.CustomerDto
import com.example.data.model.CustomerDueUpdate
import com.example.data.model.CustomerInsert
import com.example.data.model.CustomerPortalStatusDto
import com.example.data.model.CustomerUpdate
import com.example.data.model.DraftBillItem
import com.example.data.model.EmailPasswordRequest
import com.example.data.model.PaymentMode
import com.example.data.model.PkceTokenRequest
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.SabjiItemDto
import com.example.data.model.SabjiItemInsert
import com.example.data.model.SabjiItemUpdate
import com.example.data.model.SavedBillBundle
import com.example.data.model.SupabaseSession
import com.example.data.model.TransactionDto
import com.example.data.model.TransactionInsert
import com.example.data.model.UserRole
import com.example.data.remote.SupabaseAuthApi
import com.example.data.remote.SupabaseRestApi
import com.example.util.Formatters
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.round

data class DashboardPayload(
    val customers: List<CustomerDto>,
    val items: List<SabjiItemDto>,
    val bills: List<BillDto>,
    val transactions: List<TransactionDto>
)

data class CustomerLedgerPayload(
    val customer: CustomerDto,
    val bills: List<BillDto>,
    val transactions: List<TransactionDto>
)

sealed class EmailAuthResult {
    data class SignedIn(val session: SupabaseSession) : EmailAuthResult()
    data class ConfirmationRequired(val message: String) : EmailAuthResult()
}

class MandiRepository(
    private val appContext: Context,
    private val sessionStore: SessionStore
) {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val apiLock = Any()
    @Volatile
    private var cachedBaseUrl: String = SupabaseConfig.safeBaseUrl
    @Volatile
    private var cachedRetrofit: Retrofit = buildRetrofit(cachedBaseUrl)
    @Volatile
    private var cachedAuthApi: SupabaseAuthApi = cachedRetrofit.create(SupabaseAuthApi::class.java)
    @Volatile
    private var cachedRestApi: SupabaseRestApi = cachedRetrofit.create(SupabaseRestApi::class.java)

    private fun buildRetrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private fun ensureClientsUpToDate() {
        val target = SupabaseConfig.safeBaseUrl
        if (target != cachedBaseUrl) {
            synchronized(apiLock) {
                val latest = SupabaseConfig.safeBaseUrl
                if (latest != cachedBaseUrl) {
                    cachedBaseUrl = latest
                    cachedRetrofit = buildRetrofit(latest)
                    cachedAuthApi = cachedRetrofit.create(SupabaseAuthApi::class.java)
                    cachedRestApi = cachedRetrofit.create(SupabaseRestApi::class.java)
                }
            }
        }
    }

    internal val authApi: SupabaseAuthApi
        get() {
            ensureClientsUpToDate()
            return cachedAuthApi
        }

    internal val restApi: SupabaseRestApi
        get() {
            ensureClientsUpToDate()
            return cachedRestApi
        }

    val sessionFlow: Flow<SupabaseSession?> = sessionStore.sessionFlow
    val customCredentialsFlow = sessionStore.customCredentialsFlow

    suspend fun loadSavedRuntimeCredentials() {
        val creds = sessionStore.getCustomCredentials()
        if (creds.url.isNotBlank() || creds.anonKey.isNotBlank()) {
            SupabaseConfig.setRuntimeOverride(creds.url, creds.anonKey)
            ensureClientsUpToDate()
        }
    }

    suspend fun saveRuntimeCredentials(url: String, anonKey: String): Result<Unit> = runCatching {
        val cleanUrl = url.trim().trim('"', '\'').trim().trimEnd('/')
        val cleanKey = anonKey.trim().trim('"', '\'').trim()
        require(SupabaseConfig.isValidUrl(cleanUrl)) {
            "Enter a valid Supabase URL starting with https:// (e.g., https://xyz.supabase.co)"
        }
        require(SupabaseConfig.isValidAnonKey(cleanKey)) {
            "Enter a valid Supabase Anon / Publishable Key"
        }
        sessionStore.saveCustomCredentials(cleanUrl, cleanKey)
        SupabaseConfig.setRuntimeOverride(cleanUrl, cleanKey)
        ensureClientsUpToDate()
    }

    suspend fun clearRuntimeCredentials() {
        sessionStore.clearCustomCredentials()
        SupabaseConfig.clearRuntimeOverride()
        ensureClientsUpToDate()
    }

    suspend fun buildGoogleOAuthUri(): Result<Uri> = runCatching {
        requireConfigured()
        val challenge = sessionStore.createAndStorePkceChallenge()
        Uri.parse("${SupabaseConfig.rawUrl}/auth/v1/authorize")
            .buildUpon()
            .appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", SupabaseConfig.OAUTH_REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("prompt", "select_account")
            .build()
    }

    suspend fun handleOAuthCallback(uri: Uri): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            if (uri.scheme != "mandikhata" || uri.host != "auth-callback") {
                throw IllegalArgumentException("Invalid OAuth callback URI")
            }

            val errorDesc = uri.getQueryParameter("error_description")
                ?: uri.getQueryParameter("error")
            if (!errorDesc.isNullOrBlank()) {
                throw IllegalStateException("Google Sign-In cancelled: $errorDesc")
            }

            val authCode = uri.getQueryParameter("code")
            val session = if (!authCode.isNullOrBlank()) {
                val verifier = sessionStore.consumePkceVerifier()
                    ?: throw IllegalStateException("Sign-In session expired. Please try again.")
                val res = authApi.exchangePkceCode(
                    apiKey = SupabaseConfig.anonKey,
                    request = PkceTokenRequest(authCode = authCode, codeVerifier = verifier)
                )
                val body = unwrapResponse(res, "Google Sign-In token exchange failed")
                val access = body.accessToken ?: throw IllegalStateException("Missing access token")
                val refresh = body.refreshToken ?: throw IllegalStateException("Missing refresh token")
                val expiresAt = body.expiresAt
                    ?: ((System.currentTimeMillis() / 1000L) + (body.expiresIn ?: 3600L))
                val user = body.user ?: fetchUserProfile(access)
                SupabaseSession(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtEpochSec = expiresAt,
                    userId = user.id,
                    email = user.email.orEmpty(),
                    fullName = user.displayName,
                    avatarUrl = user.avatarUrl
                )
            } else {
                // Fallback for implicit OAuth fragment (#access_token=...&refresh_token=...)
                val fragmentParams = parseFragment(uri.fragment.orEmpty())
                val access = fragmentParams["access_token"]
                    ?: throw IllegalStateException("No authorization code received from Supabase")
                val refresh = fragmentParams["refresh_token"].orEmpty()
                val expiresIn = fragmentParams["expires_in"]?.toLongOrNull() ?: 3600L
                val expiresAt = (System.currentTimeMillis() / 1000L) + expiresIn
                val user = fetchUserProfile(access)
                SupabaseSession(
                    accessToken = access,
                    refreshToken = refresh.ifBlank { access },
                    expiresAtEpochSec = expiresAt,
                    userId = user.id,
                    email = user.email.orEmpty(),
                    fullName = user.displayName,
                    avatarUrl = user.avatarUrl
                )
            }

            val resolved = resolveRoleForSession(session)
            sessionStore.saveSession(resolved)
            if (resolved.role == UserRole.WHOLESALER) {
                seedDefaultSabjiItemsIfEmpty(resolved)
            }
            resolved
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<SupabaseSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val rawInput = email.trim().lowercase()
                if (rawInput.isBlank()) {
                    throw IllegalArgumentException("Kripya apna email ya login ID dalein")
                }
                val cleanEmail = resolveLoginEmail(rawInput)
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                    throw IllegalArgumentException("Sahi email ya Customer Login ID dalein (jaise: tajhotel ya naam@gmail.com)")
                }
                if (password.isEmpty()) {
                    throw IllegalArgumentException("Kripya password dalein")
                }
                if (password.length < 6) {
                    throw IllegalArgumentException("Password kam se kam 6 characters ka hona chahiye")
                }

                val res = authApi.signInWithEmail(
                    apiKey = SupabaseConfig.anonKey,
                    request = EmailPasswordRequest(email = cleanEmail, password = password)
                )
                if (!res.isSuccessful) {
                    val errBody = res.errorBody()?.string().orEmpty()
                    throw IllegalStateException(mapEmailAuthError(res.code(), errBody, isSignUp = false))
                }
                val body = res.body()
                    ?: throw IllegalStateException("Login response khali aaya. Dobara try karein.")
                val access = body.accessToken
                    ?: throw IllegalStateException("Aapka email verify nahi hua hai. Email inbox check karke confirm karein.")
                val refresh = body.refreshToken ?: access
                val expiresAt = body.expiresAt
                    ?: ((System.currentTimeMillis() / 1000L) + (body.expiresIn ?: 3600L))
                val user = body.user ?: fetchUserProfile(access)
                val baseSession = SupabaseSession(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtEpochSec = expiresAt,
                    userId = user.id,
                    email = user.email.orEmpty().ifBlank { cleanEmail },
                    fullName = user.displayName,
                    avatarUrl = user.avatarUrl
                )
                val resolved = resolveRoleForSession(baseSession)
                sessionStore.saveSession(resolved)
                if (resolved.role == UserRole.WHOLESALER) {
                    seedDefaultSabjiItemsIfEmpty(resolved)
                }
                resolved
            }
        }

    suspend fun signUpWithEmail(email: String, password: String): Result<EmailAuthResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val cleanEmail = email.trim().lowercase()
                if (cleanEmail.isBlank()) {
                    throw IllegalArgumentException("Kripya apna email dalein")
                }
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                    throw IllegalArgumentException("Sahi email address dalein (jaise: naam@gmail.com)")
                }
                if (password.isEmpty()) {
                    throw IllegalArgumentException("Kripya password dalein")
                }
                if (password.length < 6) {
                    throw IllegalArgumentException("Password kam se kam 6 characters ka hona chahiye")
                }

                val res = authApi.signUpWithEmail(
                    apiKey = SupabaseConfig.anonKey,
                    request = EmailPasswordRequest(email = cleanEmail, password = password)
                )
                if (!res.isSuccessful) {
                    val errBody = res.errorBody()?.string().orEmpty()
                    throw IllegalStateException(mapEmailAuthError(res.code(), errBody, isSignUp = true))
                }
                val body = res.body()
                    ?: throw IllegalStateException("Sign up response khali aaya. Dobara try karein.")

                val access = body.accessToken
                if (access.isNullOrBlank()) {
                    EmailAuthResult.ConfirmationRequired(
                        "Aapke email par verification link bheja gaya hai. Confirm karke login karein."
                    )
                } else {
                    val refresh = body.refreshToken ?: access
                    val expiresAt = body.expiresAt
                        ?: ((System.currentTimeMillis() / 1000L) + (body.expiresIn ?: 3600L))
                    val user = body.user ?: fetchUserProfile(access)
                    val baseSession = SupabaseSession(
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtEpochSec = expiresAt,
                        userId = user.id,
                        email = user.email.orEmpty().ifBlank { cleanEmail },
                        fullName = user.displayName,
                        avatarUrl = user.avatarUrl
                    )
                    val resolved = resolveRoleForSession(baseSession)
                    sessionStore.saveSession(resolved)
                    if (resolved.role == UserRole.WHOLESALER) {
                        seedDefaultSabjiItemsIfEmpty(resolved)
                    }
                    EmailAuthResult.SignedIn(resolved)
                }
            }
        }

    internal fun mapEmailAuthError(httpCode: Int, errorBody: String, isSignUp: Boolean): String {
        val lower = errorBody.lowercase()
        return when {
            lower.contains("email_not_confirmed") || lower.contains("email not confirmed") ->
                "Aapka email verify nahi hua hai. Email inbox check karke confirm karein."
            lower.contains("invalid_credentials") || lower.contains("invalid login credentials") ->
                "Galat email/ID ya password hai"
            lower.contains("user_already_exists") || lower.contains("already registered") || lower.contains("already exists") ->
                "Is email/login ID se pehle se account hai."
            lower.contains("weak_password") || lower.contains("password should be at least") ->
                "Password kam se kam 6 characters ka hona chahiye"
            lower.contains("invalid_email") || lower.contains("unable to validate email") ->
                "Sahi email ya Login ID dalein"
            lower.contains("email_provider_disabled") || lower.contains("signup_disabled") || lower.contains("signups not allowed") ->
                "Supabase Auth mein Email provider abhi disabled hai. Dashboard se enable karein."
            httpCode == 429 || lower.contains("rate_limit") || lower.contains("too many requests") ->
                "Bahut zyada koshish ki gayi. Kuch der baad dobara try karein."
            httpCode == 400 && !isSignUp ->
                "Galat email/ID ya password hai"
            isSignUp ->
                "Account nahi ban paya. Kripya email/password check karke dobara try karein."
            else ->
                "Login nahi ho paya. Kripya internet aur login details check karein."
        }
    }

    internal fun resolveLoginEmail(rawInput: String): String {
        val clean = rawInput.trim().lowercase()
        return if (clean.contains("@")) {
            clean
        } else {
            val slug = clean.filter { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }
            if (slug.length >= 3) "$slug@${SupabaseConfig.CUSTOMER_LOGIN_DOMAIN}" else clean
        }
    }

    internal suspend fun fetchCustomerPortalStatusInternal(accessToken: String): CustomerPortalStatusDto? {
        return runCatching {
            val res = restApi.getCustomerPortalStatus(
                apiKey = SupabaseConfig.anonKey,
                bearer = "Bearer $accessToken"
            )
            if (!res.isSuccessful) return@runCatching null
            res.body()?.firstOrNull()
        }.getOrNull()
    }

    private suspend fun resolveRoleForSession(session: SupabaseSession): SupabaseSession {
        val portal = fetchCustomerPortalStatusInternal(session.accessToken)
        return if (portal != null && portal.customerId.isNotBlank()) {
            session.copy(
                fullName = portal.customerName.ifBlank { session.fullName },
                avatarUrl = portal.customerPhotoUrl ?: session.avatarUrl,
                role = UserRole.CUSTOMER,
                customerId = portal.customerId
            )
        } else {
            session.copy(role = UserRole.WHOLESALER, customerId = null)
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val current = sessionStore.getSession()
        if (current != null && SupabaseConfig.isConfigured) {
            runCatching {
                authApi.logout(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${current.accessToken}"
                )
            }
        }
        sessionStore.clearSession()
    }

    suspend fun fetchDashboardData(): Result<DashboardPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val bearer = "Bearer ${session.accessToken}"
            val apiKey = SupabaseConfig.anonKey

            val customers = unwrapResponse(restApi.getCustomers(apiKey, bearer), "Could not load customers")
            var items = unwrapResponse(restApi.getItems(apiKey, bearer), "Could not load sabji list")
            if (items.isEmpty()) {
                items = seedDefaultSabjiItemsIfEmpty(session)
            }
            val bills = unwrapResponse(restApi.getBills(apiKey, bearer), "Could not load bills")
            val transactions = unwrapResponse(restApi.getTransactions(apiKey, bearer), "Could not load transactions")

            DashboardPayload(
                customers = customers,
                items = items,
                bills = bills,
                transactions = transactions
            )
        }
    }

    suspend fun fetchFreshCustomer(customerId: String): Result<CustomerDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val list = unwrapResponse(
                restApi.getCustomerById(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$customerId"
                ),
                "Could not fetch latest customer due"
            )
            list.firstOrNull() ?: throw IllegalStateException("Customer not found")
        }
    }

    suspend fun fetchCustomerLedger(customerId: String): Result<CustomerLedgerPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val apiKey = SupabaseConfig.anonKey
            val bearer = "Bearer ${session.accessToken}"

            val customerList = unwrapResponse(
                restApi.getCustomerById(apiKey, bearer, "eq.$customerId"),
                "Customer not found"
            )
            val customer = customerList.firstOrNull()
                ?: throw IllegalStateException("Customer record not found")
            val bills = unwrapResponse(
                restApi.getBillsForCustomer(apiKey, bearer, "eq.$customerId"),
                "Failed to load customer bills"
            )
            val transactions = unwrapResponse(
                restApi.getTransactionsForCustomer(apiKey, bearer, "eq.$customerId"),
                "Failed to load customer ledger"
            )
            CustomerLedgerPayload(customer, bills, transactions)
        }
    }

    suspend fun fetchBillItems(billId: String): Result<List<BillItemDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            unwrapResponse(
                restApi.getBillItems(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    billIdFilter = "eq.$billId"
                ),
                "Could not load bill items"
            )
        }
    }

    suspend fun createCustomer(
        name: String,
        phone: String,
        address: String,
        openingDue: Double,
        photoUri: Uri?
    ): Result<CustomerDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val trimmedName = name.trim()
            require(trimmedName.isNotEmpty()) { "Please enter restaurant or customer name" }
            val safeDue = round2(openingDue.takeIf { it.isFinite() } ?: 0.0)

            val uploadedPhotoUrl = if (photoUri != null) {
                uploadCustomerPhoto(session, photoUri)
            } else {
                null
            }

            val inserted = unwrapResponse(
                restApi.insertCustomer(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    customer = CustomerInsert(
                        userId = session.userId,
                        name = trimmedName,
                        phone = normalizePhoneForDb(phone),
                        photoUrl = uploadedPhotoUrl,
                        address = address.trim(),
                        totalDue = safeDue
                    )
                ),
                "Could not save customer"
            )
            inserted.firstOrNull() ?: throw IllegalStateException("Customer save returned empty")
        }
    }

    suspend fun updateCustomer(
        customerId: String,
        name: String,
        phone: String,
        address: String,
        existingPhotoUrl: String?,
        newPhotoUri: Uri?
    ): Result<CustomerDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val trimmedName = name.trim()
            require(trimmedName.isNotEmpty()) { "Name cannot be empty" }

            val finalPhotoUrl = if (newPhotoUri != null) {
                uploadCustomerPhoto(session, newPhotoUri)
            } else {
                existingPhotoUrl
            }

            val updated = unwrapResponse(
                restApi.updateCustomer(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$customerId",
                    update = CustomerUpdate(
                        name = trimmedName,
                        phone = normalizePhoneForDb(phone),
                        photoUrl = finalPhotoUrl,
                        address = address.trim()
                    )
                ),
                "Could not update customer"
            )
            updated.firstOrNull() ?: throw IllegalStateException("Customer update returned empty")
        }
    }

    suspend fun saveBill(
        customer: CustomerDto,
        previousDue: Double,
        draftItems: List<DraftBillItem>,
        paidAmount: Double,
        paymentMode: PaymentMode,
        notes: String = ""
    ): Result<SavedBillBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            require(draftItems.isNotEmpty()) { "Add at least one sabji item to generate a bill" }
            val safePrev = round2(previousDue)
            val safeToday = round2(draftItems.sumOf { it.totalPrice })
            val safeGrand = round2(safePrev + safeToday)
            val safePaid = round2(max(0.0, paidAmount))
            val safeClosing = round2(safeGrand - safePaid)
            val status = when {
                safeClosing <= 0.0 -> "PAID"
                safePaid > 0.0 -> "PARTIAL"
                else -> "UNPAID"
            }

            val apiKey = SupabaseConfig.anonKey
            val bearer = "Bearer ${session.accessToken}"

            val insertedBills = unwrapResponse(
                restApi.insertBill(
                    apiKey = apiKey,
                    bearer = bearer,
                    bill = BillInsert(
                        userId = session.userId,
                        customerId = customer.id,
                        billDate = Formatters.todayIsoDate(),
                        previousDue = safePrev,
                        todayTotal = safeToday,
                        grandTotal = safeGrand,
                        paidAmount = safePaid,
                        closingDue = safeClosing,
                        status = status
                    )
                ),
                "Could not save bill"
            )
            val savedBill = insertedBills.firstOrNull()
                ?: throw IllegalStateException("Bill insert returned empty")

            val itemInserts = draftItems.map { item ->
                BillItemInsert(
                    billId = savedBill.id,
                    itemName = item.itemName.trim(),
                    quantity = item.quantity,
                    unit = item.unit,
                    rate = round2(item.rate),
                    totalPrice = round2(item.totalPrice)
                )
            }
            val savedItems = unwrapResponse(
                restApi.insertBillItems(apiKey, bearer, itemInserts),
                "Bill created, but failed to save line items"
            )

            val txList = buildList {
                add(
                    TransactionInsert(
                        userId = session.userId,
                        customerId = customer.id,
                        billId = savedBill.id,
                        type = "BILL",
                        amount = safeToday,
                        paymentMode = "Bill",
                        notes = notes.ifBlank { "Sabji Supply (${savedItems.size} items)" }
                    )
                )
                if (safePaid > 0.0) {
                    add(
                        TransactionInsert(
                            userId = session.userId,
                            customerId = customer.id,
                            billId = savedBill.id,
                            type = "PAYMENT",
                            amount = safePaid,
                            paymentMode = paymentMode.dbValue,
                            notes = "Bill ke sath jama (${paymentMode.shortLabel})"
                        )
                    )
                }
            }
            unwrapResponse(
                restApi.insertTransactions(apiKey, bearer, txList),
                "Bill saved, but ledger transaction update failed"
            )

            val updatedCustomers = unwrapResponse(
                restApi.updateCustomerDue(
                    apiKey = apiKey,
                    bearer = bearer,
                    idFilter = "eq.${customer.id}",
                    update = CustomerDueUpdate(totalDue = safeClosing)
                ),
                "Bill saved, but failed to update customer closing due"
            )
            val updatedCustomer = updatedCustomers.firstOrNull() ?: customer.copy(totalDue = safeClosing)

            SavedBillBundle(
                bill = savedBill,
                items = savedItems,
                customer = updatedCustomer,
                paymentMode = paymentMode
            )
        }
    }

    suspend fun recordStandalonePayment(
        customer: CustomerDto,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String
    ): Result<CustomerDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val safeAmount = round2(amount)
            require(safeAmount > 0.0) { "Payment amount must be greater than ₹0" }

            val apiKey = SupabaseConfig.anonKey
            val bearer = "Bearer ${session.accessToken}"

            val fresh = unwrapResponse(
                restApi.getCustomerById(apiKey, bearer, "eq.${customer.id}"),
                "Could not verify customer balance"
            ).firstOrNull() ?: customer

            val newDue = round2(fresh.totalDue - safeAmount)

            unwrapResponse(
                restApi.insertTransactions(
                    apiKey = apiKey,
                    bearer = bearer,
                    transactions = listOf(
                        TransactionInsert(
                            userId = session.userId,
                            customerId = customer.id,
                            billId = null,
                            type = "PAYMENT",
                            amount = safeAmount,
                            paymentMode = paymentMode.dbValue,
                            notes = notes.trim().ifBlank { "Vasooli (${paymentMode.shortLabel})" }
                        )
                    )
                ),
                "Could not record payment"
            )

            val updated = unwrapResponse(
                restApi.updateCustomerDue(
                    apiKey = apiKey,
                    bearer = bearer,
                    idFilter = "eq.${customer.id}",
                    update = CustomerDueUpdate(totalDue = newDue)
                ),
                "Payment recorded, but balance update failed"
            )
            updated.firstOrNull() ?: fresh.copy(totalDue = newDue)
        }
    }

    suspend fun addSabjiItem(
        name: String,
        defaultRate: Double,
        unit: String,
        imageUri: Uri? = null
    ): Result<SabjiItemDto> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = requireValidSession()
                val cleanName = name.trim()
                require(cleanName.isNotEmpty()) { "Enter sabji name" }
                val uploadedUrl = imageUri?.let { uploadItemImage(session, it) }
                val inserted = unwrapResponse(
                    restApi.insertItems(
                        apiKey = SupabaseConfig.anonKey,
                        bearer = "Bearer ${session.accessToken}",
                        items = listOf(
                            SabjiItemInsert(
                                userId = session.userId,
                                name = cleanName,
                                defaultRate = round2(max(0.0, defaultRate)),
                                unit = unit,
                                isActive = true,
                                imageUrl = uploadedUrl
                            )
                        )
                    ),
                    "Could not add sabji item"
                )
                inserted.firstOrNull() ?: throw IllegalStateException("Insert returned empty")
            }
        }

    suspend fun updateSabjiItem(
        itemId: String,
        name: String? = null,
        defaultRate: Double? = null,
        unit: String? = null,
        isActive: Boolean? = null,
        imageUri: Uri? = null,
        imageUrl: String? = null
    ): Result<SabjiItemDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = requireValidSession()
            val resolvedImageUrl = imageUri?.let { uploadItemImage(session, it) } ?: imageUrl
            val updated = unwrapResponse(
                restApi.updateItem(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$itemId",
                    update = SabjiItemUpdate(
                        name = name?.trim(),
                        defaultRate = defaultRate?.let { round2(max(0.0, it)) },
                        unit = unit,
                        isActive = isActive,
                        imageUrl = resolvedImageUrl
                    )
                ),
                "Could not update sabji rate"
            )
            updated.firstOrNull() ?: throw IllegalStateException("Update returned empty")
        }
    }

    private suspend fun uploadItemImage(session: SupabaseSession, uri: Uri): String {
        val jpegBytes = compressImageUriToJpeg(uri)
            ?: throw IllegalStateException("Could not read selected vegetable photo")
        val objectPath = "${session.userId}/${UUID.randomUUID()}.jpg"
        val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val response = restApi.uploadStorageObject(
            apiKey = SupabaseConfig.anonKey,
            bearer = "Bearer ${session.accessToken}",
            contentType = "image/jpeg",
            bucket = SupabaseConfig.ITEM_IMAGES_BUCKET,
            objectPath = objectPath,
            body = body
        )
        if (!response.isSuccessful) {
            val err = response.errorBody()?.string().orEmpty()
            throw IllegalStateException("Vegetable photo upload failed (${response.code()}): $err")
        }
        return "${SupabaseConfig.safeBaseUrl}storage/v1/object/public/${SupabaseConfig.ITEM_IMAGES_BUCKET}/$objectPath"
    }

    private suspend fun uploadCustomerPhoto(session: SupabaseSession, uri: Uri): String {
        val jpegBytes = compressImageUriToJpeg(uri)
            ?: throw IllegalStateException("Could not read selected image")
        val objectPath = "${session.userId}/${UUID.randomUUID()}.jpg"
        val body = jpegBytes.toRequestBody("image/jpeg".toMediaType())
        val response = restApi.uploadStorageObject(
            apiKey = SupabaseConfig.anonKey,
            bearer = "Bearer ${session.accessToken}",
            contentType = "image/jpeg",
            bucket = SupabaseConfig.STORAGE_BUCKET,
            objectPath = objectPath,
            body = body
        )
        if (!response.isSuccessful) {
            val err = response.errorBody()?.string().orEmpty()
            throw IllegalStateException("Photo upload failed (${response.code()}): $err")
        }
        return "${SupabaseConfig.publicStoragePrefix}$objectPath"
    }

    private fun compressImageUriToJpeg(uri: Uri): ByteArray? {
        return try {
            val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            var sampleSize = 1
            val maxDim = 960
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun seedDefaultSabjiItemsIfEmpty(session: SupabaseSession): List<SabjiItemDto> {
        val apiKey = SupabaseConfig.anonKey
        val bearer = "Bearer ${session.accessToken}"
        val existing = runCatching {
            unwrapResponse(restApi.getItems(apiKey, bearer), "")
        }.getOrDefault(emptyList())
        if (existing.isNotEmpty()) return existing

        val defaults = listOf(
            SabjiItemInsert(session.userId, "Potato (Aloo)", 24.0, "Kg"),
            SabjiItemInsert(session.userId, "Onion (Pyaz)", 32.0, "Kg"),
            SabjiItemInsert(session.userId, "Tomato (Tamatar)", 38.0, "Kg"),
            SabjiItemInsert(session.userId, "Green Chili (Mirchi)", 60.0, "Kg"),
            SabjiItemInsert(session.userId, "Coriander (Dhaniya)", 40.0, "Kg"),
            SabjiItemInsert(session.userId, "Ginger (Adrak)", 120.0, "Kg"),
            SabjiItemInsert(session.userId, "Garlic (Lehsun)", 160.0, "Kg"),
            SabjiItemInsert(session.userId, "Cauliflower (Gobhi)", 45.0, "Kg"),
            SabjiItemInsert(session.userId, "Cabbage (Patta Gobhi)", 30.0, "Kg"),
            SabjiItemInsert(session.userId, "Capsicum (Shimla Mirch)", 70.0, "Kg"),
            SabjiItemInsert(session.userId, "Lady Finger (Bhindi)", 55.0, "Kg"),
            SabjiItemInsert(session.userId, "Lemon (Nimbu)", 80.0, "Kg"),
            SabjiItemInsert(session.userId, "Spinach (Palak)", 35.0, "Kg"),
            SabjiItemInsert(session.userId, "Carrot (Gajar)", 40.0, "Kg"),
            SabjiItemInsert(session.userId, "Cucumber (Kheera)", 36.0, "Kg")
        )
        return runCatching {
            unwrapResponse(restApi.insertItems(apiKey, bearer, defaults), "")
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchUserProfile(accessToken: String) = unwrapResponse(
        authApi.getCurrentUser(
            apiKey = SupabaseConfig.anonKey,
            bearer = "Bearer $accessToken"
        ),
        "Could not verify Supabase user profile"
    )

    internal suspend fun requireValidSession(): SupabaseSession {
        requireConfigured()
        val current = sessionStore.getSession()
            ?: throw IllegalStateException("Please sign in to continue")
        val nowSec = System.currentTimeMillis() / 1000L
        if (current.expiresAtEpochSec > nowSec + 60L) {
            return current
        }
        // Auto-refresh expired JWT
        val refreshRes = authApi.refreshSession(
            apiKey = SupabaseConfig.anonKey,
            request = RefreshTokenRequest(refreshToken = current.refreshToken)
        )
        if (!refreshRes.isSuccessful) {
            sessionStore.clearSession()
            throw IllegalStateException("Session expired. Please sign in again.")
        }
        val body = refreshRes.body()
            ?: throw IllegalStateException("Empty session refresh response")
        val refreshed = current.copy(
            accessToken = body.accessToken ?: current.accessToken,
            refreshToken = body.refreshToken ?: current.refreshToken,
            expiresAtEpochSec = body.expiresAt
                ?: ((System.currentTimeMillis() / 1000L) + (body.expiresIn ?: 3600L))
        )
        sessionStore.saveSession(refreshed)
        return refreshed
    }

    internal fun requireConfigured() {
        if (!SupabaseConfig.isConfigured) {
            throw IllegalStateException("Supabase connection URL or key is invalid. Please check settings.")
        }
    }

    internal fun <T> unwrapResponse(response: Response<T>, fallbackMsg: String): T {
        if (response.isSuccessful) {
            return response.body()
                ?: throw IllegalStateException("$fallbackMsg (empty response)")
        }
        val errText = response.errorBody()?.string().orEmpty().take(240)
        throw IllegalStateException(
            if (errText.isNotBlank()) "$fallbackMsg (${response.code()}): $errText"
            else "$fallbackMsg (HTTP ${response.code()})"
        )
    }

    private fun parseFragment(fragment: String): Map<String, String> {
        if (fragment.isBlank()) return emptyMap()
        return fragment.split("&").mapNotNull { pair ->
            val parts = pair.split("=", limit = 2)
            if (parts.size == 2) Uri.decode(parts[0]) to Uri.decode(parts[1]) else null
        }.toMap()
    }

    private fun normalizePhoneForDb(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91$digits"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            digits.isNotBlank() -> "+$digits"
            else -> ""
        }
    }

    suspend fun fetchAppConfig(): Result<AppConfigDto?> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val anon = SupabaseConfig.anonKey
            val sessionToken = sessionStore.getSession()?.accessToken?.takeIf { it.isNotBlank() } ?: anon
            val response = restApi.getAppConfig(
                apiKey = anon,
                bearer = "Bearer $sessionToken"
            )
            if (!response.isSuccessful) {
                throw IllegalStateException("Version check failed (HTTP ${response.code()})")
            }
            response.body()?.firstOrNull()
        }
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0
}
