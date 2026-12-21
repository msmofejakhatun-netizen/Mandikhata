package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.CustomerDto
import com.example.data.model.DraftBillItem
import com.example.data.model.PaymentMode
import com.example.data.model.SabjiItemDto
import com.example.data.model.SabjiUnit
import com.example.data.model.SavedBillBundle
import com.example.ui.BillDraftUiState
import com.example.ui.components.BillItemEntrySheet
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.DueBadge
import com.example.ui.components.VerifyBagSheet
import com.example.ui.components.VoiceBillingBottomSheet
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountMedium
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters
import kotlin.math.min
import kotlin.math.roundToInt

private data class ItemPopupState(
    val editingLocalId: String? = null,
    val name: String = "",
    val unit: String = SabjiUnit.KG.label,
    val qtyText: String = "",
    val rateText: String = "",
    val isCustomItem: Boolean = false,
    val launchCenter: Offset? = null
)

private data class FlyingCartParticle(
    val id: Int,
    val label: String,
    val startInRoot: Offset,
    val endInRoot: Offset
)

@OptIn(ExperimentalMaterial3Api::class)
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
    onConsumeOpenVerifyBag: () -> Unit = {},
    onSaveBill: (onSaved: (SavedBillBundle) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val mandiColors = LocalMandiColors.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var showCustomerPicker by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showVerifyBagSheet by remember { mutableStateOf(false) }
    var activePopup by remember { mutableStateOf<ItemPopupState?>(null) }

    var sabjiSearch by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }

    // Coordinates for flying animation from tapped vegetable card -> cart bag icon
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val itemCardCenters = remember { mutableStateMapOf<String, Offset>() }
    var bagIconCenterInRoot by remember { mutableStateOf<Offset?>(null) }

    var particleCounter by remember { mutableIntStateOf(0) }
    var activeParticle by remember { mutableStateOf<FlyingCartParticle?>(null) }
    var bagBounceTrigger by remember { mutableIntStateOf(0) }
    val bagScale = remember { Animatable(1f) }
    val flightProgress = remember { Animatable(0f) }

    // Auto-open Verify Bag / Checkout when coming directly from an Accepted Online Order
    LaunchedEffect(draftState.openVerifyBagImmediately) {
        if (draftState.openVerifyBagImmediately && draftState.draftItems.isNotEmpty()) {
            showVerifyBagSheet = true
            onConsumeOpenVerifyBag()
        } else if (draftState.openVerifyBagImmediately) {
            onConsumeOpenVerifyBag()
        }
    }

    // Trigger spring bounce on the Bag icon when an item finishes flying in or count increases
    var previousItemCount by remember { mutableIntStateOf(draftState.draftItems.size) }
    LaunchedEffect(draftState.draftItems.size) {
        if (draftState.draftItems.size > previousItemCount && activeParticle == null) {
            bagBounceTrigger++
        }
        if (draftState.draftItems.isEmpty() && showVerifyBagSheet) {
            showVerifyBagSheet = false
        }
        previousItemCount = draftState.draftItems.size
    }

    LaunchedEffect(bagBounceTrigger) {
        if (bagBounceTrigger == 0) return@LaunchedEffect
        bagScale.snapTo(1f)
        bagScale.animateTo(
            targetValue = 1.28f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh
            )
        )
        bagScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    LaunchedEffect(activeParticle?.id) {
        val current = activeParticle ?: return@LaunchedEffect
        flightProgress.snapTo(0f)
        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
        )
        if (activeParticle?.id == current.id) {
            activeParticle = null
            bagBounceTrigger++
        }
    }

    fun launchFlyingIndicator(label: String, startInRoot: Offset?) {
        val fallbackStart = Offset(
            x = rootOriginInWindow.x + rootSize.width * 0.5f,
            y = rootOriginInWindow.y + rootSize.height * 0.35f
        )
        val fallbackEnd = with(density) {
            Offset(
                x = rootOriginInWindow.x + 56.dp.toPx(),
                y = rootOriginInWindow.y + rootSize.height - 46.dp.toPx()
            )
        }
        particleCounter++
        activeParticle = FlyingCartParticle(
            id = particleCounter,
            label = label,
            startInRoot = startInRoot ?: fallbackStart,
            endInRoot = bagIconCenterInRoot ?: fallbackEnd
        )
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showVoiceSheet = true
        else onShowMessage("Bol kar item jodne ke liye Microphone permission zaroori hai.")
    }

    fun requestVoiceBilling() {
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) showVoiceSheet = true
        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val activeSabjiItems = remember(sabjiItems, sabjiSearch) {
        val q = sabjiSearch.trim().lowercase()
        sabjiItems
            .filter { it.isActive }
            .filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }

    val bagCountByName = remember(draftState.draftItems) {
        draftState.draftItems
            .groupBy { it.itemName.trim().lowercase() }
            .mapValues { (_, list) -> list.size }
    }

    val hasRateWarningInBag = remember(draftState.draftItems) {
        draftState.draftItems.any { it.needsRateReview || it.rate <= 0.0 }
    }

    val hasBagItems = draftState.draftItems.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { rootOriginInWindow = it.positionInRoot() }
            .onSizeChanged { rootSize = it }
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp)
                .padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Customer Selector Bar (Name + Kal ka Baki)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, mandiColors.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showCustomerPicker = true }
                    .testTag("bill_customer_selector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val customer = draftState.selectedCustomer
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
                                text = "Tap to change customer",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        val hasDue = draftState.previousDue > 0.01
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (hasDue) mandiColors.dueContainer else mandiColors.clearContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (draftState.isFetchingDue) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(11.dp),
                                        strokeWidth = 1.6.dp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Kal ka Baki",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = (if (hasDue) mandiColors.dueText else mandiColors.clearText).copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = Formatters.formatRupees(draftState.previousDue),
                                        style = MonoAmountSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasDue) mandiColors.dueText else mandiColors.clearText,
                                        modifier = Modifier.testTag("bill_previous_due_value")
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Select Customer",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Auto-fetches Kal ka Baki",
                                style = MaterialTheme.typography.labelSmall,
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
            }

            // 2. Clean Single-Line Search Bar + Mic Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSearchFocused) 1.5.dp else 1.dp,
                        color = if (isSearchFocused) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            mandiColors.subtleBorder
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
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
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { requestVoiceBilling() }
                        .testTag("voice_mic_inline_icon")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Bol Kar Item Jodein",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            // 3. Full Clean 2-Column Vegetable Item Grid
            if (activeSabjiItems.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        top = 2.dp,
                        bottom = if (hasBagItems) 156.dp else 92.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(activeSabjiItems, key = { it.id }) { sabji ->
                        val countInBag = bagCountByName[sabji.name.trim().lowercase()] ?: 0
                        SabjiGridCard(
                            sabji = sabji,
                            countInBag = countInBag,
                            onPositioned = { center -> itemCardCenters[sabji.id] = center },
                            onClick = {
                                keyboardController?.hide()
                                activePopup = ItemPopupState(
                                    name = sabji.name,
                                    unit = sabji.unit,
                                    qtyText = "",
                                    rateText = Formatters.formatQuantity(sabji.defaultRate),
                                    isCustomItem = false,
                                    launchCenter = itemCardCenters[sabji.id]
                                )
                            }
                        )
                    }
                }
            } else {
                // Clean Empty State
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = if (sabjiSearch.isNotBlank()) "Koi sabji nahi mili" else "Abhi koi sabji item nahi hai",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Custom Item add karein ya Mic button se bol kar bill banayein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                activePopup = ItemPopupState(
                                    name = sabjiSearch.trim(),
                                    unit = SabjiUnit.KG.label,
                                    isCustomItem = true
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("empty_state_add_custom_item")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Custom Item")
                        }
                    }
                }
            }
        }

        // Small Floating "+ Custom Item" Button (floats cleanly above Cart Bar)
        Surface(
            onClick = {
                keyboardController?.hide()
                activePopup = ItemPopupState(
                    name = "",
                    unit = SabjiUnit.KG.label,
                    isCustomItem = true
                )
            },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shadowElevation = 5.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = if (hasBagItems) 90.dp else 16.dp
                )
                .height(48.dp)
                .testTag("floating_custom_item_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Custom Item",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 4. Sticky Floating Cart Bag Bar above Bottom Navigation
        AnimatedVisibility(
            visible = hasBagItems,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .testTag("floating_cart_bag_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { showVerifyBagSheet = true }
                        .padding(start = 12.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Animated Bag Icon + Count Badge
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    bagIconCenterInRoot = Offset(
                                        x = pos.x + coords.size.width / 2f,
                                        y = pos.y + coords.size.height / 2f
                                    )
                                }
                                .graphicsLayer {
                                    scaleX = bagScale.value
                                    scaleY = bagScale.value
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingBag,
                                        contentDescription = "Shopping bag",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (hasRateWarningInBag) mandiColors.saleContainer else MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-3).dp)
                            ) {
                                AnimatedContent(
                                    targetState = draftState.draftItems.size,
                                    transitionSpec = {
                                        (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn())
                                            .togetherWith(scaleOut() + fadeOut())
                                    },
                                    label = "bag_badge_count"
                                ) { count ->
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasRateWarningInBag) mandiColors.saleText else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "${draftState.draftItems.size} ${if (draftState.draftItems.size == 1) "Item" else "Items"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            Text(
                                text = Formatters.formatRupees(draftState.todayTotal),
                                style = MonoAmountMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("floating_bag_total_value")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showVerifyBagSheet = true }
                            .testTag("view_bag_verify_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "View Bag & Verify",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Flying Item Particle Overlay (Card -> Bag Arc)
        activeParticle?.let { particle ->
            val t = flightProgress.value
            val startLocal = particle.startInRoot - rootOriginInWindow
            val endLocal = particle.endInRoot - rootOriginInWindow
            val ctrlX = (startLocal.x + endLocal.x) / 2f
            val ctrlY = min(startLocal.y, endLocal.y) - with(density) { 80.dp.toPx() }
            val oneMinusT = 1f - t
            val x = oneMinusT * oneMinusT * startLocal.x + 2f * oneMinusT * t * ctrlX + t * t * endLocal.x
            val y = oneMinusT * oneMinusT * startLocal.y + 2f * oneMinusT * t * ctrlY + t * t * endLocal.y
            val scale = 1.0f - (0.45f * t)
            val alpha = if (t < 0.82f) 1f else ((1f - t) / 0.18f).coerceIn(0f, 1f)

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (x - with(density) { 22.dp.toPx() }).roundToInt(),
                            y = (y - with(density) { 18.dp.toPx() }).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .alpha(alpha)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = particle.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    // Popup: Qty & Rate Entry
    activePopup?.let { popup ->
        BillItemEntrySheet(
            initialName = popup.name,
            initialUnit = popup.unit,
            initialQtyText = popup.qtyText,
            initialRateText = popup.rateText,
            isCustomItem = popup.isCustomItem,
            isEditingExisting = popup.editingLocalId != null,
            onDismiss = { activePopup = null },
            onConfirm = { name, qty, unit, rate ->
                val isEditing = popup.editingLocalId != null
                val launchPos = popup.launchCenter
                activePopup = null
                onAddOrUpdateItem(popup.editingLocalId, name, qty, unit, rate)
                if (!isEditing) {
                    launchFlyingIndicator(
                        label = "+${Formatters.formatQuantity(qty)}",
                        startInRoot = launchPos
                    )
                }
            }
        )
    }

    // Step 2: Dedicated Verify Bag & Checkout Sheet
    if (showVerifyBagSheet) {
        VerifyBagSheet(
            draftState = draftState,
            onDismiss = { showVerifyBagSheet = false },
            onSelectCustomerClick = { showCustomerPicker = true },
            onEditItem = { line ->
                activePopup = ItemPopupState(
                    editingLocalId = line.localId,
                    name = line.itemName,
                    unit = line.unit,
                    qtyText = Formatters.formatQuantity(line.quantity),
                    rateText = Formatters.formatQuantity(line.rate),
                    isCustomItem = false
                )
            },
            onQuickQtyDelta = { line, delta ->
                val nextQty = (line.quantity + delta).coerceAtLeast(0.5)
                onAddOrUpdateItem(line.localId, line.itemName, nextQty, line.unit, line.rate)
            },
            onQuickRateChange = { line, newRate ->
                onAddOrUpdateItem(line.localId, line.itemName, line.quantity, line.unit, newRate)
            },
            onRemoveItem = onRemoveItem,
            onPaidAmountChange = onPaidAmountChange,
            onPaymentModeChange = onPaymentModeChange,
            onNotesChange = onNotesChange,
            onConfirmGenerateBill = {
                onSaveBill { saved ->
                    showVerifyBagSheet = false
                    val msg = Formatters.buildHinglishWhatsAppBill(
                        customer = saved.customer,
                        bill = saved.bill,
                        items = saved.items,
                        paymentMode = saved.paymentMode
                    )
                    Formatters.shareOnWhatsAppOrChooser(context, saved.customer.phone, msg)
                }
            },
            onSaveWithoutShare = {
                onSaveBill {
                    showVerifyBagSheet = false
                }
            }
        )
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
                if (parsedItems.isNotEmpty()) {
                    launchFlyingIndicator(
                        label = "+${parsedItems.size}",
                        startInRoot = null
                    )
                }
            }
        )
    }
}

@Composable
private fun SabjiGridCard(
    sabji: SabjiItemDto,
    countInBag: Int,
    onPositioned: (Offset) -> Unit,
    onClick: () -> Unit
) {
    val mandiColors = LocalMandiColors.current
    val inBag = countInBag > 0

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (inBag) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (inBag) 1.5.dp else 1.dp,
            color = if (inBag) {
                MaterialTheme.colorScheme.primary
            } else {
                mandiColors.subtleBorder
            }
        ),
        tonalElevation = if (inBag) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                onPositioned(
                    Offset(
                        x = pos.x + coords.size.width / 2f,
                        y = pos.y + coords.size.height / 2f
                    )
                )
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("sabji_chip_${sabji.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = sabji.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (inBag) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (countInBag > 1) "${countInBag}×" else "✓",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = mandiColors.clearContainer.copy(alpha = 0.85f)
            ) {
                Text(
                    text = "${Formatters.formatRupees(sabji.defaultRate)} / ${sabji.unit}",
                    style = MonoAmountSmall,
                    fontWeight = FontWeight.Bold,
                    color = mandiColors.clearText,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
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
                shape = RoundedCornerShape(14.dp),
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
