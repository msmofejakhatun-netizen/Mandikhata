package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CustomerBillDetailsDto
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

/**
 * Clean printable/shareable bill details dialog shown to Customers ONLY
 * after the wholesaler has generated a bill for their online order (status = BILLED).
 */
@Composable
fun CustomerBillDetailsDialog(
    isLoading: Boolean,
    errorMessage: String?,
    bill: CustomerBillDetailsDto?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, mandiColors.subtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 680.dp)
                .testTag("customer_bill_details_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = mandiColors.clearContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = mandiColors.clearText,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sabji Bill Receipt",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (bill != null) {
                            Text(
                                text = "${bill.customerName} • ${Formatters.formatIsoDateToDisplay(bill.billDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close bill")
                    }
                }

                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Bill load ho raha hai…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    !errorMessage.isNullOrBlank() -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = mandiColors.dueContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = mandiColors.dueText,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mandiColors.dueText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Close")
                        }
                    }

                    bill != null -> {
                        val isPaidInFull = bill.closingDue <= 0.01
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Status chip banner
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPaidInFull) mandiColors.clearContainer else mandiColors.dueContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isPaidInFull) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = mandiColors.clearText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = if (isPaidInFull) "PAID (Clear)" else "Status: ${bill.status}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPaidInFull) mandiColors.clearText else mandiColors.dueText
                                        )
                                    }
                                    Text(
                                        text = "Mode: ${bill.paymentMode}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isPaidInFull) mandiColors.clearText else mandiColors.dueText
                                    )
                                }
                            }

                            // Itemized table header
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, mandiColors.subtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Item (${bill.items.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Amount",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    DashedReceiptDivider()

                                    bill.items.forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.itemName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${Formatters.formatQuantity(item.quantity)} ${item.unit} × ${Formatters.formatRupees(item.rate)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = Formatters.formatRupees(item.totalPrice),
                                                style = MonoAmountSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Hisab Summary
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, mandiColors.subtleBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BillSummaryRow("Aaj ka Bill", Formatters.formatRupees(bill.aajKaBill))
                                    BillSummaryRow("Kal ka Due (Pichhla Baki)", Formatters.formatRupees(bill.kalKaDue))
                                    DashedReceiptDivider()
                                    BillSummaryRow(
                                        label = "Total Hisab",
                                        value = Formatters.formatRupees(bill.totalHisab),
                                        emphasize = true
                                    )
                                    BillSummaryRow(
                                        label = "Paid Amount (${bill.paymentMode})",
                                        value = "- ${Formatters.formatRupees(bill.paidAmount)}",
                                        valueColor = mandiColors.clearText
                                    )
                                    DashedReceiptDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Bacha Hua Due",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = Formatters.formatRupees(bill.closingDue),
                                            style = MonoAmountLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPaidInFull) mandiColors.clearText else mandiColors.dueText
                                        )
                                    }
                                }
                            }

                            if (bill.notes.isNotBlank()) {
                                Text(
                                    text = "Note: ${bill.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Close")
                            }
                            Button(
                                onClick = {
                                    val shareText = buildShareableCustomerBillText(bill)
                                    Formatters.shareOnWhatsAppOrChooser(
                                        context = context,
                                        phone = bill.customerPhone,
                                        message = shareText
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("customer_share_bill_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Bill")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillSummaryRow(
    label: String,
    value: String,
    emphasize: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasize) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (emphasize) MonoAmountMedium else MonoAmountSmall,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

private fun buildShareableCustomerBillText(bill: CustomerBillDetailsDto): String {
    val dateStr = Formatters.formatIsoDateToDisplay(bill.billDate.ifBlank { Formatters.todayIsoDate() })
    return buildString {
        appendLine("*SABJI MANDI SUPPLY BILL* 🥬🍅")
        appendLine("*Customer:* ${bill.customerName}")
        appendLine("*Date:* $dateStr")
        appendLine()
        appendLine("*Order Items:*")
        bill.items.forEachIndexed { idx, item ->
            appendLine(
                "${idx + 1}. ${item.itemName} - ${Formatters.formatQuantity(item.quantity)} ${item.unit} x ${Formatters.formatRupees(item.rate)} = ${Formatters.formatRupees(item.totalPrice)}"
            )
        }
        appendLine("------------------------")
        appendLine("*Aaj ka Bill:* ${Formatters.formatRupees(bill.aajKaBill)}")
        appendLine("*Kal ka Due:* ${Formatters.formatRupees(bill.kalKaDue)}")
        appendLine("*Total Hisab:* ${Formatters.formatRupees(bill.totalHisab)}")
        appendLine("*Paid (${bill.paymentMode}):* ${Formatters.formatRupees(bill.paidAmount)}")
        appendLine("------------------------")
        appendLine("*Bacha Hua Due:* *${Formatters.formatRupees(bill.closingDue)}* 🙏")
        if (bill.notes.isNotBlank()) {
            appendLine("*Note:* ${bill.notes}")
        }
        append("Dhanyawad!")
    }
}
