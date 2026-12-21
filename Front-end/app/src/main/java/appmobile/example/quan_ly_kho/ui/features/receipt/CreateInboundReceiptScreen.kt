package appmobile.example.quan_ly_kho.ui.features.receipt

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.receipt.InventoryReceiptResponse
import java.text.NumberFormat
import java.util.Locale
import appmobile.example.quan_ly_kho.ui.features.product.ContinuousBarcodeScannerDialog
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInboundReceiptScreen(
    creatorDisplayName: String = "Nhân viên kho (Thủ kho)",
    onBackClick: () -> Unit,
    onSwitchToOutboundClick: () -> Unit = {},
    onCreateSuccess: (InventoryReceiptResponse) -> Unit = {},
    viewModel: CreateInboundReceiptViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val availableProducts by viewModel.availableProducts.collectAsState()
    val isLoadingOptions by viewModel.isLoadingOptions.collectAsState()
    val selectedSupplier by viewModel.selectedSupplier.collectAsState()
    val destinationLocation by viewModel.destinationLocation.collectAsState()
    val note by viewModel.note.collectAsState()
    val receiptCodes by viewModel.receiptCodes.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val scanStatus by viewModel.scanStatus.collectAsState()
    val isScanningBarcode by viewModel.isScanningBarcode.collectAsState()
    var supplierDropdownExpanded by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showManualAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InboundReceiptItemState?>(null) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = selectedSupplier != null ||
            destinationLocation.isNotBlank() ||
            note.isNotBlank() ||
            selectedItems.isNotEmpty()

    val handleExitAttempt: () -> Unit = {
        if (hasUnsavedChanges) {
            showExitConfirmDialog = true
        } else {
            viewModel.resetForm()
            onBackClick()
        }
    }

    // Chặn nút Back cứng và thao tác vuốt lùi khi form đã có dữ liệu thay đổi
    BackHandler(enabled = hasUnsavedChanges) {
        showExitConfirmDialog = true
    }

    // Bảng màu đồng bộ với CreateOutboundReceiptScreen & Figma
    val screenBg = Color(0xFFF4F6F9)
    val primaryBlue = Color(0xFF1D61E7)
    val softGrayBg = Color(0xFFF1F5F9)
    val disabledFieldBg = Color(0xFFE9EEF5)
    val borderGray = Color(0xFFE2E8F0)
    val textDark = Color(0xFF1E293B)
    val textMuted = Color(0xFF64748B)

    val inboundCode = receiptCodes["INBOUND"] ?: "PNK-Tự động tạo"
    val canSubmit = selectedSupplier != null &&
            selectedItems.isNotEmpty() &&
            selectedItems.all { it.quantity > 0 && it.unitPrice > 0.0 } &&
            uiState !is CreateInboundUiState.Loading

    LaunchedEffect(Unit) {
        viewModel.loadNextReceiptCode("INBOUND")
        if (suppliers.isEmpty() || availableProducts.isEmpty()) {
            viewModel.loadInitialData()
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is CreateInboundUiState.Success -> {
                Toast.makeText(
                    context,
                    "Tạo phiếu nhập ${state.receipt.receiptCode} thành công!",
                    Toast.LENGTH_LONG
                ).show()
                val created = state.receipt
                viewModel.resetForm()
                onCreateSuccess(created)
            }
            is CreateInboundUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.clearStatus()
            }
            else -> Unit
        }
    }

    // Dialog quét mã vạch liên tục
    if (showBarcodeScanner) {
        ContinuousBarcodeScannerDialog(
            title = "Quét mã vạch nhập kho",
            totalScannedQty = selectedItems.size,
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

    // Dialog chọn sản phẩm thủ công
    if (showManualAddDialog) {
        ManualAddInboundProductDialog(
            products = availableProducts,
            isLoading = isLoadingOptions,
            onRefresh = { viewModel.refreshProducts() },
            onDismiss = { showManualAddDialog = false },
            onConfirmAdd = { product, qty, price, expiry ->
                viewModel.addOrAccumulateProduct(
                    product = product,
                    quantityToAdd = qty,
                    unitPrice = price,
                    expiryDate = expiry
                )
                showManualAddDialog = false
            }
        )
    }

    // Dialog chỉnh sửa đơn giá nhập / HSD cho sản phẩm đã thêm
    editingItem?.let { item ->
        EditInboundItemDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { newPrice, newExpiry ->
                viewModel.updateItemUnitPrice(item.productId, newPrice)
                viewModel.updateItemExpiryDate(item.productId, newExpiry)
                editingItem = null
            }
        )
    }

    // Dialog xác nhận thoát khi có dữ liệu chưa lưu (TC-23)
    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFFFEF3C7), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "!",
                        color = Color(0xFFD97706),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    )
                }
            },
            title = {
                Text(
                    text = "Bạn có dữ liệu chưa lưu. Bạn có chắc chắn muốn thoát?",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    color = Color(0xFF1E293B)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        viewModel.resetForm()
                        onBackClick()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Thoát",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirmDialog = false }
                ) {
                    Text(
                        text = "Ở lại",
                        color = Color(0xFF64748B),
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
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
                    IconButton(onClick = handleExitAttempt) {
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
                    Button(
                        onClick = handleExitAttempt,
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

                    Button(
                        onClick = { viewModel.submitInboundReceipt() },
                        enabled = canSubmit,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .testTag("btn_submit_inbound"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryBlue,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF93C5FD),
                            disabledContentColor = Color.White
                        )
                    ) {
                        if (uiState is CreateInboundUiState.Loading) {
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
                            // Tab Phiếu Nhập Kho (active)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(primaryBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Phiếu Nhập Kho",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            // Tab Phiếu Xuất Kho (inactive)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clickable { onSwitchToOutboundClick() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Phiếu Xuất Kho",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textMuted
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

                        // Mã phiếu nhập (Tự động)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Mã phiếu nhập (Tự động)",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                            OutlinedTextField(
                                value = inboundCode,
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    disabledContainerColor = disabledFieldBg,
                                    disabledBorderColor = borderGray,
                                    disabledTextColor = Color(0xFF475569)
                                )
                            )
                        }

                        // Nhà cung cấp (*)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Nhà cung cấp (*)",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                            ExposedDropdownMenuBox(
                                expanded = supplierDropdownExpanded,
                                onExpandedChange = {
                                    supplierDropdownExpanded = !supplierDropdownExpanded
                                }
                            ) {
                                OutlinedTextField(
                                    value = selectedSupplier?.supplierName ?: "Chọn nhà cung cấp...",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = true,
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = supplierDropdownExpanded
                                        )
                                    },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedBorderColor = primaryBlue,
                                        unfocusedBorderColor = borderGray,
                                        focusedTextColor = textDark,
                                        unfocusedTextColor = if (selectedSupplier != null) textDark else textMuted
                                    )
                                )

                                ExposedDropdownMenu(
                                    expanded = supplierDropdownExpanded,
                                    onDismissRequest = { supplierDropdownExpanded = false }
                                ) {
                                    if (suppliers.isEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (isLoadingOptions) "Đang tải nhà cung cấp..." else "Không có nhà cung cấp",
                                                    color = textMuted
                                                )
                                            },
                                            onClick = { supplierDropdownExpanded = false }
                                        )
                                    } else {
                                        suppliers.forEach { supplier ->
                                            DropdownMenuItem(
                                                text = { Text(supplier.supplierName) },
                                                onClick = {
                                                    viewModel.selectSupplier(supplier)
                                                    supplierDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Người lập phiếu
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Người lập phiếu",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                            OutlinedTextField(
                                value = creatorDisplayName,
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    disabledContainerColor = disabledFieldBg,
                                    disabledBorderColor = borderGray,
                                    disabledTextColor = Color(0xFF475569)
                                )
                            )
                        }

                        // Ghi chú
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Ghi chú",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                            OutlinedTextField(
                                value = note,
                                onValueChange = { viewModel.updateNote(it) },
                                placeholder = {
                                    Text(
                                        text = "Ví dụ: Hàng giao kèm hóa đơn số 8892",
                                        fontSize = 13.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = primaryBlue,
                                    unfocusedBorderColor = borderGray
                                )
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
                    ) {
                        Row(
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
                            TextButton(
                                onClick = { showManualAddDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = primaryBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Chọn thủ công",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryBlue
                                )
                            }
                        }

                        // Nút BẮT ĐẦU QUÉT MÃ VẠCH LIÊN TỤC
                        OutlinedButton(
                            onClick = { showBarcodeScanner = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = softGrayBg,
                                contentColor = primaryBlue
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BẮT ĐẦU QUÉT MÃ VẠCH LIÊN TỤC",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (selectedItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(softGrayBg)
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Chưa có sản phẩm nào. Quét mã hoặc chọn thủ công.",
                                    fontSize = 12.sp,
                                    color = textMuted
                                )
                            }
                        } else {
                            selectedItems.forEach { item ->
                                InboundProductItemCard(
                                    item = item,
                                    onIncrement = { viewModel.incrementItemQuantity(item.productId) },
                                    onDecrement = { viewModel.decrementItemQuantity(item.productId) },
                                    onEditClick = { editingItem = item },
                                    onRemoveClick = { viewModel.removeItem(item.productId) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun InboundProductItemCard(
    item: InboundReceiptItemState,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val currencyFormatter = remember { NumberFormat.getInstance(Locale("vi", "VN")) }
    val formattedPrice = "${currencyFormatter.format(item.unitPrice)} đ"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() },
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hàng 1: Tên sản phẩm (SKU) + HSD + nút xóa
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.productName} (${item.sku})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "HSD: ${item.expiryDate ?: "Chưa nhập"}",
                    fontSize = 11.sp,
                    color = Color(0xFF64748B)
                )

                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier
                        .size(22.dp)
                        .padding(start = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Xóa sản phẩm",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Hàng 2: Bộ tăng giảm số lượng (-) [qty] (+) và nhãn "Số lượng"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onDecrement,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "−",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF334155)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.quantity.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }

                    Surface(
                        onClick = onIncrement,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF334155)
                            )
                        }
                    }
                }

                Text(
                    text = "Số lượng",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B)
                )
            }

            // Hàng 3: Đơn giá nhập (bấm vào thẻ để chỉnh sửa giá/HSD)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đơn giá nhập: $formattedPrice",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF334155)
                )
                Text(
                    text = "Sửa giá / HSD",
                    fontSize = 11.sp,
                    color = Color(0xFF1D61E7),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ManualAddInboundProductDialog(
    products: List<ProductResponse>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmAdd: (ProductResponse, Int, Double, String?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedProduct by remember { mutableStateOf<ProductResponse?>(null) }
    var qtyText by remember { mutableStateOf("1") }
    var priceText by remember { mutableStateOf("") }
    var expiryText by remember { mutableStateOf("") }
    val expiryError = remember(expiryText) { validateExpiryDateInput(expiryText) }

    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) products
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.sku.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (selectedProduct == null) "Chọn sản phẩm nhập kho" else "Chi tiết nhập hàng",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            if (selectedProduct == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Tìm tên hoặc mã SKU...", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (filteredProducts.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Không tìm thấy sản phẩm", color = Color.Gray, fontSize = 13.sp)
                            TextButton(onClick = onRefresh) {
                                Text("Tải lại danh sách")
                            }
                        }
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            items(filteredProducts, key = { it.id }) { prod ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedProduct = prod
                                            priceText = if (prod.importPrice > 0) {
                                                prod.importPrice.toLong().toString()
                                            } else ""
                                        }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${prod.name} (${prod.sku})",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Tồn hiện tại: ${prod.stock} • Giá nhập gợi ý: ${prod.importPrice.toLong()} đ",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            } else {
                val prod = selectedProduct!!
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${prod.name} (${prod.sku})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Số lượng nhập (*)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Đơn giá nhập (VNĐ) (*)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = expiryText,
                        onValueChange = { expiryText = it },
                        label = { Text("Hạn sử dụng (YYYY-MM-DD)") },
                        placeholder = { Text("Ví dụ: 2027-12-31") },
                        isError = expiryError != null,
                        supportingText = {
                            if (expiryError != null) {
                                Text(text = expiryError)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            if (selectedProduct != null) {
                val qty = qtyText.toIntOrNull() ?: 0
                val price = priceText.toDoubleOrNull() ?: 0.0
                Button(
                    enabled = qty > 0 && price > 0.0 && expiryError == null,
                    onClick = {
                        if (qty > 0 && price > 0.0 && expiryError == null) {
                            onConfirmAdd(
                                selectedProduct!!,
                                qty,
                                price,
                                expiryText.trim().ifBlank { null }
                            )
                        }
                    }
                ) {
                    Text("Thêm vào phiếu")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (selectedProduct != null) selectedProduct = null else onDismiss()
                }
            ) {
                Text(if (selectedProduct != null) "Quay lại" else "Đóng")
            }
        }
    )
}

@Composable
private fun EditInboundItemDialog(
    item: InboundReceiptItemState,
    onDismiss: () -> Unit,
    onSave: (Double, String?) -> Unit
) {
    var priceText by remember {
        mutableStateOf(if (item.unitPrice > 0) item.unitPrice.toLong().toString() else "")
    }
    var expiryText by remember { mutableStateOf(item.expiryDate.orEmpty()) }
    val expiryError = remember(expiryText) { validateExpiryDateInput(expiryText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Cập nhật ${item.productName}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Đơn giá nhập (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = expiryText,
                    onValueChange = { expiryText = it },
                    label = { Text("Hạn sử dụng (YYYY-MM-DD)") },
                    placeholder = { Text("Ví dụ: 2027-12-31") },
                    isError = expiryError != null,
                    supportingText = {
                        if (expiryError != null) {
                            Text(text = expiryError)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val price = priceText.toDoubleOrNull() ?: 0.0
            Button(
                enabled = price > 0 && expiryError == null,
                onClick = {
                    if (price > 0 && expiryError == null) {
                        onSave(price, expiryText.trim().ifBlank { null })
                    }
                }
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}