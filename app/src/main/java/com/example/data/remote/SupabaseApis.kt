package com.example.data.remote

import com.example.data.model.AppConfigDto
import com.example.data.model.BillDto
import com.example.data.model.BillInsert
import com.example.data.model.BillItemDto
import com.example.data.model.BillItemInsert
import com.example.data.model.CustomerBillDetailsDto
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.CustomerDueUpdate
import com.example.data.model.CustomerInsert
import com.example.data.model.CustomerLoginLinkUpdate
import com.example.data.model.CustomerOnlineToggleUpdate
import com.example.data.model.CustomerPortalStatusDto
import com.example.data.model.CustomerUpdate
import com.example.data.model.EmailPasswordRequest
import com.example.data.model.GetCustomerBillDetailsRpcRequest
import com.example.data.model.OnlineOrderDto
import com.example.data.model.OnlineOrderInsert
import com.example.data.model.OnlineOrderItemDto
import com.example.data.model.OnlineOrderItemInsert
import com.example.data.model.OnlineOrderStatusUpdate
import com.example.data.model.PkceTokenRequest
import com.example.data.model.PlaceOrderRpcRequest
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.SabjiItemDto
import com.example.data.model.SabjiItemInsert
import com.example.data.model.SabjiItemUpdate
import com.example.data.model.SupabaseAuthResponse
import com.example.data.model.SupabaseUserDto
import com.example.data.model.TransactionDto
import com.example.data.model.TransactionInsert
import com.example.data.model.WholesalerSettingsDto
import com.example.data.model.WholesalerSettingsUpsert
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SupabaseAuthApi {
    @POST("auth/v1/token?grant_type=pkce")
    suspend fun exchangePkceCode(
        @Header("apikey") apiKey: String,
        @Body request: PkceTokenRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(
        @Header("apikey") apiKey: String,
        @Body request: RefreshTokenRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithEmail(
        @Header("apikey") apiKey: String,
        @Body request: EmailPasswordRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/signup")
    suspend fun signUpWithEmail(
        @Header("apikey") apiKey: String,
        @Body request: EmailPasswordRequest
    ): Response<SupabaseAuthResponse>

    @GET("auth/v1/user")
    suspend fun getCurrentUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<SupabaseUserDto>

    @POST("auth/v1/logout")
    suspend fun logout(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<ResponseBody>
}

interface SupabaseRestApi {
    // --- CUSTOMERS ---
    @GET("rest/v1/customers")
    suspend fun getCustomers(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "total_due.desc,name.asc"
    ): Response<List<CustomerDto>>

    @GET("rest/v1/customers")
    suspend fun getCustomerById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<CustomerDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/customers")
    suspend fun insertCustomer(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body customer: CustomerInsert
    ): Response<List<CustomerDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/customers")
    suspend fun updateCustomer(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: CustomerUpdate
    ): Response<List<CustomerDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/customers")
    suspend fun updateCustomerDue(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: CustomerDueUpdate
    ): Response<List<CustomerDto>>

    // --- ITEMS (MASTER SABJI LIST) ---
    @GET("rest/v1/items")
    suspend fun getItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "is_active.desc,name.asc"
    ): Response<List<SabjiItemDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/items")
    suspend fun insertItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body items: List<SabjiItemInsert>
    ): Response<List<SabjiItemDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/items")
    suspend fun updateItem(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: SabjiItemUpdate
    ): Response<List<SabjiItemDto>>

    @DELETE("rest/v1/items")
    suspend fun deleteItem(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String
    ): Response<ResponseBody>

    // --- BILLS ---
    @GET("rest/v1/bills")
    suspend fun getBills(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 100
    ): Response<List<BillDto>>

    @GET("rest/v1/bills")
    suspend fun getBillsForCustomer(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("customer_id") customerIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc"
    ): Response<List<BillDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/bills")
    suspend fun insertBill(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body bill: BillInsert
    ): Response<List<BillDto>>

    // --- BILL ITEMS ---
    @GET("rest/v1/bill_items")
    suspend fun getBillItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("bill_id") billIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<BillItemDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/bill_items")
    suspend fun insertBillItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body items: List<BillItemInsert>
    ): Response<List<BillItemDto>>

    // --- TRANSACTIONS ---
    @GET("rest/v1/transactions")
    suspend fun getTransactions(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "transaction_date.desc",
        @Query("limit") limit: Int = 150
    ): Response<List<TransactionDto>>

    @GET("rest/v1/transactions")
    suspend fun getTransactionsForCustomer(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("customer_id") customerIdFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "transaction_date.desc"
    ): Response<List<TransactionDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/transactions")
    suspend fun insertTransactions(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body transactions: List<TransactionInsert>
    ): Response<List<TransactionDto>>

    // --- WHOLESALER SETTINGS ---
    @GET("rest/v1/wholesaler_settings")
    suspend fun getWholesalerSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<WholesalerSettingsDto>>

    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/wholesaler_settings")
    suspend fun upsertWholesalerSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body settings: WholesalerSettingsUpsert
    ): Response<List<WholesalerSettingsDto>>

    // --- CUSTOMER ONLINE ACCESS ---
    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/customers")
    suspend fun updateCustomerOnlineEnabled(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: CustomerOnlineToggleUpdate
    ): Response<List<CustomerDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/customers")
    suspend fun linkCustomerLogin(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: CustomerLoginLinkUpdate
    ): Response<List<CustomerDto>>

    // --- ONLINE ORDERS ---
    @GET("rest/v1/online_orders")
    suspend fun getOnlineOrders(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 100
    ): Response<List<OnlineOrderDto>>

    @GET("rest/v1/online_orders")
    suspend fun getOnlineOrdersByStatus(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("status") statusFilter: String,
        @Query("select") select: String = "*",
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 50
    ): Response<List<OnlineOrderDto>>

    @GET("rest/v1/online_orders")
    suspend fun getOnlineOrderById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<OnlineOrderDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/online_orders")
    suspend fun updateOnlineOrderStatus(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String,
        @Body update: OnlineOrderStatusUpdate
    ): Response<List<OnlineOrderDto>>

    @GET("rest/v1/online_order_items")
    suspend fun getOnlineOrderItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("order_id") orderIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<OnlineOrderItemDto>>

    @GET("rest/v1/online_order_items")
    suspend fun getOnlineOrderItemsBatch(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("order_id") orderIdInFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<OnlineOrderItemDto>>

    // --- ZERO-PRICE CUSTOMER PORTAL RPCs ---
    @POST("rest/v1/rpc/get_customer_portal_status")
    suspend fun getCustomerPortalStatus(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<List<CustomerPortalStatusDto>>

    @POST("rest/v1/rpc/get_customer_catalog")
    suspend fun getCustomerCatalog(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String
    ): Response<List<CustomerCatalogItemDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/online_orders")
    suspend fun insertOnlineOrder(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body order: OnlineOrderInsert
    ): Response<List<OnlineOrderDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/online_order_items")
    suspend fun insertOnlineOrderItems(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body items: List<OnlineOrderItemInsert>
    ): Response<List<OnlineOrderItemDto>>

    @POST("rest/v1/rpc/place_customer_online_order")
    suspend fun placeCustomerOnlineOrder(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body request: PlaceOrderRpcRequest
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/get_customer_bill_details")
    suspend fun getCustomerBillDetails(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Body request: GetCustomerBillDetailsRpcRequest
    ): Response<CustomerBillDetailsDto>

    // --- APP CONFIG (VERSION CHECK) ---
    @GET("rest/v1/app_config")
    suspend fun getAppConfig(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Query("id") idFilter: String = "eq.android",
        @Query("select") select: String = "*"
    ): Response<List<AppConfigDto>>

    // --- STORAGE ---
    @Headers("x-upsert: true")
    @POST("storage/v1/object/{bucket}/{path}")
    suspend fun uploadStorageObject(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearer: String,
        @Header("Content-Type") contentType: String,
        @Path("bucket") bucket: String,
        @Path("path", encoded = true) objectPath: String,
        @Body body: RequestBody
    ): Response<ResponseBody>
}
