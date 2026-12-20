package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderWithItems
import com.example.ui.CustomerOrderUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DashedReceiptDivider
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

/**
 * Simplified, strictly ZERO-PRICE ordering interface for restaurant/hotel customers.
 * Displays ONLY vegetable name, unit, and quantity steppers — never any rates or totals.
 */
@Composable
fun CustomerOrderScreen(
    customerName: String,
    customerPhotoUrl: String?,
    state: CustomerOrderUiState,
    onRefresh: () -> Unit,
    onQuantityChange: (itemId: String, newQty: Double) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitOrder: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onSignOut: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Order Karein, 1 = My Orders
    var searchQuery by remember { mutableStateOf("") }
    var editingQtyItem by remember { mutableStateOf<CustomerCatalogItemDto?>(null) }

    val filteredItems = remember(state.catalogItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.catalogItems.filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (selectedTab == 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = onSubmitOrder,
                            enabled = state.canPlaceOrders && state.selectedItemCount > 0 && !state.isSubmitting,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("customer_submit_order_button")
                        ) {
                            if (state.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Order bhej rahe hain…")
                            } else {
                                Icon(Icons.Rounded.ShoppingBasket, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Order Bhejein (${state.selectedItemCount} items)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Clean Customer Header
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CustomerAvatar(
                            name = state.portalStatus?.customerName?.ifBlank { customerName } ?: customerName,
                            photoUrl = state.portalStatus?.customerPhotoUrl ?: customerPhotoUrl,
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.portalStatus?.customerName?.ifBlank { customerName } ?: customerName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Sabji Online Order",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("customer_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh sabji list",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("customer_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign Out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }

                    // Order Closed Banner when Wholesaler or Customer toggle is OFF
                    if (!state.canPlaceOrders) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = mandiColors.dueContainer,
                            border = BorderStroke(1.dp, mandiColors.dueText.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("online_order_closed_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PauseCircleOutline,
                                    contentDescription = "Online order closed",
                                    tint = mandiColors.dueText,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Abhi Online Order band hai, baad mein try karein.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = mandiColors.dueText
                                )
                            }
                        }
                    }

                    if (!state.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = mandiColors.dueContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = mandiColors.dueText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mandiColors.dueText
                                )
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("customer_tab_order")
                        ) {
                            Text("Order Karein")
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("customer_tab_my_orders")
                        ) {
                            Text("My Orders (${state.myOrders.size})")
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item(key = "search_and_note") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            maxLines = 1,
                            placeholder = { Text("Sabji search karein…", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_search_input")
                        )

                        OutlinedTextField(
                            value = state.orderNotes,
                            onValueChange = onNotesChange,
                            enabled = state.canPlaceOrders,
                            singleLine = true,
                            label = { Text("Order Note (Optional)") },
                            placeholder = { Text("Jaise: Taaza tamatar bhejna") },
                            leadingIcon = { Icon(Icons.Rounded.StickyNote2, contentDescription = null) },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_order_note_input")
                        )
                    }
                }

                if (filteredItems.isEmpty() && !state.isLoading) {
                    item(key = "empty_catalog") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, mandiColors.subtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Abhi koi sabji item list mein nahi hai. Pull/refresh karke dobara dekhein.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    val rows = filteredItems.chunked(2)
                    items(rows.size) { rowIndex ->
                        val pair = rows[rowIndex]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                val qty = state.cartQuantities[item.id] ?: 0.0
                                CustomerProduceCard(
                                    item = item,
                                    quantity = qty,
                                    enabled = state.canPlaceOrders,
                                    onDecrease = {
                                        onQuantityChange(item.id, qty - stepForUnit(item.unit))
                                    },
                                    onIncrease = {
                                        onQuantityChange(item.id, qty + stepForUnit(item.unit))
                                    },
                                    onTapQuantity = { editingQtyItem = item },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                // MY ORDERS STATUS LIST (ZERO PRICES)
                if (state.myOrders.isEmpty() && !state.isLoading) {
                    item(key = "empty_orders") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, mandiColors.subtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Aapne abhi tak koi online order nahi bheja hai.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(state.myOrders, key = { it.order.id }) { bundle ->
                        CustomerOrderStatusCard(bundle = bundle)
                    }
                }
            }
        }
    }

    // Exact Decimal Quantity Dialog
    editingQtyItem?.let { item ->
        val currentQty = state.cartQuantities[item.id] ?: 0.0
        var qtyText by remember(item.id) {
            mutableStateOf(if (currentQty > 0.0) Formatters.formatQuantity(currentQty) else "")
        }
        AlertDialog(
            onDismissRequest = { editingQtyItem = null },
            title = { Text(item.name, style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { input ->
                        val clean = input.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) qtyText = clean
                    },
                    label = { Text("Quantity (${item.unit})") },
                    placeholder = { Text("Jaise: 0.5, 1.5, 2.5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = qtyText.toDoubleOrNull() ?: 0.0
                        onQuantityChange(item.id, parsed)
                        editingQtyItem = null
                    }
                ) {
                    Text("Set Qty")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingQtyItem = null }) { Text("Cancel") }
            }
        )
    }

    // Confirmation Dialog after placing order
    if (state.orderSubmittedSuccess) {
        AlertDialog(
            onDismissRequest = {
                onDismissConfirmation()
                selectedTab = 1
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Order placed",
                    tint = mandiColors.clearText,
                    modifier = Modifier.size(44.dp)
                )
            },
            title = {
                Text(
                    text = "Order Bhej Diya Gaya!",
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Aapka order bhej diya gaya hai! Confirmation ka wait karein.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissConfirmation()
                        selectedTab = 1
                    }
                ) {
                    Text("My Orders Dekhein")
                }
            }
        )
    }
}

@Composable
private fun CustomerProduceCard(
    item: CustomerCatalogItemDto,
    quantity: Double,
    enabled: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onTapQuantity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mandiColors = LocalMandiColors.current
    val isSelected = quantity > 0.0

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else mandiColors.subtleBorder
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isSelected) {
                Button(
                    onClick = onIncrease,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("customer_add_${item.id}")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add (${Formatters.formatQuantity(stepForUnit(item.unit))} ${item.unit})", maxLines = 1)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDecrease,
                        enabled = enabled,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${item.name}", modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = "${Formatters.formatQuantity(quantity)} ${item.unit}",
                        style = MonoAmountSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = enabled, onClick = onTapQuantity)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )

                    IconButton(
                        onClick = onIncrease,
                        enabled = enabled,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Increase ${item.name}",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerOrderStatusCard(bundle: OnlineOrderWithItems) {
    val mandiColors = LocalMandiColors.current
    val status = bundle.order.statusEnum
    val (bg, fg) = when (status) {
        OnlineOrderStatus.NEW -> mandiColors.saleContainer to mandiColors.saleText
        OnlineOrderStatus.ACCEPTED, OnlineOrderStatus.BILLED -> mandiColors.clearContainer to mandiColors.clearText
        OnlineOrderStatus.REJECTED -> mandiColors.dueContainer to mandiColors.dueText
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, mandiColors.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = Formatters.formatTimestampShort(bundle.order.createdAt),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = status.customerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!bundle.order.notes.isNullOrBlank()) {
                Text(
                    text = "Note: ${bundle.order.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DashedReceiptDivider()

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
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun stepForUnit(unit: String): Double = when (unit.lowercase()) {
    "kg" -> 0.5
    "gram" -> 250.0
    else -> 1.0
}
