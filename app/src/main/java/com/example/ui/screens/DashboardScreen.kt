package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CustomerDto
import com.example.ui.CustomerFilter
import com.example.ui.MandiUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DueBadge
import com.example.ui.components.SummaryMetricTile
import com.example.ui.theme.LocalMandiColors
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    uiState: MandiUiState,
    onlineOrderEnabled: Boolean,
    isTogglingOnlineOrder: Boolean,
    newOrdersCount: Int,
    onToggleOnlineOrder: (Boolean) -> Unit,
    onOpenOnlineOrders: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CustomerFilter) -> Unit,
    onRefresh: () -> Unit,
    onAddCustomerClick: () -> Unit,
    onCustomerClick: (CustomerDto) -> Unit,
    onQuickBillClick: (CustomerDto) -> Unit
) {
    val mandiColors = LocalMandiColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp
            val customers = uiState.filteredCustomers

            if (isWide) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(2) }) {
                        DashboardHeaderBlock(
                            uiState = uiState,
                            onlineOrderEnabled = onlineOrderEnabled,
                            isTogglingOnlineOrder = isTogglingOnlineOrder,
                            newOrdersCount = newOrdersCount,
                            onToggleOnlineOrder = onToggleOnlineOrder,
                            onOpenOnlineOrders = onOpenOnlineOrders,
                            onSearchChange = onSearchChange,
                            onFilterChange = onFilterChange,
                            onRefresh = onRefresh
                        )
                    }
                    if (customers.isEmpty() && !uiState.isLoadingData) {
                        item(span = { GridItemSpan(2) }) {
                            EmptyCustomersCard(
                                hasSearchFilter = uiState.searchQuery.isNotBlank() || uiState.customerFilter != CustomerFilter.ALL,
                                onAddCustomerClick = onAddCustomerClick
                            )
                        }
                    } else {
                        items(customers, key = { it.id }) { customer ->
                            CustomerMandiCard(
                                customer = customer,
                                onClick = { onCustomerClick(customer) },
                                onQuickBillClick = { onQuickBillClick(customer) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "header") {
                        DashboardHeaderBlock(
                            uiState = uiState,
                            onlineOrderEnabled = onlineOrderEnabled,
                            isTogglingOnlineOrder = isTogglingOnlineOrder,
                            newOrdersCount = newOrdersCount,
                            onToggleOnlineOrder = onToggleOnlineOrder,
                            onOpenOnlineOrders = onOpenOnlineOrders,
                            onSearchChange = onSearchChange,
                            onFilterChange = onFilterChange,
                            onRefresh = onRefresh
                        )
                    }
                    if (customers.isEmpty() && !uiState.isLoadingData) {
                        item(key = "empty") {
                            EmptyCustomersCard(
                                hasSearchFilter = uiState.searchQuery.isNotBlank() || uiState.customerFilter != CustomerFilter.ALL,
                                onAddCustomerClick = onAddCustomerClick
                            )
                        }
                    } else {
                        items(customers, key = { it.id }) { customer ->
                            CustomerMandiCard(
                                customer = customer,
                                onClick = { onCustomerClick(customer) },
                                onQuickBillClick = { onQuickBillClick(customer) }
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAddCustomerClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Add Customer") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_customer_fab")
        )
    }
}

@Composable
private fun DashboardHeaderBlock(
    uiState: MandiUiState,
    onlineOrderEnabled: Boolean,
    isTogglingOnlineOrder: Boolean,
    newOrdersCount: Int,
    onToggleOnlineOrder: (Boolean) -> Unit,
    onOpenOnlineOrders: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CustomerFilter) -> Unit,
    onRefresh: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Brand Greeting + Sync Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MandiKhata",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${uiState.session?.fullName?.ifBlank { "Wholesaler" } ?: "Wholesaler"} • ${Formatters.formatIsoDateToDisplay(Formatters.todayIsoDate())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_dashboard_button")
            ) {
                if (uiState.isLoadingData) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sync Supabase data",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (uiState.isLoadingData) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
            )
        }

        // Master Online Order ON/OFF Toggle Card
        OnlineOrderMasterToggleCard(
            enabled = onlineOrderEnabled,
            isUpdating = isTogglingOnlineOrder,
            newOrdersCount = newOrdersCount,
            onToggle = onToggleOnlineOrder,
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenOnlineOrders)
        )

        // Top Summary Bar: Total Market Due, Aaj ki Sale, Aaj ki Vasooli
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricTile(
                title = "Market Due",
                subtitle = "Aaj tak baki",
                amount = uiState.totalMarketDue,
                icon = Icons.Rounded.AccountBalanceWallet,
                containerColor = mandiColors.dueContainer,
                contentColor = mandiColors.dueText,
                modifier = Modifier
                    .weight(1f)
                    .testTag("summary_market_due")
            )
            SummaryMetricTile(
                title = "Aaj Sale",
                subtitle = "Today's bills",
                amount = uiState.todaySaleTotal,
                icon = Icons.Rounded.TrendingUp,
                containerColor = mandiColors.saleContainer,
                contentColor = mandiColors.saleText,
                modifier = Modifier
                    .weight(1f)
                    .testTag("summary_today_sale")
            )
            SummaryMetricTile(
                title = "Vasooli",
                subtitle = "Aaj jama",
                amount = uiState.todayVasooliTotal,
                icon = Icons.Rounded.Payments,
                containerColor = mandiColors.clearContainer,
                contentColor = mandiColors.clearText,
                modifier = Modifier
                    .weight(1f)
                    .testTag("summary_today_vasooli")
            )
        }

        // Quick Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search Hotel, Canteen, or Phone…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("customer_search_input")
        )

        // Filter Chips + Section Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = uiState.customerFilter == CustomerFilter.ALL,
                onClick = { onFilterChange(CustomerFilter.ALL) },
                label = { Text("All (${uiState.customers.size})") }
            )
            val dueCount = uiState.customers.count { it.totalDue > 0.01 }
            FilterChip(
                selected = uiState.customerFilter == CustomerFilter.DUE_ONLY,
                onClick = { onFilterChange(CustomerFilter.DUE_ONLY) },
                label = { Text("Baki ($dueCount)") }
            )
            FilterChip(
                selected = uiState.customerFilter == CustomerFilter.CLEARED,
                onClick = { onFilterChange(CustomerFilter.CLEARED) },
                label = { Text("Clear") }
            )
        }
    }
}

