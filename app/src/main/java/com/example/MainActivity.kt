package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.CustomerDto
import com.example.data.model.UserRole
import com.example.ui.MandiViewModel
import com.example.ui.components.AddEditCustomerSheet
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CreateCustomerLoginSheet
import com.example.ui.components.IncomingOrderAlertDialog
import com.example.ui.components.ReceivePaymentSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillGeneratorScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomerOrderScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OnlineOrdersScreen
import com.example.ui.screens.SabjiRatesScreen
import com.example.ui.screens.SupabaseConfigScreen
import com.example.ui.screens.VasooliLedgerScreen
import com.example.ui.theme.MandiKhataTheme
import com.example.util.OrderAlertManager
import com.example.util.Formatters

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_ONLINE_ORDERS = "online_orders"
private const val ROUTE_BILL_GENERATOR = "bill_generator"
private const val ROUTE_SABJI_RATES = "sabji_rates"
private const val ROUTE_VASOOLI = "vasooli_ledger"
private const val ROUTE_CUSTOMER_DETAIL = "customer_detail/{customerId}"

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_DASHBOARD,
        label = "Mandi",
        selectedIcon = Icons.Rounded.Storefront,
        unselectedIcon = Icons.Outlined.Storefront,
        testTag = "nav_mandi"
    ),
    TopLevelDestination(
        route = ROUTE_ONLINE_ORDERS,
        label = "Orders",
        selectedIcon = Icons.Rounded.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
        testTag = "nav_online_orders"
    ),
    TopLevelDestination(
        route = ROUTE_BILL_GENERATOR,
        label = "New Bill",
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_new_bill"
    ),
    TopLevelDestination(
        route = ROUTE_SABJI_RATES,
        label = "Rates",
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_rates"
    ),
    TopLevelDestination(
        route = ROUTE_VASOOLI,
        label = "Vasooli",
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_vasooli"
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: MandiViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableShowWhenLocked()
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)

        setContent {
            MandiKhataTheme {
                MandiKhataRoot(
                    viewModel = viewModel,
                    onLaunchExternalUrl = { uri -> openExternalOAuthBrowser(uri) }
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enableShowWhenLocked() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val openOrderId = intent?.getStringExtra(OrderAlertManager.EXTRA_OPEN_ORDER_ID)
        if (!openOrderId.isNullOrBlank()) {
            intent.removeExtra(OrderAlertManager.EXTRA_OPEN_ORDER_ID)
            viewModel.openOrderFromNotification(openOrderId)
        }
        val data: Uri = intent?.data ?: return
        if (data.scheme == "mandikhata" && data.host == "auth-callback") {
            viewModel.handleAuthRedirect(data)
        }
    }

    private fun openExternalOAuthBrowser(uri: Uri) {
        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(browserIntent)
        } catch (_: ActivityNotFoundException) {
            // No browser installed
        }
    }
}

