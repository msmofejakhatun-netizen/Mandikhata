package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.OnlineOrderStatus
import com.example.data.model.OnlineOrderWithItems
import com.example.ui.CustomerOrderUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.CustomerBillDetailsDialog
import com.example.ui.components.CustomerOrderConfirmedDialog
import com.example.ui.components.CustomerOrderReviewSheet
import com.example.ui.components.CustomerQuantitySheet
import com.example.ui.components.CustomerReviewOrderItem
import com.example.ui.components.DashedReceiptDivider
import com.example.ui.components.customerProducePalette
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters
import kotlinx.coroutines.delay

/**
 * Clean, strictly ZERO-PRICE ordering interface for restaurant/hotel customers.
 * 2-step flow: Tap clean item card -> Quantity/Unit popup -> Sticky Review Bar -> Confirm & Send Order.
 * Generated bill details are only revealed via a secure RPC after wholesaler marks an order BILLED.
 */
@Composable
fun CustomerOrderScreen(
    customerName: String,
    customerPhotoUrl: String?,
    state: CustomerOrderUiState,
    onRefresh: () -> Unit,
    onQuantityChange: (itemId: String, newQty: Double, unit: String?) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitOrder: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onViewBill: (orderId: String) -> Unit,
    onDismissBillDetails: () -> Unit,
    onSignOut: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Order Karein, 1 = My Orders
    var searchQuery by remember { mutableStateOf("") }
    var activePopupItem by remember { mutableStateOf<CustomerCatalogItemDto?>(null) }
    var showReviewSheet by remember { mutableStateOf(false) }

    val filteredItems = remember(state.catalogItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.catalogItems.filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    val reviewItems = remember(state.catalogItems, state.cartQuantities, state.cartUnits) {
        state.catalogItems.mapNotNull { item ->
            val qty = state.cartQuantities[item.id] ?: 0.0
            if (qty > 0.0) {
                CustomerReviewOrderItem(
                    item = item,
                    quantity = qty,
                    unit = state.selectedUnitFor(item)
                )
            } else null
        }
    }

    // Automatically close review sheet once order submission succeeds
    LaunchedEffect(state.orderSubmittedSuccess) {
        if (state.orderSubmittedSuccess) {
            showReviewSheet = false
            activePopupItem = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
            ) {
                // Sticky Review & Confirm bar positioned cleanly ABOVE the bottom nav bar
                AnimatedVisibility(
                    visible = selectedTab == 0 && state.canPlaceOrders && state.selectedItemCount > 0,
                    enter = slideInVertically(initialOffsetY = { it / 2 }) + expandVertically() + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 2 }) + shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = mandiColors.subtleBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${state.selectedItemCount} ${if (state.selectedItemCount == 1) "Item" else "Items"} Selected",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Review karke bhejein",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = { showReviewSheet = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = mandiColors.clearText,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("customer_review_order_button")
                                ) {
                                    Text(
                                        text = "Review & Confirm",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = mandiColors.subtleBorder)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (state.selectedItemCount > 0) {
                                        Badge { Text("${state.selectedItemCount}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBasket,
                                    contentDescription = "Order Karein"
                                )
                            }
                        },
                        label = { Text("Order Karein", maxLines = 1) },
                        modifier = Modifier.testTag("customer_tab_order")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (state.myOrders.isNotEmpty()) {
                                        Badge { Text("${state.myOrders.size}") }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = "My Orders"
                                )
                            }
                        },
                        label = { Text("My Orders", maxLines = 1) },
                        modifier = Modifier.testTag("customer_tab_my_orders")
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Super Clean Customer Header
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                text = if (selectedTab == 0) "Sabji Online Order • Item tap karke add karein"
                                else "Mere Orders & Bills",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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

                    if (!state.errorMessage.isNullOrBlank() && !showReviewSheet) {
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
                }
            }

            if (selectedTab == 0) {
                item(key = "search_bar") {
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
                                text = "Abhi koi sabji item list mein nahi hai. Refresh karke dobara dekhein.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    val rows = filteredItems.chunked(2)
                    items(rows.size, key = { idx -> rows[idx].joinToString("_") { it.id } }) { rowIndex ->
                        val pair = rows[rowIndex]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                val qty = state.cartQuantities[item.id] ?: 0.0
                                val displayUnit = state.selectedUnitFor(item)
                                CustomerProduceCard(
                                    item = item,
                                    selectedQuantity = qty,
                                    displayUnit = displayUnit,
                                    enabled = state.canPlaceOrders,
                                    onClick = { activePopupItem = item },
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
                // MY ORDERS STATUS LIST (ZERO PRICES except via "Bill Dekhein" on BILLED orders)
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
                        CustomerOrderStatusCard(
                            bundle = bundle,
                            onViewBill = { onViewBill(bundle.order.id) }
                        )
                    }
                }
            }
        }
    }

    // Step 2: Clean Item Click -> Quantity & Unit Popup (ZERO PRICES)
    activePopupItem?.let { item ->
        val existingQty = state.cartQuantities[item.id] ?: 0.0
        val initialUnit = state.selectedUnitFor(item)
        CustomerQuantitySheet(
            item = item,
            existingQty = existingQty,
            initialUnit = initialUnit,
            onDismiss = { activePopupItem = null },
            onSave = { qty, unit ->
                onQuantityChange(item.id, qty, unit)
                activePopupItem = null
            },
            onRemove = {
                onQuantityChange(item.id, 0.0, null)
                activePopupItem = null
            }
        )
    }

    // Step 3: Order Review & Confirmation Sheet before submitting
    if (showReviewSheet) {
        CustomerOrderReviewSheet(
            selectedItems = reviewItems,
            orderNotes = state.orderNotes,
            isSubmitting = state.isSubmitting,
            errorMessage = state.errorMessage,
            onNotesChange = onNotesChange,
            onEditItem = { item ->
                showReviewSheet = false
                activePopupItem = item
            },
            onDeleteItem = { itemId ->
                onQuantityChange(itemId, 0.0, null)
            },
            onConfirmSend = onSubmitOrder,
            onDismiss = { showReviewSheet = false }
        )
    }

    // Step 4: Celebratory Order Confirmed! Dialog
    if (state.orderSubmittedSuccess) {
        CustomerOrderConfirmedDialog(
            onViewMyOrders = {
                onDismissConfirmation()
                selectedTab = 1
            },
            onNewOrder = {
                onDismissConfirmation()
                selectedTab = 0
            }
        )
    }

    // Printable / Shareable Bill Details Dialog (ONLY opened for BILLED orders)
    if (state.isLoadingBillDetails || state.viewingBillDetails != null || state.billDetailsError != null) {
        CustomerBillDetailsDialog(
            isLoading = state.isLoadingBillDetails,
            errorMessage = state.billDetailsError,
            bill = state.viewingBillDetails,
            onDismiss = onDismissBillDetails
        )
    }
}

