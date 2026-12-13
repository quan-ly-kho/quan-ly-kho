package appmobile.example.quan_ly_kho.ui.features.stocktake

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import appmobile.example.quan_ly_kho.ui.features.product.BarcodeScannerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StocktakeCountScreen(
    viewModel: StocktakeViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.countUiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val context = LocalContext.current

    var showCameraScanner by remember { mutableStateOf(false) }
    var showManualScanDialog by remember { mutableStateOf(false) }
    var manualBarcodeInput by remember { mutableStateOf("") }
    var showConfirmCompleteDialog by remember { mutableStateOf(false) }

    // ST-4.02.6: Tự động cuộn (scroll) đến đúng mặt hàng vừa quét mã vạch
    LaunchedEffect(uiState.scrollToIndex) {
        val targetIndex = uiState.scrollToIndex
        if (targetIndex != null && targetIndex in uiState.items.indices) {
            listState.animateScrollToItem(targetIndex)
            viewModel.consumeScrollEvent()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeCountSnackbar()
        }
    }

    LaunchedEffect(uiState.isCompletedSuccess) {
        if (uiState.isCompletedSuccess) {
            val msg = uiState.snackbarMessage ?: "Gửi kết quả kiểm kê thành công!"
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.consumeCountSnackbar()
            viewModel.consumeCompletedEvent()
            onBackClick()
        }
    }

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (uiState.isReadOnly) "KẾT QUẢ KIỂM KHO" else "CHI TIẾT ĐẾM KIỂM KHO",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        if (uiState.code.isNotBlank()) {
                            Text(
                                text = "${uiState.code} • Đã đếm ${uiState.countedCount}/${uiState.items.size} SP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            manualBarcodeInput = ""
                            showManualScanDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Tìm theo mã vạch / SKU"
                        )
                    }

                    IconButton(
                        onClick = { showCameraScanner = true }
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Quét mã vạch",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0)
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Danh sách sản phẩm tự co gọn và cuộn được tới tận item cuối cùng khi mở bàn phím
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(
                        top = 10.dp,
                        bottom = if (isKeyboardOpen) 260.dp else 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(uiState.items, key = { _, item -> item.productId }) { index, item ->
                        StocktakeCountItemCard(
                            item = item,
                            isReadOnly = uiState.isReadOnly,
                            isHighlighted = uiState.highlightedProductId == item.productId,
                            onDecrement = { viewModel.decrementItemQty(item.productId) },
                            onIncrement = { viewModel.incrementItemQty(item.productId) },
                            onQtyChange = { newVal -> viewModel.updateItemActualQty(item.productId, newVal) },
                            onInputFocused = {
                                coroutineScope.launch {
                                    delay(220.milliseconds)
                                    listState.animateScrollToItem(index)
                                }
                            }
                        )
                    }
                }

                // Thanh 2 nút cố định ở chân màn hình (tạm ẩn khi đang mở bàn phím để nhường chỗ nhập liệu)
                if (!uiState.isReadOnly && !isKeyboardOpen) {
                    Surface(
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.saveDraftQuantities() },
                                enabled = !uiState.isSavingDraft && !uiState.isCompleting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                if (uiState.isSavingDraft) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("LƯU NHÁP", fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = { showConfirmCompleteDialog = true },
                                enabled = !uiState.isSavingDraft && !uiState.isCompleting,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                            ) {
                                if (uiState.isCompleting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Text("HOÀN THÀNH & GỬI", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Camera quét mã vạch dùng chung component BarcodeScannerDialog của nhóm
    if (showCameraScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scannedCode ->
                showCameraScanner = false
                viewModel.onBarcodeScanned(scannedCode)
            },
            onDismiss = {
                showCameraScanner = false
            },
            showManualInput = false
        )
    }

    // Dialog xác nhận chốt phiếu kiểm kê
    if (showConfirmCompleteDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmCompleteDialog = false },
            title = { Text("Xác nhận gửi kết quả kiểm kê", fontWeight = FontWeight.Bold) },
            text = {
                Text("Sau khi hoàn thành và gửi kết quả, phiếu kiểm kho ${uiState.code} sẽ bị khóa và không thể chỉnh sửa số lượng. Bạn chắc chắn muốn gửi?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmCompleteDialog = false
                        viewModel.submitCompleteStocktake()
                    }
                ) {
                    Text("Xác nhận gửi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmCompleteDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }

    // Dialog nhập mã vạch / SKU tìm nhanh
    if (showManualScanDialog) {
        AlertDialog(
            onDismissRequest = { showManualScanDialog = false },
            title = { Text("Tìm sản phẩm theo mã vạch", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = manualBarcodeInput,
                    onValueChange = { manualBarcodeInput = it },
                    label = { Text("Barcode hoặc SKU") },
                    placeholder = { Text("VD: 8934561230010 hoặc SKU-OMO-010") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualScanDialog = false
                        viewModel.onBarcodeScanned(manualBarcodeInput)
                    }
                ) {
                    Text("Tìm mặt hàng")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualScanDialog = false }) {
                    Text("Đóng")
                }
            }
        )
    }
}

@Composable
private fun StocktakeCountItemCard(
    item: StocktakeDetailUiItem,
    isReadOnly: Boolean,
    isHighlighted: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onQtyChange: (Int?) -> Unit,
    onInputFocused: () -> Unit = {}
) {
    // ST-4.02.5: Xử lý đổi màu trực quan độ chênh lệch (Thực tế - Lý thuyết)
    val diff = item.difference
    val (diffText, diffBgColor, diffTextColor) = when {
        diff == null -> Triple("Chưa đếm", Color(0xFFF1F5F9), Color(0xFF64748B))
        diff < 0 -> Triple("Chênh lệch: $diff (Hụt)", Color(0xFFFEE2E2), Color(0xFFDC2626))
        diff > 0 -> Triple("Chênh lệch: +$diff (Dư)", Color(0xFFDBEAFE), Color(0xFF2563EB))
        else -> Triple("Chênh lệch: 0 (Khớp)", Color(0xFFDCFCE7), Color(0xFF16A34A))
    }

    // Giữ text cục bộ cho ô nhập số lượng để xóa/gõ mượt mà không kẹt ký tự
    var textValue by remember(item.productId, item.actualQty) {
        mutableStateOf(item.actualQty?.toString() ?: "")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.productName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "SKU: ${item.sku} • Barcode: ${item.barcode.ifBlank { "N/A" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = diffBgColor
                ) {
                    Text(
                        text = diffText,
                        color = diffTextColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tồn lý thuyết",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${item.expectedQty} ${item.unit}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                // Cụm nhập số lượng thực tế kèm nút [-] [+] (ST-4.02.4)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrement,
                        enabled = !isReadOnly && (item.actualQty ?: 0) > 0,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Giảm")
                    }

                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { raw ->
                            val digitsOnly = raw.filter { it.isDigit() }
                            textValue = digitsOnly
                            onQtyChange(digitsOnly.toIntOrNull())
                        },
                        enabled = !isReadOnly,
                        singleLine = true,
                        placeholder = { Text("0", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                        textStyle = LocalTextStyle.current.copy(
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .width(84.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    onInputFocused()
                                }
                            }
                    )

                    FilledTonalIconButton(
                        onClick = onIncrement,
                        enabled = !isReadOnly,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tăng")
                    }
                }
            }
        }
    }
}