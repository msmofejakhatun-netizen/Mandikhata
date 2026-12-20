package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import com.example.data.model.CustomerDto
import com.example.data.model.DraftBillItem
import com.example.data.model.PaymentMode
import com.example.data.model.SabjiItemDto
import com.example.data.model.SabjiUnit
import com.example.data.model.SavedBillBundle
import com.example.ui.BillDraftUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DashedReceiptDivider
import com.example.ui.components.DueBadge
import com.example.ui.components.VoiceBillingBottomSheet
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountLarge
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BillGeneratorScreen(
    customers: List<CustomerDto>,
    sabjiItems: List<SabjiItemDto>,
    draftState: BillDraftUiState,
    onSelectCustomer: (CustomerDto) -> Unit,
    onAddCustomerClick: () -> Unit,
    onAddOrUpdateItem: (editingLocalId: String?, name: String, qty: Double, unit: String, rate: Double) -> Unit,
    onAddVoiceItems: (List<DraftBillItem>) -> Unit,
    onShowMessage: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onPaymentModeChange: (PaymentMode) -> Unit,
    onNotesChange: (String) -> Unit,
    onSaveBill: (onSaved: (SavedBillBundle) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var sabjiSearch by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var editingLocalId by remember { mutableStateOf<String?>(null) }
    var itemName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }
    var selectedUnit by remember { mutableStateOf(SabjiUnit.KG.label) }
    val qtyFocusRequester = remember { FocusRequester() }
    val addFormBringIntoView = remember { BringIntoViewRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showVoiceSheet = true
        } else {
            onShowMessage("Bol kar item jodne ke liye Microphone permission zaroori hai.")
        }
    }

    fun requestVoiceBilling() {
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            showVoiceSheet = true
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val activeSabjiChips = remember(sabjiItems, sabjiSearch) {
        val q = sabjiSearch.trim().lowercase()
        sabjiItems
            .filter { it.isActive }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    val previewLineTotal = remember(qtyText, rateText) {
        val q = qtyText.toDoubleOrNull() ?: 0.0
        val r = rateText.toDoubleOrNull() ?: 0.0
        if (q > 0.0 && r >= 0.0) q * r else 0.0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Turant Bill Banao",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Instant Wholesale Supply Bill • ${Formatters.formatIsoDateToDisplay(Formatters.todayIsoDate())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. Customer Selector + Auto-Fetched Previous Due Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, mandiColors.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCustomerPicker = true }
                    .testTag("bill_customer_selector")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val customer = draftState.selectedCustomer
                        if (customer != null) {
                            CustomerAvatar(name = customer.name, photoUrl = customer.photoUrl, size = 46.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = Formatters.formatDisplayPhone(customer.phone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Select Restaurant / Customer",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Tap to choose customer and auto-fetch Kal ka Baki",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose customer",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (draftState.selectedCustomer != null) {
                        val hasDue = draftState.previousDue > 0.01
                        Surface(
                            color = if (hasDue) mandiColors.dueContainer else mandiColors.clearContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Kal ka Baki (Previous Due)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (hasDue) mandiColors.dueText else mandiColors.clearText
                                    )
                                    if (draftState.isFetchingDue) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                                Text(
                                    text = Formatters.formatRupees(draftState.previousDue),
                                    style = MonoAmountMedium,
                                    color = if (hasDue) mandiColors.dueText else mandiColors.clearText,
                                    modifier = Modifier.testTag("bill_previous_due_value")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick Sabji Item Adder
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, mandiColors.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingLocalId != null) "Edit Sabji Item" else "Quick Sabji Adder",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (editingLocalId != null) {
                            TextButton(onClick = {
                                editingLocalId = null
                                itemName = ""
                                qtyText = ""
                                rateText = ""
                            }) {
                                Text("Cancel Edit")
                            }
                        }
                    }

                    // 1. Neat & Clean Single-Line Search Bar + Green Mic Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isSearchFocused) 1.5.dp else 1.dp,
                                color = if (isSearchFocused) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 14.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (isSearchFocused) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (sabjiSearch.isEmpty()) {
                                        Text(
                                            text = "Sabji search karein...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = sabjiSearch,
                                        onValueChange = { sabjiSearch = it },
                                        singleLine = true,
                                        maxLines = 1,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Words,
                                            imeAction = ImeAction.Search
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onSearch = { keyboardController?.hide() }
                                        ),
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { isSearchFocused = it.isFocused }
                                            .testTag("sabji_chip_search_input")
                                    )
                                }
                                if (sabjiSearch.isNotEmpty()) {
                                    IconButton(
                                        onClick = { sabjiSearch = "" },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("sabji_chip_search_clear")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { requestVoiceBilling() }
                                .testTag("voice_mic_inline_icon")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Bol Kar Item Jodein",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // 2. Larger, Easy-to-Find 2-Column Scrollable Vegetable Cards
                    if (activeSabjiChips.isNotEmpty()) {
                        val chipRows = remember(activeSabjiChips) { activeSabjiChips.chunked(2) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                chipRows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { sabji ->
                                            val isSelected = itemName.equals(sabji.name, ignoreCase = true)
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                                },
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .heightIn(min = 56.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        editingLocalId = null
                                                        itemName = sabji.name
                                                        selectedUnit = sabji.unit
                                                        rateText = Formatters.formatQuantity(sabji.defaultRate)
                                                        qtyFocusRequester.requestFocus()
                                                        keyboardController?.show()
                                                        coroutineScope.launch {
                                                            addFormBringIntoView.bringIntoView()
                                                        }
                                                    }
                                                    .testTag("sabji_chip_${sabji.id}")
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = sabji.name,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            lineHeight = 18.sp
                                                        ),
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.onPrimaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                        maxLines = 2
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Surface(
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                        } else {
                                                            mandiColors.clearContainer.copy(alpha = 0.78f)
                                                        },
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "${Formatters.formatRupees(sabji.defaultRate)} / ${sabji.unit}",
                                                            style = MonoAmountSmall,
                                                            color = mandiColors.clearText,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (rowItems.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    } else if (sabjiSearch.isNotBlank()) {
                        Text(
                            text = "No matching sabji — type custom name below or tap Mic",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = itemName,
                        onValueChange = { itemName = it },
                        label = { Text("Sabji / Item Name") },
                        placeholder = { Text("Tap card above or type custom item") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bill_item_name_input")
                    )

                    // Unit selector row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SabjiUnit.entries) { unit ->
                            FilterChip(
                                selected = selectedUnit.equals(unit.label, ignoreCase = true),
                                onClick = { selectedUnit = unit.label },
                                label = { Text(unit.label) }
                            )
                        }
                    }

                    // Quantity (decimals supported!) + Rate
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
                            placeholder = { Text("1.5") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(qtyFocusRequester)
                                .testTag("bill_item_qty_input")
                        )
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { input ->
                                val clean = input.filter { it.isDigit() || it == '.' }
                                if (clean.count { it == '.' } <= 1) rateText = clean
                            },
                            label = { Text("Rate / $selectedUnit") },
                            prefix = { Text("₹") },
                            placeholder = { Text("25") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bill_item_rate_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(addFormBringIntoView),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Line Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupees(previewLineTotal),
                                style = MonoAmountMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val canAdd = itemName.isNotBlank() &&
                            (qtyText.toDoubleOrNull() ?: 0.0) > 0.0 &&
                            (rateText.toDoubleOrNull() ?: -1.0) >= 0.0

                        Button(
                            onClick = {
                                val qty = qtyText.toDoubleOrNull() ?: return@Button
                                val rate = rateText.toDoubleOrNull() ?: return@Button
                                onAddOrUpdateItem(editingLocalId, itemName, qty, selectedUnit, rate)
                                editingLocalId = null
                                itemName = ""
                                qtyText = ""
                                rateText = ""
                            },
                            enabled = canAdd,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bill_add_item_button")
                        ) {
                            Icon(
                                imageVector = if (editingLocalId != null) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (editingLocalId != null) "Update Item" else "Add to Bill")
                        }
                    }
                }
            }

            // 3. Added Order Line Items
            if (draftState.draftItems.isNotEmpty()) {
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
                            text = "Aaj ka Order (${draftState.draftItems.size} items)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        draftState.draftItems.forEachIndexed { idx, line ->
                            DraftBillItemRow(
                                index = idx + 1,
                                item = line,
                                onEdit = {
                                    editingLocalId = line.localId
                                    itemName = line.itemName
                                    qtyText = Formatters.formatQuantity(line.quantity)
                                    rateText = Formatters.formatQuantity(line.rate)
                                    selectedUnit = line.unit
                                },
                                onDelete = { onRemoveItem(line.localId) }
                            )
                            if (idx < draftState.draftItems.lastIndex) {
                                DashedReceiptDivider(color = mandiColors.subtleBorder)
                            }
                        }
                    }
                }
            }

            // 4. Live Bill Calculation Box (Paper Ledger Receipt Style)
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
                        color = MaterialTheme.colorScheme.primary
                    )

                    CalcRow("Aaj ka Bill (Today's Items)", Formatters.formatRupees(draftState.todayTotal))
                    CalcRow("Kal ka Due (Previous Balance)", Formatters.formatRupees(draftState.previousDue))
                    DashedReceiptDivider()
                    CalcRow(
                        label = "Total Hisab (Grand Total)",
                        value = Formatters.formatRupees(draftState.grandTotal),
                        bold = true
                    )

                    // Optional Aaj Jama Hua (Paid Today) + Payment Mode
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
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("Full")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draftState.paymentMode == mode,
                                onClick = { onPaymentModeChange(mode) },
                                label = { Text(mode.shortLabel) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draftState.notes,
                        onValueChange = onNotesChange,
                        label = { Text("Bill Note (Optional)") },
                        placeholder = { Text("e.g., Morning crate delivery") },
                        singleLine = true,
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

            // 5. Save & Share on WhatsApp CTA
            val canSave = draftState.selectedCustomer != null &&
                draftState.draftItems.isNotEmpty() &&
                !draftState.isSubmitting

            Button(
                onClick = {
                    onSaveBill { saved ->
                        val msg = Formatters.buildHinglishWhatsAppBill(
                            customer = saved.customer,
                            bill = saved.bill,
                            items = saved.items,
                            paymentMode = saved.paymentMode
                        )
                        Formatters.shareOnWhatsAppOrChooser(context, saved.customer.phone, msg)
                    }
                },
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = mandiColors.whatsappBg,
                    contentColor = mandiColors.whatsappOnBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_share_whatsapp_button")
            ) {
                if (draftState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = mandiColors.whatsappOnBg
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving Bill to Supabase…")
                } else {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Save & Share on WhatsApp",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            OutlinedButton(
                onClick = { onSaveBill { } },
                enabled = canSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_bill_only_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Bill Only")
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showCustomerPicker) {
        CustomerPickerSheet(
            customers = customers,
            onDismiss = { showCustomerPicker = false },
            onSelect = {
                onSelectCustomer(it)
                showCustomerPicker = false
            },
            onAddNew = {
                showCustomerPicker = false
                onAddCustomerClick()
            }
        )
    }

    if (showVoiceSheet) {
        VoiceBillingBottomSheet(
            masterItems = sabjiItems,
            onDismiss = { showVoiceSheet = false },
            onItemsRecognized = { parsedItems ->
                showVoiceSheet = false
                onAddVoiceItems(parsedItems)
            }
        )
    }
}

@Composable
private fun DraftBillItemRow(
    index: Int,
    item: DraftBillItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val needsRate = item.needsRateReview || item.rate <= 0.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (needsRate) mandiColors.saleContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surface,
        border = if (needsRate) BorderStroke(1.dp, mandiColors.saleText.copy(alpha = 0.4f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onEdit)
            .testTag("draft_bill_item_${item.localId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (needsRate) 10.dp else 2.dp, vertical = 6.dp),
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
                            text = "${Formatters.formatQuantity(item.quantity)} ${item.unit} • Rate ₹0 (Tap to enter rate)",
                            style = MonoAmountSmall,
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
                color = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${item.itemName}",
                    tint = if (needsRate) mandiColors.saleText else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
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

@Composable
private fun CalcRow(label: String, value: String, bold: Boolean = false) {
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
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickerSheet(
    customers: List<CustomerDto>,
    onDismiss: () -> Unit,
    onSelect: (CustomerDto) -> Unit,
    onAddNew: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        val q = query.trim().lowercase()
        customers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) || it.phone.contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Customer", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onAddNew) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search restaurant or phone…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { customer ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(customer) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CustomerAvatar(name = customer.name, photoUrl = customer.photoUrl, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(customer.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    Formatters.formatDisplayPhone(customer.phone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DueBadge(amount = customer.totalDue)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
