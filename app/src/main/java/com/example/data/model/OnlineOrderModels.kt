package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class UserRole {
    WHOLESALER,
    CUSTOMER
}

enum class OnlineOrderStatus(val dbValue: String, val wholesalerLabel: String, val customerLabel: String) {
    NEW("NEW", "New", "Pending"),
    ACCEPTED("ACCEPTED", "Accepted", "Accepted"),
    REJECTED("REJECTED", "Rejected", "Rejected"),
    BILLED("BILLED", "Billed", "Billed");

    companion object {
        fun fromDb(value: String?): OnlineOrderStatus =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: NEW
    }
}

@JsonClass(generateAdapter = true)
data class WholesalerSettingsDto(
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "online_order_enabled") val onlineOrderEnabled: Boolean = true,
    @Json(name = "updated_at") val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WholesalerSettingsUpsert(
    @Json(name = "user_id") val userId: String,
    @Json(name = "online_order_enabled") val onlineOrderEnabled: Boolean
)

@JsonClass(generateAdapter = true)
data class CustomerOnlineToggleUpdate(
    @Json(name = "online_order_enabled") val onlineOrderEnabled: Boolean
)

@JsonClass(generateAdapter = true)
data class CustomerLoginLinkUpdate(
    @Json(name = "customer_auth_id") val customerAuthId: String,
    @Json(name = "customer_login_id") val customerLoginId: String,
    @Json(name = "online_order_enabled") val onlineOrderEnabled: Boolean = true
)

/**
 * Strictly non-financial customer portal info returned by RPC get_customer_portal_status().
 * Never exposes total_due, rates, or other customers' information.
 */
@JsonClass(generateAdapter = true)
data class CustomerPortalStatusDto(
    @Json(name = "customer_id") val customerId: String = "",
    @Json(name = "wholesaler_id") val wholesalerId: String = "",
    @Json(name = "customer_name") val customerName: String = "",
    @Json(name = "customer_phone") val customerPhone: String = "",
    @Json(name = "customer_photo_url") val customerPhotoUrl: String? = null,
    @Json(name = "customer_login_id") val customerLoginId: String? = null,
    @Json(name = "customer_online_order_enabled") val customerOnlineOrderEnabled: Boolean = true,
    @Json(name = "wholesaler_online_order_enabled") val wholesalerOnlineOrderEnabled: Boolean = true
) {
    val canPlaceOrders: Boolean
        get() = customerOnlineOrderEnabled && wholesalerOnlineOrderEnabled
}

/**
 * Strictly ZERO-PRICE vegetable item returned by RPC get_customer_catalog().
 * Contains no default_rate or pricing fields by design.
 */
@JsonClass(generateAdapter = true)
data class CustomerCatalogItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "unit") val unit: String = "Kg",
    @Json(name = "image_url") val imageUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class OnlineOrderDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "wholesaler_id") val wholesalerId: String = "",
    @Json(name = "customer_id") val customerId: String = "",
    @Json(name = "bill_id") val billId: String? = null,
    @Json(name = "status") val status: String = "NEW",
    @Json(name = "notes") val notes: String? = null,
    @Json(name = "created_at") val createdAt: String = ""
) {
    val statusEnum: OnlineOrderStatus
        get() = OnlineOrderStatus.fromDb(status)
}

@JsonClass(generateAdapter = true)
data class OnlineOrderItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "order_id") val orderId: String = "",
    @Json(name = "item_id") val itemId: String? = null,
    @Json(name = "item_name") val itemName: String = "",
    @Json(name = "quantity") val quantity: Double = 0.0,
    @Json(name = "unit") val unit: String = "Kg"
)

@JsonClass(generateAdapter = true)
data class OnlineOrderStatusUpdate(
    @Json(name = "status") val status: String,
    @Json(name = "bill_id") val billId: String? = null
)

@JsonClass(generateAdapter = true)
data class PlaceOrderItemPayload(
    @Json(name = "item_id") val itemId: String?,
    @Json(name = "item_name") val itemName: String,
    @Json(name = "quantity") val quantity: Double,
    @Json(name = "unit") val unit: String
)

@JsonClass(generateAdapter = true)
data class PlaceOrderRpcRequest(
    @Json(name = "p_notes") val notes: String = "",
    @Json(name = "p_items") val items: List<PlaceOrderItemPayload>
)

@JsonClass(generateAdapter = true)
data class OnlineOrderInsert(
    @Json(name = "wholesaler_id") val wholesalerId: String,
    @Json(name = "customer_id") val customerId: String,
    @Json(name = "status") val status: String = "NEW",
    @Json(name = "notes") val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class OnlineOrderItemInsert(
    @Json(name = "order_id") val orderId: String,
    @Json(name = "item_id") val itemId: String? = null,
    @Json(name = "item_name") val itemName: String,
    @Json(name = "quantity") val quantity: Double,
    @Json(name = "unit") val unit: String
)

data class OnlineOrderWithItems(
    val order: OnlineOrderDto,
    val items: List<OnlineOrderItemDto>,
    val customerName: String = "",
    val customerPhotoUrl: String? = null,
    val customerPhone: String = ""
)

/**
 * In-memory only credentials returned right after wholesaler creates a Customer Login ID.
 * Passwords are NEVER saved to DataStore or the app's database tables.
 */
data class CreatedCustomerCredentials(
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val loginId: String,
    val authEmail: String,
    val password: String,
    val confirmationRequired: Boolean
)

@JsonClass(generateAdapter = true)
data class GetCustomerBillDetailsRpcRequest(
    @Json(name = "p_order_id") val orderId: String
)

@JsonClass(generateAdapter = true)
data class CustomerBillLineItemDto(
    @Json(name = "item_name") val itemName: String = "",
    @Json(name = "quantity") val quantity: Double = 0.0,
    @Json(name = "unit") val unit: String = "Kg",
    @Json(name = "rate") val rate: Double = 0.0,
    @Json(name = "total_price") val totalPrice: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class CustomerBillDetailsDto(
    @Json(name = "bill_id") val billId: String = "",
    @Json(name = "bill_date") val billDate: String = "",
    @Json(name = "customer_name") val customerName: String = "",
    @Json(name = "customer_phone") val customerPhone: String = "",
    @Json(name = "aaj_ka_bill") val aajKaBill: Double = 0.0,
    @Json(name = "kal_ka_due") val kalKaDue: Double = 0.0,
    @Json(name = "total_hisab") val totalHisab: Double = 0.0,
    @Json(name = "paid_amount") val paidAmount: Double = 0.0,
    @Json(name = "closing_due") val closingDue: Double = 0.0,
    @Json(name = "payment_mode") val paymentMode: String = "Cash",
    @Json(name = "status") val status: String = "UNPAID",
    @Json(name = "notes") val notes: String = "",
    @Json(name = "items") val items: List<CustomerBillLineItemDto> = emptyList()
)
