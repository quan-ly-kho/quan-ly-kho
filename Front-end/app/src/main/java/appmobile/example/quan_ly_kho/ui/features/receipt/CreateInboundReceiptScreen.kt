package appmobile.example.quan_ly_kho.ui.features.receipt

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import appmobile.example.quan_ly_kho.data.local.SessionManager
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import kotlinx.coroutines.launch
import java.util.Locale

private val PrimaryBlue = Color(0xFF1D61E7)
private val ScreenBg = Color(0xFFF6F7F9)
private val ReadOnlyBg = Color(0xFFF0F1F5)
private val BorderGray = Color(0xFFE2E5EC)
private val TextDark = Color(0xFF1A1D26)
private val TextMuted = Color(0xFF6B7280)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateInboundReceiptScreen(
    onBackClick: () -> Unit,
    onSubmitSuccess: () -> Unit,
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

    var isInbound by remember { mutableStateOf(true) }
    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var showProductPickerDialog by remember { mutableStateOf(false) }
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    val receiptType = if (isInbound) "INBOUND" else "OUTBOUND"
    val autoReceiptCode = receiptCodes[receiptType] ?: if (isInbound) "PNK-..." else "PXK-..."

    val creatorDisplay = remember {
        val name = SessionManager.userName?.takeIf { it.isNotBlank() } ?: "Người dùng"
        val role = SessionManager.userRole?.takeIf { it.isNotBlank() }
        if (role != null) "$name ($role)" else name
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is CreateInboundUiState.Success -> {
                Toast.makeText(
                    context,
                    "Đã tạo phiếu ${state.receipt.receiptCode} (${state.receipt.status})",
                    Toast.LENGTH_LONG
                ).show()
                viewModel.resetForm()
                onSubmitSuccess()
            }
            is CreateInboundUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.clearStatus()
            }
            else -> Unit
        }
    }

    val isSubmitting = uiState is CreateInboundUiState.Loading
    val totalQuantity = remember(selectedItems) { selectedItems.sumOf { it.quantity } }
    val totalAmount = remember(selectedItems) { selectedItems.sumOf { it.lineTotal } }
    val hasUnsavedChanges = selectedSupplier != null ||
            destinationLocation.isNotBlank() ||
            note.isNotBlank() ||
            selectedItems.isNotEmpty()

    val leaveScreen = {
        viewModel.resetForm()
        onBackClick()
    }
    val requestBack = {
        if (hasUnsavedChanges) {
            showDiscardConfirmation = true
        } else {
            leaveScreen()
        }
    }

    BackHandler(enabled = !showDiscardConfirmation) {
        requestBack()
    }

    LaunchedEffect(isInbound) {
        viewModel.loadNextReceiptCode(receiptType)
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = ScreenBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = requestBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Quay lại",
                            tint = TextDark,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "TẠO PHIẾU NHẬP / XUẤT KHO",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = requestBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("btn_cancel_receipt"),
                        shape = RoundedCornerShape(10.dp),
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF1F2F6),
                            contentColor = Color(0xFF374151),
                            disabledContainerColor = Color(0xFFF1F2F6).copy(alpha = 0.6f),
                            disabledContentColor = Color(0xFF374151).copy(alpha = 0.5f)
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
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("btn_submit_receipt"),
                        shape = RoundedCornerShape(10.dp),
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryBlue,
                            contentColor = Color.White
                        )
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "GỬI PHIẾU CHỜ DUYỆT",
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
                .imeNestedScroll()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("lazy_column_receipt"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (isLoadingOptions) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = PrimaryBlue
                    )
                }
            }

            // 1. LOẠI PHIẾU (Segmented toggle giống ảnh)
            item {
                SectionCard {
                    Text(
                        text = "LOẠI PHIẾU:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF3F4F6))
                            .padding(2.dp)
                    ) {
                        SegmentTab(
                            title = "Phiếu Nhập Kho",
                            selected = isInbound,
                            onClick = { isInbound = true },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentTab(
                            title = "Phiếu Xuất Kho",
                            selected = !isInbound,
                            onClick = { isInbound = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. THÔNG TIN CHUNG
            item {
                SectionCard {
                    Text(
                        text = "THÔNG TIN CHUNG:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Mã phiếu (Tự động)
                    FieldCaption(
                        text = if (isInbound) "Mã phiếu nhập (Tự động)" else "Mã phiếu xuất (Tự động)"
                    )
                    ReadOnlyFieldBox(text = autoReceiptCode)

                    Spacer(modifier = Modifier.height(12.dp))

                    // Nhà cung cấp (*)
                    FieldCaption(text = if (isInbound) "Nhà cung cấp (*)" else "Đơn vị nhận (*)")
                    ExposedDropdownMenuBox(
                        expanded = supplierMenuExpanded,
                        onExpandedChange = { supplierMenuExpanded = !supplierMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedSupplier?.supplierName ?: "",
                            onValueChange = {},
                            readOnly = true,
                            placeholder = {
                                Text(
                                    text = "Chọn nhà cung cấp",
                                    fontSize = 13.sp,
                                    color = Color(0xFF9CA3AF)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = TextMuted
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryBlue,
                                unfocusedBorderColor = BorderGray,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("dropdown_supplier")
                        )

                        ExposedDropdownMenu(
                            expanded = supplierMenuExpanded,
                            onDismissRequest = { supplierMenuExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            if (suppliers.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Không có dữ liệu nhà cung cấp", fontSize = 13.sp) },
                                    onClick = { supplierMenuExpanded = false },
                                    enabled = false
                                )
                            } else {
                                suppliers.forEach { supplier ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = supplier.supplierName,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = TextDark
                                                )
                                                if (!supplier.phone.isNullOrBlank()) {
                                                    Text(
                                                        text = "SĐT: ${supplier.phone}",
                                                        fontSize = 11.sp,
                                                        color = TextMuted
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            viewModel.selectSupplier(supplier)
                                            supplierMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Người lập phiếu
                    FieldCaption(text = "Người lập phiếu")
                    ReadOnlyFieldBox(text = creatorDisplay)

                    Spacer(modifier = Modifier.height(12.dp))

                    FieldCaption(
                        text = if (isInbound) "Vị trí nhập (tuỳ chọn)" else "Vị trí nhận (tuỳ chọn)"
                    )
                    OutlinedTextField(
                        value = destinationLocation,
                        onValueChange = { viewModel.updateDestinationLocation(it) },
                        placeholder = {
                            Text(
                                text = if (isInbound) "VD: Kho chính - Kệ A1" else "VD: Cửa hàng - Khu vực A",
                                fontSize = 13.sp,
                                color = Color(0xFF9CA3AF)
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = BorderGray,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Ghi chú
                    FieldCaption(text = "Ghi chú")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { viewModel.updateNote(it) },
                        placeholder = {
                            Text(
                                text = "Ví dụ: Hàng giao kèm hóa đơn số 8892",
                                fontSize = 13.sp,
                                color = Color(0xFF9CA3AF)
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = BorderGray,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 3. DANH SÁCH SẢN PHẨM
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DANH SÁCH SẢN PHẨM:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        TextButton(
                            onClick = { showProductPickerDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("btn_open_product_picker")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Chọn SP",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryBlue
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Nút Bắt đầu quét mã vạch liên tục (mở dialog chọn/quét sản phẩm)
                    Button(
                        onClick = { showProductPickerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("btn_scan_barcode_receipt"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF3F5F9),
                            contentColor = PrimaryBlue
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BẮT ĐẦU QUÉT MÃ VẠCH LIÊN TỤC",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (selectedItems.isEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showProductPickerDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFAFBFD),
                            border = BorderStroke(1.dp, Color(0xFFECEEF3))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Chưa có sản phẩm nào trong phiếu",
                                    fontSize = 13.sp,
                                    color = TextMuted
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Nhấn để thêm sản phẩm (chọn trùng sẽ tự cộng dồn)",
                                    fontSize = 11.sp,
                                    color = PrimaryBlue
                                )
                            }
                        }
                    }
                }
            }

            if (selectedItems.isNotEmpty()) {
                items(selectedItems, key = { it.productId }) { item ->
                    InboundReceiptItemCard(
                        item = item,
                        onIncrement = { viewModel.incrementItemQuantity(item.productId) },
                        onDecrement = { viewModel.decrementItemQuantity(item.productId) },
                        onQuantityChange = { qty -> viewModel.updateItemQuantity(item.productId, qty) },
                        onUnitPriceChange = { price -> viewModel.updateItemUnitPrice(item.productId, price) },
                        onExpiryChange = { exp -> viewModel.updateItemExpiryDate(item.productId, exp) },
                        onRemove = { viewModel.removeItem(item.productId) }
                    )
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEEF3FD),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tổng: ${selectedItems.size} mặt hàng ($totalQuantity SP)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextDark
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%,.0f đ", totalAmount),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(showProductPickerDialog) {
        if (showProductPickerDialog) viewModel.refreshProducts()
    }

    if (showProductPickerDialog) {
        ProductPickerDialog(
            products = availableProducts,
            isLoading = isLoadingOptions,
            onDismiss = { showProductPickerDialog = false },
            onSelectProduct = { product ->
                viewModel.addOrAccumulateProduct(product, quantityToAdd = 1)
                Toast.makeText(
                    context,
                    "Đã thêm/cộng dồn: ${product.name}",
                    Toast.LENGTH_SHORT
                ).show()
                showProductPickerDialog = false
            }
        )
    }

    if (showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text("Hủy phiếu chưa lưu?") },
            text = { Text("Thông tin đã nhập sẽ bị mất nếu bạn rời khỏi màn hình này.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        leaveScreen()
                    }
                ) {
                    Text("Hủy phiếu")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmation = false }) {
                    Text("Tiếp tục nhập")
                }
            }
        )
    }
}

@Composable
private fun SegmentTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) PrimaryBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else TextMuted
        )
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        shadowElevation = 0.5.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
private fun FieldCaption(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = Color(0xFF4B5563),
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

private fun formatExpiryDateInput(value: String): String {
    val digits = value.filter { it.isDigit() }.take(8)
    return buildString {
        append(digits.take(4))
        if (digits.length > 4) {
            append('-')
            append(digits.substring(4, minOf(6, digits.length)))
        }
        if (digits.length > 6) {
            append('-')
            append(digits.substring(6))
        }
    }
}

@Composable
private fun ReadOnlyFieldBox(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = ReadOnlyBg,
        border = BorderStroke(1.dp, BorderGray)
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = Color(0xFF374151),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
        )
    }
}

@Composable
private fun InboundReceiptItemCard(
    item: InboundReceiptItemState,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onUnitPriceChange: (Double) -> Unit,
    onExpiryChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val quantityBringIntoViewRequester = remember(item.productId) { BringIntoViewRequester() }
    val priceBringIntoViewRequester = remember(item.productId) { BringIntoViewRequester() }
    val expiryBringIntoViewRequester = remember(item.productId) { BringIntoViewRequester() }

    var priceText by remember(item.productId) {
        mutableStateOf(if (item.unitPrice > 0) item.unitPrice.toLong().toString() else "0")
    }
    var expiryText by remember(item.productId) {
        mutableStateOf(item.expiryDate ?: "")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFECEEF3)),
        shadowElevation = 0.5.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.productName} (${item.sku})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (expiryText.isNotBlank()) "HSD: $expiryText" else "Tồn: ${item.availableStock}",
                    fontSize = 11.sp,
                    color = TextMuted
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xoá sản phẩm",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Hàng số lượng (- [qty] +) và nhãn "Số lượng" giống mẫu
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
                        color = Color(0xFFF1F3F6),
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_dec_qty")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Giảm số lượng",
                                tint = TextDark,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = item.quantity.toString(),
                        onValueChange = { value ->
                            val parsed = value.filter { it.isDigit() }.toIntOrNull()
                            if (parsed != null && parsed > 0) {
                                onQuantityChange(parsed)
                            }
                        },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextDark
                        ),
                        shape = RoundedCornerShape(6.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryBlue,
                            unfocusedBorderColor = BorderGray,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        ),
                        modifier = Modifier
                            .bringIntoViewRequester(quantityBringIntoViewRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    coroutineScope.launch {
                                        quantityBringIntoViewRequester.bringIntoView()
                                    }
                                }
                            }
                            .width(64.dp)
                            .testTag("input_qty")
                    )

                    Surface(
                        onClick = onIncrement,
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF1F3F6),
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("btn_inc_qty")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Tăng số lượng",
                                tint = TextDark,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Số lượng",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }

            // Đơn giá nhập & HSD / Thành tiền
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { value ->
                        val numericValue = value.filter(Char::isDigit)
                        priceText = numericValue
                        onUnitPriceChange(numericValue.toDoubleOrNull() ?: 0.0)
                    },
                    label = { Text("Đơn giá nhập", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = BorderGray
                    ),
                    modifier = Modifier
                        .bringIntoViewRequester(priceBringIntoViewRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                coroutineScope.launch {
                                    priceBringIntoViewRequester.bringIntoView()
                                }
                            }
                        }
                        .weight(1f)
                        .testTag("input_unit_price")
                )

                OutlinedTextField(
                    value = expiryText,
                    onValueChange = { value ->
                        val formattedDate = formatExpiryDateInput(value)
                        expiryText = formattedDate
                        onExpiryChange(formattedDate)
                    },
                    label = { Text("HSD", fontSize = 11.sp) },
                    placeholder = { Text("YYYY-MM-DD", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = BorderGray
                    ),
                    modifier = Modifier
                        .bringIntoViewRequester(expiryBringIntoViewRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                coroutineScope.launch {
                                    expiryBringIntoViewRequester.bringIntoView()
                                }
                            }
                        }
                        .width(120.dp)
                        .testTag("input_expiry_date")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Đơn giá nhập: ${String.format(Locale.getDefault(), "%,.0f đ", item.unitPrice)}",
                    fontSize = 12.sp,
                    color = Color(0xFF374151)
                )
                Text(
                    text = "Thành tiền: ${String.format(Locale.getDefault(), "%,.0f đ", item.lineTotal)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
            }
        }
    }
}

@Composable
private fun ProductPickerDialog(
    products: List<ProductResponse>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSelectProduct: (ProductResponse) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) products
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.sku.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Chọn sản phẩm nhập kho",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextDark
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm theo tên hoặc SKU...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = BorderGray
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_search_product_dialog")
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                    }
                } else if (filteredProducts.isEmpty()) {
                    Text(
                        text = "Không tìm thấy sản phẩm phù hợp",
                        fontSize = 13.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFAFBFD),
                                border = BorderStroke(1.dp, Color(0xFFECEEF3)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProduct(product) }
                                    .testTag("item_product_picker")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "SKU: ${product.sku} • Tồn: ${product.stock}",
                                            fontSize = 11.sp,
                                            color = TextMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Giá nhập: ${
                                            String.format(
                                                Locale.getDefault(),
                                                "%,.0f đ",
                                                product.importPrice
                                            )
                                        }",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue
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
                Text("Đóng", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}