@Composable
private fun MandiKhataRoot(
    viewModel: MandiViewModel,
    onLaunchExternalUrl: (Uri) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detailState by viewModel.customerDetailState.collectAsStateWithLifecycle()
    val billDraftState by viewModel.billDraftState.collectAsStateWithLifecycle()
    val onlineOrderState by viewModel.onlineOrderState.collectAsStateWithLifecycle()
    val customerOrderState by viewModel.customerOrderState.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(uiState.session?.role) {
        if (uiState.session?.role == UserRole.WHOLESALER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.session, uiState.errorMessage, uiState.statusMessage) {
        if (uiState.session == null || uiState.session?.role == UserRole.CUSTOMER) return@LaunchedEffect
        val message = uiState.errorMessage ?: uiState.statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    if (!uiState.isSessionChecked) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (appUpdateState.shouldShowDialog) {
        appUpdateState.availableUpdate?.let { updateConfig ->
            AppUpdateDialog(
                config = updateConfig,
                currentVersionName = BuildConfig.VERSION_NAME,
                isForceUpdate = appUpdateState.isForceUpdate,
                onUpdateNow = { url ->
                    runCatching { onLaunchExternalUrl(Uri.parse(url)) }
                },
                onLater = viewModel::dismissAppUpdateDialog
            )
        }
    }

    var showManualConfigScreen by remember { mutableStateOf(false) }

    if (uiState.session == null) {
        if (showManualConfigScreen) {
            SupabaseConfigScreen(
                credentialSource = uiState.credentialSource,
                hasBuildConfigSecrets = uiState.hasBuildConfigSecrets,
                isLoading = uiState.isAuthLoading,
                errorMessage = uiState.errorMessage,
                canNavigateBack = true,
                onBack = { showManualConfigScreen = false },
                onSaveCredentials = { url, anonKey ->
                    viewModel.saveSupabaseCredentials(url, anonKey) {
                        showManualConfigScreen = false
                    }
                },
                onResetToSecrets = viewModel::resetSupabaseCredentialsToSecrets
            )
        } else {
            AuthScreen(
                isLoading = uiState.isAuthLoading,
                activeAuthAction = uiState.activeAuthAction,
                errorMessage = uiState.errorMessage,
                authNoticeMessage = uiState.authNoticeMessage,
                onGoogleSignInClick = { viewModel.startGoogleSignIn(onLaunchExternalUrl) },
                onEmailSignInClick = { email, password ->
                    viewModel.signInWithEmail(email, password)
                },
                onEmailSignUpClick = { email, password ->
                    viewModel.signUpWithEmail(email, password)
                },
                onClearAuthFeedback = viewModel::clearAuthFeedback,
                onOpenManualConfig = { showManualConfigScreen = true }
            )
        }
        return
    }

    // Strictly route Customer logins to zero-price CustomerOrderScreen
    val activeSession = uiState.session
    if (activeSession != null && activeSession.role == UserRole.CUSTOMER) {
        CustomerOrderScreen(
            customerName = activeSession.fullName,
            customerPhotoUrl = activeSession.avatarUrl,
            state = customerOrderState,
            onRefresh = viewModel::refreshCustomerPortal,
            onQuantityChange = { itemId, newQty, unit ->
                viewModel.updateCustomerCartQuantity(itemId, newQty, unit)
            },
            onNotesChange = viewModel::updateCustomerOrderNotes,
            onSubmitOrder = viewModel::submitCustomerOnlineOrder,
            onDismissConfirmation = viewModel::dismissCustomerOrderConfirmation,
            onViewBill = viewModel::loadCustomerBillDetails,
            onDismissBillDetails = viewModel::dismissCustomerBillDetails,
            onSignOut = viewModel::signOut
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in topLevelDestinations.map { it.route }

    var showAddCustomerSheet by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerDto?>(null) }
    var paymentCustomer by remember { mutableStateOf<CustomerDto?>(null) }
    var loginIdCustomer by remember { mutableStateOf<CustomerDto?>(null) }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && showTopLevelNav) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topLevelDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                if (dest.route == ROUTE_ONLINE_ORDERS && onlineOrderState.newOrdersCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("${onlineOrderState.newOrdersCount}")
                                            }
                                        }
                                    ) {
                                        Icon(imageVector = icon, contentDescription = dest.label)
                                    }
                                } else {
                                    Icon(imageVector = icon, contentDescription = dest.label)
                                }
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail && showTopLevelNav) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            topLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.route == ROUTE_ONLINE_ORDERS && onlineOrderState.newOrdersCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge {
                                                        Text("${onlineOrderState.newOrdersCount}")
                                                    }
                                                }
                                            ) {
                                                Icon(imageVector = icon, contentDescription = dest.label)
                                            }
                                        } else {
                                            Icon(imageVector = icon, contentDescription = dest.label)
                                        }
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onlineOrderEnabled = onlineOrderState.onlineOrderEnabled,
                            isTogglingOnlineOrder = onlineOrderState.isTogglingGlobal,
                            newOrdersCount = onlineOrderState.newOrdersCount,
                            onToggleOnlineOrder = viewModel::toggleGlobalOnlineOrder,
                            onOpenOnlineOrders = { navigateTopLevel(ROUTE_ONLINE_ORDERS) },
                            onSearchChange = viewModel::onSearchQueryChanged,
                            onFilterChange = viewModel::onFilterChanged,
                            onRefresh = viewModel::refreshDashboard,
                            onAddCustomerClick = {
                                editingCustomer = null
                                showAddCustomerSheet = true
                            },
                            onCustomerClick = { customer ->
                                viewModel.loadCustomerLedger(customer.id)
                                navController.navigate("customer_detail/${customer.id}")
                            },
                            onQuickBillClick = { customer ->
                                viewModel.startBillForCustomer(customer)
                                navigateTopLevel(ROUTE_BILL_GENERATOR)
                            }
                        )
                    }

                    composable(ROUTE_ONLINE_ORDERS) {
                        OnlineOrdersScreen(
                            state = onlineOrderState,
                            onToggleGlobalOnlineOrder = viewModel::toggleGlobalOnlineOrder,
                            onRefresh = { viewModel.fetchWholesalerOnlineOrders(triggerAlertForNew = false) },
                            onAcceptOrder = { order -> viewModel.acceptOnlineOrder(order, showBillPrompt = true) },
                            onRejectOrder = viewModel::rejectOnlineOrder,
                            onCreateBillFromOrder = { order ->
                                viewModel.prefillBillFromOnlineOrder(order)
                                navigateTopLevel(ROUTE_BILL_GENERATOR)
                            }
                        )
                    }

                    composable(ROUTE_BILL_GENERATOR) {
                        BillGeneratorScreen(
                            customers = uiState.customers,
                            sabjiItems = uiState.sabjiItems,
                            draftState = billDraftState,
                            onSelectCustomer = viewModel::selectBillCustomer,
                            onAddCustomerClick = {
                                editingCustomer = null
                                showAddCustomerSheet = true
                            },
                            onAddOrUpdateItem = viewModel::addOrUpdateDraftItem,
                            onAddVoiceItems = viewModel::addVoiceParsedItems,
                            onShowMessage = viewModel::showTransientMessage,
                            onRemoveItem = viewModel::removeDraftItem,
                            onPaidAmountChange = viewModel::updateDraftPaidAmount,
                            onPaymentModeChange = viewModel::updateDraftPaymentMode,
                            onNotesChange = viewModel::updateDraftNotes,
                            onConsumeOpenVerifyBag = viewModel::consumeOpenVerifyBag,
                            onSaveBill = { onSaved ->
                                viewModel.saveCurrentBill { bundle ->
                                    onSaved(bundle)
                                    navigateTopLevel(ROUTE_DASHBOARD)
                                }
                            }
                        )
                    }

                    composable(ROUTE_SABJI_RATES) {
                        SabjiRatesScreen(
                            sabjiItems = uiState.sabjiItems,
                            isSaving = uiState.isSaving,
                            onAddSabji = { name, rate, unit, imageUri ->
                                viewModel.addSabjiItem(name, rate, unit, imageUri = imageUri)
                            },
                            onUpdateRate = { item, newRate, newUnit, imageUri ->
                                viewModel.updateSabjiRate(item, newRate, newUnit, imageUri = imageUri)
                            },
                            onToggleActive = viewModel::toggleSabjiActive
                        )
                    }

                    composable(ROUTE_VASOOLI) {
                        VasooliLedgerScreen(
                            session = uiState.session,
                            customers = uiState.customers,
                            transactions = uiState.transactions,
                            isCheckingUpdate = appUpdateState.isChecking,
                            onCheckForUpdate = { viewModel.checkForAppUpdate(manual = true) },
                            onCustomerClick = { customer ->
                                viewModel.loadCustomerLedger(customer.id)
                                navController.navigate("customer_detail/${customer.id}")
                            },
                            onSignOut = viewModel::signOut
                        )
                    }

                    composable(
                        route = ROUTE_CUSTOMER_DETAIL,
                        arguments = listOf(navArgument("customerId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val customerId = backStackEntry.arguments?.getString("customerId").orEmpty()
                        LaunchedEffect(customerId) {
                            if (customerId.isNotBlank() && detailState.customer?.id != customerId) {
                                viewModel.loadCustomerLedger(customerId)
                            }
                        }
                        CustomerDetailScreen(
                            detailState = detailState,
                            onBack = { navController.popBackStack() },
                            onEditCustomer = { cust ->
                                editingCustomer = cust
                                showAddCustomerSheet = true
                            },
                            onCreateBill = { cust ->
                                viewModel.startBillForCustomer(cust)
                                navigateTopLevel(ROUTE_BILL_GENERATOR)
                            },
                            onReceivePayment = { cust ->
                                paymentCustomer = cust
                            },
                            onToggleCustomerOnlineOrder = { cust, enabled ->
                                viewModel.toggleCustomerOnlineOrder(cust, enabled)
                            },
                            onCreateOnlineLoginClick = { cust ->
                                viewModel.clearCreatedCustomerCredentials()
                                loginIdCustomer = cust
                            },
                            onExpandBill = { billId, onLoaded ->
                                viewModel.loadBillItemsIfNeeded(billId, onLoaded)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddCustomerSheet) {
        val currentEdit = editingCustomer
        AddEditCustomerSheet(
            existingCustomer = currentEdit,
            isSaving = uiState.isSaving,
            onDismiss = {
                showAddCustomerSheet = false
                editingCustomer = null
            },
            onSave = { name, phone, address, openingDue, photoUri ->
                if (currentEdit == null) {
                    viewModel.createCustomer(name, phone, address, openingDue, photoUri) { created ->
                        showAddCustomerSheet = false
                        if (currentRoute == ROUTE_BILL_GENERATOR) {
                            viewModel.selectBillCustomer(created)
                        }
                    }
                } else {
                    viewModel.updateCustomer(currentEdit, name, phone, address, photoUri) {
                        showAddCustomerSheet = false
                        editingCustomer = null
                    }
                }
            }
        )
    }

    paymentCustomer?.let { target ->
        ReceivePaymentSheet(
            customer = target,
            isSaving = uiState.isSaving,
            onDismiss = { paymentCustomer = null },
            onConfirmPayment = { amount, mode, notes, shareWhatsApp ->
                viewModel.recordPayment(target, amount, mode, notes) { updatedCustomer ->
                    paymentCustomer = null
                    if (shareWhatsApp) {
                        val msg = Formatters.buildHinglishPaymentReceipt(
                            customer = updatedCustomer,
                            paidAmount = amount,
                            paymentMode = mode,
                            remainingDue = updatedCustomer.totalDue,
                            notes = notes
                        )
                        Formatters.shareOnWhatsAppOrChooser(context, updatedCustomer.phone, msg)
                    }
                }
            }
        )
    }

    loginIdCustomer?.let { target ->
        CreateCustomerLoginSheet(
            customer = target,
            isCreating = onlineOrderState.isCreatingLogin,
            errorMessage = onlineOrderState.loginCreationError,
            createdCredentials = onlineOrderState.createdCredentials,
            onDismiss = {
                viewModel.clearCreatedCustomerCredentials()
                loginIdCustomer = null
            },
            onCreateLogin = { loginId, password ->
                viewModel.createCustomerLoginId(target, loginId, password)
            }
        )
    }

    IncomingOrderAlertDialog(
        ringingOrder = onlineOrderState.ringingOrder,
        acceptedOrderPrompt = onlineOrderState.acceptedOrderPrompt,
        onAccept = { order -> viewModel.acceptOnlineOrder(order, showBillPrompt = true) },
        onReject = { order -> viewModel.rejectOnlineOrder(order) },
        onCreateBillNow = { order ->
            viewModel.prefillBillFromOnlineOrder(order)
            navigateTopLevel(ROUTE_BILL_GENERATOR)
        },
        onDismissAcceptedPrompt = viewModel::dismissAcceptedOrderPrompt
    )
}
