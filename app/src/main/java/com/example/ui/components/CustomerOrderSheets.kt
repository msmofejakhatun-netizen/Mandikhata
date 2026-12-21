package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CustomerCatalogItemDto
import com.example.data.model.SabjiUnit
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters
import kotlinx.coroutines.delay

/**
 * Clean ZERO-PRICE quantity & unit selection popup for Customer ordering.
 * Strictly NEVER shows any rate, ₹ symbol, price, or amount.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerQuantitySheet(
    item: CustomerCatalogItemDto,
    existingQty: Double,
    initialUnit: String,
    onDismiss: () -> Unit,
    onSave: (quantity: Double, unit: String) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    val initialText = if (existingQty > 0.0) Formatters.formatQuantity(existingQty) else ""
    var qtyField by remember(item.id) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var selectedUnit by remember(item.id) {
        mutableStateOf(initialUnit.ifBlank { item.unit })
    }

    // Build ordered unit options ensuring the item's own unit is always selectable
    val unitOptions = remember(item.unit) {
        val base = listOf(
            SabjiUnit.KG.label,
            SabjiUnit.GRAM.label,
            SabjiUnit.CRATE.label,
            SabjiUnit.BORA.label,
            SabjiUnit.PIECE.label
        ) + SabjiUnit.entries.map { it.label }
        (listOf(item.unit.trim()).filter { it.isNotEmpty() } + base)
            .distinctBy { it.lowercase() }
    }

    val quickPresets = remember { listOf("0.5", "1", "2", "5", "10") }
    val parsedQty = qtyField.text.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    val isEditing = existingQty > 0.0
    val (fallbackBg, fallbackFg) = customerProducePalette(item.name)

    LaunchedEffect(Unit) {
        delay(180)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // Focus optional if sheet dismissed early
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("customer_qty_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Item header with photo + name (strictly NO price)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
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
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isEditing) "Order quantity update karein" else "Quantity & unit chunein",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Unit selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Unit Chunein",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(unitOptions, key = { it }) { u ->
                        FilterChip(
                            selected = selectedUnit.equals(u, ignoreCase = true),
                            onClick = { selectedUnit = u },
                            label = {
                                Text(
                                    text = u,
                                    fontWeight = if (selectedUnit.equals(u, ignoreCase = true)) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("customer_unit_chip_${u.lowercase()}")
                        )
                    }
                }
            }

            // Auto-focused numeric quantity input
            OutlinedTextField(
                value = qtyField,
                onValueChange = { incoming ->
                    val clean = incoming.text.filter { it.isDigit() || it == '.' }
                    if (clean.count { it == '.' } <= 1) {
                        val cursor = clean.length.coerceAtMost(incoming.selection.end.coerceAtLeast(0))
                        qtyField = TextFieldValue(clean, TextRange(cursor))
                    }
                },
                label = { Text("Quantity ($selectedUnit)") },
                placeholder = { Text("Jaise: 0.5, 2, 5") },
                suffix = {
                    Text(
                        text = selectedUnit,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (parsedQty > 0.0) {
                            onSave(parsedQty, selectedUnit)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("customer_qty_input")
            )

            // Quick preset buttons: 0.5, 1, 2, 5, 10
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPresets.forEach { preset ->
                    val isSelectedPreset = qtyField.text.trim() == preset
                    Surface(
                        onClick = {
                            qtyField = TextFieldValue(preset, TextRange(preset.length))
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelectedPreset) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = if (isSelectedPreset) 1.5.dp else 1.dp,
                            color = if (isSelectedPreset) MaterialTheme.colorScheme.primary else mandiColors.subtleBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("customer_preset_$preset")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelectedPreset) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Action buttons: optional Remove + primary green Add/Update button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing) {
                    OutlinedButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, mandiColors.dueText.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = mandiColors.dueText),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("customer_remove_item_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove item",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Remove", fontWeight = FontWeight.SemiBold)
                    }
                }

                Button(
                    onClick = {
                        if (parsedQty > 0.0) {
                            onSave(parsedQty, selectedUnit)
                        }
                    },
                    enabled = parsedQty > 0.0,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mandiColors.clearText,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("customer_add_to_order_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEditing) "Update Qty" else "Add to Order",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

data class CustomerReviewOrderItem(
    val item: CustomerCatalogItemDto,
    val quantity: Double,
    val unit: String
)

/**
 * Clean "Confirm Your Order" review sheet shown before submitting to Supabase.
 * Strictly ZERO prices/rates/totals shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerOrderReviewSheet(
    selectedItems: List<CustomerReviewOrderItem>,
    orderNotes: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onNotesChange: (String) -> Unit,
    onEditItem: (CustomerCatalogItemDto) -> Unit,
    onDeleteItem: (itemId: String) -> Unit,
    onConfirmSend: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("customer_order_review_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        text = "Confirm Your Order",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${selectedItems.size} ${if (selectedItems.size == 1) "item" else "items"} selected • Check karke confirm karein",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = mandiColors.subtleBorder)

            if (selectedItems.isEmpty()) {
                Text(
                    text = "Aapka order khaali hai. Pehle sabji add karein.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(selectedItems, key = { it.item.id }) { entry ->
                        val (fallbackBg, fallbackFg) = customerProducePalette(entry.item.name)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, mandiColors.subtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(fallbackBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!entry.item.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(entry.item.imageUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = entry.item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Eco,
                                            contentDescription = null,
                                            tint = fallbackFg,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = mandiColors.clearContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${Formatters.formatQuantity(entry.quantity)} ${entry.unit}",
                                            style = MonoAmountSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = mandiColors.clearText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onEditItem(entry.item) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.testTag("review_edit_${entry.item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${entry.item.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteItem(entry.item.id) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.testTag("review_delete_${entry.item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${entry.item.name}",
                                        tint = mandiColors.dueText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Order Note box
            OutlinedTextField(
                value = orderNotes,
                onValueChange = onNotesChange,
                enabled = !isSubmitting,
                singleLine = false,
                maxLines = 2,
                label = { Text("Order Note (Optional)") },
                placeholder = { Text("Taaza tamatar bhejna") },
                leadingIcon = { Icon(Icons.Rounded.StickyNote2, contentDescription = null) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_review_note_input")
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = mandiColors.dueContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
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
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.dueText
                        )
                    }
                }
            }

            Button(
                onClick = onConfirmSend,
                enabled = selectedItems.isNotEmpty() && !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = mandiColors.clearText,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("customer_confirm_send_order_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Order bhej rahe hain…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Confirm & Send Order",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Celebratory confirmation dialog displayed immediately after a customer order is submitted.
 */
