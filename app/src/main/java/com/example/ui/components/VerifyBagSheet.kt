package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DraftBillItem
import com.example.data.model.PaymentMode
import com.example.ui.BillDraftUiState
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

/**
 * Step 2 -> Full Verify Bag & Checkout bottom sheet where the wholesaler reviews every
 * line item, tweaks quantities or rates, checks the Live Hisab Summary, enters payment,
 * and confirms bill generation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyBagSheet(
    draftState: BillDraftUiState,
    onDismiss: () -> Unit,
    onSelectCustomerClick: () -> Unit,
    onEditItem: (DraftBillItem) -> Unit,
    onQuickQtyDelta: (DraftBillItem, Double) -> Unit,
    onQuickRateChange: (DraftBillItem, Double) -> Unit,
    onRemoveItem: (String) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onPaymentModeChange: (PaymentMode) -> Unit,
    onNotesChange: (String) -> Unit,
    onConfirmGenerateBill: () -> Unit,
    onSaveWithoutShare: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canConfirm = draftState.selectedCustomer != null &&
        draftState.draftItems.isNotEmpty() &&
        !draftState.isSubmitting

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sticky Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingBag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Verify Bag & Bill",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${draftState.draftItems.size} items • ${Formatters.formatIsoDateToDisplay(Formatters.todayIsoDate())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("verify_bag_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close bag review"
                    )
                }
            }

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Customer Pill (or warning to pick one)
                val customer = draftState.selectedCustomer
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (customer == null) mandiColors.saleContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (customer == null) mandiColors.saleText.copy(alpha = 0.45f) else mandiColors.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onSelectCustomerClick)
                        .testTag("verify_bag_customer_selector")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (customer != null) {
                            CustomerAvatar(name = customer.name, photoUrl = customer.photoUrl, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Kal ka Baki: ${Formatters.formatRupees(draftState.previousDue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = mandiColors.saleText
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Customer chunein (Required)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = mandiColors.saleText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Bill save karne ke liye tap karein",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mandiColors.saleText.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change customer",
                            tint = if (customer == null) mandiColors.saleText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Item Review List
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bag Items (${draftState.draftItems.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        draftState.draftItems.forEachIndexed { idx, line ->
                            BagVerifyItemRow(
                                index = idx + 1,
                                item = line,
                                onEdit = { onEditItem(line) },
                                onDecrement = {
                                    val step = if (line.quantity > 1.0) 1.0 else 0.5
                                    if (line.quantity - step > 0.01) {
                                        onQuickQtyDelta(line, -step)
                                    } else {
                                        onRemoveItem(line.localId)
                                    }
                                },
                                onIncrement = {
                                    val step = if (line.quantity < 1.0) 0.5 else 1.0
                                    onQuickQtyDelta(line, step)
                                },
                                onRateChange = { newRate -> onQuickRateChange(line, newRate) },
                                onDelete = { onRemoveItem(line.localId) }
                            )
                            if (idx < draftState.draftItems.lastIndex) {
                                DashedReceiptDivider(color = mandiColors.subtleBorder)
                            }
                        }
                    }
                }

                // Live Hisab Summary Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Live Hisab Summary",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        BagCalcRow("Aaj ka Bill (Today's Items)", Formatters.formatRupees(draftState.todayTotal))
                        BagCalcRow("Kal ka Due (Previous Balance)", Formatters.formatRupees(draftState.previousDue))
                        DashedReceiptDivider()
                        BagCalcRow(
                            label = "Total Hisab (Grand Total)",
                            value = Formatters.formatRupees(draftState.grandTotal),
                            bold = true
                        )

                        // Paid Today + Full Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draftState.paidAmountText,
                                onValueChange = onPaidAmountChange,
                                label = { Text("Aaj Jama Hua (Paid Today)") },
                                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                                placeholder = { Text("0") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("bill_paid_amount_input")
                            )
                            if (draftState.grandTotal > 0.0) {
                                OutlinedButton(
                                    onClick = {
                                        onPaidAmountChange(Formatters.formatQuantity(draftState.grandTotal))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("verify_bag_full_pay_button")
                                ) {
                                    Text("Full", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Payment Mode Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaymentMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draftState.paymentMode == mode,
                                    onClick = { onPaymentModeChange(mode) },
                                    label = { Text(mode.shortLabel) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("verify_bag_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draftState.notes,
                            onValueChange = onNotesChange,
                            label = { Text("Bill Note (Optional)") },
                            placeholder = { Text("e.g., Morning crate delivery") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        DashedReceiptDivider()

                        val isClosingDue = draftState.closingDue > 0.01
                        Surface(
                            color = if (isClosingDue) mandiColors.dueContainer else mandiColors.clearContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Net Bacha Hua Due",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isClosingDue) mandiColors.dueText else mandiColors.clearText
                                    )
                                    Text(
                                        text = "Closing Balance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = (if (isClosingDue) mandiColors.dueText else mandiColors.clearText).copy(alpha = 0.8f)
                                    )
                                }
                                Text(
                                    text = Formatters.formatRupees(draftState.closingDue),
                                    style = MonoAmountLarge,
                                    color = if (isClosingDue) mandiColors.dueText else mandiColors.clearText,
                                    modifier = Modifier.testTag("bill_closing_due_value")
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }

            // Sticky Confirm & Generate Bill Footer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onConfirmGenerateBill,
                        enabled = canConfirm,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = mandiColors.whatsappBg,
                            contentColor = mandiColors.whatsappOnBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("confirm_generate_bill_button")
                    ) {
                        if (draftState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = mandiColors.whatsappOnBg
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Saving Bill…")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Confirm & Generate Bill",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    TextButton(
                        onClick = onSaveWithoutShare,
                        enabled = canConfirm,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_bill_only_button")
                    ) {
                        Text(
                            text = "Save Bill Only (No WhatsApp Share)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BagVerifyItemRow(
    index: Int,
    item: DraftBillItem,
    onEdit: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRateChange: (Double) -> Unit,
    onDelete: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val needsRate = item.needsRateReview || item.rate <= 0.0
    var rateText by remember(item.localId) {
        mutableStateOf(if (item.rate > 0.0) Formatters.formatQuantity(item.rate) else "")
    }
    LaunchedEffect(item.rate) {
        val currentParsed = rateText.toDoubleOrNull()
        if (currentParsed == null && item.rate > 0.0) {
            rateText = Formatters.formatQuantity(item.rate)
        } else if (currentParsed != null && kotlin.math.abs(currentParsed - item.rate) > 0.001) {
            rateText = if (item.rate > 0.0) Formatters.formatQuantity(item.rate) else ""
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (needsRate) mandiColors.saleContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surface,
        border = if (needsRate) BorderStroke(1.dp, mandiColors.saleText.copy(alpha = 0.4f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit)
            .testTag("draft_bill_item_${item.localId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (needsRate) 10.dp else 2.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$index. ${item.itemName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.addedByVoice) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Added by voice",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (needsRate) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = mandiColors.saleText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Rate ₹0 • Tap to enter rate",
                                style = MaterialTheme.typography.bodySmall,
                                color = mandiColors.saleText
                            )
                        }
                    } else {
                        Text(
                            text = "${Formatters.formatQuantity(item.quantity)} ${item.unit} × ${Formatters.formatRupees(item.rate)}",
                            style = MonoAmountSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = Formatters.formatRupees(item.totalPrice),
                    style = MonoAmountMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.onSurface
                )
            }

            // Bottom quick action strip: [-] qty [+] | Edit | Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDecrement)
                            .testTag("bag_qty_minus_${item.localId}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease quantity of ${item.itemName}",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${Formatters.formatQuantity(item.quantity)} ${item.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onIncrement)
                            .testTag("bag_qty_plus_${item.localId}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase quantity of ${item.itemName}",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Inline editable Rate / Price box
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (needsRate) mandiColors.saleContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.height(38.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "₹",
                            style = MonoAmountSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.primary
                        )
                        BasicTextField(
                            value = rateText,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isDigit() || it == '.' }
                                if (clean.count { it == '.' } <= 1) {
                                    rateText = clean
                                    val parsed = clean.toDoubleOrNull()
                                    if (parsed != null && parsed >= 0.0) {
                                        onRateChange(parsed)
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MonoAmountSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .width(52.dp)
                                .testTag("bag_inline_rate_${item.localId}"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (rateText.isEmpty()) {
                                        Text(
                                            text = "Rate",
                                            style = MonoAmountSmall,
                                            color = mandiColors.saleText.copy(alpha = 0.7f)
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                        Text(
                            text = "/${item.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("bag_edit_${item.localId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${item.itemName}",
                            tint = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("bag_delete_${item.localId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${item.itemName}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BagCalcRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (bold) MonoAmountMedium else MonoAmountSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
