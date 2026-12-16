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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerDto
import com.example.data.model.SabjiItemDto
import com.example.data.model.SabjiUnit
import com.example.data.model.SupabaseSession
import com.example.data.model.TransactionDto
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.SupabaseSetupSheet
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountMedium
import com.example.util.Formatters

@Composable
fun SabjiRatesScreen(
    sabjiItems: List<SabjiItemDto>,
    isSaving: Boolean,
    onAddSabji: (name: String, rate: Double, unit: String) -> Unit,
    onUpdateRate: (item: SabjiItemDto, newRate: Double, newUnit: String) -> Unit,
    onToggleActive: (SabjiItemDto) -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<SabjiItemDto?>(null) }

    val filtered = remember(sabjiItems, search) {
        val q = search.trim().lowercase()
        sabjiItems.filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = "Aaj ka Sabji Bhav",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Master Sabji List — Update morning wholesale rates for 1-tap billing",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search Aloo, Tamatar, Gobhi…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(filtered, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { editingItem = item }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (item.isActive) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${Formatters.formatRupees(item.defaultRate)} / ${item.unit}",
                                style = MonoAmountMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { editingItem = item }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit ${item.name} rate",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = item.isActive,
                            onCheckedChange = { onToggleActive(item) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_sabji_item_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add new sabji item")
        }
    }

    if (showAddDialog) {
        SabjiItemDialog(
            title = "Add Sabji to Master List",
            initialName = "",
            initialRate = "",
            initialUnit = SabjiUnit.KG.label,
            isNameEditable = true,
            isSaving = isSaving,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, rate, unit ->
                onAddSabji(name, rate, unit)
                showAddDialog = false
            }
        )
    }

    editingItem?.let { item ->
        SabjiItemDialog(
            title = "Update Rate • ${item.name}",
            initialName = item.name,
            initialRate = Formatters.formatQuantity(item.defaultRate),
            initialUnit = item.unit,
            isNameEditable = false,
            isSaving = isSaving,
            onDismiss = { editingItem = null },
            onConfirm = { _, rate, unit ->
                onUpdateRate(item, rate, unit)
                editingItem = null
            }
        )
    }
}

@Composable
private fun SabjiItemDialog(
    title: String,
    initialName: String,
    initialRate: String,
    initialUnit: String,
    isNameEditable: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, rate: Double, unit: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var rateText by remember { mutableStateOf(initialRate) }
    var unit by remember { mutableStateOf(initialUnit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isNameEditable) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Sabji Name") },
                        placeholder = { Text("e.g., Peas (Matar)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { input ->
                        val clean = input.filter { it.isDigit() || it == '.' }
                        if (clean.count { it == '.' } <= 1) rateText = clean
                    },
                    label = { Text("Default Rate (₹)") },
                    prefix = { Text("₹ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SabjiUnit.entries) { u ->
                        FilterChip(
                            selected = unit.equals(u.label, ignoreCase = true),
                            onClick = { unit = u.label },
                            label = { Text(u.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.toDoubleOrNull() ?: 0.0
                    onConfirm(name.trim(), rate, unit)
                },
                enabled = name.isNotBlank() && !isSaving
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun VasooliLedgerScreen(
    session: SupabaseSession?,
    customers: List<CustomerDto>,
    transactions: List<TransactionDto>,
    onCustomerClick: (CustomerDto) -> Unit,
    onSignOut: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    var showSetupSheet by remember { mutableStateOf(false) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, PAYMENT, BILL

    val customerMap = remember(customers) { customers.associateBy { it.id } }
    val filteredTx = remember(transactions, filterMode) {
        when (filterMode) {
            "PAYMENT" -> transactions.filter { it.type.equals("PAYMENT", ignoreCase = true) }
            "BILL" -> transactions.filter { it.type.equals("BILL", ignoreCase = true) }
            else -> transactions
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Vasooli & Account",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                // Wholesaler Google Profile Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CustomerAvatar(
                                name = session?.fullName ?: "Wholesaler",
                                photoUrl = session?.avatarUrl,
                                size = 50.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session?.fullName?.ifBlank { "Mandi Wholesaler" } ?: "Mandi Wholesaler",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = session?.email.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSetupSheet = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Supabase SQL")
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }

                // Filter chips for global ledger
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("All Entries") }
                    )
                    FilterChip(
                        selected = filterMode == "PAYMENT",
                        onClick = { filterMode = "PAYMENT" },
                        label = { Text("Vasooli (Paid)") }
                    )
                    FilterChip(
                        selected = filterMode == "BILL",
                        onClick = { filterMode = "BILL" },
                        label = { Text("Supply Bills") }
                    )
                }
            }
        }

        if (filteredTx.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No transactions recorded yet. Bills and Vasooli payments appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredTx, key = { it.id }) { tx ->
                val customer = customerMap[tx.customerId]
                val isPayment = tx.type.equals("PAYMENT", ignoreCase = true)
                val bg = if (isPayment) mandiColors.clearContainer else mandiColors.saleContainer
                val fg = if (isPayment) mandiColors.clearText else mandiColors.saleText

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, mandiColors.subtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = customer != null) {
                            customer?.let(onCustomerClick)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPayment) Icons.Rounded.Payments else Icons.Rounded.ReceiptLong,
                                contentDescription = tx.type,
                                tint = fg,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = customer?.name ?: "Restaurant",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isPayment) "Vasooli • ${tx.paymentMode}" else tx.notes.ifBlank { "Sabji Supply Bill" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatTimestampShort(tx.transactionDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = (if (isPayment) "+" else "") + Formatters.formatRupees(tx.amount),
                            style = MonoAmountMedium,
                            color = fg
                        )
                    }
                }
            }
        }
    }

    if (showSetupSheet) {
        SupabaseSetupSheet(onDismiss = { showSetupSheet = false })
    }
}
