package appmobile.example.quan_ly_kho.ui.features.stocktake



import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeSessionItem
import androidx.compose.ui.graphics.Color
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StocktakeListScreen(
    viewModel: StocktakeViewModel,
    canCreateStocktake: Boolean,
    onBackClick: () -> Unit,
    onCreateClick: () -> Unit,
    onSessionClick: (StocktakeSessionItem) -> Unit
) {
    val uiState by viewModel.listUiState.collectAsState()
    val statusOptions = listOf("Tất cả", "Đang kiểm", "Đã chốt")
    var selectedStatus by remember { mutableStateOf("Tất cả") }
    var statusExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "QUẢN LÝ KIỂM KHO",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0) // Khử khoảng trắng thừa phía trên
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. NÚT TẠO KỲ KIỂM KHO MỚI (DISABLE ĐỐI VỚI THỦ KHO)
            Button(
                onClick = onCreateClick,
                enabled = canCreateStocktake,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = Color(0xFFCBD5E1),
                    disabledContentColor = Color(0xFF64748B)
                )
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "TẠO KỲ KIỂM KHO MỚI",
                    fontWeight = FontWeight.Bold
                )
            }

            // 2. NÚT LỌC TRẠNG THÁI
            Box {
                OutlinedButton(onClick = { statusExpanded = true }) {
                    Text(text = "Trạng thái: $selectedStatus")
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null
                    )
                }
                DropdownMenu(
                    expanded = statusExpanded,
                    onDismissRequest = { statusExpanded = false }
                ) {
                    statusOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                statusExpanded = false
                                selectedStatus = option
                                viewModel.fetchSessions(option)
                            }
                        )
                    }
                }
            }

            // 3. DANH SÁCH KỲ KIỂM KHO
            when (val state = uiState) {
                is StocktakeListUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is StocktakeListUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is StocktakeListUiState.Success -> {
                    Text(
                        text = "DANH SÁCH (${state.sessions.size} kỳ kiểm kho)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    if (state.sessions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "Chưa có kỳ kiểm kho nào.")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.sessions, key = { it.sessionId }) { item ->
                                StocktakeSessionCard(
                                    item = item,
                                    onClick = { onSessionClick(item) }
                                )
                            }
                        }
                    }
                }
            }
        } // <-- Đóng Column tại đây
    }
}


@Composable
private fun StocktakeSessionCard(
    item: StocktakeSessionItem,@OptIn(ExperimentalMaterial3Api::class)

    onClick: () -> Unit
) {
    val isOpen = item.status.equals("Open", ignoreCase = true)

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mã kỳ: ${item.code}",
                    fontWeight = FontWeight.Bold
                )
                AssistChip(
                    onClick = {},
                    label = {
                        Text(if (isOpen) "Đang kiểm" else "Đã chốt")
                    }
                )
            }

            Text(
                text = "Tên đợt: ${item.name}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Người phụ trách: ${item.assignedToName ?: "Chưa phân công"}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Ngày tạo: ${item.createdAt.take(10)} • ${item.totalItems} mặt hàng",
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = onClick) {
                    Text(if (isOpen) "TIẾP TỤC" else "XEM KẾT QUẢ")
                }
            }
        }
    }
}