package appmobile.example.quan_ly_kho.ui.features.receipt
import androidx.compose.ui.platform.testTag
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import appmobile.example.quan_ly_kho.R
import appmobile.example.quan_ly_kho.ui.features.product.ContinuousBarcodeScannerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOutboundReceiptScreen(
    creatorDisplayName: String = "Nhân viên kho (Nhân viên)",
    onBackClick: () -> Unit,
    onSwitchToInboundClick: () -> Unit = {},
    onCreateSuccess: (CreatedOutboundInfo) -> Unit = {},
    viewModel: CreateOutboundReceiptViewModel = viewModel()
) {
    val context = LocalContext.current
    val selectedArea by viewModel.selectedArea.collectAsState()
    val note by viewModel.note.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val scanFeedback by viewModel.scanFeedback.collectAsState()
    val scanStatus by viewModel.scanStatus.collectAsState()
    val isScanningBarcode by viewModel.isScanningBarcode.collectAsState()
    //bổ sung cho +sp
    var showManualProductDialog by remember { mutableStateOf(false) }
    val availableProducts by viewModel.availableProducts.collectAsState()
    val isLoadingProducts by viewModel.isLoadingProducts.collectAsState()
    val manualSearchQuery by viewModel.manualSearchQuery.collectAsState()


    var areaDropdownExpanded by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    // Bảng màu khớp thiết kế
    val screenBg = Color(0xFFF4F6F9)
    val primaryBlue = Color(0xFF1D61E7)
    val softGrayBg = Color(0xFFF1F5F9)
    val borderGray = Color(0xFFE2E8F0)
    val textDark = Color(0xFF1E293B)
    val textMuted = Color(0xFF64748B)

    val hasAnyInvalidItem = cartItems.any { it.isOverStock || it.isInvalidQty }
    val canSubmit = selectedArea.isNotBlank() &&
            cartItems.isNotEmpty() &&
            !hasAnyInvalidItem &&
            uiState !is OutboundReceiptUiState.Loading

    LaunchedEffect(scanFeedback) {
        scanFeedback?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearScanFeedback()
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is OutboundReceiptUiState.Success -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                val info = state.createdInfo
                viewModel.resetState()
                onCreateSuccess(info)
            }
            is OutboundReceiptUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetState()
            }
            else -> Unit
        }
    }

    if (showBarcodeScanner) {
        ContinuousBarcodeScannerDialog(
            title = "Quét mã vạch xuất kho",
            totalScannedQty = cartItems.size,
            scanStatus = scanStatus,
            isProcessing = isScanningBarcode,
            onBarcodeDetected = { scannedCode ->
                viewModel.addProductByBarcodeContinuous(scannedCode)
            },
            onDismiss = {
                showBarcodeScanner = false
                viewModel.resetScanStatus()
            }
        )
    }

    Scaffold(
        containerColor = screenBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Quay lại",
                            tint = textDark,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "TẠO PHIẾU NHẬP / XUẤT KHO",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = textDark,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = screenBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Nút HỦY bên trái
                    Button(
                        onClick = onBackClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE9EEF5),
                            contentColor = Color(0xFF475569)
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp)
                    ) {
                        Text(
                            text = "HỦY",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    // Nút GỬI PHIẾU CHỜ DUYỆT bên phải
                    Button(
                        onClick = { viewModel.submitOutboundReceipt() },
                        enabled = canSubmit,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .testTag("btn_submit_outbound"),

                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryBlue,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF93C5FD),
                            disabledContentColor = Color.White
                        )
                    ) {
                        if (uiState is OutboundReceiptUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "GỬI PHIẾU CHỜ\nDUYỆT",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(modifier = Modifier.height(2.dp)) }

            // CARD 1: LOẠI PHIẾU (Segmented Tab)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "LOẠI PHIẾU:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(softGrayBg)
                        ) {
                            // Tab Phiếu Nhập Kho (inactive)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clickable { onSwitchToInboundClick() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Phiếu Nhập Kho",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textMuted
                                )
                            }

                            // Tab Phiếu Xuất Kho (active)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(primaryBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Phiếu Xuất Kho",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // CARD 2: THÔNG TIN CHUNG
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "THÔNG TIN CHUNG:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )

                        // Mã phiếu xuất (Tự động)
                        ReadOnlyFormField(
                            label = "Mã phiếu xuất (Tự động)",
                            value = viewModel.previewReceiptCode,
                            fillColor = softGrayBg,
                            borderColor = borderGray
                        )

                        // Khu vực / Quầy kệ nhận (*)
                        Column {
                            Text(
                                text = "Khu vực / Quầy kệ nhận (*)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ExposedDropdownMenuBox(
                                expanded = areaDropdownExpanded,
                                onExpandedChange = { areaDropdownExpanded = !areaDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedArea,
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = areaDropdownExpanded)
                                    },
                                    textStyle = TextStyle(fontSize = 14.sp, color = textDark),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = Color.White,
                                        focusedContainerColor = Color.White,
                                        unfocusedBorderColor = borderGray,
                                        focusedBorderColor = primaryBlue
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = areaDropdownExpanded,
                                    onDismissRequest = { areaDropdownExpanded = false }
                                ) {
                                    viewModel.shelfAreas.forEach { area ->
                                        DropdownMenuItem(
                                            text = { Text(area, fontSize = 14.sp) },
                                            onClick = {
                                                viewModel.selectArea(area)
                                                areaDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Người lập phiếu (Read-only)
                        ReadOnlyFormField(
                            label = "Người lập phiếu",
                            value = creatorDisplayName,
                            fillColor = softGrayBg,
                            borderColor = borderGray
                        )

                        // Ghi chú
                        Column {
                            Text(
                                text = "Ghi chú",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = note,
                                onValueChange = { viewModel.updateNote(it) },
                                placeholder = {
                                    Text(
                                        text = "Nhập ghi chú xuất hàng...",
                                        fontSize = 14.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                },
                                textStyle = TextStyle(fontSize = 14.sp, color = textDark),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = Color.White,
                                    focusedContainerColor = Color.White,
                                    unfocusedBorderColor = borderGray,
                                    focusedBorderColor = primaryBlue
                                ),
                                shape = RoundedCornerShape(10.dp),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // CARD 3: DANH SÁCH SẢN PHẨM
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DANH SÁCH SẢN PHẨM:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155)
                        )

                        IconButton(
                            onClick = {
                                viewModel.updateManualSearchQuery("")
                                viewModel.loadAvailableProducts()
                                showManualProductDialog = true
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("btn_add_manual_product")
                        ) {
                            Icon(

                                imageVector = Icons.Default.Add,
                                contentDescription = "Chọn sản phẩm thủ công",
                                tint = Color(0xFF1D61E7)
                            )

                        }
                    }
                        // Nút BẮT ĐẦU QUÉT MÃ VẠCH LIÊN TỤC
                        Button(
                            onClick = { showBarcodeScanner = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = softGrayBg,
                                contentColor = primaryBlue
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.barcode),
                                contentDescription = "Quét mã vạch",
                                tint = primaryBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BẮT ĐẦU QUÉT MÃ VẠCH LIÊN TỤC",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = primaryBlue
                            )
                        }

                        if (cartItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .padding(vertical = 24.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Chưa có sản phẩm nào trong phiếu xuất.\nNhấn nút quét mã vạch phía trên để thêm hàng.",
                                    fontSize = 13.sp,
                                    color = textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("empty_cart_message")
                                )
                            }
                        } else {
                            cartItems.forEach { item ->
                                OutboundProductItemBox(
                                    item = item,
                                    onQuantityChange = { newQty ->
                                        viewModel.updateItemQuantity(item.productId, newQty)
                                    },
                                    onRemove = { viewModel.removeItem(item.productId) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
    if (showManualProductDialog) {
        SelectOutboundProductDialog(
            products = availableProducts,
            isLoading = isLoadingProducts,
            searchQuery = manualSearchQuery,
            onSearchQueryChange = viewModel::updateManualSearchQuery,
            onSelectProduct = { selected ->
                viewModel.onManualProductSelected(selected)
                showManualProductDialog = false
            },
            onDismiss = { showManualProductDialog = false }
        )
    }
}

@Composable
private fun ReadOnlyFormField(
    label: String,
    value: String,
    fillColor: Color,
    borderColor: Color
) {
    Column {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF64748B)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = fillColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Text(
                text = value,
                fontSize = 14.sp,
                color = Color(0xFF475569),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
            )
        }
    }
}

@Composable
private fun OutboundProductItemBox(
    item: OutboundCartItem,
    onQuantityChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val hasError = item.isOverStock || item.isInvalidQty
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(
            width = if (hasError) 1.5.dp else 1.dp,
            color = if (hasError) Color(0xFFDC2626) else Color(0xFFF1F5F9)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.productName} (${item.sku})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF1E293B),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Xóa sản phẩm",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hàng điều chỉnh số lượng: [ - ] [ 20 ] [ + ]          Số lượng
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Nút trừ (-)
                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onQuantityChange((item.exportQuantity - 1).coerceAtLeast(1)) },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFEEF2F6)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("-", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF334155))
                        }
                    }

                    // Ô nhập số lượng ở giữa
                    Surface(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (hasError) Color(0xFFDC2626) else Color(0xFFE2E8F0)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            BasicTextField(
                                value = if (item.exportQuantity == 0) "" else item.exportQuantity.toString(),
                                onValueChange = { raw ->
                                    val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                                    onQuantityChange(parsed)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasError) Color(0xFFDC2626) else Color(0xFF1E293B),
                                    textAlign = TextAlign.Center
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_quantity_${item.productId}")
                            )
                        }
                    }

                    // Nút cộng (+)
                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onQuantityChange(item.exportQuantity + 1) },
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFEEF2F6)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF334155))
                        }
                    }
                }

                Text(
                    text = "Số lượng",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dòng Tồn kho khả dụng & Cảnh báo vượt tồn
            Text(
                text = "Tồn kho khả dụng: ${item.availableStock}",
                fontSize = 12.sp,
                color = Color(0xFF475569),
                modifier = Modifier.testTag("text_stock_${item.productId}")
            )

            if (item.isOverStock) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Số lượng xuất (${item.exportQuantity}) vượt quá tồn kho khả dụng!",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFDC2626)
                )
            } else if (item.isInvalidQty) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Số lượng xuất phải lớn hơn 0!",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFDC2626)
                )
            }
        }
    }
}

