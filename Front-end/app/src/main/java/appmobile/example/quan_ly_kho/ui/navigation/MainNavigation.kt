package appmobile.example.quan_ly_kho.ui.navigation


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.UserRole
import appmobile.example.quan_ly_kho.ui.features.dashboard.DashboardScreen
import appmobile.example.quan_ly_kho.ui.features.product.ProductDetailScreen
import appmobile.example.quan_ly_kho.ui.features.product.ProductListScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel

import appmobile.example.quan_ly_kho.ui.features.stocktake.CreateStocktakeScreen
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeListScreen
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundReceiptScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundReceiptViewModel
import appmobile.example.quan_ly_kho.ui.features.stocktake.StocktakeCountScreen
import kotlinx.coroutines.launch
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptListItemDto
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import appmobile.example.quan_ly_kho.ui.features.receipt.ReceiptDetailApprovalScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptSampleItem

private data class BottomNavItem(
    val key: String,
    val title: String,
    val icon: String
)

private val navigationItems = listOf(
    BottomNavItem("home", "Trang chủ", "⌂"),
    BottomNavItem("products", "Sản phẩm", "▣"),
    BottomNavItem("transactions", "Giao dịch", "⇄"),
    BottomNavItem("settings", "Cài đặt", "⚙")
)

