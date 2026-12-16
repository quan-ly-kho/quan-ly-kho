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
import androidx.compose.ui.platform.LocalContext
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

    fun refreshReceipts() {
        coroutineScope.launch {
            try {
                val response = RetrofitClient.apiService.getInventoryReceipts()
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
                        ReceiptSampleItem(
                            dbId = dto.id,
                            id = dto.receiptCode,
                            type = if (isInbound) "Phiếu nhập kho" else "Phiếu xuất kho",
                            description = desc,
                            quantity = dto.totalQuantity,
                            createdBy = dto.createdByName ?: "Nhân viên kho",
                            status = dto.status
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    LaunchedEffect(jwtToken, selectedTab) {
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
        CreateOutboundReceiptScreen(
            viewModel = outboundViewModel,
            onBackClick = {
                activeReceiptForm = null
            },
            onCreateSuccess = { _ -> // (Giữ nguyên số tham số theo chữ ký hàm CreateOutboundReceiptScreen hiện tại của bạn)
                activeReceiptForm = null
                onTabSelected("transactions")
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
                        TransactionsScreen(
                            receipts = receipts,
                            userRole = userRole,
                            onCreateInboundClick = {
                                inboundViewModel.resetForm()
                                activeReceiptForm = "INBOUND"
                            },
                            onCreateOutboundClick = {
                                outboundViewModel.resetForm()
                                activeReceiptForm = "OUTBOUND"
                            },
                            onApproveReceipt = { receiptCode ->
                                val target = receipts.firstOrNull { it.id == receiptCode }
                                if (target != null && target.dbId > 0L) {
                                    coroutineScope.launch {
                                        try {
                                            val res = RetrofitClient.apiService.approveInventoryReceipt(target.dbId)
                                            if (res.isSuccessful && res.body()?.success == true) {
                                                Toast.makeText(
                                                    context,
                                                    "Duyệt phiếu #$receiptCode thành công!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                refreshReceipts()
                                            } else {
                                                val err = res.body()?.message ?: "Duyệt phiếu thất bại!"
                                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Lỗi kết nối: ${e.localizedMessage}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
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
private data class ReceiptSampleItem(
    val dbId: Long = 0L,
    val id: String,
    val type: String,
    val description: String,
    val quantity: Int,
    val createdBy: String,
    var status: String
)

// =====================================================
// MÀN HÌNH GIAO DỊCH (KIỂM SOÁT DUYỆT PHIẾU & XEM BÁO CÁO)
// ST-1.02.4 & ST-1.02.5
// =====================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable

private fun TransactionsScreen(
    userRole: String,
    receipts: List<ReceiptSampleItem>,
    onApproveReceipt: (String) -> Unit,
    onCreateInboundClick: () -> Unit = {},
    onCreateOutboundClick: () -> Unit = {},
    onResetOutboundForm: () -> Unit = {},
    // Thêm tham số vào composable màn hình giao dịch:
    onUnauthorizedAccess: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val canApprove = UserRole.canApproveReceipt(userRole)
    val canViewReport = UserRole.canViewReports(userRole)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Giao Dịch Kho",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Quản lý và phê duyệt các phiếu nhập/xuất",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ST-1.02.4 & ST-1.02.5: NÚT "XEM BÁO CÁO"
            OutlinedButton(
                onClick = {
                    if (canViewReport) {
                        Toast.makeText(context, "Mở báo cáo thống kê giao dịch...", Toast.LENGTH_SHORT).show()
                    } else {
                        onUnauthorizedAccess()
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (canViewReport) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (canViewReport) "▥ Xem báo cáo" else "🔒 Xem báo cáo",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        HorizontalDivider()

        Text(
            text = "Danh sách phiếu cần xử lý",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(receipts, key = { it.id }) { receipt ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${receipt.type} #${receipt.id}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (receipt.status == "APPROVED") Color(0xFFD1FAE5) else Color(0xFFFEF3C7)
                            ) {
                                Text(
                                    text = if (receipt.status == "APPROVED") "ĐÃ DUYỆT" else "CHỜ DUYỆT",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (receipt.status == "APPROVED") Color(0xFF0F5132) else Color(0xFF854D0E),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = receipt.description,
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Số lượng: ${receipt.quantity} SP",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Tạo bởi: ${receipt.createdBy}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (receipt.status == "PENDING") {
                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = {
                                    if (canApprove) {
                                        onApproveReceipt(receipt.id)
                                        Toast.makeText(context, "Duyệt phiếu #${receipt.id} thành công!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        onUnauthorizedAccess()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (canApprove) Color(0xFF16A34A) else Color(0xFFCBD5E1),
                                    contentColor = if (canApprove) Color.White else Color(0xFF64748B)
                                )
                            ) {
                                Text(
                                    text = if (canApprove) "✔ Duyệt phiếu" else "🔒 Duyệt phiếu (Cần quyền Quản lý)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // NÚT "+ Tạo Phiếu Nhập / Xuất Mới" NẰM NGAY TRÊN TASKBAR
        Button(
            onClick = { onResetOutboundForm()
                onCreateOutboundClick() },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1D61E7),
                contentColor = Color.White
            )
        ) {
            Text(
                text = "+   Tạo Phiếu Nhập / Xuất Mới",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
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