@Composable
private fun SelectOutboundProductDialog(
    products: List<ManualProductOption>,
    isLoading: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectProduct: (ManualProductOption) -> Unit,
    onDismiss: () -> Unit
) {
    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) {
            products
        } else {
            val q = searchQuery.trim().lowercase()
            products.filter {
                it.name.lowercase().contains(q) || it.sku.lowercase().contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = "Chọn sản phẩm xuất kho",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_manual_product_search"),
                    singleLine = true,
                    placeholder = { Text("Tìm theo tên hoặc SKU...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    shape = RoundedCornerShape(12.dp)
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (filteredProducts.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Không tìm thấy sản phẩm phù hợp",
                            color = Color(0xFF64748B),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { item ->
                            val outOfStock = item.stockQuantity <= 0
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !outOfStock) {
                                        onSelectProduct(item)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (outOfStock) Color(0xFFF8FAFC) else Color.White
                                ),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = item.name,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (outOfStock) Color(0xFF94A3B8) else Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = "SKU: ${item.sku} • Tồn: ${item.stockQuantity} ${item.unit}",
                                            fontSize = 12.sp,
                                            color = if (outOfStock) Color(0xFFEF4444) else Color(0xFF64748B)
                                        )
                                    }

                                    Text(
                                        text = "${String.format("%,.0f", item.sellingPrice)} đ",
                                        fontWeight = FontWeight.Bold,
                                        color = if (outOfStock) Color(0xFF94A3B8) else Color(0xFF1D61E7)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Đóng",
                    color = Color(0xFF1D61E7),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}