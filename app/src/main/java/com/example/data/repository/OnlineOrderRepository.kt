package com.example.data.repository

import com.example.data.SupabaseConfig
import com.example.data.model.CreatedCustomerCredentials
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.CustomerLoginLinkUpdate
import com.example.data.model.CustomerOnlineToggleUpdate
import com.example.data.model.CustomerPortalStatusDto
import com.example.data.model.EmailPasswordRequest
import com.example.data.model.OnlineOrderDto
import com.example.data.model.OnlineOrderItemDto
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderStatusUpdate
import com.example.data.model.OnlineOrderWithItems
import com.example.data.model.PlaceOrderItemPayload
import com.example.data.model.PlaceOrderRpcRequest
import com.example.data.model.WholesalerSettingsUpsert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OnlineOrderRepository(
    private val mandiRepository: MandiRepository
) {
    suspend fun fetchWholesalerOnlineOrderEnabled(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val res = mandiRepository.restApi.getWholesalerSettings(
                apiKey = SupabaseConfig.anonKey,
                bearer = "Bearer ${session.accessToken}",
                userIdFilter = "eq.${session.userId}"
            )
            if (!res.isSuccessful) {
                return@runCatching true
            }
            res.body()?.firstOrNull()?.onlineOrderEnabled ?: true
        }
    }

    suspend fun setWholesalerOnlineOrderEnabled(enabled: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = mandiRepository.requireValidSession()
                val rows = mandiRepository.unwrapResponse(
                    mandiRepository.restApi.upsertWholesalerSettings(
                        apiKey = SupabaseConfig.anonKey,
                        bearer = "Bearer ${session.accessToken}",
                        settings = WholesalerSettingsUpsert(
                            userId = session.userId,
                            onlineOrderEnabled = enabled
                        )
                    ),
                    "Could not update Online Order setting. Run updated supabase_schema.sql first."
                )
                rows.firstOrNull()?.onlineOrderEnabled ?: enabled
            }
        }

    suspend fun setCustomerOnlineOrderEnabled(
        customerId: String,
        enabled: Boolean
    ): Result<CustomerDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val updated = mandiRepository.unwrapResponse(
                mandiRepository.restApi.updateCustomerOnlineEnabled(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$customerId",
                    update = CustomerOnlineToggleUpdate(onlineOrderEnabled = enabled)
                ),
                "Could not update customer online order access"
            )
            updated.firstOrNull() ?: throw IllegalStateException("Customer update returned empty")
        }
    }

    /**
     * Creates a Supabase Auth login for a customer using the public signup endpoint
     * WITHOUT replacing the wholesaler's active SessionStore tokens.
     * Passwords are never logged or saved to DataStore / database tables.
     */
    suspend fun createCustomerLoginId(
        customer: CustomerDto,
        rawLoginId: String,
        password: String
    ): Result<CreatedCustomerCredentials> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val trimmedLogin = rawLoginId.trim().lowercase()
            if (trimmedLogin.length < 3) {
                throw IllegalArgumentException("Login ID kam se kam 3 characters ka hona chahiye")
            }
            if (!trimmedLogin.contains("@")) {
                val validSlug = Regex("^[a-z0-9._-]{3,32}$").matches(trimmedLogin)
                if (!validSlug) {
                    throw IllegalArgumentException("Login ID mein sirf letters, numbers, dot ya underscore use karein")
                }
            }
            val authEmail = mandiRepository.resolveLoginEmail(trimmedLogin)
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(authEmail).matches()) {
                throw IllegalArgumentException("Sahi Login ID ya email address dalein")
            }
            if (password.length < 6) {
                throw IllegalArgumentException("Password kam se kam 6 characters ka hona chahiye")
            }

            // 1. Create Supabase Auth user (do NOT touch wholesaler SessionStore!)
            val signUpRes = mandiRepository.authApi.signUpWithEmail(
                apiKey = SupabaseConfig.anonKey,
                request = EmailPasswordRequest(email = authEmail, password = password)
            )
            if (!signUpRes.isSuccessful) {
                val errBody = signUpRes.errorBody()?.string().orEmpty()
                throw IllegalStateException(
                    mandiRepository.mapEmailAuthError(signUpRes.code(), errBody, isSignUp = true)
                )
            }
            val signUpBody = signUpRes.body()
                ?: throw IllegalStateException("Supabase signup response khali aaya.")
            val newUserId = signUpBody.user?.id?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Customer user ID nahi mila. Dobara try karein.")

            // 2. Link customer_auth_id & customer_login_id on wholesaler's customer record
            mandiRepository.unwrapResponse(
                mandiRepository.restApi.linkCustomerLogin(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.${customer.id}",
                    update = CustomerLoginLinkUpdate(
                        customerAuthId = newUserId,
                        customerLoginId = trimmedLogin,
                        onlineOrderEnabled = true
                    )
                ),
                "Customer Login ID ban gaya, par link nahi ho paya. Unique Login ID aur supabase_schema.sql check karein."
            )

            CreatedCustomerCredentials(
                customerId = customer.id,
                customerName = customer.name,
                customerPhone = customer.phone,
                loginId = trimmedLogin,
                authEmail = authEmail,
                password = password,
                confirmationRequired = signUpBody.accessToken.isNullOrBlank()
            )
        }
    }

    suspend fun fetchWholesalerOnlineOrders(
        customersById: Map<String, CustomerDto>
    ): Result<List<OnlineOrderWithItems>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val orders = mandiRepository.unwrapResponse(
                mandiRepository.restApi.getOnlineOrders(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}"
                ),
                "Could not load online orders"
            )
            attachItems(session.accessToken, orders, customersById)
        }
    }

    suspend fun fetchNewOnlineOrderById(
        orderId: String,
        customersById: Map<String, CustomerDto>
    ): Result<OnlineOrderWithItems?> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val order = mandiRepository.unwrapResponse(
                mandiRepository.restApi.getOnlineOrderById(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$orderId"
                ),
                "Could not load incoming order"
            ).firstOrNull() ?: return@runCatching null

            val items = mandiRepository.unwrapResponse(
                mandiRepository.restApi.getOnlineOrderItems(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    orderIdFilter = "eq.${order.id}"
                ),
                "Could not load order items"
            )
            val customer = customersById[order.customerId]
                ?: mandiRepository.fetchFreshCustomer(order.customerId).getOrNull()

            OnlineOrderWithItems(
                order = order,
                items = items,
                customerName = customer?.name ?: "Restaurant Customer",
                customerPhotoUrl = customer?.photoUrl,
                customerPhone = customer?.phone.orEmpty()
            )
        }
    }

    suspend fun updateOrderStatus(
        orderId: String,
        status: OnlineOrderStatus
    ): Result<OnlineOrderDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val rows = mandiRepository.unwrapResponse(
                mandiRepository.restApi.updateOnlineOrderStatus(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$orderId",
                    update = OnlineOrderStatusUpdate(status = status.dbValue)
                ),
                "Could not update order status"
            )
            rows.firstOrNull() ?: throw IllegalStateException("Order update returned empty")
        }
    }

    // --- ZERO-PRICE CUSTOMER PORTAL ---

    suspend fun fetchCustomerPortalStatus(): Result<CustomerPortalStatusDto?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = mandiRepository.requireValidSession()
                mandiRepository.fetchCustomerPortalStatusInternal(session.accessToken)
            }
        }

    suspend fun fetchCustomerCatalog(): Result<List<CustomerCatalogItemDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = mandiRepository.requireValidSession()
                mandiRepository.unwrapResponse(
                    mandiRepository.restApi.getCustomerCatalog(
                        apiKey = SupabaseConfig.anonKey,
                        bearer = "Bearer ${session.accessToken}"
                    ),
                    "Sabji list load nahi ho payi"
                )
            }
        }

    suspend fun fetchCustomerMyOrders(): Result<List<OnlineOrderWithItems>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = mandiRepository.requireValidSession()
                val orders = mandiRepository.unwrapResponse(
                    mandiRepository.restApi.getOnlineOrders(
                        apiKey = SupabaseConfig.anonKey,
                        bearer = "Bearer ${session.accessToken}"
                    ),
                    "Orders load nahi ho paye"
                )
                attachItems(session.accessToken, orders, emptyMap())
            }
        }

    suspend fun placeCustomerOrder(
        notes: String,
        items: List<PlaceOrderItemPayload>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            if (items.isEmpty()) {
                throw IllegalArgumentException("Kam se kam ek sabji item chunein")
            }
            val cleanItems = items.filter { it.quantity > 0.0 && it.itemName.isNotBlank() }
            if (cleanItems.isEmpty()) {
                throw IllegalArgumentException("Kam se kam ek valid quantity dalein")
            }
            val res = mandiRepository.restApi.placeCustomerOnlineOrder(
                apiKey = SupabaseConfig.anonKey,
                bearer = "Bearer ${session.accessToken}",
                request = PlaceOrderRpcRequest(
                    notes = notes.trim().takeIf { it.isNotBlank() },
                    items = cleanItems
                )
            )
            if (!res.isSuccessful) {
                val errBody = res.errorBody()?.string().orEmpty()
                if (errBody.contains("band hai", ignoreCase = true)) {
                    throw IllegalStateException("Abhi Online Order band hai, baad mein try karein.")
                }
                throw IllegalStateException("Order nahi bhej paye. Dobara try karein.")
            }
            res.body().orEmpty().trim('"')
        }
    }

    private suspend fun attachItems(
        accessToken: String,
        orders: List<OnlineOrderDto>,
        customersById: Map<String, CustomerDto>
    ): List<OnlineOrderWithItems> {
        if (orders.isEmpty()) return emptyList()
        val ids = orders.joinToString(",") { it.id }
        val allItems: List<OnlineOrderItemDto> = runCatching {
            mandiRepository.unwrapResponse(
                mandiRepository.restApi.getOnlineOrderItemsBatch(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer $accessToken",
                    orderIdInFilter = "in.($ids)"
                ),
                ""
            )
        }.getOrDefault(emptyList())

        val grouped = allItems.groupBy { it.orderId }
        return orders.map { order ->
            val customer = customersById[order.customerId]
            OnlineOrderWithItems(
                order = order,
                items = grouped[order.id].orEmpty(),
                customerName = customer?.name ?: "Restaurant",
                customerPhotoUrl = customer?.photoUrl,
                customerPhone = customer?.phone.orEmpty()
            )
        }
    }
}
