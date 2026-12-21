package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SabjiUnit
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountLarge
import com.example.util.Formatters
import kotlinx.coroutines.delay

private val QUICK_QTY_PRESETS = listOf(0.5, 1.0, 2.0, 5.0, 10.0)

private val POPUP_UNITS = listOf(
    SabjiUnit.KG,
    SabjiUnit.GRAM,
    SabjiUnit.CRATE,
    SabjiUnit.BORA,
    SabjiUnit.KATTA,
    SabjiUnit.PIECE
)

/**
 * Step 1 -> Popup sheet for entering Quantity, Unit, and Rate before adding an item to the bag.
 * Reused for grid item selection, custom new items, and editing rows inside Verify Bag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillItemEntrySheet(
    initialName: String,
    initialUnit: String,
    initialQtyText: String = "",
    initialRateText: String = "",
    isCustomItem: Boolean,
    isEditingExisting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, qty: Double, unit: String, rate: Double) -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val qtyFocusRequester = remember { FocusRequester() }
    val nameFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedUnit by remember(initialUnit) {
        mutableStateOf(initialUnit.ifBlank { SabjiUnit.KG.label })
    }
    var qtyText by remember(initialQtyText) { mutableStateOf(initialQtyText) }
    var rateText by remember(initialRateText) { mutableStateOf(initialRateText) }

    val availableUnits = remember(initialUnit) {
        val initialEnum = SabjiUnit.fromLabel(initialUnit)
        if (POPUP_UNITS.contains(initialEnum) || initialUnit.isBlank()) {
            POPUP_UNITS
        } else {
            POPUP_UNITS + initialEnum
        }
    }

    LaunchedEffect(Unit) {
        delay(220)
        runCatching {
            if (isCustomItem && name.isBlank()) {
                nameFocusRequester.requestFocus()
            } else {
                qtyFocusRequester.requestFocus()
            }
            keyboardController?.show()
        }
    }

    val qtyValue = qtyText.toDoubleOrNull() ?: 0.0
    val rateValue = rateText.toDoubleOrNull() ?: -1.0
    val lineTotal = if (qtyValue > 0.0 && rateValue >= 0.0) qtyValue * rateValue else 0.0
    val canSubmit = name.isNotBlank() && qtyValue > 0.0 && rateValue >= 0.0

    fun submit() {
        if (!canSubmit) return
        keyboardController?.hide()
        onConfirm(name.trim(), qtyValue, selectedUnit, rateValue)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isEditingExisting -> "Edit Bag Item"
                            isCustomItem -> "Add Custom Item"
                            else -> name
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCustomItem && !isEditingExisting) {
                        Text(
                            text = "Qty & Rate set karein, phir Bag mein jodein",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("item_popup_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close popup",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (isCustomItem || isEditingExisting) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Sabji / Item Name") },
                    placeholder = { Text("e.g., Desi Matar, Dhaniya") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(nameFocusRequester)
                        .testTag("popup_item_name_input")
                )
            }

            // Unit selector chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Unit",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableUnits.forEach { unit ->
                        val selected = selectedUnit.equals(unit.label, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedUnit = unit.label },
                            label = {
                                Text(
                                    text = unit.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("popup_unit_${unit.label.lowercase()}")
                        )
                    }
                }
            }

            // Qty Input + Quick 1-tap Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { input ->
                            val clean = input.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) qtyText = clean
                        },
                        label = { Text("Qty ($selectedUnit)") },
                        placeholder = { Text("1") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(qtyFocusRequester)
                            .testTag("popup_qty_input")
                    )

                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { input ->
                            val clean = input.filter { it.isDigit() || it == '.' }
                            if (clean.count { it == '.' } <= 1) rateText = clean
                        },
                        label = { Text("Rate / $selectedUnit") },
                        prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("popup_rate_input")
                    )
                }

                // 1-tap quick quantity buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_QTY_PRESETS.forEach { preset ->
                        val presetStr = Formatters.formatQuantity(preset)
                        val isActive = qtyText == presetStr
                        if (isActive) {
                            Button(
                                onClick = { qtyText = presetStr },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("popup_preset_$presetStr")
                            ) {
                                Text(text = presetStr, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { qtyText = presetStr },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("popup_preset_$presetStr")
                            ) {
                                Text(text = presetStr, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Live Line Total preview
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = mandiColors.clearContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Line Total",
                            style = MaterialTheme.typography.labelMedium,
                            color = mandiColors.clearText
                        )
                        Text(
                            text = if (qtyValue > 0.0 && rateValue >= 0.0) {
                                "${Formatters.formatQuantity(qtyValue)} $selectedUnit × ${Formatters.formatRupees(rateValue)}"
                            } else {
                                "Enter Qty & Rate"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.clearText.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = Formatters.formatRupees(lineTotal),
                        style = MonoAmountLarge,
                        color = mandiColors.clearText,
                        modifier = Modifier.testTag("popup_line_total_value")
                    )
                }
            }

            // Primary CTA
            Button(
                onClick = { submit() },
                enabled = canSubmit,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("popup_add_to_bag_button")
            ) {
                Icon(
                    imageVector = if (isEditingExisting) Icons.Rounded.Check else Icons.Rounded.ShoppingBag,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isEditingExisting) "Update Item" else "Add to Bag",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
