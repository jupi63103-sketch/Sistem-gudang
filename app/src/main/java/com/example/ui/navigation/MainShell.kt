package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.StatusPill
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.OpnameScreen
import com.example.ui.screens.PurchaseRequestScreen
import com.example.ui.screens.ReceivingScreen
import com.example.ui.screens.RequestsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSafe
import com.example.ui.viewmodel.AppBannerMessage
import com.example.ui.viewmodel.LogiHotelViewModel
import com.example.util.todayIsoDate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import kotlinx.coroutines.launch

private enum class AppTab(
    val route: String,
    val label: String,
    val title: String,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector
) {
    DASHBOARD("dashboard", "Ringkasan", "Dashboard & Laporan", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    INVENTORY("inventory", "Stok", "Master Stok Gudang", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    REQUESTS("requests", "Minta", "Permintaan & Approval", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    RECEIVING("receiving", "Masuk", "Barang Masuk", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    OPNAME("opname", "Opname", "Stok Opname Rutin", Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    PR("pr", "PR", "Purchase Request", Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart),
    SETTINGS("settings", "Akun", "Pengaturan", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(
    profile: UserProfile,
    viewModel: LogiHotelViewModel,
    onSignOut: () -> Unit
) {
    val role = profile.userRole
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()
    val availableTabs = remember(role) {
        when (role) {
            UserRole.KEPALA_GUDANG -> listOf(
                AppTab.DASHBOARD, AppTab.INVENTORY, AppTab.REQUESTS,
                AppTab.RECEIVING, AppTab.OPNAME, AppTab.PR, AppTab.SETTINGS
            )
            UserRole.STAF_DEPARTEMEN -> listOf(
                AppTab.INVENTORY, AppTab.REQUESTS, AppTab.SETTINGS
            )
            UserRole.STAF_GUDANG -> listOf(
                AppTab.INVENTORY, AppTab.RECEIVING, AppTab.OPNAME, AppTab.SETTINGS
            )
            UserRole.FINANCE -> listOf(
                AppTab.DASHBOARD, AppTab.INVENTORY, AppTab.OPNAME, AppTab.PR, AppTab.SETTINGS
            )
            UserRole.MENUNGGU_VERIFIKASI -> listOf(AppTab.SETTINGS)
        }
    }

    var currentTab by remember(availableTabs) { mutableStateOf(availableTabs.first()) }
    var inventoryLowFilter by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    var lastMessageIsError by remember { mutableStateOf(false) }

    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val categoriesUi by viewModel.categoriesState.collectAsStateWithLifecycle()
    val itemsUi by viewModel.itemsState.collectAsStateWithLifecycle()
    val requestsUi by viewModel.requestsState.collectAsStateWithLifecycle()
    val receivingsUi by viewModel.receivingsState.collectAsStateWithLifecycle()
    val opnamesUi by viewModel.opnamesState.collectAsStateWithLifecycle()
    val prsUi by viewModel.purchaseRequestsState.collectAsStateWithLifecycle()
    val movementsUi by viewModel.movementsState.collectAsStateWithLifecycle()
    val usersUi by viewModel.allUsersState.collectAsStateWithLifecycle()

    val categories = (categoriesUi as? UiState.Success)?.data.orEmpty()
    val items = (itemsUi as? UiState.Success)?.data.orEmpty()
    val requests = (requestsUi as? UiState.Success)?.data.orEmpty()
    val receivings = (receivingsUi as? UiState.Success)?.data.orEmpty()
    val opnames = (opnamesUi as? UiState.Success)?.data.orEmpty()
    val prs = (prsUi as? UiState.Success)?.data.orEmpty()
    val movements = (movementsUi as? UiState.Success)?.data.orEmpty()
    val allUsers = (usersUi as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is AppBannerMessage.Success -> {
                    lastMessageIsError = false
                    snackbarHostState.showSnackbar(msg.text)
                }
                is AppBannerMessage.Error -> {
                    lastMessageIsError = true
                    snackbarHostState.showSnackbar(msg.text)
                }
            }
        }
    }

    // Primary bottom bar tabs (max 4 + "Lainnya" if > 5 tabs)
    val primaryBarTabs = remember(availableTabs) {
        if (availableTabs.size <= 5) availableTabs else availableTabs.take(4)
    }
    val overflowTabs = remember(availableTabs) {
        if (availableTabs.size <= 5) emptyList() else availableTabs.drop(4)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = currentTab.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (!useRail && overflowTabs.isNotEmpty()) {
                            IconButton(
                                onClick = { showMoreSheet = true },
                                modifier = Modifier.testTag("more_menu_button")
                            ) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = "Menu lainnya")
                            }
                        } else {
                            StatusPill(
                                label = role.labelId.split(" ").first(),
                                fgColor = StatusInfo,
                                bgColor = StatusInfoBg,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        primaryBarTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    inventoryLowFilter = false
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.iconSelected else tab.iconUnselected,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                        if (overflowTabs.isNotEmpty()) {
                            val selectedOverflow = currentTab in overflowTabs
                            NavigationBarItem(
                                selected = selectedOverflow,
                                onClick = { showMoreSheet = true },
                                icon = {
                                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "Lainnya")
                                },
                                label = { Text("Lainnya", maxLines = 1) },
                                modifier = Modifier.testTag("nav_more")
                            )
                        }
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (lastMessageIsError) StatusDanger else StatusSafe,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        availableTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    inventoryLowFilter = false
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.iconSelected else tab.iconUnselected,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            profile = profile,
                            items = items,
                            requests = requests,
                            opnames = opnames,
                            movements = movements,
                            onNavigateInventoryLow = {
                                inventoryLowFilter = true
                                currentTab = AppTab.INVENTORY
                            },
                            onNavigateRequests = {
                                if (AppTab.REQUESTS in availableTabs) currentTab = AppTab.REQUESTS
                            },
                            onSeedClick = if (role == UserRole.KEPALA_GUDANG) {
                                { viewModel.seedInitialHotelData() }
                            } else null,
                            onShowMessage = { msg, ok ->
                                lastMessageIsError = !ok
                                uiScope.launch {
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        )
                        AppTab.INVENTORY -> InventoryScreen(
                            items = items,
                            categories = categories,
                            canEditMaster = role == UserRole.KEPALA_GUDANG,
                            initialLowFilter = inventoryLowFilter,
                            onSaveItem = viewModel::saveItem,
                            onDeleteItem = viewModel::deleteItem
                        )
                        AppTab.REQUESTS -> RequestsScreen(
                            profile = profile,
                            requests = requests,
                            inventoryItems = items,
                            categories = categories,
                            onCreateRequest = viewModel::createStockRequest,
                            onProcessApproval = viewModel::processRequestApproval,
                            onQuickCreatePr = { itemId, code, name, dept, sub, unit, qty, price, reqId ->
                                viewModel.createPurchaseRequest(
                                    itemId = itemId,
                                    itemCode = code,
                                    itemName = name,
                                    department = dept,
                                    subCategory = sub,
                                    unit = unit,
                                    orderQty = qty,
                                    estimatedUnitPrice = price,
                                    urgency = "Urgent",
                                    estimatedArrival = todayIsoDate(),
                                    sourceRequestId = reqId,
                                    notes = "Dibuat otomatis dari kekurangan stok permintaan"
                                )
                            }
                        )
                        AppTab.RECEIVING -> ReceivingScreen(
                            profile = profile,
                            receivings = receivings,
                            inventoryItems = items,
                            onRecordReceiving = viewModel::recordGoodsReceiving
                        )
                        AppTab.OPNAME -> OpnameScreen(
                            profile = profile,
                            opnames = opnames,
                            inventoryItems = items,
                            categories = categories,
                            onCreateSession = viewModel::createOpnameSession,
                            onSaveDraft = viewModel::saveOpnameDraft,
                            onCompleteOpname = viewModel::completeOpname
                        )
                        AppTab.PR -> PurchaseRequestScreen(
                            profile = profile,
                            purchaseRequests = prs,
                            inventoryItems = items,
                            onCreatePr = { itemId, code, name, dept, sub, unit, qty, price, urgency, eta, notes, onDone ->
                                viewModel.createPurchaseRequest(
                                    itemId, code, name, dept, sub, unit, qty, price, urgency, eta, null, notes, onDone
                                )
                            },
                            onUpdateStatus = viewModel::updatePurchaseRequestStatus
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            profile = profile,
                            categories = categories,
                            allUsers = allUsers,
                            onSaveCategory = viewModel::saveCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onUpdateUserAccess = viewModel::updateUserAccess,
                            onSeedInitialData = viewModel::seedInitialHotelData,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "Modul Lainnya",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                overflowTabs.forEach { tab ->
                    ListItem(
                        headlineContent = { Text(tab.title) },
                        leadingContent = {
                            Icon(
                                imageVector = if (currentTab == tab) tab.iconSelected else tab.iconUnselected,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.clickable {
                            currentTab = tab
                            showMoreSheet = false
                        }
                    )
                }
            }
        }
    }
}
