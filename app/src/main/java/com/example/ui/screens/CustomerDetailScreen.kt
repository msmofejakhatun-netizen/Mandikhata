package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BillDto
import com.example.data.model.BillItemDto
import com.example.data.model.CustomerDto
import com.example.data.model.PaymentMode
import com.example.data.model.TransactionDto
import com.example.ui.CustomerDetailUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DashedReceiptDivider
import com.example.ui.components.DueBadge
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    detailState: CustomerDetailUiState,
    onBack: () -> Unit,
    onEditCustomer: (CustomerDto) -> Unit,
    onCreateBill: (CustomerDto) -> Unit,
    onReceivePayment: (CustomerDto) -> Unit,
    onToggleCustomerOnlineOrder: (CustomerDto, Boolean) -> Unit,
    onCreateOnlineLoginClick: (CustomerDto) -> Unit,
    onExpandBill: (billId: String, onLoaded: (List<BillItemDto>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val customer = detailState.customer
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Ledger, 1 = Bills

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("customer_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = customer?.name ?: "Customer Ledger",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (customer != null) {
                        if (customer.phone.isNotBlank()) {
                            IconButton(
                                onClick = { Formatters.openPhoneDialer(context, customer.phone) },
                                modifier = Modifier.testTag("customer_call_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call customer")
                            }
                        }
                        IconButton(
                            onClick = { onEditCustomer(customer) },
                            modifier = Modifier.testTag("customer_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit customer")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (customer == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (detailState.isLoading) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            // Customer Profile & Total Baki Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CustomerAvatar(name = customer.name, photoUrl = customer.photoUrl, size = 66.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = Formatters.formatDisplayPhone(customer.phone),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (customer.address.isNotBlank()) {
                                    Text(
                                        text = customer.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        val isDue = customer.totalDue > 0.01
                        Surface(
                            color = if (isDue) mandiColors.dueContainer else mandiColors.clearContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Total Bacha Hua Due",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isDue) mandiColors.dueText else mandiColors.clearText
                                    )
                                    Text(
                                        text = if (isDue) "Pending Vasooli" else "Hisab Clear",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = (if (isDue) mandiColors.dueText else mandiColors.clearText).copy(alpha = 0.8f)
                                    )
                                }
                                Text(
                                    text = Formatters.formatRupees(customer.totalDue),
                                    style = MonoAmountLarge,
                                    color = if (isDue) mandiColors.dueText else mandiColors.clearText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onCreateBill(customer) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("detail_create_bill_button")
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Bill")
                            }
                            Button(
                                onClick = { onReceivePayment(customer) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mandiColors.whatsappBg,
                                    contentColor = mandiColors.whatsappOnBg
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("detail_receive_payment_button")
                            ) {
                                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Vasooli")
                            }
                        }

                        if (customer.totalDue > 0.01) {
                            OutlinedButton(
                                onClick = {
                                    val reminder = buildString {
                                        appendLine("*SABJI MANDI HISAB REMINDER* 🥬")
                                        appendLine("*Customer:* ${customer.name}")
                                        appendLine("Namaste! Aapka abhi tak ka total bacha hua due *${Formatters.formatRupees(customer.totalDue)}* hai.")
                                        append("Kripya payment UPI ya Cash se clear kar dein. Dhanyawad! 🙏")
                                    }
                                    Formatters.shareOnWhatsAppOrChooser(context, customer.phone, reminder)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("send_due_reminder_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Hinglish Due Reminder on WhatsApp")
                            }
                        }
                    }
                }
            }

            // Online Order Access & Customer Login ID Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Online Order Access",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (customer.customerLoginId.isNullOrBlank()) {
                                        "Login ID abhi nahi bana hai"
                                    } else {
                                        "Login ID: ${customer.customerLoginId}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (customer.customerLoginId.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        mandiColors.clearText
                                    },
                                    fontWeight = if (customer.customerLoginId.isNullOrBlank()) FontWeight.Normal else FontWeight.SemiBold
                                )
                            }
                            Switch(
                                checked = customer.onlineOrderEnabled,
                                onCheckedChange = { onToggleCustomerOnlineOrder(customer, it) },
                                modifier = Modifier.testTag("customer_online_order_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = { onCreateOnlineLoginClick(customer) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_online_order_id_button")
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (customer.customerLoginId.isNullOrBlank()) {
                                    "Create Online Order ID"
                                } else {
                                    "Reset / New Online Order ID"
                                }
                            )
                        }
                    }
                }
            }

            // Segmented Switch: Hisab Ledger vs Saved Bills
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Hisab Ledger (${detailState.transactions.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Bills (${detailState.bills.size})")
                    }
                }
            }

            if (selectedTab == 0) {
                if (detailState.transactions.isEmpty() && !detailState.isLoading) {
                    item {
                        EmptyLedgerNote("No bills or vasooli entries yet. Tap Create Bill above to start!")
                    }
                } else {
                    items(detailState.transactions, key = { it.id }) { tx ->
                        TransactionCard(tx = tx)
                    }
                }
            } else {
                if (detailState.bills.isEmpty() && !detailState.isLoading) {
                    item {
                        EmptyLedgerNote("No saved supply bills for ${customer.name} yet.")
                    }
                } else {
                    items(detailState.bills, key = { it.id }) { bill ->
                        SavedBillCard(
                            bill = bill,
                            customer = customer,
                            items = detailState.billItemsByBillId[bill.id],
                            isLoadingItems = bill.id in detailState.loadingBillIds,
                            onExpand = { onExpandBill(bill.id) {} },
                            onShareWhatsApp = {
                                onExpandBill(bill.id) { loadedItems ->
                                    val msg = Formatters.buildHinglishWhatsAppBill(
                                        customer = customer,
                                        bill = bill,
                                        items = loadedItems,
                                        paymentMode = PaymentMode.UPI
                                    )
                                    Formatters.shareOnWhatsAppOrChooser(context, customer.phone, msg)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(tx: TransactionDto) {
    val mandiColors = LocalMandiColors.current
    val isPayment = tx.type.equals("PAYMENT", ignoreCase = true)
    val tintBg = if (isPayment) mandiColors.clearContainer else mandiColors.saleContainer
    val tintFg = if (isPayment) mandiColors.clearText else mandiColors.saleText

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, mandiColors.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPayment) Icons.Rounded.Payments else Icons.Rounded.ReceiptLong,
                    contentDescription = tx.type,
                    tint = tintFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isPayment) "Jama (Payment • ${tx.paymentMode})" else "Sabji Bill",
                    style = MaterialTheme.typography.titleSmall
                )
                if (tx.notes.isNotBlank()) {
                    Text(
                        text = tx.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = Formatters.formatTimestampShort(tx.transactionDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = (if (isPayment) "- " else "+ ") + Formatters.formatRupees(tx.amount),
                style = MonoAmountMedium,
                color = tintFg
            )
        }
    }
}

@Composable
private fun SavedBillCard(
    bill: BillDto,
    customer: CustomerDto,
    items: List<BillItemDto>?,
    isLoadingItems: Boolean,
    onExpand: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, mandiColors.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expanded = !expanded
                        if (expanded) onExpand()
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Bill • ${Formatters.formatIsoDateToDisplay(bill.billDate)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Aaj: ${Formatters.formatRupees(bill.todayTotal)}  •  Paid: ${Formatters.formatRupees(bill.paidAmount)}",
                        style = MonoAmountSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DueBadge(amount = bill.closingDue)
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle items"
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashedReceiptDivider()
                    if (isLoadingItems) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    } else if (!items.isNullOrEmpty()) {
                        items.forEachIndexed { i, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${i + 1}. ${item.itemName} (${Formatters.formatQuantity(item.quantity)} ${item.unit} × ${Formatters.formatRupees(item.rate)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = Formatters.formatRupees(item.totalPrice),
                                    style = MonoAmountSmall
                                )
                            }
                        }
                    }
                    DashedReceiptDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Kal ka Baki:", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatRupees(bill.previousDue), style = MonoAmountSmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Grand Total:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(Formatters.formatRupees(bill.grandTotal), style = MonoAmountSmall)
                    }
                }
            }

            Button(
                onClick = onShareWhatsApp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = mandiColors.whatsappBg,
                    contentColor = mandiColors.whatsappOnBg
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Re-share on WhatsApp (${customer.name})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun EmptyLedgerNote(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMandiColors.current.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}
