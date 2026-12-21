package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class SabjiUnit(val label: String) {
    KG("Kg"),
    GRAM("Gram"),
    CRATE("Crate"),
    BORA("Bora"),
    KATTA("Katta"),
    DOZEN("Dozen"),
    PIECE("Piece");

    companion object {
        fun fromLabel(value: String): SabjiUnit =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) } ?: KG
    }
}

enum class PaymentMode(val dbValue: String, val shortLabel: String) {
    CASH("Cash", "Cash"),
    UPI("UPI / GPay / PhonePe", "UPI"),
    BANK("Bank Transfer", "Bank");

    companion object {
        fun fromDb(value: String?): PaymentMode =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: CASH
    }
}

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String,
    val fullName: String,
    val avatarUrl: String?,
    val role: UserRole = UserRole.WHOLESALER,
    val customerId: String? = null
)

@JsonClass(generateAdapter = true)
data class PkceTokenRequest(
    @Json(name = "auth_code") val authCode: String,
    @Json(name = "code_verifier") val codeVerifier: String
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class EmailPasswordRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Long? = null,
    @Json(name = "expires_at") val expiresAt: Long? = null,
    @Json(name = "user") val user: SupabaseUserDto? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseUserDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "email") val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null
) {
    val displayName: String
        get() {
            val full = userMetadata?.get("full_name")?.toString()?.takeIf { it.isNotBlank() }
            val name = userMetadata?.get("name")?.toString()?.takeIf { it.isNotBlank() }
            return full ?: name ?: email?.substringBefore("@") ?: "Wholesaler"
        }

    val avatarUrl: String?
        get() = userMetadata?.get("avatar_url")?.toString()?.takeIf { it.isNotBlank() }
            ?: userMetadata?.get("picture")?.toString()?.takeIf { it.isNotBlank() }
}

@JsonClass(generateAdapter = true)
data class CustomerDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "phone") val phone: String = "",
    @Json(name = "photo_url") val photoUrl: String? = null,
    @Json(name = "address") val address: String = "",
    @Json(name = "total_due") val totalDue: Double = 0.0,
    @Json(name = "online_order_enabled") val onlineOrderEnabled: Boolean = true,
    @Json(name = "customer_auth_id") val customerAuthId: String? = null,
    @Json(name = "customer_login_id") val customerLoginId: String? = null,
    @Json(name = "created_at") val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class CustomerInsert(
    @Json(name = "user_id") val userId: String,
    @Json(name = "name") val name: String,
    @Json(name = "phone") val phone: String,
    @Json(name = "photo_url") val photoUrl: String?,
    @Json(name = "address") val address: String,
    @Json(name = "total_due") val totalDue: Double
)

@JsonClass(generateAdapter = true)
data class CustomerUpdate(
    @Json(name = "name") val name: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "photo_url") val photoUrl: String? = null,
    @Json(name = "address") val address: String? = null,
    @Json(name = "total_due") val totalDue: Double? = null
)

@JsonClass(generateAdapter = true)
data class CustomerDueUpdate(
    @Json(name = "total_due") val totalDue: Double
)

@JsonClass(generateAdapter = true)
data class SabjiItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "default_rate") val defaultRate: Double = 0.0,
    @Json(name = "unit") val unit: String = "Kg",
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "is_active") val isActive: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SabjiItemInsert(
    @Json(name = "user_id") val userId: String,
    @Json(name = "name") val name: String,
    @Json(name = "default_rate") val defaultRate: Double,
    @Json(name = "unit") val unit: String,
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "is_active") val isActive: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SabjiItemUpdate(
    @Json(name = "name") val name: String? = null,
    @Json(name = "default_rate") val defaultRate: Double? = null,
    @Json(name = "unit") val unit: String? = null,
    @Json(name = "image_url") val imageUrl: String? = null,
    @Json(name = "is_active") val isActive: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class BillDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "customer_id") val customerId: String = "",
    @Json(name = "bill_date") val billDate: String = "",
    @Json(name = "previous_due") val previousDue: Double = 0.0,
    @Json(name = "today_total") val todayTotal: Double = 0.0,
    @Json(name = "grand_total") val grandTotal: Double = 0.0,
    @Json(name = "paid_amount") val paidAmount: Double = 0.0,
    @Json(name = "closing_due") val closingDue: Double = 0.0,
    @Json(name = "status") val status: String = "UNPAID",
    @Json(name = "created_at") val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class BillInsert(
    @Json(name = "user_id") val userId: String,
    @Json(name = "customer_id") val customerId: String,
    @Json(name = "bill_date") val billDate: String,
    @Json(name = "previous_due") val previousDue: Double,
    @Json(name = "today_total") val todayTotal: Double,
    @Json(name = "grand_total") val grandTotal: Double,
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "closing_due") val closingDue: Double,
    @Json(name = "status") val status: String
)

@JsonClass(generateAdapter = true)
data class BillItemDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "bill_id") val billId: String = "",
    @Json(name = "item_name") val itemName: String = "",
    @Json(name = "quantity") val quantity: Double = 0.0,
    @Json(name = "unit") val unit: String = "Kg",
    @Json(name = "rate") val rate: Double = 0.0,
    @Json(name = "total_price") val totalPrice: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class BillItemInsert(
    @Json(name = "bill_id") val billId: String,
    @Json(name = "item_name") val itemName: String,
    @Json(name = "quantity") val quantity: Double,
    @Json(name = "unit") val unit: String,
    @Json(name = "rate") val rate: Double,
    @Json(name = "total_price") val totalPrice: Double
)

@JsonClass(generateAdapter = true)
data class TransactionDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "customer_id") val customerId: String = "",
    @Json(name = "bill_id") val billId: String? = null,
    @Json(name = "type") val type: String = "BILL",
    @Json(name = "amount") val amount: Double = 0.0,
    @Json(name = "payment_mode") val paymentMode: String = "Cash",
    @Json(name = "notes") val notes: String = "",
    @Json(name = "transaction_date") val transactionDate: String = ""
)

@JsonClass(generateAdapter = true)
data class TransactionInsert(
    @Json(name = "user_id") val userId: String,
    @Json(name = "customer_id") val customerId: String,
    @Json(name = "bill_id") val billId: String? = null,
    @Json(name = "type") val type: String,
    @Json(name = "amount") val amount: Double,
    @Json(name = "payment_mode") val paymentMode: String,
    @Json(name = "notes") val notes: String
)

data class DraftBillItem(
    val localId: String = UUID.randomUUID().toString(),
    val itemName: String,
    val quantity: Double,
    val unit: String,
    val rate: Double,
    val addedByVoice: Boolean = false,
    val needsRateReview: Boolean = false
) {
    val totalPrice: Double
        get() = kotlin.math.round(quantity * rate * 100.0) / 100.0
}

data class SavedBillBundle(
    val bill: BillDto,
    val items: List<BillItemDto>,
    val customer: CustomerDto,
    val paymentMode: PaymentMode
)