@Composable
private fun CustomerMandiCard(
    customer: CustomerDto,
    onClick: () -> Unit,
    onQuickBillClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMandiColors.current.subtleBorder),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("customer_card_${customer.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CustomerAvatar(
                name = customer.name,
                photoUrl = customer.photoUrl,
                size = 56.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = customer.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(Formatters.formatDisplayPhone(customer.phone))
                        if (customer.address.isNotBlank()) {
                            append(" • ${customer.address}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                DueBadge(amount = customer.totalDue)
            }

            Button(
                onClick = onQuickBillClick,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("quick_bill_button_${customer.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = "Create bill for ${customer.name}",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Bill",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun EmptyCustomersCard(
    hasSearchFilter: Boolean,
    onAddCustomerClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalMandiColors.current.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_customers_1797332682033),
                contentDescription = "Add your first restaurant or customer",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = if (hasSearchFilter) "No matching restaurants found" else "Apna Pehla Restaurant / Grahak Jodein",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasSearchFilter) {
                    "Try a different name or clear the filter above."
                } else {
                    "Add hotels, canteens, or retail shops with their WhatsApp number and opening baki to start 1-tap billing."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!hasSearchFilter) {
                Button(
                    onClick = onAddCustomerClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_add_customer_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add First Customer")
                }
            }
        }
    }
}
