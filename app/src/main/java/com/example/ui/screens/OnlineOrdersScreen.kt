package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderWithItems
import com.example.ui.WholesalerOnlineOrderUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DashedReceiptDivider
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

@Composable
fun OnlineOrdersScreen(
    state: WholesalerOnlineOrderUiState,
    onToggleGlobalOnlineOrder: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onAcceptOrder: (OnlineOrderWithItems) -> Unit,
    onRejectOrder: (OnlineOrderWithItems) -> Unit,
    onCreateBillFromOrder: (OnlineOrderWithItems) -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var selectedFilter by remember { mutableStateOf("ALL") }

    val filteredOrders = remember(state.orders, selectedFilter) {
        when (selectedFilter) {
            "NEW" -> state.orders.filter { it.order.statusEnum == OnlineOrderStatus.NEW }
            "ACCEPTED" -> state.orders.filter { it.order.statusEnum == OnlineOrderStatus.ACCEPTED }
            "BILLED" -> state.orders.filter { it.order.statusEnum == OnlineOrderStatus.BILLED }
            "REJECTED" -> state.orders.filter { it.order.statusEnum == OnlineOrderStatus.REJECTED }
            else -> state.orders
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Online Orders",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.isRealtimeConnected) mandiColors.clearText
                                        else mandiColors.saleText
                                    )
                            )
                            Text(
                                text = if (state.isRealtimeConnected) {
                                    "Live ringing alerts connected"
                                } else {
                                    "Auto-sync active • Checking orders"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_online_orders_button")
                    ) {
                        if (state.isLoadingOrders) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh online orders",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Master ON/OFF Toggle Card
                OnlineOrderMasterToggleCard(
                    enabled = state.onlineOrderEnabled,
                    isUpdating = state.isTogglingGlobal,
                    newOrdersCount = state.newOrdersCount,
                    onToggle = onToggleGlobalOnlineOrder
                )

                if (state.isLoadingOrders) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val newCount = state.orders.count { it.order.statusEnum == OnlineOrderStatus.NEW }
                    val accCount = state.orders.count { it.order.statusEnum == OnlineOrderStatus.ACCEPTED }
                    item {
                        FilterChip(
                            selected = selectedFilter == "ALL",
                            onClick = { selectedFilter = "ALL" },
                            label = { Text("All (${state.orders.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "NEW",
                            onClick = { selectedFilter = "NEW" },
                            label = { Text("New ($newCount)") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "ACCEPTED",
                            onClick = { selectedFilter = "ACCEPTED" },
                            label = { Text("Accepted ($accCount)") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "BILLED",
                            onClick = { selectedFilter = "BILLED" },
                            label = { Text("Billed") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedFilter == "REJECTED",
                            onClick = { selectedFilter = "REJECTED" },
                            label = { Text("Rejected") }
                        )
                    }
                }
            }
        }

        if (filteredOrders.isEmpty() && !state.isLoadingOrders) {
            item(key = "empty") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (selectedFilter == "ALL") "Abhi koi Online Order nahi hai"
                            else "Is filter mein koi order nahi hai",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Customer profile mein 'Create Online Order ID' banakar WhatsApp par bhejein. Naya order aate hi phone ring karega!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredOrders, key = { it.order.id }) { bundle ->
                WholesalerOrderCard(
                    bundle = bundle,
                    isUpdating = bundle.order.id in state.updatingOrderIds,
                    onAccept = { onAcceptOrder(bundle) },
                    onReject = { onRejectOrder(bundle) },
                    onCreateBill = { onCreateBillFromOrder(bundle) }
                )
            }
        }
    }
}

@Composable
fun OnlineOrderMasterToggleCard(
    enabled: Boolean,
    isUpdating: Boolean,
    newOrdersCount: Int,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val mandiColors = LocalMandiColors.current
    val bg = if (enabled) mandiColors.clearContainer else mandiColors.dueContainer
    val fg = if (enabled) mandiColors.clearText else mandiColors.dueText

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Online Order status",
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (enabled) "Online Order ON" else "Online Order OFF",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    if (newOrdersCount > 0) {
                        Surface(
                            color = mandiColors.dueText,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$newOrdersCount NEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (enabled) {
                        "Grahak ab order bhej sakte hain"
                    } else {
                        "Abhi customers ke liye band hai"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                enabled = !isUpdating,
                modifier = Modifier.testTag("master_online_order_switch")
            )
        }
    }
}

@Composable
private fun WholesalerOrderCard(
    bundle: OnlineOrderWithItems,
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onCreateBill: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val status = bundle.order.statusEnum
    val (statusBg, statusFg) = when (status) {
        OnlineOrderStatus.NEW -> mandiColors.dueContainer to mandiColors.dueText
        OnlineOrderStatus.ACCEPTED -> mandiColors.clearContainer to mandiColors.clearText
        OnlineOrderStatus.BILLED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        OnlineOrderStatus.REJECTED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (status == OnlineOrderStatus.NEW) 1.5.dp else 1.dp,
            color = if (status == OnlineOrderStatus.NEW) mandiColors.dueText.copy(alpha = 0.45f)
            else mandiColors.subtleBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("online_order_card_${bundle.order.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CustomerAvatar(
                    name = bundle.customerName,
                    photoUrl = bundle.customerPhotoUrl,
                    size = 46.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bundle.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${Formatters.formatTimestampShort(bundle.order.createdAt)} • ${bundle.items.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = status.wholesalerLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!bundle.order.notes.isNullOrBlank()) {
                Surface(
                    color = mandiColors.saleContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StickyNote2,
                            contentDescription = null,
                            tint = mandiColors.saleText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = bundle.order.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.saleText
                        )
                    }
                }
            }

            DashedReceiptDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                bundle.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.itemName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${Formatters.formatQuantity(item.quantity)} ${item.unit}",
                            style = MonoAmountSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            when (status) {
                OnlineOrderStatus.NEW -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReject,
                            enabled = !isUpdating,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, mandiColors.dueText.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = mandiColors.dueText, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject", color = mandiColors.dueText)
                        }
                        Button(
                            onClick = onAccept,
                            enabled = !isUpdating,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = mandiColors.whatsappBg,
                                contentColor = mandiColors.whatsappOnBg
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Accept Order")
                        }
                    }
                }
                OnlineOrderStatus.ACCEPTED -> {
                    Button(
                        onClick = onCreateBill,
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("order_turant_bill_${bundle.order.id}")
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Turant Bill Banao (Auto Rates)")
                    }
                }
                else -> Unit
            }
        }
    }
}
