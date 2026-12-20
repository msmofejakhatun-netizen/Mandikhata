package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.BillDto
import com.example.data.model.BillItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.PaymentMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

object Formatters {

    private val indianSymbols = DecimalFormatSymbols(Locale("en", "IN"))
    private val wholeIndianFormat = DecimalFormat("#,##,##0", indianSymbols)
    private val decimalIndianFormat = DecimalFormat("#,##,##0.##", indianSymbols)

    fun formatRupees(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        val sign = if (safe < -0.004) "-" else ""
        val absVal = abs(safe)
        val isWhole = abs(absVal - floor(absVal)) < 0.005
        val formatted = if (isWhole) wholeIndianFormat.format(absVal) else decimalIndianFormat.format(absVal)
        return "${sign}₹$formatted"
    }

    fun formatQuantity(qty: Double): String {
        val safe = if (qty.isFinite()) qty else 0.0
        val isWhole = abs(safe - floor(safe)) < 0.0005
        return if (isWhole) safe.toLong().toString()
        else DecimalFormat("0.###", DecimalFormatSymbols(Locale.US)).format(safe)
    }

    fun todayIsoDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun formatIsoDateToDisplay(isoDate: String): String {
        return try {
            val clean = isoDate.take(10)
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean)
            if (parsed != null) SimpleDateFormat("dd-MM-yyyy", Locale.US).format(parsed)
            else clean
        } catch (_: Exception) {
            isoDate.take(10)
        }
    }

    fun formatTimestampShort(isoTimestamp: String): String {
        val datePart = formatIsoDateToDisplay(isoTimestamp)
        val timePart = if (isoTimestamp.length >= 16 && isoTimestamp.contains("T")) {
            isoTimestamp.substringAfter("T").take(5)
        } else {
            ""
        }
        return if (timePart.isNotEmpty()) "$datePart • $timePart" else datePart
    }

    fun sanitizeIndianPhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }

    fun formatDisplayPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        val ten = when {
            digits.length >= 10 -> digits.takeLast(10)
            else -> digits
        }
        return if (ten.length == 10) "+91 ${ten.substring(0, 5)} ${ten.substring(5)}"
        else rawPhone.ifBlank { "No phone added" }
    }

    fun buildHinglishWhatsAppBill(
        customer: CustomerDto,
        bill: BillDto,
        items: List<BillItemDto>,
        paymentMode: PaymentMode = PaymentMode.UPI
    ): String {
        val dateStr = formatIsoDateToDisplay(bill.billDate.ifBlank { todayIsoDate() })
        val sb = StringBuilder()
        sb.appendLine("*SABJI MANDI SUPPLY BILL* 🥬🍅")
        sb.appendLine("*Customer:* ${customer.name}")
        sb.appendLine("*Date:* $dateStr")
        sb.appendLine()
        sb.appendLine("*Aaj ka Order:*")
        items.forEachIndexed { idx, item ->
            sb.appendLine(
                "${idx + 1}. ${item.itemName} - ${formatQuantity(item.quantity)} ${item.unit} x ${formatRupees(item.rate)} = ${formatRupees(item.totalPrice)}"
            )
        }
        sb.appendLine("------------------------")
        sb.appendLine("*Aaj ka Bill:* ${formatRupees(bill.todayTotal)}")
        sb.appendLine("*Kal ka Due (Pichhla Baki):* ${formatRupees(bill.previousDue)}")
        sb.appendLine("*Total Amount:* ${formatRupees(bill.grandTotal)}")
        if (bill.paidAmount > 0.0) {
            sb.appendLine("*Aaj Paid:* ${formatRupees(bill.paidAmount)} (${paymentMode.shortLabel})")
        } else {
            sb.appendLine("*Aaj Paid:* ₹0")
        }
        sb.appendLine("------------------------")
        sb.appendLine("*Ab Total Bacha Hua Due:* *${formatRupees(bill.closingDue)}* 🙏")
        sb.append("Dhanyawad!")
        return sb.toString()
    }

    fun buildHinglishPaymentReceipt(
        customer: CustomerDto,
        paidAmount: Double,
        paymentMode: PaymentMode,
        remainingDue: Double,
        notes: String
    ): String {
        val dateStr = formatIsoDateToDisplay(todayIsoDate())
        return buildString {
            appendLine("*SABJI MANDI PAYMENT RECEIPT* ✅🥬")
            appendLine("*Customer:* ${customer.name}")
            appendLine("*Date:* $dateStr")
            appendLine("------------------------")
            appendLine("*Jama Amount (Paid):* ${formatRupees(paidAmount)} (${paymentMode.shortLabel})")
            if (notes.isNotBlank()) {
                appendLine("*Note:* $notes")
            }
            appendLine("*Ab Bacha Hua Due:* *${formatRupees(remainingDue)}* 🙏")
            append("Dhanyawad!")
        }
    }

    fun buildCustomerLoginWhatsAppMessage(
        customerName: String,
        loginId: String,
        password: String
    ): String {
        return buildString {
            appendLine("*MANDIKHATA ONLINE ORDER LOGIN* 🥬")
            appendLine("Namaste *$customerName*!")
            appendLine("Ab aap seedha app se apna daily sabji order bhej sakte hain:")
            appendLine("------------------------")
            appendLine("*Login ID:* $loginId")
            appendLine("*Password:* $password")
            appendLine("------------------------")
            append("MandiKhata app kholein aur upar diye Login ID & Password se login karein. Dhanyawad! 🙏")
        }
    }

    fun shareOnWhatsAppOrChooser(context: Context, phone: String, message: String) {
        val waPhone = sanitizeIndianPhoneForWhatsApp(phone)
        val encoded = Uri.encode(message)
        val waUrl = if (waPhone.length >= 10) {
            "https://wa.me/$waPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }

        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(waIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(fallback, "Share Sabji Bill").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun openPhoneDialer(context: Context, phone: String) {
        val digits = sanitizeIndianPhoneForWhatsApp(phone)
        if (digits.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$digits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // No dialer installed on emulator
        }
    }
}
