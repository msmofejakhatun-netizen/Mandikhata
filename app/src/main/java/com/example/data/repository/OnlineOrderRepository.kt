package com.example.data.repository

import com.example.data.SupabaseConfig
import com.example.data.model.CreatedCustomerCredentials
import com.example.data.model.CustomerBillDetailsDto
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.CustomerLoginLinkUpdate
import com.example.data.model.CustomerOnlineToggleUpdate
import com.example.data.model.CustomerPortalStatusDto
import com.example.data.model.EmailPasswordRequest
import com.example.data.model.GetCustomerBillDetailsRpcRequest
import com.example.data.model.OnlineOrderDto
import com.example.data.model.OnlineOrderInsert
import com.example.data.model.OnlineOrderItemDto
import com.example.data.model.OnlineOrderItemInsert
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderStatusUpdate
import com.example.data.model.OnlineOrderWithItems
import com.example.data.model.PlaceOrderItemPayload
import com.example.data.model.PlaceOrderRpcRequest
import com.example.data.model.WholesalerSettingsUpsert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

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
        status: OnlineOrderStatus,
        billId: String? = null
    ): Result<OnlineOrderDto> = withContext(Dispatchers.IO) {
        runCatching {
            val session = mandiRepository.requireValidSession()
            val rows = mandiRepository.unwrapResponse(
                mandiRepository.restApi.updateOnlineOrderStatus(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    idFilter = "eq.$orderId",
                    update = OnlineOrderStatusUpdate(status = status.dbValue, billId = billId)
                ),
                "Could not update order status"
            )
            rows.firstOrNull() ?: throw IllegalStateException("Order update returned empty")
        }
    }

    suspend fun fetchCustomerBillDetails(orderId: String): Result<CustomerBillDetailsDto> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = mandiRepository.requireValidSession()
                val res = mandiRepository.restApi.getCustomerBillDetails(
                    apiKey = SupabaseConfig.anonKey,
                    bearer = "Bearer ${session.accessToken}",
                    request = GetCustomerBillDetailsRpcRequest(orderId = orderId)
                )
                if (!res.isSuccessful) {
                    val errBody = res.errorBody()?.string().orEmpty()
                    throw IllegalStateException(
                        formatSupabaseError("Bill load nahi ho paya", res.code(), errBody)
                    )
                }
                res.body() ?: throw IllegalStateException("Bill details empty mila")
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
        items: List<PlaceOrderItemPayload>,
        portalStatus: CustomerPortalStatusDto? = null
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

            val cleanNotes = notes.trim()
            val bearer = "Bearer ${session.accessToken}"
            val apiKey = SupabaseConfig.anonKey

            // 1. Try secure atomic RPC first (always sending non-null p_notes)
            val rpcRes = mandiRepository.restApi.placeCustomerOnlineOrder(
                apiKey = apiKey,
                bearer = bearer,
                request = PlaceOrderRpcRequest(
                    notes = cleanNotes,
                    items = cleanItems
                )
            )
            if (rpcRes.isSuccessful) {
                val rawOrderId = rpcRes.body()?.string().orEmpty().trim().trim('"')
                if (rawOrderId.isNotBlank()) {
                    return@runCatching rawOrderId
                }
            }

            val rpcErrBody = if (!rpcRes.isSuccessful) rpcRes.errorBody()?.string().orEmpty() else ""
            val isMissingRpc = rpcRes.code() == 404 ||
                rpcErrBody.contains("PGRST202", ignoreCase = true) ||
                rpcErrBody.contains("could not find the function", ignoreCase = true)

            if (!rpcRes.isSuccessful && !isMissingRpc) {
                if (rpcErrBody.contains("band hai", ignoreCase = true)) {
                    throw IllegalStateException("Abhi Online Order band hai, baad mein try karein.")
                }
                throw IllegalStateException(
                    formatSupabaseError("Order RPC failed", rpcRes.code(), rpcErrBody)
                )
            }

            // 2. Fallback to direct table insert with exact wholesaler_id, customer_id, status='NEW', notes
            val portal = portalStatus
                ?.takeIf { it.wholesalerId.isNotBlank() && it.customerId.isNotBlank() }
                ?: mandiRepository.fetchCustomerPortalStatusInternal(session.accessToken)
                ?: throw IllegalStateException(
                    "Order insert blocked: Customer portal link (customer_id / wholesaler_id) missing. Run supabase_schema.sql."
                )

            if (portal.wholesalerId.isBlank() || portal.customerId.isBlank()) {
                throw IllegalStateException(
                    "Order insert blocked: wholesaler_id='${portal.wholesalerId}', customer_id='${portal.customerId}' is empty."
                )
            }

            val orderRes = mandiRepository.restApi.insertOnlineOrder(
                apiKey = apiKey,
                bearer = bearer,
                order = OnlineOrderInsert(
                    wholesalerId = portal.wholesalerId,
                    customerId = portal.customerId,
                    status = "NEW",
                    notes = cleanNotes.takeIf { it.isNotBlank() }
                )
            )
            if (!orderRes.isSuccessful) {
                val errBody = orderRes.errorBody()?.string().orEmpty()
                throw IllegalStateException(
                    formatSupabaseError("online_orders insert failed", orderRes.code(), errBody)
                )
            }
            val createdOrder = orderRes.body()?.firstOrNull()
                ?: throw IllegalStateException(
                    "online_orders insert returned empty row (check SELECT RLS policy for customer)."
                )

            val itemInserts = cleanItems.map { item ->
                OnlineOrderItemInsert(
                    orderId = createdOrder.id,
                    itemId = item.itemId?.takeIf { it.isNotBlank() },
                    itemName = item.itemName,
                    quantity = item.quantity,
                    unit = item.unit
                )
            }
            val itemsRes = mandiRepository.restApi.insertOnlineOrderItems(
                apiKey = apiKey,
                bearer = bearer,
                items = itemInserts
            )
            if (!itemsRes.isSuccessful) {
                val errBody = itemsRes.errorBody()?.string().orEmpty()
                throw IllegalStateException(
                    formatSupabaseError("online_order_items insert failed", itemsRes.code(), errBody)
                )
            }

            createdOrder.id
        }
    }

    private fun formatSupabaseError(prefix: String, httpCode: Int, rawBody: String): String {
        val parsed = runCatching {
            val json = JSONObject(rawBody)
            val code = json.optString("code").takeIf { it.isNotBlank() }
            val msg = json.optString("message").takeIf { it.isNotBlank() }
            val details = json.optString("details").takeIf { it.isNotBlank() && it != "null" }
            val hint = json.optString("hint").takeIf { it.isNotBlank() && it != "null" }
            buildString {
                if (code != null) append("[$code] ")
                append(msg ?: rawBody.take(220))
                if (details != null) append(" | $details")
                if (hint != null) append(" | Hint: $hint")
            }
        }.getOrElse {
            rawBody.trim().take(260).ifBlank { "No response body from Supabase" }
        }
        return "$prefix (HTTP $httpCode): $parsed"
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