@Composable
private fun CustomerProduceCard(
    item: CustomerCatalogItemDto,
    selectedQuantity: Double,
    displayUnit: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val isSelected = selectedQuantity > 0.0

    // Subtle spring pop animation when item quantity is added or updated
    var popped by remember { mutableStateOf(false) }
    LaunchedEffect(selectedQuantity) {
        if (selectedQuantity > 0.0) {
            popped = true
            delay(140)
            popped = false
        }
    }
    val cardScale by animateFloatAsState(
        targetValue = if (popped) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cleanCardScale"
    )
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) mandiColors.clearContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "cleanCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) mandiColors.clearText else mandiColors.subtleBorder,
        animationSpec = tween(180),
        label = "cleanCardBorder"
    )
    val (fallbackBg, fallbackFg) = customerProducePalette(item.name)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("customer_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Vegetable photo/icon with green selected qty badge in top-right corner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(fallbackBg),
                contentAlignment = Alignment.Center
            ) {
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = fallbackFg,
                        modifier = Modifier.size(44.dp)
                    )
                }

                // Green badge showing selected quantity (ONLY when item is in the cart)
                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = mandiColors.clearText,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .testTag("customer_qty_badge_${item.id}")
                    ) {
                        Text(
                            text = "${Formatters.formatQuantity(selectedQuantity)} $displayUnit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Clean Item Name + Unit only (NO inline + Add button, NO price)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    minLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CustomerOrderStatusCard(
    bundle: OnlineOrderWithItems,
    onViewBill: () -> Unit
) {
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

            if (status == OnlineOrderStatus.BILLED) {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = onViewBill,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mandiColors.clearText,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("customer_view_bill_${bundle.order.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Bill Dekhein",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
