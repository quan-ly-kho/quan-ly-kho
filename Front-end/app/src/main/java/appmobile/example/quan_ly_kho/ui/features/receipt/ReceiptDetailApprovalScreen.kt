package appmobile.example.quan_ly_kho.ui.features.receipt

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptDetailResponseDto
import appmobile.example.quan_ly_kho.data.model.receipt.ReceiptItemDetailDto
import appmobile.example.quan_ly_kho.data.model.receipt.RejectReceiptRequest
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailApprovalScreen(
    receiptId: Long,
    userRole: String,
    onBackClick: () -> Unit,
    onActionCompleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var receiptDetail by remember { mutableStateOf<ReceiptDetailResponseDto?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    // State Popup từ chối (ST-3.04.7)
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectionReason by remember { mutableStateOf("") }
    var reasonError by remember { mutableStateOf<String?>(null) }

    val isManager = remember(userRole) {
        userRole.equals("MANAGER", ignoreCase = true) ||
                userRole.equals("ADMIN", ignoreCase = true) ||
                userRole.contains("Quản lý", ignoreCase = true)
    }

    LaunchedEffect(receiptId) {
        isLoading = true
        try {
            val res = RetrofitClient.apiService.getReceiptDetail(receiptId)
            if (res.isSuccessful && res.body()?.success == true) {
                receiptDetail = res.body()?.data
            } else {
                Toast.makeText(context, res.body()?.message ?: "Không tải được chi tiết phiếu", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi mạng: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "CHI TIẾT PHIẾU DUYỆT",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = Color(0xFF1E293B)
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            val detail = receiptDetail
            // Chỉ hiển thị 2 nút hành động khi phiếu đang PENDING và tài khoản là Quản lý
            if (detail != null && detail.status.equals("PENDING", ignoreCase = true) && isManager) {
                Surface(color = Color.White, shadowElevation = 8.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Nút TỪ CHỐI
                        Button(
                            onClick = {
                                rejectionReason = ""
                                reasonError = null
                                showRejectDialog = true
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = Color(0xFFB91C1C)
                            )
                        ) {
                            Text("TỪ CHỐI", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        // Nút ĐỒNG Ý
                        Button(
                            onClick = {
                                scope.launch {
                                    isSubmitting = true
                                    try {
                                        val res = RetrofitClient.apiService.approveInventoryReceipt(detail.id)
                                        if (res.isSuccessful && res.body()?.success == true) {
                                            Toast.makeText(
                                                context,
                                                "Đã duyệt phiếu ${detail.receiptCode} và cập nhật tồn kho!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            onActionCompleted()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                res.body()?.message ?: "Duyệt phiếu thất bại!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Lỗi kết nối: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        isSubmitting = false
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1D63DC),
                                contentColor = Color.White
                            )
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("ĐỒNG Ý", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        },
        containerColor = Color(0xFFF8FAFC)
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1D63DC))
            }
        } else if (receiptDetail != null) {
            val detail = receiptDetail!!
            val isInbound = detail.receiptType.equals("INBOUND", ignoreCase = true)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Card 1: THÔNG TIN CHUNG
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "THÔNG TIN CHUNG",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )

                            Text("Mã phiếu:", fontSize = 13.sp, color = Color(0xFF64748B))
                            Text(
                                text = detail.receiptCode,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Trạng thái:   ", fontSize = 13.sp, color = Color(0xFF64748B))
                                StatusBadgeChip(status = detail.status)
                            }

                            HorizontalDivider(color = Color(0xFFF1F5F9))

                            InfoRowItem("Người tạo:", detail.createdByName ?: "Nhân viên kho")
                            InfoRowItem("Ngày tạo:", detail.createdAt?.take(16)?.replace("T", " - ") ?: "--")
                            InfoRowItem(
                                label = if (isInbound) "Đơn vị giao:" else "Khu vực nhận:",
                                value = if (isInbound) {
                                    detail.supplierName ?: "Không xác định"
                                } else {
                                    detail.destinationLocation ?: "Quầy trưng bày"
                                }
                            )

                            if (!detail.note.isNullOrBlank()) {
                                InfoRowItem("Ghi chú:", detail.note)
                            }

                            if (!detail.rejectionReason.isNullOrBlank()) {
                                Surface(
                                    color = Color(0xFFFEF2F2),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Lý do từ chối: ${detail.rejectionReason}",
                                        color = Color(0xFFB91C1C),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 2: DANH SÁCH MẶT HÀNG CHỜ DUYỆT
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "DANH SÁCH MẶT HÀNG CHỜ DUYỆT (${detail.details.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )

                            detail.details.forEach { item ->
                                ApprovalProductItemCard(item = item, isInbound = isInbound)
                            }
                        }
                    }
                }
            }
        }
    }

    // ST-3.04.7: POPUP / DIALOG LÝ DO TỪ CHỐI PHIẾU
    if (showRejectDialog && receiptDetail != null) {
        Dialog(onDismissRequest = { if (!isSubmitting) showRejectDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "LÝ DO TỪ CHỐI PHIẾU",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Vui lòng nhập lý do từ chối (bắt buộc):",
                        fontSize = 13.sp,
                        color = Color(0xFF475569)
                    )

                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = {
                            rejectionReason = it
                            if (it.isNotBlank()) reasonError = null
                        },
                        placeholder = {
                            Text("Sai số lượng thực tế so với hóa đơn...", color = Color(0xFF94A3B8), fontSize = 13.sp)
                        },
                        isError = reasonError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        shape = RoundedCornerShape(10.dp)
                    )

                    if (reasonError != null) {
                        Text(reasonError!!, color = Color(0xFFDC2626), fontSize = 12.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showRejectDialog = false },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(0.38f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = Color(0xFF334155)
                            )
                        ) {
                            Text("HỦY", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        Button(
                            onClick = {
                                val cleanReason = rejectionReason.trim()
                                if (cleanReason.isEmpty()) {
                                    reasonError = "Vui lòng nhập lý do từ chối!"
                                    return@Button
                                }
                                scope.launch {
                                    isSubmitting = true
                                    try {
                                        val res = RetrofitClient.apiService.rejectInventoryReceipt(
                                            id = receiptDetail!!.id,
                                            request = RejectReceiptRequest(cleanReason)
                                        )
                                        if (res.isSuccessful && res.body()?.success == true) {
                                            showRejectDialog = false
                                            Toast.makeText(
                                                context,
                                                "Đã từ chối phiếu ${receiptDetail!!.receiptCode}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            onActionCompleted()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                res.body()?.message ?: "Từ chối phiếu thất bại!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Lỗi kết nối: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        isSubmitting = false
                                    }
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(0.62f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1D63DC),
                                contentColor = Color.White
                            )
                        ) {
                            Text("XÁC NHẬN TỪ CHỐI", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRowItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFF64748B), modifier = Modifier.weight(0.35f))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1E293B),
            modifier = Modifier.weight(0.65f)
        )
    }
}

@Composable
private fun StatusBadgeChip(status: String) {
    val (bg, fg, label) = when (status.uppercase()) {
        "PENDING" -> Triple(Color(0xFFFEF3C7), Color(0xFFB45309), "CHỜ DUYỆT")
        "APPROVED" -> Triple(Color(0xFFDCFCE7), Color(0xFF15803D), "ĐÃ DUYỆT")
        "REJECTED" -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "TỪ CHỐI")
        else -> Triple(Color(0xFFF1F5F9), Color(0xFF475569), status)
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ApprovalProductItemCard(item: ReceiptItemDetailDto, isInbound: Boolean) {
    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }
    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.productName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Text(
                text = "SKU: ${item.sku}",
                fontSize = 12.sp,
                color = Color(0xFF64748B)
            )
            Spacer(Modifier.height(2.dp))
            InfoRowItem(
                label = if (isInbound) "Số lượng nhập:" else "Số lượng xuất:",
                value = "${item.quantity} ${item.unit ?: "Cái"}"
            )
            if (item.unitPrice > 0) {
                InfoRowItem(
                    label = "Đơn giá:",
                    value = "${currencyFormatter.format(item.unitPrice)} đ"
                )
            }
            if (!item.expiryDate.isNullOrBlank()) {
                InfoRowItem(label = "HSD:", value = item.expiryDate.take(10))
            }
        }
    }
}