@Composable
fun CustomerOrderConfirmedDialog(
    onViewMyOrders: () -> Unit,
    onNewOrder: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    AlertDialog(
        onDismissRequest = onNewOrder,
        icon = {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = mandiColors.clearContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Order confirmed",
                    tint = mandiColors.clearText,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(44.dp)
                )
            }
        },
        title = {
            Text(
                text = "Order Confirmed! 🎉",
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Aapka order bhej diya gaya hai! Confirmation ka wait karein.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onViewMyOrders,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mandiColors.clearText,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("order_confirmed_view_orders_button")
                ) {
                    Text("My Orders Dekhein", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onNewOrder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("order_confirmed_new_order_button")
                ) {
                    Text("Naya Order Karein", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}

fun customerProducePalette(name: String): Pair<Color, Color> {
    val palettes = listOf(
        Color(0xFFE8F5E9) to Color(0xFF2E7D32), // leafy green
        Color(0xFFFFF3E0) to Color(0xFFE65100), // carrot orange
        Color(0xFFFFEBEE) to Color(0xFFC62828), // tomato red
        Color(0xFFF3E5F5) to Color(0xFF6A1B9A), // brinjal purple
        Color(0xFFFFFDE7) to Color(0xFFF9A825), // lemon/ginger yellow
        Color(0xFFE0F2F1) to Color(0xFF00695C)  // cucumber teal
    )
    val idx = (name.trim().lowercase().hashCode() and 0x7fffffff) % palettes.size
    return palettes[idx]
}