@Composable
fun MainNavigation(
    userName: String,
    userRole: String,
    jwtToken: String,
    selectedTab: String = "home",
    deepLinkProductId: Int? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onTabSelected: (String) -> Unit = {},
    onAddProductClick: () -> Unit = {},
    onProductClick: (appmobile.example.quan_ly_kho.data.model.product.ProductResponse) -> Unit = {},
    onCreateInboundClick: () -> Unit = {},
    onResetOutboundForm: () -> Unit = {},
    onUnauthorizedAccess: () -> Unit = {},
    onLogout: () -> Unit = {}
) {val context = LocalContext.current
    var activeReceiptForm by remember { mutableStateOf<String?>(null) }// null | "INBOUND" | "OUTBOUND"
    var selectedProductId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(deepLinkProductId) {
        if (deepLinkProductId != null && deepLinkProductId > 0) {
            selectedProductId = deepLinkProductId
            onDeepLinkConsumed()
        }
    }

    // 1. Tạo 1 instance ViewModel duy nhất dùng chung cho cả TransactionsScreen và CreateOutboundReceiptScreen
    val outboundViewModel: CreateOutboundReceiptViewModel = viewModel()
    val inboundViewModel: CreateInboundReceiptViewModel = viewModel()
    val coroutineScope = rememberCoroutineScope()
    var receipts by remember { mutableStateOf<List<ReceiptSampleItem>>(emptyList()) }
    var isLoadingReceipts by remember { mutableStateOf(false) }
// State điều hướng sang màn hình Chi tiết phiếu duyệt (ST-3.04.6)
    var selectedReceiptId by remember { mutableStateOf<Long?>(null) }

    // State bộ lọc danh sách phiếu (ST-3.04.1 & ST-3.04.5)
    var filterType by remember { mutableStateOf("ALL") }       // "ALL" | "INBOUND" | "OUTBOUND"
    var filterStatus by remember { mutableStateOf("ALL") }     // "ALL" | "PENDING" | "APPROVED" | "REJECTED"
    var filterCreator by remember { mutableStateOf("") }       // Lọc theo tên người tạo hoặc mã phiếu
    var selectedCreatorFilter by remember { mutableStateOf("ALL") }
    fun refreshReceipts() {
        coroutineScope.launch {
            isLoadingReceipts = true
            try {
                val typeParam = if (filterType == "ALL") null else filterType
                val statusParam = if (filterStatus == "ALL") null else filterStatus

                val response = RetrofitClient.apiService.getInventoryReceipts(
                    receiptType = typeParam,
                    status = statusParam
                )
                if (response.isSuccessful && response.body()?.success == true) {
                    val list = response.body()?.data ?: emptyList()
                    receipts = list.map { dto ->
                        val isInbound = dto.receiptType.equals("INBOUND", ignoreCase = true)
                        val desc = dto.note?.takeIf { it.isNotBlank() }
                            ?: if (isInbound) {
                                "Nhập kho từ ${dto.supplierName ?: "nhà cung cấp"}"
                            } else {
                                "Xuất hàng ra ${dto.destinationLocation ?: "quầy kệ"}"
                            }
                        // Trong refreshReceipts() của MainNavigation.kt:
                        ReceiptSampleItem(
                            dbId = dto.id,
                            id = dto.receiptCode,
                            type = if (isInbound) "Phiếu Nhập Kho" else "Phiếu Xuất Kho",
                            description = desc,
                            quantity = dto.totalQuantity,
                            totalItems = dto.totalItems,
                            partnerOrLocation = if (isInbound) {
                                dto.supplierName ?: "Nhà cung cấp"
                            } else {
                                dto.destinationLocation ?: "Quầy nhận"
                            },
                            createdBy = dto.createdByName ?: "Nhân viên kho",
                            status = dto.status
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoadingReceipts = false
            }
        }
    }
    LaunchedEffect(jwtToken, selectedTab, filterType, filterStatus) {
        if (jwtToken.isNotBlank() && (receipts.isEmpty() || selectedTab == "transactions")) {
            refreshReceipts()
        }
    }
    val stocktakeViewModel: StocktakeViewModel = viewModel()
    // Trong MainNavigation.kt
    val canCreateStocktake = userRole.equals("Admin", ignoreCase = true)
    if (selectedProductId != null) {
        ProductDetailScreen(
            productId = selectedProductId!!,
            onBackClick = { selectedProductId = null },
            onEditClick = { detail ->
                selectedProductId = null
                onProductClick(
                    ProductResponse(
                        id = detail.id,
                        name = detail.name,
                        sku = detail.sku,
                        barcode = detail.barcode,
                        unit = detail.unit,
                        categoryId = 0,
                        categoryName = detail.categoryName ?: "",
                        price = detail.sellingPrice,
                        stock = detail.stock,
                        minStock = detail.minStockLevel,
                        imageUrl = detail.imageUrl
                    )
                )
            }
        )
    } else if (activeReceiptForm == "INBOUND") {
        CreateInboundReceiptScreen(
            creatorDisplayName = "$userName ($userRole)",
            viewModel = inboundViewModel,
            onBackClick = { activeReceiptForm = null },
            onSwitchToOutboundClick = { activeReceiptForm = "OUTBOUND" },
            onCreateSuccess = {
                activeReceiptForm = null
                onTabSelected("transactions")
                refreshReceipts()
            }
        )
    } else if (activeReceiptForm == "OUTBOUND") {
        val canCreateInbound = userRole.equals("ADMIN", ignoreCase = true) ||
                userRole.equals("MANAGER", ignoreCase = true) ||
                userRole.contains("Quản lý", ignoreCase = true) ||
                userRole.equals("WAREHOUSE", ignoreCase = true) ||
                userRole.equals("STOREKEEPER", ignoreCase = true) ||
                userRole.contains("Thủ kho", ignoreCase = true)

        CreateOutboundReceiptScreen(
            creatorDisplayName = "$userName ($userRole)",
            viewModel = outboundViewModel,
            onBackClick = {
                activeReceiptForm = null
            },
            onSwitchToInboundClick = {
                if (canCreateInbound) {
                    activeReceiptForm = "INBOUND"
                } else {
                    Toast.makeText(
                        context,
                        "Nhân viên chỉ có quyền tạo phiếu xuất kho!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onCreateSuccess = { _ ->
                activeReceiptForm = null
                onTabSelected("transactions")
                refreshReceipts()
            }
        )
    }else if (selectedReceiptId != null) {
        ReceiptDetailApprovalScreen(
            receiptId = selectedReceiptId!!,
            userRole = userRole,
            onBackClick = { selectedReceiptId = null },
            onActionCompleted = {
                selectedReceiptId = null
                refreshReceipts()
            }
        )
    }
    else {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    navigationItems.forEach { item ->
                        NavigationBarItem(
                            selected = selectedTab == item.key,
                            onClick = {
                                onTabSelected(item.key)
                            },
                            icon = {
                                Text(
                                    text = item.icon,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            },
                            label = {
                                Text(item.title)
                            },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    "home" -> {
                        DashboardScreen(
                            userName = userName,
                            userRole = userRole,
                            jwtToken = jwtToken,
                            onUnauthorizedAccess = onUnauthorizedAccess,
                            onNavigateTab = onTabSelected,
                            onNavigateStocktake = {
                                // Nếu app chuyển màn bằng selectedTab / onTabSelected:
                                onTabSelected("stocktake")
                                // Hoặc nếu dùng NavController thì gọi navController.navigate("stocktake_list")
                            },
                            onOpenProductDetail = { prodId ->
                                selectedProductId = prodId
                            }
                        )
                    }

                    "products" -> {
                        ProductListScreen(
                            userRole = userRole,
                            onAddProductClick = onAddProductClick,
                            onProductClick = { productId ->
                                selectedProductId = productId
                            }
                        )
                    }

                    "transactions" -> {
                        // ST-1.02.4 & ST-1.02.5: Màn hình Giao dịch với các nút "Duyệt phiếu", "Xem báo cáo"
                        val displayedReceipts = remember(receipts, filterCreator) {
                            if (filterCreator.isBlank()) receipts
                            else receipts.filter {
                                it.createdBy.contains(filterCreator.trim(), ignoreCase = true) ||
                                        it.id.contains(filterCreator.trim(), ignoreCase = true)
                            }
                        }
                        TransactionsScreen(
                            receipts = receipts,
                            userRole = userRole,
                            selectedType = filterType,
                            onTypeSelected = { filterType = it },
                            selectedStatus = filterStatus,
                            onStatusSelected = { filterStatus = it },
                            selectedCreatorFilter = selectedCreatorFilter,
                            onCreatorFilterSelected = { selectedCreatorFilter = it },
                            searchQuery = filterCreator,
                            onSearchQueryChange = { filterCreator = it },
                            onReceiptClick = { dbId ->
                                if (dbId > 0L) selectedReceiptId = dbId
                            },
                            onCreateInboundClick = {
                                inboundViewModel.resetForm()
                                activeReceiptForm = "INBOUND"
                            },
                            onCreateOutboundClick = {
                                outboundViewModel.resetForm()
                                activeReceiptForm = "OUTBOUND"
                            }
                        )


                    }

                    "settings" -> {
                        SettingsScreen(
                            userName = userName,
                            userRole = userRole,
                            onLogout = onLogout
                        )
                    }
                    "stocktake" -> {
                        LaunchedEffect(Unit) {
                            stocktakeViewModel.fetchSessions()
                        }
                        StocktakeListScreen(
                            viewModel = stocktakeViewModel,
                            canCreateStocktake = canCreateStocktake,
                            onBackClick = { onTabSelected("home") },
                            onCreateClick = {
                                stocktakeViewModel.openCreateForm()
                                onTabSelected("create_stocktake")
                            },
                            onSessionClick = { session ->
                                stocktakeViewModel.loadSessionDetails(session.sessionId)
                                onTabSelected("stocktake_count")
                            }
                        )
                    }

                    "create_stocktake" -> {
                        CreateStocktakeScreen(
                            viewModel = stocktakeViewModel,
                            onBackClick = { onTabSelected("stocktake") }
                        )
                    }

                    "stocktake_count" -> {
                        StocktakeCountScreen(
                            viewModel = stocktakeViewModel,
                            onBackClick = { onTabSelected("stocktake") }
                        )
                    }
                }
            }
        }
    }
}



// =====================================================
// MÀN HÌNH GIAO DỊCH (KIỂM SOÁT DUYỆT PHIẾU & XEM BÁO CÁO)
// ST-1.02.4 & ST-1.02.5
// =====================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable

fun TransactionsScreen(
    receipts: List<ReceiptSampleItem>,
    userRole: String,
    selectedType: String = "ALL",
    onTypeSelected: (String) -> Unit = {},
    selectedStatus: String = "ALL",
    onStatusSelected: (String) -> Unit = {},
    selectedCreatorFilter: String = "ALL",
    onCreatorFilterSelected: (String) -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onReceiptClick: (Long) -> Unit = {},
    onCreateInboundClick: () -> Unit = {},
    onCreateOutboundClick: () -> Unit = {},
    onBackClick: (() -> Unit)? = null
) {
    var showSearchBar by remember { mutableStateOf(searchQuery.isNotEmpty()) }


    // Danh sách người tạo trích xuất động từ danh sách phiếu để đổ vào dropdown "Người tạo"
    val creatorOptions = remember(receipts) {
        val names = receipts.map { it.createdBy }.filter { it.isNotBlank() }.distinct()
        listOf("ALL" to "Tất cả") + names.map { it to it }
    }

    // Lọc thêm theo dropdown Người tạo trên UI (nếu chọn cụ thể 1 người)
    val finalReceipts = remember(receipts, selectedCreatorFilter) {
        if (selectedCreatorFilter == "ALL") receipts
        else receipts.filter { it.createdBy.equals(selectedCreatorFilter, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
    ) {
        // 1. TOP BAR: < DANH SÁCH PHIẾU GIAO DỊCH [Kính lúp]
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = "DANH SÁCH PHIẾU GIAO DỊCH",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
            },
            navigationIcon = {
                if (onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = Color(0xFF0F172A)
                        )
                    }
                }
            },
            actions = {
                IconButton(onClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) onSearchQueryChange("")
                }) {
                    Icon(
                        imageVector = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Tìm kiếm",
                        tint = Color(0xFF0F172A)
                    )
                }
            },
            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
        )

        // Thanh tìm kiếm mở rộng khi bấm icon kính lúp góc phải trên
        AnimatedVisibility(visible = showSearchBar) {
            Surface(color = Color.White, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            "Nhập mã phiếu (PNK..., PXK...) hoặc tên...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Xóa")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // 2. KHU VỰC BỘ LỌC TÌM KIẾM (2 hàng dropdown đúng theo mockup)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "BỘ LỌC TÌM KIẾM:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF475569)
            )

            // Hàng 1: Loại phiếu + Trạng thái
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterDropdownBox(
                    prefix = "Loại phiếu: ",
                    selectedKey = selectedType,
                    options = listOf(
                        "ALL" to "Tất cả",
                        "INBOUND" to "Phiếu Nhập",
                        "OUTBOUND" to "Phiếu Xuất"
                    ),
                    onSelected = onTypeSelected,
                    modifier = Modifier.weight(1f)
                )

                FilterDropdownBox(
                    prefix = "Trạng thái: ",
                    selectedKey = selectedStatus,
                    options = listOf(
                        "ALL" to "Tất cả",
                        "PENDING" to "Chờ duyệt",
                        "APPROVED" to "Đã duyệt",
                        "REJECTED" to "Từ chối"
                    ),
                    onSelected = onStatusSelected,
                    modifier = Modifier.weight(1f)
                )
            }

            // Hàng 2: Người tạo (Full width)
            FilterDropdownBox(
                prefix = "Người tạo: ",
                selectedKey = selectedCreatorFilter,
                options = creatorOptions,
                onSelected = onCreatorFilterSelected,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 3. TIÊU ĐỀ SỐ LƯỢNG: "Danh sách (X phiếu)"
        Text(
            text = "Danh sách (${finalReceipts.size} phiếu)",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // 4. DANH SÁCH THẺ PHIẾU
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (finalReceipts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Không có phiếu giao dịch nào phù hợp",
                            color = Color(0xFF64748B),
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(finalReceipts, key = { "${it.dbId}_${it.id}" }) { receipt ->
                    ReceiptTransactionCard(
                        receipt = receipt,
                        onClick = { onReceiptClick(receipt.dbId) }
                    )
                }
            }
        }

        // 5. NÚT HÀNH ĐỘNG DƯỚI CÙNG: "+ Tạo Phiếu Nhập / Xuất Mới"
        val canCreateInbound = remember(userRole) {
            userRole.equals("ADMIN", ignoreCase = true) ||
                    userRole.equals("MANAGER", ignoreCase = true) ||
                    userRole.contains("Quản lý", ignoreCase = true) ||
                    userRole.equals("WAREHOUSE", ignoreCase = true) ||
                    userRole.equals("STOREKEEPER", ignoreCase = true) ||
                    userRole.contains("Thủ kho", ignoreCase = true)
        }

        val createButtonText = if (canCreateInbound) {
            "Tạo Phiếu Nhập / Xuất Mới"
        } else {
            "Tạo Phiếu Xuất Kho Mới"
        }
        Surface(
            color = Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    if (canCreateInbound) {
                        onCreateInboundClick()  // Admin, Manager, Thủ kho: vào thẳng form (tự chuyển 2 tab Nhập/Xuất)
                    } else {
                        onCreateOutboundClick() // Staff: vào thẳng form Xuất kho
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1D63DC),
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = createButtonText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }


    }
}
@Composable
private fun FilterDropdownBox(
    prefix: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second ?: "Tất cả"

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFFF1F5F9),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$prefix$selectedLabel",
                    fontSize = 12.5.sp,
                    color = Color(0xFF334155),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (key == selectedKey) FontWeight.Bold else FontWeight.Normal,
                            color = if (key == selectedKey) Color(0xFF1D63DC) else Color(0xFF1E293B)
                        )
                    },
                    onClick = {
                        onSelected(key)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ReceiptTransactionCard(
    receipt: ReceiptSampleItem,
    onClick: () -> Unit
) {
    val isInbound = receipt.type.contains("Nhập", ignoreCase = true)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Dòng 1: Mã phiếu + Badge Trạng thái
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = receipt.id,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
                ReceiptStatusPill(status = receipt.status)
            }

            Spacer(Modifier.height(2.dp))

            // Dòng 2: Loại: Phiếu Nhập Kho / Phiếu Xuất Kho
            LabeledBoldLine(label = "Loại: ", value = receipt.type)

            // Dòng 3: Người tạo: Nguyễn Văn A (Thủ kho)
            LabeledBoldLine(label = "Người tạo: ", value = receipt.createdBy)

            // Dòng 4: Đối tác (nếu Nhập) hoặc Quầy nhận (nếu Xuất)
            LabeledBoldLine(
                label = if (isInbound) "Đối tác: " else "Quầy nhận: ",
                value = receipt.partnerOrLocation.ifBlank { receipt.description }
            )

            // Dòng 5: Số lượng: 2 mặt hàng (150 sp)
            val itemCountText = if (receipt.totalItems > 0) {
                "${receipt.totalItems} mặt hàng (${receipt.quantity} sp)"
            } else {
                "${receipt.quantity} sp"
            }
            LabeledBoldLine(label = "Số lượng: ", value = itemCountText)
        }
    }
}

@Composable
private fun LabeledBoldLine(label: String, value: String) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Color(0xFF64748B), fontWeight = FontWeight.Normal)) {
                append(label)
            }
            withStyle(SpanStyle(color = Color(0xFF1E293B), fontWeight = FontWeight.SemiBold)) {
                append(value)
            }
        },
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ReceiptStatusPill(status: String) {
    val (bg, fg, label) = when (status.uppercase()) {
        "PENDING" -> Triple(Color(0xFFFEF3C7), Color(0xFFB45309), "Chờ duyệt")
        "APPROVED" -> Triple(Color(0xFFDCFCE7), Color(0xFF15803D), "Đã duyệt")
        "REJECTED" -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "Từ chối")
        else -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), status)
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingsScreen(
    userName: String,
    userRole: String,
    onLogout: () -> Unit
) {
    val displayRole = UserRole.getDisplayName(userRole)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Tài khoản người dùng",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Họ và tên: $userName",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Vai trò: $displayRole ($userRole)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Đăng xuất",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onError
                )
            }
        }
    }
}
